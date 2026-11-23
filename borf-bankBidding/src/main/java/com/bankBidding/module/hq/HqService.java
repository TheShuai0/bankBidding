package com.bankBidding.module.hq;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bankBidding.auth.CurrentUser;
import com.bankBidding.common.ErrorCode;
import com.bankBidding.common.PageResult;
import com.bankBidding.domain.BidEngine;
import com.bankBidding.module.bid.entity.Bid;
import com.bankBidding.module.bid.entity.BidAudit;
import com.bankBidding.module.bid.entity.BidPublic;
import com.bankBidding.module.bid.mapper.BidAuditMapper;
import com.bankBidding.module.bid.mapper.BidMapper;
import com.bankBidding.module.bid.mapper.BidPublicMapper;
import com.bankBidding.module.bid.service.BidQuerySupport;
import com.bankBidding.module.system.entity.Metric;
import com.bankBidding.module.system.entity.Org;
import com.bankBidding.module.system.entity.Round;
import com.bankBidding.module.system.entity.Season;
import com.bankBidding.module.system.mapper.RoundMapper;
import com.bankBidding.module.system.service.OrgService;
import com.bankBidding.module.system.service.SeasonService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 总行端：申报审核、结果公示、全行看板。 */
@Service
public class HqService {

    private static final Logger log = LoggerFactory.getLogger(HqService.class);
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    private final SeasonService seasonService;
    private final OrgService orgService;
    private final BidQuerySupport support;
    private final BidMapper bidMapper;
    private final BidAuditMapper auditMapper;
    private final BidPublicMapper publicMapper;
    private final RoundMapper roundMapper;

    public HqService(SeasonService seasonService, OrgService orgService, BidQuerySupport support,
                     BidMapper bidMapper, BidAuditMapper auditMapper, BidPublicMapper publicMapper,
                     RoundMapper roundMapper) {
        this.seasonService = seasonService;
        this.orgService = orgService;
        this.support = support;
        this.bidMapper = bidMapper;
        this.auditMapper = auditMapper;
        this.publicMapper = publicMapper;
        this.roundMapper = roundMapper;
    }

    public static String auditStatusText(String status) {
        if (status == null) {
            return "未提交";
        }
        return switch (status) {
            case Bid.SUBMITTED -> "待审核";
            case Bid.AUDIT_PASS -> "已通过";
            case Bid.AUDIT_REJECT -> "已退回";
            case Bid.DRAFT -> "草稿";
            default -> status;
        };
    }

    // ------------------------------------------------------------------
    // 申报审核
    // ------------------------------------------------------------------

    public PageResult<HqVO.AuditItem> audits(CurrentUser user, Integer roundNo, String status, int page, int size) {
        Season season = seasonService.current();
        Round round = roundNo == null ? seasonService.currentRound(season.getId())
                : seasonService.round(season.getId(), roundNo);
        List<HqVO.AuditItem> all = auditItems(season, round);
        String st = status == null ? "" : status.toUpperCase();
        List<HqVO.AuditItem> filtered = all.stream()
                .filter(it -> st.isBlank()
                        || ("PENDING".equals(st) && Bid.SUBMITTED.equals(it.status()))
                        || st.equals(it.status()))
                .toList();
        int from = Math.min((Math.max(page, 1) - 1) * size, filtered.size());
        int to = Math.min(from + size, filtered.size());
        return new PageResult<>(filtered.subList(from, to), filtered.size(), Math.max(page, 1), size);
    }

