package com.bankBidding.module.bid.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bankBidding.auth.CurrentUser;
import com.bankBidding.common.BizException;
import com.bankBidding.common.ErrorCode;
import com.bankBidding.domain.BidEngine;
import com.bankBidding.module.bid.entity.AllocTarget;
import com.bankBidding.module.bid.entity.Bid;
import com.bankBidding.module.bid.entity.BidAudit;
import com.bankBidding.module.bid.entity.RoundSkip;
import com.bankBidding.module.bid.mapper.BidAuditMapper;
import com.bankBidding.module.bid.mapper.BidMapper;
import com.bankBidding.module.bid.mapper.RoundSkipMapper;
import com.bankBidding.module.bid.vo.BidPanelVO;
import com.bankBidding.module.bid.vo.HistoryVO;
import com.bankBidding.module.bid.vo.SubmitReq;
import com.bankBidding.module.bid.vo.SubmitVO;
import com.bankBidding.module.system.entity.Metric;
import com.bankBidding.module.system.entity.Org;
import com.bankBidding.module.system.entity.Round;
import com.bankBidding.module.system.entity.Season;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 竞标申报（V0.5）：本轮增量 + 累计 + 逐项晋级判定。 */
@Service
public class BidService {

    private static final Logger log = LoggerFactory.getLogger(BidService.class);
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final SeasonService seasonService;
    private final OrgService orgService;
    private final BidQuerySupport support;
    private final BidMapper bidMapper;
    private final RoundSkipMapper skipMapper;
    private final BidAuditMapper auditMapper;
    private final com.bankBidding.module.system.mapper.GateAmountMapper gateAmountMapper;

    public BidService(SeasonService seasonService, OrgService orgService, BidQuerySupport support,
                      BidMapper bidMapper, RoundSkipMapper skipMapper, BidAuditMapper auditMapper,
                      com.bankBidding.module.system.mapper.GateAmountMapper gateAmountMapper) {
        this.seasonService = seasonService;
        this.orgService = orgService;
        this.support = support;
        this.bidMapper = bidMapper;
        this.skipMapper = skipMapper;
        this.auditMapper = auditMapper;
        this.gateAmountMapper = gateAmountMapper;
    }

    public static String statusText(String status) {
        if (status == null) {
            return "未参与";
        }
        return switch (status) {
            case Bid.DRAFT -> "草稿";
            case Bid.SUBMITTED -> "待审核";
            case Bid.AUDIT_PASS -> "已通过（待公示）";
            case Bid.AUDIT_REJECT -> "已退回";
            default -> status;
        };
    }

    // ------------------------------------------------------------------
    // 申报页
    // ------------------------------------------------------------------