    private List<HqVO.AuditItem> auditItems(Season season, Round round) {
        List<Metric> metrics = seasonService.metrics(season.getId());
        List<BidEngine.TierDef> tiers = seasonService.tierDefs(season.getId());
        List<Bid> bids = support.roundBidsOfSeason(season.getId(), round.getRoundNo());
        List<BidAudit> audits = auditMapper.selectList(Wrappers.<BidAudit>lambdaQuery()
                .eq(BidAudit::getSeasonId, season.getId())
                .eq(BidAudit::getRoundNo, round.getRoundNo()));
        Map<Long, BidAudit> auditMap = new HashMap<>();
        audits.forEach(a -> auditMap.put(a.getOrgId(), a));

        Map<Long, Map<String, Bid>> byOrg = new LinkedHashMap<>();
        for (Bid b : bids) {
            byOrg.computeIfAbsent(b.getOrgId(), k -> new LinkedHashMap<>()).put(b.getMetricCode(), b);
        }
        List<Map.Entry<Long, Map<String, Bid>>> list = new ArrayList<>(byOrg.entrySet());
        list.sort(Comparator.comparing((Map.Entry<Long, Map<String, Bid>> e) -> {
            Bid any = e.getValue().values().iterator().next();
            return any.getSubmitTime() == null ? LocalDateTime.MIN : any.getSubmitTime();
        }).thenComparing(Map.Entry::getKey));

        List<HqVO.AuditItem> out = new ArrayList<>();
        for (Map.Entry<Long, Map<String, Bid>> e : list) {
            Long orgId = e.getKey();
            Org org = orgService.byId(orgId);
            Map<String, Bid> mine = e.getValue();
            Bid any = mine.values().iterator().next();
            String status = any.getStatus();
            if (Bid.DRAFT.equals(status)) {
                continue;
            }
            String classCode = org.getOrgClass();
            Long gate = round.gateOf(classCode);

            Map<String, Long> adds = new LinkedHashMap<>();
            Map<String, Long> cums = new LinkedHashMap<>();
            Map<String, Long> targets = new LinkedHashMap<>();
            List<String> fails = new ArrayList<>();
            int pass = 0;
            long totalAdd = 0;
            long totalCum = 0;
            long totalTarget = 0;
            BigDecimal qSum = BigDecimal.ZERO;
            for (Metric m : metrics) {
                Bid b = mine.get(m.getCode());
                long add = b == null || b.getAddValue() == null ? 0L : b.getAddValue();
                long cum = b == null || b.getCumValue() == null ? 0L : b.getCumValue();
                long alloc = b == null || b.getAllocSnapshot() == null ? 0L : b.getAllocSnapshot();
                adds.put(m.getCode(), add);
                cums.put(m.getCode(), cum);
                targets.put(m.getCode(), alloc + cum);
                totalAdd += add;
                totalCum += cum;
                totalTarget += alloc + cum;
                Long firstGate = firstGate(season.getId(), classCode);
                BigDecimal q = BidEngine.q(cum, firstGate == null ? 0 : firstGate);
                qSum = qSum.add(q);
                if (BidEngine.gateOk(add, gate) || round.isFinal()) {
                    pass++;
                } else {
                    fails.add(m.getName());
                }
            }
            BigDecimal q = metrics.isEmpty() ? BigDecimal.ZERO
                    : qSum.divide(BigDecimal.valueOf(metrics.size()), 2, RoundingMode.HALF_UP);
            BidEngine.TierDef tier = BidEngine.tierOf(q, tiers);
            BidAudit audit = auditMap.get(orgId);

            out.add(new HqVO.AuditItem(String.valueOf(orgId), org.getName(), org.getShortName(),
                    classCode, SeasonService.className(classCode), round.getRoundNo(),
                    adds, cums, targets, q, tier.name(), tier.tagClass(),
                    round.isFinal() ? metrics.size() : pass, metrics.size(), fails,
                    totalAdd, totalTarget, status, auditStatusText(status),
                    any.getSubmitTime() == null ? null : any.getSubmitTime().format(DT),
                    audit == null ? null : audit.getAuditorName(),
                    audit == null || audit.getAuditTime() == null ? null : audit.getAuditTime().format(DT),
                    audit == null || !BidAudit.REJECT.equals(audit.getResult()) ? null : audit.getRemark()));
        }
        return out;
    }

    private Long firstGate(Long seasonId, String classCode) {
        return seasonService.rounds(seasonId).stream()
                .filter(r -> r.getRoundNo() != null && r.getRoundNo() == 1)
                .findFirst()
                .map(r -> r.gateOf(classCode))
                .orElse(null);
    }

    public record AuditReq(Integer roundNo, List<Long> orgIds, String remark) {
    }

    @Transactional(rollbackFor = Exception.class)
    public void audit(CurrentUser user, AuditReq req, boolean pass) {
        if (!user.canAudit()) {
            throw ErrorCode.FORBIDDEN.ex("仅总行管理员可审核");
        }
        Season season = seasonService.current();
        Round round = seasonService.round(season.getId(), req.roundNo());
        List<Long> orgIds = req.orgIds() == null ? List.of() : req.orgIds();
        if (orgIds.isEmpty()) {
            throw ErrorCode.PARAM_INVALID.ex("请选择要审核的机构");
        }
        if (!pass && (req.remark() == null || req.remark().isBlank())) {
            throw ErrorCode.PARAM_INVALID.ex("退回必须填写原因");
        }
        for (Long orgId : orgIds) {
            List<Bid> bids = support.roundBids(season.getId(), orgId, round.getRoundNo());
            List<Bid> submitted = bids.stream()
                    .filter(b -> Bid.SUBMITTED.equals(b.getStatus()))
                    .toList();
            if (submitted.isEmpty()) {
                throw ErrorCode.PARAM_INVALID.ex(orgService.byId(orgId).getName() + " 本轮没有待审核的申报");
            }
            for (Bid b : submitted) {
                b.setStatus(pass ? Bid.AUDIT_PASS : Bid.AUDIT_REJECT);
                bidMapper.updateById(b);
            }
            BidAudit audit = auditMapper.selectOne(Wrappers.<BidAudit>lambdaQuery()
                    .eq(BidAudit::getSeasonId, season.getId())
                    .eq(BidAudit::getRoundNo, round.getRoundNo())
                    .eq(BidAudit::getOrgId, orgId).last("limit 1"));
            if (audit == null) {
                audit = new BidAudit();
                audit.setSeasonId(season.getId());
                audit.setRoundNo(round.getRoundNo());
                audit.setOrgId(orgId);
            }
            audit.setResult(pass ? BidAudit.PASS : BidAudit.REJECT);
            audit.setRemark(pass ? null : req.remark());
            audit.setAuditorId(user.userId());
            audit.setAuditorName(user.name());
            audit.setAuditTime(LocalDateTime.now());
            if (audit.getId() == null) {
                auditMapper.insert(audit);
            } else if (pass) {
                // MyBatis-Plus updateById 默认忽略 null 字段，通过时必须显式把退回原因清空
                auditMapper.update(null, Wrappers.<BidAudit>lambdaUpdate()
                        .eq(BidAudit::getId, audit.getId())
                        .set(BidAudit::getResult, BidAudit.PASS)
                        .set(BidAudit::getRemark, null)
                        .set(BidAudit::getAuditorId, user.userId())
                        .set(BidAudit::getAuditorName, user.name())
                        .set(BidAudit::getAuditTime, LocalDateTime.now()));
            } else {
                auditMapper.updateById(audit);
            }
        }
        log.info("audit {} round={} orgs={} by={}", pass ? "pass" : "reject", round.getRoundNo(), orgIds, user.userId());
    }

    // ------------------------------------------------------------------
    // 结果公示
    // ------------------------------------------------------------------