    /** 一次性返回本赛季所有轮次的面板：支行端首屏只发 1 个请求，之后切轮全部命中前端缓存。 */
    public List<BidPanelVO> panels(CurrentUser user) {
        Season season = seasonService.current();
        List<Round> rounds = seasonService.rounds(season.getId());
        List<BidPanelVO> out = new ArrayList<>();
        for (Round r : rounds) {
            out.add(panel(user, r.getRoundNo()));
        }
        return out;
    }
    public BidPanelVO panel(CurrentUser user, Integer roundNo) {
        Season season = seasonService.current();
        List<Round> rounds = seasonService.rounds(season.getId());
        Round round = roundNo == null
                ? seasonService.currentRound(season.getId())
                : rounds.stream().filter(r -> r.getRoundNo().intValue() == roundNo)
                        .findFirst()
                        .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND.code(), "轮次不存在"));
        requireBranch(user);

        Org org = orgService.byId(user.orgId());
        String classCode = org.getOrgClass();
        List<Metric> metrics = seasonService.metrics(season.getId());
        List<BidEngine.TierDef> tiers = seasonService.tierDefs(season.getId());
        if (tiers.isEmpty()) {
            // 赛季档位缺失时按内置默认四档兜底，避免支行首页/申报页整页 500
            tiers = BidEngine.defaultTiers();
        }
        Round first = rounds.stream().filter(r -> r.getRoundNo() != null && r.getRoundNo() == 1).findFirst().orElse(null);
        long firstGate = first == null || first.gateOf(classCode) == null ? 0L : first.gateOf(classCode);
        // 晋级门槛（万元）：按「本轮 × 本类 × 指标」配置，配置了就覆盖该轮该类的统一门槛
        Map<String, Long> metricGates = new HashMap<>();
        for (com.bankBidding.module.system.entity.GateAmount g : gateAmountMapper.selectList(
                Wrappers.<com.bankBidding.module.system.entity.GateAmount>lambdaQuery()
                        .eq(com.bankBidding.module.system.entity.GateAmount::getSeasonId, season.getId())
                        .eq(com.bankBidding.module.system.entity.GateAmount::getRoundNo, round.getRoundNo())
                        .eq(com.bankBidding.module.system.entity.GateAmount::getOrgClass, classCode))) {
            if (g.getAmount() != null) {
                metricGates.put(g.getMetricCode(), g.getAmount().setScale(0, RoundingMode.HALF_UP).longValue());
            }
        }

        // 规则：上一轮某项未达门槛，则该支行本轮该项不可竞标（按指标锁定）
        Map<String, String> locked = lockedMetrics(season, round, user.orgId(), classCode);
        Map<String, AllocTarget> allocs = support.allocMap(season.getId(), user.orgId(), round.getRoundNo());
        Map<String, Long> cumBefore = support.cumBefore(season.getId(), user.orgId(), round.getRoundNo());
        List<Bid> current = support.roundBids(season.getId(), user.orgId(), round.getRoundNo());
        Map<String, Bid> currentMap = new HashMap<>();
        current.forEach(b -> currentMap.put(b.getMetricCode(), b));

        boolean submitted = current.stream().anyMatch(b -> BidQuerySupport.EFFECTIVE.contains(b.getStatus()));
        boolean withinDeadline = round.getDeadlineAt() == null || LocalDateTime.now().isBefore(round.getDeadlineAt());
        // 只有「正在竞标中」且未过截止时间的本轮，才允许撤回修改
        boolean canWithdraw = submitted && round.isRunning() && withinDeadline;
        boolean skipped = support.skipped(season.getId(), user.orgId(), round.getRoundNo());
        boolean timeOpen = seasonService.isOpenForBid(round, LocalDateTime.now());
        // 分配目标为 0 / 未配置也允许竞标：上限仍按 12 步计算
        boolean notIssued = false;
        boolean editable = timeOpen && !submitted && !skipped;
        // 规则：上一轮未竞标的支行不能参与下一轮
        String ineligibleReason = prevRoundBlockReason(season, round, user.orgId());
        if (ineligibleReason != null) {
            editable = false;
        }

        Long gate = round.gateOf(classCode);
        List<BidPanelVO.Item> items = new ArrayList<>();
        List<String> fails = new ArrayList<>();
        long totalAlloc = 0;
        long totalCum = 0;
        long totalTarget = 0;
        BigDecimal qSum = BigDecimal.ZERO;

        for (Metric m : metrics) {
            AllocTarget at = allocs.get(m.getCode());
            long alloc = at == null || at.getAllocValue() == null ? 0L : at.getAllocValue();
            BigDecimal capCoef = support.capCoef(at, round);
            long before = cumBefore.getOrDefault(m.getCode(), 0L);
            long step = round.getStepValue() == null ? 1000L : round.getStepValue();
            Bid existing = currentMap.get(m.getCode());
            long rawAdd = existing != null ? existing.getAddValue() : 0L;

            long maxAdd = BidEngine.maxAdd(alloc, capCoef, before, step);
            long minAdd = BidEngine.minAdd(step, maxAdd);
            // 该指标实际生效的门槛：优先用「按指标配置的万元门槛」，否则用本轮该类的统一门槛
            Long metricGate = metricGates.get(m.getCode());
            long effGateVal = metricGate != null ? metricGate : (gate == null ? 0L : gate);
            Long effGate = effGateVal > 0 ? effGateVal : null;
            // Q 的分母兜底：首轮门槛 → 本轮门槛 → 分配目标 → 步长（门槛没配时也不能恒为 0）
            long qBase = firstGate > 0 ? firstGate
                    : (effGate != null ? effGate : (alloc > 0 ? alloc : Math.max(step, 1L)));
            BidEngine.Calc calc = alloc <= 0
                    ? null
                    : BidEngine.calc(alloc, capCoef, before, rawAdd, step, effGate, qBase, tiers);

            String lockReason = locked.get(m.getCode());
            // 分配目标为 0 时 calc 为空：直接取已申报的加投量，保证面板显示真实数值
            long add = lockReason != null ? 0L
                    : (calc == null
                            ? (existing != null && existing.getAddValue() != null ? existing.getAddValue() : 0L)
                            : calc.add());
            if (lockReason != null) {
                maxAdd = 0L;
                minAdd = 0L;
            }
            long cum = before + add;
            long target = alloc + cum;
            BigDecimal q = calc == null ? BigDecimal.ZERO : calc.q();
            BidEngine.TierDef tier = calc == null ? tiers.get(tiers.size() - 1) : calc.tier();
            BigDecimal gatePct = effGate == null || alloc <= 0 ? null
                    : BigDecimal.valueOf(effGate).multiply(BigDecimal.valueOf(100))
                            .divide(BigDecimal.valueOf(alloc), 1, RoundingMode.HALF_UP);
            boolean gateOk = BidEngine.gateOk(add, effGate);

            items.add(new BidPanelVO.Item(
                    m.getCode(), m.getName(), m.getColor(),
                    alloc, capCoef, BidEngine.capCum(alloc, capCoef), before,
                    minAdd, maxAdd, add, cum, target,
                    q, tier.code(), tier.name(), tier.tagClass(),
                    tier.baseScore(),
                    calc == null ? BigDecimal.ZERO : calc.scoreFull(),
                    calc == null ? BigDecimal.ZERO : calc.scoreOnlyAlloc(),
                    calc == null ? BigDecimal.ZERO : calc.gainPerStep(),
                    gateOk, effGate, gatePct,
                    step, (int) (step == 0 ? 0 : add / step),
                    calc != null && calc.atMax(), editable && lockReason == null, qBase, lockReason));

            if (!gateOk) {
                fails.add(m.getName());
            }
            totalAlloc += alloc;
            totalCum += cum;
            totalTarget += target;
            qSum = qSum.add(q);
        }

        BigDecimal avgQ = metrics.isEmpty() ? BigDecimal.ZERO
                : qSum.divide(BigDecimal.valueOf(metrics.size()), 2, RoundingMode.HALF_UP);
        BidEngine.TierDef avgTier = BidEngine.tierOf(avgQ, tiers);
        Round next = rounds.stream()
                .filter(r -> r.getRoundNo() > round.getRoundNo())
                .min((a, b) -> a.getRoundNo().compareTo(b.getRoundNo()))
                .orElse(null);
        BidAudit audit = auditMapper.selectOne(Wrappers.<BidAudit>lambdaQuery()
                .eq(BidAudit::getSeasonId, season.getId())
                .eq(BidAudit::getOrgId, user.orgId())
                .eq(BidAudit::getRoundNo, round.getRoundNo()));
        boolean auditRejected = audit != null && BidAudit.REJECT.equals(audit.getResult());
        String rejectRemark = auditRejected ? audit.getRemark() : null;

        return new BidPanelVO(
                season.getId(), season.getName(), round.getRoundNo(), rounds.size(),
                round.getStatus(), roundStatusText(round), round.getStepValue() == null ? 1000L : round.getStepValue(),
                classCode, SeasonService.className(classCode),
                gate, gateText(round, classCode), next == null ? null : next.getName(),
                round.isFinal(), editable, submitted, auditRejected, skipped, notIssued,
                rejectRemark, auditRejected ? audit.getAuditTime() : null,
                current.stream().map(Bid::getSubmitTime).filter(t -> t != null).findFirst().orElse(null),
                round.getStartTime(), round.getDeadlineAt(),
                ineligibleReason != null, ineligibleReason, canWithdraw,
                totalAlloc, totalCum, totalTarget,
                metrics.size() - fails.size(), fails, avgQ, avgTier.name(), avgTier.tagClass(),
                items);
    }

    private static String gateText(Round round, String classCode) {
        if (round.isFinal()) {
            return "终轮，不设晋级门槛";
        }
        return "本类门槛 " + fmt(round.gateOf(classCode)) + " 万元（A " + fmt(round.getGateA())
                + " ／ B " + fmt(round.getGateB()) + " ／ C " + fmt(round.getGateC()) + "）";
    }

    public static String roundStatusText(Round r) {
        if (r.isPublished()) {
            return "已公示";
        }
        return switch (r.getStatus()) {
            case "RUNNING" -> "竞标中";
            case "CLOSED" -> "已截止";
            default -> "未开始";
        };
    }

    private static String fmt(Long v) {
        return v == null ? "—" : String.format("%,d", v);
    }

    // ------------------------------------------------------------------
    // 暂存 / 提交 / 不参与
    // ------------------------------------------------------------------

    @Transactional(rollbackFor = Exception.class)
    public SubmitVO draft(CurrentUser user, SubmitReq req) {
        Season season = seasonService.current();
        Round round = seasonService.round(season.getId(), req.roundNo());
        requireBranch(user);
        requireRoundOpen(round);
        requirePrevRoundBid(season, round, user.orgId());
        Org org = orgService.byId(user.orgId());
        List<Bid> current = support.roundBids(season.getId(), user.orgId(), round.getRoundNo());
        if (current.stream().anyMatch(b -> BidQuerySupport.EFFECTIVE.contains(b.getStatus()))) {
            throw ErrorCode.BID_ALREADY_SUBMITTED.ex("本轮已提交，不能修改草稿");
        }
        write(season, round, user, org, req, Bid.DRAFT);
        support.clearSkip(season.getId(), user.orgId(), round.getRoundNo());
        return submitVo(season, round, user);
    }

    @Transactional(rollbackFor = Exception.class)
    public SubmitVO submit(CurrentUser user, SubmitReq req) {
        Season season = seasonService.current();
        Round round = seasonService.round(season.getId(), req.roundNo());
        requireBranch(user);
        requireRoundOpen(round);
        requirePrevRoundBid(season, round, user.orgId());
        Org org = orgService.byId(user.orgId());

        List<Bid> current = support.roundBids(season.getId(), user.orgId(), round.getRoundNo());
        if (current.stream().anyMatch(b -> BidQuerySupport.EFFECTIVE.contains(b.getStatus()))) {
            // 幂等：同一 requestId 直接返回首次结果
            if (req.requestId() != null && current.stream()
                    .anyMatch(b -> req.requestId().equals(b.getRequestId()))) {
                return submitVo(season, round, user);
            }
            throw ErrorCode.BID_ALREADY_SUBMITTED.ex("本轮已提交，不能重复申报");
        }
        // 取消审批环节：提交即生效（记 AUDIT_PASS，直接参与晋级与计分）
        write(season, round, user, org, req, Bid.AUDIT_PASS);
        support.clearSkip(season.getId(), user.orgId(), round.getRoundNo());
        log.info("bid submitted season={} round={} org={} by={}", season.getId(), round.getRoundNo(),
                user.orgId(), user.userId());
        return submitVo(season, round, user);
    }

    /** 撤回本轮申报（无需审批后允许支行自己撤回修改，仅限本轮仍可申报时）。 */
    @Transactional(rollbackFor = Exception.class)
    public SubmitVO withdraw(CurrentUser user, Integer roundNo) {
        Season season = seasonService.current();
        Round round = seasonService.round(season.getId(), roundNo);
        requireBranch(user);
        // 只有「正在竞标中且未过截止」的轮次可以撤回；已截止、未开始都不行
        boolean withinDeadline = round.getDeadlineAt() == null || LocalDateTime.now().isBefore(round.getDeadlineAt());
        if (!round.isRunning() || !withinDeadline) {
            throw ErrorCode.PARAM_INVALID.ex("只有正在竞标中的轮次可以撤回修改，已截止或未开始的轮次不可撤回");
        }
        List<Bid> current = support.roundBids(season.getId(), user.orgId(), round.getRoundNo());
        if (!current.stream().anyMatch(b -> BidQuerySupport.EFFECTIVE.contains(b.getStatus()))) {
            throw ErrorCode.PARAM_INVALID.ex("本轮还没有已提交的申报");
        }
        bidMapper.deletePhysically(season.getId(), user.orgId(), round.getRoundNo());
        auditMapper.delete(Wrappers.<BidAudit>lambdaQuery()
                .eq(BidAudit::getSeasonId, season.getId())
                .eq(BidAudit::getOrgId, user.orgId())
                .eq(BidAudit::getRoundNo, round.getRoundNo()));
        log.info("bid withdrawn season={} round={} org={} by={}", season.getId(), round.getRoundNo(),
                user.orgId(), user.userId());
        return submitVo(season, round, user);
    }


    private void write(Season season, Round round, CurrentUser user, Org org,
                       SubmitReq req, String status) {
        // 规则：上一轮某项未达门槛，则该支行本轮该项不可竞标（按指标锁定）
        String classCode = org.getOrgClass();
        Map<String, String> locked = lockedMetrics(season, round, user.orgId(), classCode);
        Map<String, AllocTarget> allocs = support.allocMap(season.getId(), user.orgId(), round.getRoundNo());
        Map<String, Long> cumBefore = support.cumBefore(season.getId(), user.orgId(), round.getRoundNo());
        Map<String, Long> given = new LinkedHashMap<>();
        for (SubmitReq.Item it : req.items()) {
            given.put(it.metricCode() == null ? "" : it.metricCode().toUpperCase(), it.addValue());
        }
        long step = round.getStepValue() == null ? 1000L : round.getStepValue();
        Long gate = round.gateOf(classCode);

        List<Bid> old = support.roundBids(season.getId(), user.orgId(), round.getRoundNo());
        bidMapper.deletePhysically(season.getId(), user.orgId(), round.getRoundNo());

        for (Metric m : seasonService.metrics(season.getId())) {
            AllocTarget at = allocs.get(m.getCode());
            // 分配目标可以先不配置（= 0）：本轮仍可竞标，上限按 12 步
            long alloc = at == null || at.getAllocValue() == null ? 0L : at.getAllocValue();
            BigDecimal capCoef = support.capCoef(at, round);
            long before = cumBefore.getOrDefault(m.getCode(), 0L);
            long maxAdd = BidEngine.maxAdd(alloc, capCoef, before, step);
            long minAdd = BidEngine.minAdd(step, maxAdd);
            Long raw = given.get(m.getCode());
            long add = raw == null ? (Bid.DRAFT.equals(status) ? 0L : minAdd) : raw;
            String lockReason = locked.get(m.getCode());
            if (lockReason != null) {
                if (add > 0) {
                    throw ErrorCode.PARAM_INVALID.ex("「" + m.getName() + "」" + lockReason);
                }
                add = 0L;
            }

            if (add == 0 && Bid.DRAFT.equals(status)) {
                continue; // 草稿允许空缺
            }
            if (add % step != 0) {
                throw ErrorCode.PARAM_INVALID.ex("「" + m.getName() + "」竞标量须为本轮步长 "
                        + String.format("%,d", step) + " 万元的整数倍");
            }
            if (add < minAdd) {
                throw ErrorCode.PARAM_INVALID.ex("「" + m.getName() + "」本轮至少需申报 "
                        + String.format("%,d", minAdd) + " 万元");
            }
            if (add > maxAdd) {
                throw ErrorCode.PARAM_INVALID.ex("「" + m.getName() + "」累计加投上限为 "
                        + String.format("%,d", BidEngine.capCum(alloc, capCoef)) + " 万元，本轮最多还可投 "
                        + String.format("%,d", maxAdd) + " 万元");
            }

            Bid bid = new Bid();
            bid.setSeasonId(season.getId());
            bid.setRoundNo(round.getRoundNo());
            bid.setOrgId(user.orgId());
            bid.setMetricCode(m.getCode());
            bid.setAllocSnapshot(alloc);
            bid.setClassSnapshot(classCode);
            bid.setGateSnapshot(gate);
            bid.setAddValue(add);
            bid.setCumValue(before + add);
            bid.setSteps((int) (add / step));
            bid.setStatus(status);
            bid.setSubmitTime(Bid.SUBMITTED.equals(status) || Bid.AUDIT_PASS.equals(status) ? LocalDateTime.now() : null);
            bid.setSubmitUserId(user.userId());
            bid.setSubmitUserName(user.name());
            bid.setRequestId(Bid.SUBMITTED.equals(status) ? req.requestId() : null);
            bidMapper.insert(bid);
        }
        if (Bid.SUBMITTED.equals(status) && old.isEmpty()) {
            log.debug("first submit season={} round={} org={}", season.getId(), round.getRoundNo(), user.orgId());
        }
    }

    private SubmitVO submitVo(Season season, Round round, CurrentUser user) {
        BidPanelVO p = panel(user, round.getRoundNo());
        long totalAdd = p.items().stream().mapToLong(BidPanelVO.Item::add).sum();
        return new SubmitVO(p.roundNo(), p.submitted() ? Bid.SUBMITTED : Bid.DRAFT,
                p.submitTime(), totalAdd, p.totalCum(), p.totalTarget(),
                p.advPass(), p.advFails(), p.avgQ());
    }

    private void requireRoundOpen(Round round) {
        if (!round.isRunning()) {
            throw ErrorCode.ROUND_CLOSED.ex("本轮竞标已截止");
        }
        if (round.getDeadlineAt() != null && LocalDateTime.now().isAfter(round.getDeadlineAt())) {
            throw ErrorCode.ROUND_CLOSED.ex("本轮竞标已截止");
        }
    }

    private void requireBranch(CurrentUser user) {
        if (user.isHq() || user.orgId() == null) {
            throw ErrorCode.FORBIDDEN.ex("仅支行账号可申报");
        }
    }

    /**
     * 规则：上一轮未竞标的支行不能参与下一轮。
     * 第 N 轮（N≥2）要求该行社在第 N-1 轮存在有效申报；第一轮不受此限制。
     * 返回 null 表示可以参与，否则返回不能参与的原因。
     */
    /**
     * 按指标锁定：上一轮该项「加投量 < 该轮该项门槛」的，本轮不可再竞标。
     */
    private Map<String, String> lockedMetrics(Season season, Round round, Long orgId, String classCode) {
        Map<String, String> locked = new HashMap<>();
        if (round.getRoundNo() == null || round.getRoundNo() <= 1) {
            return locked;
        }
        Round prev = seasonService.rounds(season.getId()).stream()
                .filter(r -> r.getRoundNo() != null && r.getRoundNo() == round.getRoundNo() - 1)
                .findFirst().orElse(null);
        if (prev == null) {
            return locked;
        }
        Map<String, Long> prevGates = new HashMap<>();
        for (com.bankBidding.module.system.entity.GateAmount g : gateAmountMapper.selectList(
                Wrappers.<com.bankBidding.module.system.entity.GateAmount>lambdaQuery()
                        .eq(com.bankBidding.module.system.entity.GateAmount::getSeasonId, season.getId())
                        .eq(com.bankBidding.module.system.entity.GateAmount::getRoundNo, prev.getRoundNo())
                        .eq(com.bankBidding.module.system.entity.GateAmount::getOrgClass, classCode))) {
            if (g.getAmount() != null) {
                prevGates.put(g.getMetricCode(), g.getAmount().setScale(0, RoundingMode.HALF_UP).longValue());
            }
        }
        Long prevRoundGate = prev.gateOf(classCode);
        Map<String, Bid> prevBids = new HashMap<>();
        support.roundBids(season.getId(), orgId, prev.getRoundNo())
                .forEach(b -> prevBids.put(b.getMetricCode(), b));
        for (Metric m : seasonService.metrics(season.getId())) {
            Long g = prevGates.getOrDefault(m.getCode(), prevRoundGate);
            Bid pb = prevBids.get(m.getCode());
            long add = pb == null ? 0L : pb.getAddValue();
            boolean advanced = g == null ? add > 0 : add >= g;
            if (!advanced) {
                locked.put(m.getCode(), g == null
                        ? "上一轮未申报该项，本轮不可竞标"
                        : "上一轮该项 " + fmt(add) + " 万未达门槛 " + fmt(g) + " 万，本轮不可竞标");
            }
        }
        return locked;
    }

    private String prevRoundBlockReason(Season season, Round round, Long orgId) {
        if (orgId == null || round.getRoundNo() == null || round.getRoundNo() <= 1) {
            return null;
        }
        int prevNo = round.getRoundNo() - 1;
        List<Bid> prev = support.roundBids(season.getId(), orgId, prevNo);
        boolean bid = prev.stream().anyMatch(b -> BidQuerySupport.EFFECTIVE.contains(b.getStatus()));
        return bid ? null : "第 " + prevNo + " 轮未参与竞标，不能参与第 " + round.getRoundNo() + " 轮";
    }

    /** 不可参与时直接拒绝（提交/暂存/不参与都会走到这里） */
    private void requirePrevRoundBid(Season season, Round round, Long orgId) {
        String reason = prevRoundBlockReason(season, round, orgId);
        if (reason != null) {
            throw ErrorCode.PARAM_INVALID.ex(reason);
        }
    }

    // ------------------------------------------------------------------
    // 我的竞标记录
    // ------------------------------------------------------------------

    public HistoryVO history(CurrentUser user) {
        Season season = seasonService.current();
        requireBranch(user);
        Org org = orgService.byId(user.orgId());
        String classCode = org.getOrgClass();
        List<Round> rounds = seasonService.rounds(season.getId());
        List<Metric> metrics = seasonService.metrics(season.getId());
        List<HistoryVO.Node> nodes = new ArrayList<>();

        for (Round r : rounds) {
            List<Bid> bids = support.roundBids(season.getId(), user.orgId(), r.getRoundNo());
            Map<String, Bid> map = new HashMap<>();
            bids.forEach(b -> map.put(b.getMetricCode(), b));
            Map<String, Long> cumBefore = support.cumBefore(season.getId(), user.orgId(), r.getRoundNo());
            Map<String, com.bankBidding.module.bid.entity.AllocTarget> allocs =
                    support.allocMap(season.getId(), user.orgId(), r.getRoundNo());
            boolean skipped = support.skipped(season.getId(), user.orgId(), r.getRoundNo());

            String status = statusOf(r, bids, skipped);
            Long gate = r.gateOf(classCode);
            Map<String, Long> metricGates = metricGatesOf(season.getId(), r.getRoundNo(), classCode);
            List<HistoryVO.Item> items = new ArrayList<>();
            List<String> fails = new ArrayList<>();
            long cumTotal = 0;
            long targetTotal = 0;
            long allocTotal = 0;
            int pass = 0;

            for (Metric m : metrics) {
                Bid b = map.get(m.getCode());
                long add = b == null ? 0 : b.getAddValue();
                long before = cumBefore.getOrDefault(m.getCode(), 0L);
                long cum = before + add;
                com.bankBidding.module.bid.entity.AllocTarget at = allocs.get(m.getCode());
                Long alloc = b != null ? b.getAllocSnapshot() : (at == null ? null : at.getAllocValue());
                long target = (alloc == null ? 0 : alloc) + cum;
                Long mGate = metricGates.get(m.getCode());
                Long effGate = mGate != null ? mGate : gate;
                Boolean ok = effGate == null ? null : add >= effGate;
                if (ok != null && !ok) {
                    fails.add(m.getName());
                } else if (ok != null) {
                    pass++;
                }
                items.add(new HistoryVO.Item(m.getCode(), m.getName(), m.getColor(), add, cum, target, ok));
                cumTotal += cum;
                targetTotal += target;
                allocTotal += (alloc == null ? 0 : alloc);
            }

            String tip = r.getDeadlineAt() == null ? ""
                    : r.getDeadlineAt().format(DateTimeFormatter.ofPattern("MM-dd HH:mm")) + " 截止";
            nodes.add(new HistoryVO.Node(r.getRoundNo(), status, statusTextOf(status),
                    bids.stream().map(Bid::getSubmitTime).filter(t -> t != null)
                            .max(LocalDateTime::compareTo).map(t -> t.format(DT)).orElse(null),
                    r.getStepValue() == null ? 1000L : r.getStepValue(), gate,
                    gateTextOf(r, gate, metricGates, metrics),
                    r.isFinal(), tip,
                    r.isFinal() ? metrics.size() : pass, fails, cumTotal, targetTotal, allocTotal, items));
        }
        return new HistoryVO(org.getName(), classCode, SeasonService.className(classCode),
                org.getOrgLevel(), user.name(), nodes);
    }

    /** 该轮该类行「按指标」的晋级门槛（未配置则回落轮次级门槛）。 */
    private Map<String, Long> metricGatesOf(Long seasonId, Integer roundNo, String classCode) {
        Map<String, Long> map = new HashMap<>();
        for (com.bankBidding.module.system.entity.GateAmount g : gateAmountMapper.selectList(
                Wrappers.<com.bankBidding.module.system.entity.GateAmount>lambdaQuery()
                        .eq(com.bankBidding.module.system.entity.GateAmount::getSeasonId, seasonId)
                        .eq(com.bankBidding.module.system.entity.GateAmount::getRoundNo, roundNo)
                        .eq(com.bankBidding.module.system.entity.GateAmount::getOrgClass, classCode))) {
            if (g.getAmount() != null) {
                map.put(g.getMetricCode(), g.getAmount().longValue());
            }
        }
        return map;
    }

    /** 门槛文案：终轮不设门槛；三项一致时合并，否则逐项列出。 */
    private static String gateTextOf(Round r, Long roundGate, Map<String, Long> metricGates, List<Metric> metrics) {
        if (r.isFinal()) {
            return "终轮，不设门槛";
        }
        List<String> parts = new ArrayList<>();
        List<Long> values = new ArrayList<>();
        for (Metric m : metrics) {
            Long v = metricGates.get(m.getCode());
            if (v == null) {
                v = roundGate;
            }
            if (v != null) {
                values.add(v);
                parts.add(m.getName() + " " + fmt(v) + " 万");
            }
        }
        if (values.isEmpty()) {
            return "本轮未设门槛";
        }
        boolean same = values.stream().distinct().count() == 1;
        if (same) {
            return "本类门槛 " + fmt(values.get(0)) + " 万元";
        }
        return "本类门槛 " + String.join(" / ", parts);
    }

    private static String statusOf(Round r, List<Bid> bids, boolean skipped) {
        if (r.isPublished()) {
            return "PUBLISHED";
        }
        if (bids.stream().anyMatch(b -> Bid.AUDIT_PASS.equals(b.getStatus()))) {
            return Bid.AUDIT_PASS;
        }
        if (bids.stream().anyMatch(b -> Bid.SUBMITTED.equals(b.getStatus()))) {
            return Bid.SUBMITTED;
        }
        if (bids.stream().anyMatch(b -> Bid.AUDIT_REJECT.equals(b.getStatus()))) {
            return Bid.AUDIT_REJECT;
        }
        if (bids.stream().anyMatch(b -> Bid.DRAFT.equals(b.getStatus()))) {
            return Bid.DRAFT;
        }
        if (skipped) {
            return "SKIPPED";
        }
        if ("NOT_STARTED".equals(r.getStatus())) {
            return "NOT_STARTED";
        }
        if (r.isRunning()) {
            return "OPEN";
        }
        return "ABSENT";
    }

    private static String statusTextOf(String status) {
        return switch (status) {
            case "PUBLISHED" -> "已公示";
            case Bid.AUDIT_PASS -> "已通过（待公示）";
            case Bid.SUBMITTED -> "待审核";
            case Bid.AUDIT_REJECT -> "已退回";
            case Bid.DRAFT -> "草稿未提交";
            case "SKIPPED" -> "本轮不参与";
            case "NOT_STARTED" -> "未开启";
            case "OPEN" -> "申报中";
            default -> "未参与";
        };
    }
}