    public HqVO.PublicRound publicView(CurrentUser user, Integer roundNo) {
        Season season = seasonService.current();
        Round round = roundNo == null ? seasonService.currentRound(season.getId())
                : seasonService.round(season.getId(), roundNo);
        BidPublic pub = publicMapper.selectOne(Wrappers.<BidPublic>lambdaQuery()
                .eq(BidPublic::getSeasonId, season.getId())
                .eq(BidPublic::getRoundNo, round.getRoundNo()).last("limit 1"));
        String status = pub == null ? "NOT_PUBLISHED" : pub.getStatus();

        List<HqVO.AuditItem> items = auditItems(season, round);
        List<HqVO.Row> rows = new ArrayList<>();
        int submitCount = 0;
        int passCount = 0;
        List<Org> participating = orgService.participating(season.getId());
        Map<Long, HqVO.AuditItem> map = new HashMap<>();
        items.forEach(i -> map.put(Long.valueOf(i.orgId()), i));

        for (Org org : participating) {
            HqVO.AuditItem it = map.get(org.getId());
            if (it == null) {
                rows.add(new HqVO.Row(String.valueOf(org.getId()), org.getName(), org.getShortName(),
                        org.getOrgClass(), SeasonService.className(org.getOrgClass()),
                        "ABSENT", "未参与", Map.of(), Map.of(), Map.of(),
                        BigDecimal.ZERO, "—", "gray", 0, 3, List.of()));
                continue;
            }
            if (!Bid.DRAFT.equals(it.status())) {
                submitCount++;
            }
            if (Bid.AUDIT_PASS.equals(it.status())) {
                passCount++;
            }
            rows.add(new HqVO.Row(it.orgId(), it.orgName(), it.shortName(), it.orgClass(), it.className(),
                    it.status(), it.statusText(), it.add(), it.cum(), it.target(), it.q(),
                    it.tierName(), it.tagClass(), it.advPass(), it.advNeed(), it.advFails()));
        }
        int absent = participating.size() - submitCount;
        String statusText = switch (status) {
            case "PUBLISHED" -> "已公示";
            case "PUBLISHING" -> "公示中";
            case "CANCELED" -> "已撤销";
            default -> "未公示";
        };
        return new HqVO.PublicRound(round.getRoundNo(), round.getName(), round.getStatus(),
                status, statusText, participating.size(), submitCount, passCount, absent,
                pub == null ? null : pub.getPublicTime(), pub == null ? null : pub.getPublicBy(),
                pub == null ? null : pub.getCancelReason(),
                rows.stream().filter(r -> !"ABSENT".equals(r.status())).toList());
    }

    @Transactional(rollbackFor = Exception.class)
    public void publish(CurrentUser user, Integer roundNo) {
        if (!user.canAudit()) {
            throw ErrorCode.FORBIDDEN.ex("仅行领导可审核与公示");
        }
        Season season = seasonService.current();
        Round round = seasonService.round(season.getId(), roundNo);
        List<Bid> bids = support.roundBidsOfSeason(season.getId(), round.getRoundNo());
        long pending = bids.stream().filter(b -> Bid.SUBMITTED.equals(b.getStatus())).count();
        if (pending > 0) {
            throw ErrorCode.PARAM_INVALID.ex("尚有 " + pending + " 条申报未审核，不能公示");
        }
        if (bids.stream().noneMatch(b -> Bid.AUDIT_PASS.equals(b.getStatus()))) {
            throw ErrorCode.PARAM_INVALID.ex("本轮没有通过审核的申报，不能公示");
        }
        BidPublic pub = publicMapper.selectOne(Wrappers.<BidPublic>lambdaQuery()
                .eq(BidPublic::getSeasonId, season.getId())
                .eq(BidPublic::getRoundNo, round.getRoundNo()).last("limit 1"));
        if (pub == null) {
            pub = new BidPublic();
            pub.setSeasonId(season.getId());
            pub.setRoundNo(round.getRoundNo());
        }
        pub.setStatus("PUBLISHED");
        pub.setPublicTime(LocalDateTime.now());
        pub.setPublicBy(user.name());
        pub.setCancelTime(null);
        pub.setCancelReason(null);
        if (pub.getId() == null) {
            publicMapper.insert(pub);
        } else {
            publicMapper.updateById(pub);
        }
        round.setStatus("PUBLISHED");
        round.setPublicTime(LocalDateTime.now());
        roundMapper.updateById(round);
        seasonService.refreshNotices(season.getId());
        log.info("round published round={} by={}", round.getRoundNo(), user.userId());
    }

    public record CancelReq(Integer roundNo, String reason) {
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancelPublic(CurrentUser user, CancelReq req) {
        if (!user.canAudit()) {
            throw ErrorCode.FORBIDDEN.ex("仅行领导可审核与公示");
        }
        if (req.reason() == null || req.reason().isBlank()) {
            throw ErrorCode.PARAM_INVALID.ex("请填写撤销原因");
        }
        Season season = seasonService.current();
        Round round = seasonService.round(season.getId(), req.roundNo());
        BidPublic pub = publicMapper.selectOne(Wrappers.<BidPublic>lambdaQuery()
                .eq(BidPublic::getSeasonId, season.getId())
                .eq(BidPublic::getRoundNo, round.getRoundNo()).last("limit 1"));
        if (pub == null || !"PUBLISHED".equals(pub.getStatus())) {
            throw ErrorCode.PARAM_INVALID.ex("本轮尚未公示");
        }
        pub.setStatus("CANCELED");
        pub.setCancelTime(LocalDateTime.now());
        pub.setCancelReason(req.reason());
        publicMapper.updateById(pub);
        round.setStatus("CLOSED");
        round.setPublicTime(null);
        roundMapper.updateById(round);
        seasonService.refreshNotices(season.getId());
        log.info("public canceled round={} reason={} by={}", round.getRoundNo(), req.reason(), user.userId());
    }

    // ------------------------------------------------------------------
    // 全行看板
    // ------------------------------------------------------------------

    public HqVO.Overview overview(CurrentUser user, Integer roundNo) {
        Season season = seasonService.current();
        List<Round> rounds = seasonService.rounds(season.getId());
        Round round = roundNo == null ? seasonService.currentRound(season.getId())
                : seasonService.round(season.getId(), roundNo);
        List<Metric> metrics = seasonService.metrics(season.getId());
        List<BidEngine.TierDef> tiers = seasonService.tierDefs(season.getId());
        List<Org> orgs = orgService.participating(season.getId());
        List<Bid> bids = support.roundBidsOfSeason(season.getId(), round.getRoundNo());

        Map<Long, List<Bid>> byOrg = new LinkedHashMap<>();
        for (Bid b : bids) {
            if (BidQuerySupport.EFFECTIVE.contains(b.getStatus())) {
                byOrg.computeIfAbsent(b.getOrgId(), k -> new ArrayList<>()).add(b);
            }
        }
        int submittedOrgs = byOrg.size();
        int passedOrgs = (int) byOrg.values().stream()
                .filter(list -> list.stream().anyMatch(b -> Bid.AUDIT_PASS.equals(b.getStatus()))).count();
        int pending = (int) bids.stream().filter(b -> Bid.SUBMITTED.equals(b.getStatus())).count();

        List<String> absent = new ArrayList<>();
        BigDecimal qSum = BigDecimal.ZERO;
        int advItems = 0;
        int advOrgCount = 0;
        long allocTotal = 0;
        long cumTotal = 0;
        long targetTotal = 0;
        Map<String, Integer> tierCount = new LinkedHashMap<>();
        Map<String, long[]> metricStat = new LinkedHashMap<>();
        Map<String, BigDecimal> metricQSum = new LinkedHashMap<>();

        for (Org org : orgs) {
            List<Bid> mine = byOrg.getOrDefault(org.getId(), List.of());
            Map<String, Bid> map = new HashMap<>();
            mine.forEach(b -> map.put(b.getMetricCode(), b));
            if (mine.isEmpty()) {
                absent.add(org.getShortName() == null ? org.getName() : org.getShortName());
            }
            Long g1 = firstGate(season.getId(), org.getOrgClass());
            Long gate = round.gateOf(org.getOrgClass());
            BigDecimal orgQSum = BigDecimal.ZERO;
            int orgPass = 0;
            for (Metric m : metrics) {
                Bid b = map.get(m.getCode());
                long c = b == null || b.getCumValue() == null ? 0L : b.getCumValue();
                long a = b == null || b.getAddValue() == null ? 0L : b.getAddValue();
                long alloc = b == null || b.getAllocSnapshot() == null ? 0L : b.getAllocSnapshot();
                BigDecimal q = BidEngine.q(c, g1 == null ? 0 : g1);
                orgQSum = orgQSum.add(q);
                boolean ok = round.isFinal() || BidEngine.gateOk(a, gate);
                if (ok && !mine.isEmpty()) {
                    orgPass++;
                }
                metricQSum.merge(m.getCode(), q, BigDecimal::add);
                long[] arr = metricStat.computeIfAbsent(m.getCode(), k -> new long[3]);
                arr[0] += alloc;
                arr[1] += c;
                arr[2] += alloc + c;
                allocTotal += alloc;
                cumTotal += c;
                targetTotal += alloc + c;
            }
            BigDecimal orgQ = metrics.isEmpty() ? BigDecimal.ZERO
                    : orgQSum.divide(BigDecimal.valueOf(metrics.size()), 2, RoundingMode.HALF_UP);
            qSum = qSum.add(orgQ);
            tierCount.merge(BidEngine.tierOf(orgQ, tiers).name(), 1, Integer::sum);
            if (!mine.isEmpty()) {
                advItems += round.isFinal() ? metrics.size() : orgPass;
                if (!round.isFinal() && orgPass > 0) {
                    advOrgCount++;
                }
            }
        }
        BigDecimal avgQ = orgs.isEmpty() ? BigDecimal.ZERO
                : qSum.divide(BigDecimal.valueOf(orgs.size()), 2, RoundingMode.HALF_UP);

        Round prev = rounds.stream()
                .filter(r -> r.getRoundNo() < round.getRoundNo())
                .max(Comparator.comparing(Round::getRoundNo)).orElse(null);
        BigDecimal lastAvgQ = prev == null ? null : roundAvgQ(season, prev, orgs);
        BigDecimal delta = lastAvgQ == null ? null : avgQ.subtract(lastAvgQ);

        List<HqVO.Funnel> funnel = new ArrayList<>();
        for (Round r : rounds) {
            List<Bid> rb = support.roundBidsOfSeason(season.getId(), r.getRoundNo());
            long orgCount = rb.stream()
                    .filter(b -> BidQuerySupport.EFFECTIVE.contains(b.getStatus()))
                    .map(Bid::getOrgId).distinct().count();
            long items = rb.stream()
                    .filter(b -> BidQuerySupport.EFFECTIVE.contains(b.getStatus()))
                    .filter(b -> r.isFinal() || BidEngine.gateOk(
                            b.getAddValue() == null ? 0 : b.getAddValue(), r.gateOf(b.getClassSnapshot())))
                    .count();
            funnel.add(new HqVO.Funnel("第" + NoticeCN.cn(r.getRoundNo()) + "轮申报", orgCount, "家机构参与"));
            funnel.add(new HqVO.Funnel("第" + NoticeCN.cn(r.getRoundNo()) + "轮晋级", items,
                    r.isFinal() ? "终轮不设门槛" : "项指标达门槛"));
        }

        List<HqVO.RoundFlow> roundFlow = new ArrayList<>();
        for (Round r : rounds) {
            List<Bid> rb = support.roundBidsOfSeason(season.getId(), r.getRoundNo()).stream()
                    .filter(b -> BidQuerySupport.EFFECTIVE.contains(b.getStatus()))
                    .toList();
            Map<Long, List<Bid>> rbByOrg = new LinkedHashMap<>();
            for (Bid b : rb) {
                rbByOrg.computeIfAbsent(b.getOrgId(), k -> new ArrayList<>()).add(b);
            }
            int bidOrgs = rbByOrg.size();
            int advOrgs = 0;
            if (!r.isFinal()) {
                for (List<Bid> list : rbByOrg.values()) {
                    Map<String, Bid> byCode = new HashMap<>();
                    list.forEach(b -> byCode.put(b.getMetricCode(), b));
                    boolean all = !metrics.isEmpty();
                    for (Metric m : metrics) {
                        Bid b = byCode.get(m.getCode());
                        if (b == null) {
                            all = false;
                            break;
                        }
                        Long gate = b.getClassSnapshot() == null ? null : r.gateOf(b.getClassSnapshot());
                        if (!BidEngine.gateOk(b.getAddValue() == null ? 0L : b.getAddValue(), gate)) {
                            all = false;
                            break;
                        }
                    }
                    if (all) {
                        advOrgs++;
                    }
                }
            }
            roundFlow.add(new HqVO.RoundFlow(r.getRoundNo(), r.getName(), r.getStatus(), bidOrgs, advOrgs, r.isFinal()));
        }

        List<HqVO.TierBucket> buckets = new ArrayList<>();
        int totalOrgs = Math.max(orgs.size(), 1);
        tiers.forEach(t -> {
            int c = tierCount.getOrDefault(t.name(), 0);
            buckets.add(new HqVO.TierBucket(t.name(), t.tagClass(), c,
                    BigDecimal.valueOf(c * 100L).divide(BigDecimal.valueOf(totalOrgs), 1, RoundingMode.HALF_UP)));
        });

        List<HqVO.MetricStat> metricStats = new ArrayList<>();
        for (Metric m : metrics) {
            long[] arr = metricStat.getOrDefault(m.getCode(), new long[3]);
            long adv = support.roundBidsOfSeason(season.getId(), round.getRoundNo()).stream()
                    .filter(b -> m.getCode().equals(b.getMetricCode()))
                    .filter(b -> round.isFinal() || BidEngine.gateOk(
                            b.getAddValue() == null ? 0 : b.getAddValue(), b.getGateSnapshot()))
                    .count();
            BigDecimal mq = orgs.isEmpty() ? BigDecimal.ZERO
                    : metricQSum.getOrDefault(m.getCode(), BigDecimal.ZERO)
                            .divide(BigDecimal.valueOf(orgs.size()), 2, RoundingMode.HALF_UP);
            metricStats.add(new HqVO.MetricStat(m.getCode(), m.getName(), m.getColor(),
                    arr[0], arr[1], arr[2], mq, (int) adv));
        }

        return new HqVO.Overview(season.getId(), season.getName(), round.getRoundNo(), round.getName(),
                round.getStatus(), orgs.size(), submittedOrgs, passedOrgs, absent.size(), pending,
                advItems, advOrgCount, avgQ, lastAvgQ, delta,
                allocTotal, cumTotal, targetTotal, funnel, roundFlow, buckets, metricStats, absent);
    }

    private BigDecimal roundAvgQ(Season season, Round round, List<Org> orgs) {
        Map<Long, List<Bid>> byOrg = new HashMap<>();
        for (Bid b : support.roundBidsOfSeason(season.getId(), round.getRoundNo())) {
            if (BidQuerySupport.EFFECTIVE.contains(b.getStatus())) {
                byOrg.computeIfAbsent(b.getOrgId(), k -> new ArrayList<>()).add(b);
            }
        }
        List<Metric> metrics = seasonService.metrics(season.getId());
        BigDecimal sum = BigDecimal.ZERO;
        for (Org org : orgs) {
            Long g1 = firstGate(season.getId(), org.getOrgClass());
            BigDecimal orgQ = BigDecimal.ZERO;
            Map<String, Bid> map = new HashMap<>();
            byOrg.getOrDefault(org.getId(), List.of()).forEach(b -> map.put(b.getMetricCode(), b));
            for (Metric m : metrics) {
                Bid b = map.get(m.getCode());
                orgQ = orgQ.add(BidEngine.q(b == null || b.getCumValue() == null ? 0 : b.getCumValue(),
                        g1 == null ? 0 : g1));
            }
            sum = sum.add(metrics.isEmpty() ? BigDecimal.ZERO
                    : orgQ.divide(BigDecimal.valueOf(metrics.size()), 2, RoundingMode.HALF_UP));
        }
        return orgs.isEmpty() ? BigDecimal.ZERO
                : sum.divide(BigDecimal.valueOf(orgs.size()), 2, RoundingMode.HALF_UP);
    }

    /** 轮次序号的汉字写法，与公告一致。 */
    static final class NoticeCN {
        static String cn(Integer no) {
            return no == null ? "?" : com.bankBidding.module.system.service.NoticeService.cn(no);
        }
    }

}
