package com.bankBidding.module.admin;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bankBidding.auth.CurrentUser;
import com.bankBidding.common.ErrorCode;
import com.bankBidding.module.bid.entity.AllocTarget;
import com.bankBidding.module.bid.entity.Bid;
import com.bankBidding.module.bid.mapper.AllocTargetMapper;
import com.bankBidding.module.bid.mapper.BidMapper;
import com.bankBidding.module.system.entity.Metric;
import com.bankBidding.module.system.entity.Org;
import com.bankBidding.module.system.entity.Round;
import com.bankBidding.module.system.entity.Season;
import com.bankBidding.module.system.entity.SeasonOrg;
import com.bankBidding.module.system.mapper.OrgMapper;
import com.bankBidding.module.system.mapper.RoundMapper;
import com.bankBidding.module.system.mapper.SeasonMapper;
import com.bankBidding.module.system.mapper.SeasonOrgMapper;
import com.bankBidding.module.system.service.OpLogService;
import com.bankBidding.module.system.service.SeasonService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 分配目标下达、机构类别与门槛配置。 */
@Service
public class AllocAdminService {

    private static final Logger log = LoggerFactory.getLogger(AllocAdminService.class);

    private final SeasonMapper seasonMapper;
    private final RoundMapper roundMapper;
    private final SeasonOrgMapper seasonOrgMapper;
    private final OrgMapper orgMapper;
    private final AllocTargetMapper allocMapper;
    private final BidMapper bidMapper;
    private final SeasonService seasonService;
    private final OpLogService opLogService;
    private final com.bankBidding.module.system.service.NoticeService noticeService;

    public AllocAdminService(SeasonMapper seasonMapper, RoundMapper roundMapper, SeasonOrgMapper seasonOrgMapper,
                             OrgMapper orgMapper, AllocTargetMapper allocMapper, BidMapper bidMapper,
                             SeasonService seasonService, OpLogService opLogService,
                             com.bankBidding.module.system.service.NoticeService noticeService) {
        this.seasonMapper = seasonMapper;
        this.roundMapper = roundMapper;
        this.seasonOrgMapper = seasonOrgMapper;
        this.orgMapper = orgMapper;
        this.allocMapper = allocMapper;
        this.bidMapper = bidMapper;
        this.seasonService = seasonService;
        this.opLogService = opLogService;
        this.noticeService = noticeService;
    }

    private static String statusText(String status) {
        return switch (status == null ? "" : status) {
            case "ISSUED" -> "已下达";
            case "WITHDRAWN" -> "已撤回";
            default -> "未下达";
        };
    }

    // ------------------------------------------------------------------
    // 分配目标矩阵
    // ------------------------------------------------------------------

    public AdminVo.AllocMatrix allocMatrix(CurrentUser user, Long seasonId, Integer roundNo) {
        requireConfig(user);
        Season season = seasonService.byId(seasonId);
        int rn = effectiveRoundNo(seasonId, roundNo);
        List<Metric> metrics = seasonService.metrics(seasonId);
        List<Org> orgs = participating(seasonId);
        Map<Long, Map<String, AllocTarget>> map = new HashMap<>();
        for (AllocTarget t : allocMapper.selectList(Wrappers.<AllocTarget>lambdaQuery()
                .eq(AllocTarget::getSeasonId, seasonId)
                .eq(AllocTarget::getRoundNo, rn))) {
            map.computeIfAbsent(t.getOrgId(), k -> new HashMap<>()).put(t.getMetricCode(), t);
        }
        List<AdminVo.MetricRef> refs = new ArrayList<>();
        metrics.forEach(m -> refs.add(new AdminVo.MetricRef(m.getCode(), m.getName(), m.getColor())));

        int issuedOrgs = 0;
        List<AdminVo.AllocRow> rows = new ArrayList<>();
        for (Org org : orgs) {
            Map<String, AllocTarget> mine = map.getOrDefault(org.getId(), Map.of());
            Map<String, AdminVo.AllocCell> items = new LinkedHashMap<>();
            boolean allIssued = true;
            BigDecimal capCoef = null;
            for (Metric m : metrics) {
                AllocTarget t = mine.get(m.getCode());
                if (t == null || !"ISSUED".equals(t.getStatus())) {
                    allIssued = false;
                }
                if (t != null && t.getCapCoef() != null) {
                    capCoef = t.getCapCoef();
                }
                items.put(m.getCode(), new AdminVo.AllocCell(m.getCode(),
                        t == null || t.getAllocValue() == null ? 0L : t.getAllocValue(),
                        t == null ? "NOT_ISSUED" : t.getStatus(),
                        statusText(t == null ? null : t.getStatus()),
                        t == null ? null : t.getIssueTime(), t == null ? null : t.getIssuer(),
                        t == null ? null : t.getWithdrawReason(),
                        t == null ? null : t.getCapCoef()));
            }
            if (allIssued && !metrics.isEmpty()) {
                issuedOrgs++;
            }
            rows.add(new AdminVo.AllocRow(String.valueOf(org.getId()), org.getName(), org.getShortName(),
                    org.getOrgClass(), SeasonService.className(org.getOrgClass()), capCoef, allIssued, items));
        }
        return new AdminVo.AllocMatrix(seasonId, rn, season.getName(),
                issuedOrgs == orgs.size() && !orgs.isEmpty(), orgs.size(), issuedOrgs, refs, rows);
    }

    /** roundNo 缺省时取「进行中的轮次」，没有则取第一轮；赛季还没有轮次时按第 1 轮返回空矩阵。 */
    private int effectiveRoundNo(Long seasonId, Integer roundNo) {
        List<Round> rounds = seasonService.rounds(seasonId);
        // roundNo = 0 / null 都表示「赛季级」（一次配置、三轮通用），展示时取第一轮
        if (roundNo != null && roundNo > 0) {
            return rounds.stream()
                    .filter(r -> r.getRoundNo() != null && r.getRoundNo().intValue() == roundNo)
                    .findFirst()
                    .map(Round::getRoundNo)
                    .orElseThrow(() -> new com.bankBidding.common.BizException(
                            ErrorCode.NOT_FOUND.code(), "第 " + roundNo + " 轮不存在"));
        }
        if (rounds.isEmpty()) {
            return 1;
        }
        return rounds.stream()
                .filter(r -> "RUNNING".equals(r.getStatus()))
                .map(Round::getRoundNo)
                .findFirst()
                .orElseGet(() -> rounds.stream().map(Round::getRoundNo)
                        .min(java.util.Comparator.naturalOrder()).orElse(1));
    }

    /** 某轮的目标汇总：已配置机构数 + 分配目标合计。 */
    public long[] allocStats(Long seasonId, Integer roundNo) {
        List<AllocTarget> list = allocMapper.selectList(Wrappers.<AllocTarget>lambdaQuery()
                .eq(AllocTarget::getSeasonId, seasonId)
                .eq(AllocTarget::getRoundNo, roundNo == null ? 1 : roundNo));
        java.util.Set<Long> orgs = new java.util.HashSet<>();
        long total = 0;
        for (AllocTarget t : list) {
            if (t.getAllocValue() != null && t.getAllocValue() > 0) {
                orgs.add(t.getOrgId());
                total += t.getAllocValue();
            }
        }
        return new long[]{orgs.size(), total};
    }

    /**
     * 分配目标：不传 roundNo（或传 0）= 赛季级一次性配置，同一套目标写入本赛季每一轮；
     * 传了 roundNo 则只改该轮（兼容旧接口）。
     */
    @Transactional(rollbackFor = Exception.class)
    public AdminVo.AllocMatrix saveAlloc(CurrentUser user, Long seasonId, Integer roundNo, AdminDto.AllocReq req) {
        requireConfig(user);
        Season season = seasonService.byId(seasonId);
        if (roundNo == null || roundNo <= 0) {
            List<Round> rounds = roundsOf(seasonId);
            List<Integer> nos = rounds.isEmpty() ? List.of(1)
                    : rounds.stream().map(r -> r.getRoundNo()).collect(java.util.stream.Collectors.toList());
            AdminVo.AllocMatrix last = null;
            for (Integer no : nos) {
                last = saveAllocRound(user, season, no, req);
            }
            return last != null ? last : allocMatrix(user, seasonId, null);
        }
        return saveAllocRound(user, season, effectiveRoundNo(seasonId, roundNo), req);
    }

    private AdminVo.AllocMatrix saveAllocRound(CurrentUser user, Season season, int rn, AdminDto.AllocReq req) {
        Long seasonId = season.getId();
        List<Metric> metrics = seasonService.metrics(seasonId);
        List<AdminDto.AllocRowReq> rows = req.rows() == null ? List.of() : req.rows();
        boolean issue = Boolean.TRUE.equals(req.issue());
        // 分配目标是「赛季级一次配置、三轮通用」，取整单位统一按第 1 轮步长（最粗的一档）。
        // 不再按各轮步长分别校验：否则第 3 轮步长设成 300 时，1,000 的整数倍目标会被判不合法。
        Round round = roundsOf(seasonId).stream()
                .filter(x -> x.getRoundNo() != null && x.getRoundNo() == rn).findFirst().orElse(null);
        long step = roundsOf(seasonId).stream()
                .filter(x -> x.getRoundNo() != null && x.getRoundNo() == 1)
                .map(Round::getStepValue)
                .filter(v -> v != null && v > 0)
                .findFirst()
                .orElseGet(() -> round == null || round.getStepValue() == null || round.getStepValue() <= 0
                        ? 1000L : round.getStepValue());

        for (AdminDto.AllocRowReq row : rows) {
            if (row.orgId() == null) {
                continue;
            }
            Org org = orgMapper.selectById(row.orgId());
            if (org == null) {
                throw ErrorCode.NOT_FOUND.ex("行社不存在");
            }
            for (Metric m : metrics) {
                Long value = row.alloc() == null ? null : row.alloc().get(m.getCode());
                if (value == null) {
                    continue;
                }
                if (value < 0) {
                    throw ErrorCode.PARAM_INVALID.ex(org.getName() + "「" + m.getName() + "」分配目标不能为负");
                }
                if (value % step != 0) {
                    throw ErrorCode.PARAM_INVALID.ex(org.getName() + "「" + m.getName()
                            + "」分配目标须按 " + String.format("%,d", step) + " 万元取整（当前 "
                            + String.format("%,d", value) + " 万元）");
                }
                AllocTarget t = allocMapper.selectOne(Wrappers.<AllocTarget>lambdaQuery()
                        .eq(AllocTarget::getSeasonId, seasonId)
                        .eq(AllocTarget::getRoundNo, rn)
                        .eq(AllocTarget::getOrgId, org.getId())
                        .eq(AllocTarget::getMetricCode, m.getCode()).last("limit 1"));
                if (t == null) {
                    t = new AllocTarget();
                    t.setSeasonId(seasonId);
                    t.setRoundNo(rn);
                    t.setOrgId(org.getId());
                    t.setMetricCode(m.getCode());
                }
                // 该轮已有申报的指标不允许再改分配目标；但整表提交时未变更的值直接跳过，
                // 否则配置页会因为历史机构而整体保存失败。
                boolean valueUnchanged = t.getId() != null && java.util.Objects.equals(t.getAllocValue(), value);
                if (!valueUnchanged && t.getId() != null && "ISSUED".equals(t.getStatus())
                        && bidMapper.selectCount(Wrappers.<Bid>lambdaQuery()
                                .eq(Bid::getSeasonId, seasonId)
                                .eq(Bid::getRoundNo, rn)
                                .eq(Bid::getOrgId, org.getId())
                                .eq(Bid::getMetricCode, m.getCode())) > 0) {
                    throw ErrorCode.PARAM_INVALID.ex(org.getName() + "「" + m.getName()
                            + "」第 " + rn + " 轮已有竞标申报，分配目标不能再改，请先撤回");
                }
                if (valueUnchanged && !issue) {
                    if (row.capCoef() != null && !java.util.Objects.equals(t.getCapCoef(), row.capCoef())) {
                        t.setCapCoef(row.capCoef());
                        allocMapper.updateById(t);
                    }
                    continue;
                }
                t.setAllocValue(value);
                t.setCapCoef(row.capCoef());
                if (issue) {
                    t.setStatus("ISSUED");
                    t.setIssueTime(LocalDateTime.now());
                    t.setIssuer(user.name());
                    t.setWithdrawReason(null);
                } else if (t.getStatus() == null) {
                    t.setStatus("NOT_ISSUED");
                }
                if (t.getId() == null) {
                    allocMapper.insert(t);
                } else {
                    allocMapper.updateById(t);
                }
            }
        }
        if (issue) {
            seasonService.refreshNotices(season.getId());
            log.info("alloc issued season={} round={} rows={} by={}", seasonId, rn, rows.size(), user.userId());
        }
        return allocMatrix(user, seasonId, rn);
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminVo.AllocMatrix withdraw(CurrentUser user, Long seasonId, Integer roundNo, AdminDto.WithdrawReq req) {
        requireConfig(user);
        Season season = seasonService.byId(seasonId);
        if (roundNo == null || roundNo <= 0) {
            // 赛季级配置：撤回覆盖本赛季每一轮
            AdminVo.AllocMatrix last = null;
            for (Round r : roundsOf(seasonId)) {
                last = withdrawRound(user, season, r.getRoundNo(), req);
            }
            return last != null ? last : allocMatrix(user, seasonId, null);
        }
        return withdrawRound(user, season, effectiveRoundNo(seasonId, roundNo), req);
    }

    private AdminVo.AllocMatrix withdrawRound(CurrentUser user, Season season, int rn, AdminDto.WithdrawReq req) {
        Long seasonId = season.getId();
        if (req.reason() == null || req.reason().isBlank()) {
            throw ErrorCode.PARAM_INVALID.ex("请填写撤回原因");
        }
        Org org = orgMapper.selectById(req.orgId());
        if (org == null) {
            throw ErrorCode.NOT_FOUND.ex("行社不存在");
        }
        if (bidMapper.selectCount(Wrappers.<Bid>lambdaQuery()
                .eq(Bid::getSeasonId, seasonId).eq(Bid::getRoundNo, rn)
                .eq(Bid::getOrgId, org.getId())) > 0) {
            throw ErrorCode.PARAM_INVALID.ex("该行社第 " + rn + " 轮已有竞标申报，不能撤回分配目标");
        }
        for (Metric m : seasonService.metrics(seasonId)) {
            AllocTarget t = allocMapper.selectOne(Wrappers.<AllocTarget>lambdaQuery()
                    .eq(AllocTarget::getSeasonId, seasonId)
                    .eq(AllocTarget::getRoundNo, rn)
                    .eq(AllocTarget::getOrgId, org.getId())
                    .eq(AllocTarget::getMetricCode, m.getCode()).last("limit 1"));
            if (t == null || !"ISSUED".equals(t.getStatus())) {
                continue;
            }
            t.setStatus("WITHDRAWN");
            t.setWithdrawReason(req.reason());
            allocMapper.updateById(t);
        }
        opLogService.log(seasonId, "ALLOC_WITHDRAW",
                "第" + rn + "轮 机构#" + org.getId() + " " + org.getName(),
                "撤回第 " + rn + " 轮分配目标，原因：" + req.reason(), user);
        return allocMatrix(user, seasonId, rn);
    }

    // ------------------------------------------------------------------
    // 门槛配置
    // ------------------------------------------------------------------

    public List<AdminVo.Round> gates(CurrentUser user, Long seasonId) {
        requireConfig(user);
        requireSeason(seasonId);
        List<Round> rounds = seasonService.rounds(seasonId);
        int maxNo = rounds.stream()
                .mapToInt(x -> x.getRoundNo() == null ? 0 : x.getRoundNo()).max().orElse(0);
        List<AdminVo.Round> out = new ArrayList<>();
        for (Round r : rounds) {
            boolean finalRound = r.getRoundNo() != null && r.getRoundNo() == maxNo;
            long[] stat = allocStats(seasonId, r.getRoundNo());
            out.add(new AdminVo.Round(r.getId(), r.getRoundNo(), r.getName(), r.getStatus(),
                    com.bankBidding.module.bid.service.BidService.roundStatusText(r),
                    r.getStepValue(), r.getGateA(), r.getGateB(), r.getGateC(), r.getCapCoef(),
                    r.getStartTime(), r.getDeadlineAt(), r.getAuditTime(), r.getPublicTime(), finalRound,
                    (int) stat[0], stat[1]));
        }
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public List<AdminVo.Round> saveGates(CurrentUser user, Long seasonId, AdminDto.GatesReq req) {
        requireConfig(user);
        Season season = requireSeason(seasonId);
        List<AdminDto.GateRowReq> rows = req.rounds() == null ? List.of() : req.rounds();
        boolean confirmed = Boolean.TRUE.equals(req.confirmed());
        List<String> warnings = new ArrayList<>();
        int maxNo = roundsOf(seasonId).stream()
                .mapToInt(x -> x.getRoundNo() == null ? 0 : x.getRoundNo()).max().orElse(0);

        for (AdminDto.GateRowReq row : rows) {
            Round r = roundMapper.selectOne(Wrappers.<Round>lambdaQuery()
                    .eq(Round::getSeasonId, seasonId).eq(Round::getRoundNo, row.roundNo()).last("limit 1"));
            if (r == null) {
                throw ErrorCode.NOT_FOUND.ex("第 " + row.roundNo() + " 轮不存在");
            }
            long oldStep = r.getStepValue() == null ? 0 : r.getStepValue();
            Long oldA = r.getGateA();
            Long oldB = r.getGateB();
            Long oldC = r.getGateC();
            // 已开启的轮次：整表提交时未变更的门槛直接跳过，只有真改动才拒绝，
            // 否则配置页会因为历史轮次已开启而整体无法保存。
            if (!"NOT_STARTED".equals(r.getStatus())) {
                boolean same = (row.stepValue() == null || row.stepValue() == oldStep)
                        && java.util.Objects.equals(row.gateA(), oldA)
                        && java.util.Objects.equals(row.gateB(), oldB)
                        && java.util.Objects.equals(row.gateC(), oldC);
                if (!same) {
                    throw ErrorCode.PARAM_INVALID.ex("第 " + row.roundNo() + " 轮已开启，步长与门槛不可修改");
                }
                continue;
            }
            long step = row.stepValue() == null || row.stepValue() <= 0 ? oldStep : row.stepValue();
            if (step <= 0) {
                throw ErrorCode.PARAM_INVALID.ex("第 " + row.roundNo() + " 轮步长必须大于 0");
            }
            checkGate(row.gateA(), step, row.roundNo());
            checkGate(row.gateB(), step, row.roundNo());
            checkGate(row.gateC(), step, row.roundNo());
            warnings.addAll(gateWarnings(seasonId, row.roundNo(), row.gateA(), row.gateB(), row.gateC()));

            r.setStepValue(step);
            r.setGateA(row.gateA());
            r.setGateB(row.gateB());
            r.setGateC(row.gateC());
            if (row.capCoef() != null) {
                if (row.capCoef().compareTo(new BigDecimal("0.1")) < 0
                        || row.capCoef().compareTo(new BigDecimal("5.0")) > 0) {
                    throw ErrorCode.PARAM_INVALID.ex("累计上限系数需在 0.1–5.0 之间");
                }
                r.setCapCoef(row.capCoef());
            } else if (r.getCapCoef() == null) {
                r.setCapCoef(BigDecimal.ONE);
            }
            roundMapper.updateById(r);
            opLogService.log(seasonId, "GATE_CHANGE", "第" + row.roundNo() + "轮",
                    "步长 " + oldStep + "→" + step + "，门槛 A " + oldA + "→" + row.gateA()
                            + "，B " + oldB + "→" + row.gateB() + "，C " + oldC + "→" + row.gateC(), user);
        }
        if (!warnings.isEmpty() && !confirmed) {
            throw ErrorCode.PARAM_INVALID.ex("门槛超过部分行社分配目标的 80%：" + String.join("；", warnings)
                    + "。确认无误请再次提交（confirm）。");
        }
        seasonService.refreshNotices(season.getId());
        return gates(user, seasonId);
    }

    /** 晋级门槛只要求大于 0，不再要求为步长整数倍 */
    private void checkGate(Long gate, long step, int roundNo) {
        if (gate == null) {
            return;
        }
        if (gate <= 0) {
            throw ErrorCode.PARAM_INVALID.ex("晋级门槛必须大于 0");
        }
    }

    /** 门槛 > 分配目标 80% 的提示（保存时二次确认）。按该轮目标判断。 */
    private List<String> gateWarnings(Long seasonId, int roundNo, Long... gates) {
        List<String> out = new ArrayList<>();
        Map<Long, Map<String, AllocTarget>> map = new HashMap<>();
        for (AllocTarget t : allocMapper.selectList(Wrappers.<AllocTarget>lambdaQuery()
                .eq(AllocTarget::getSeasonId, seasonId)
                .eq(AllocTarget::getRoundNo, roundNo))) {
            map.computeIfAbsent(t.getOrgId(), k -> new HashMap<>()).put(t.getMetricCode(), t);
        }
        String[] classes = {"A", "B", "C"};
        List<Long> gateList = new ArrayList<>();
        gateList.add(gates[0]);
        gateList.add(gates[1]);
        gateList.add(gates[2]);
        for (Org org : participating(seasonId)) {
            Map<String, AllocTarget> mine = map.getOrDefault(org.getId(), Map.of());
            int idx = classIndex(org.getOrgClass());
            Long gate = gateList.get(idx);
            if (gate == null) {
                continue;
            }
            for (AllocTarget t : mine.values()) {
                if (t.getAllocValue() == null || t.getAllocValue() <= 0) {
                    continue;
                }
                if (gate > t.getAllocValue() * 0.8) {
                    out.add(org.getShortName() + " 门槛 " + String.format("%,d", gate)
                            + " 万元已超分配目标 " + String.format("%,d", t.getAllocValue()) + " 万元的 80%");
                }
            }
        }
        return out;
    }

    private static int classIndex(String cls) {
        return switch (cls == null ? "A" : cls) {
            case "B" -> 1;
            case "C" -> 2;
            default -> 0;
        };
    }

    // ------------------------------------------------------------------
    // 机构类别
    // ------------------------------------------------------------------

    public AdminVo.ClassMatrix classes(CurrentUser user, Long seasonId) {
        requireConfig(user);
        Season season = requireSeason(seasonId);
        // 类别页展示的口径与计分一致：取该赛季最大一轮的分配目标
        int maxNo = roundsOf(seasonId).stream()
                .mapToInt(x -> x.getRoundNo() == null ? 0 : x.getRoundNo()).max().orElse(1);
        Map<Long, Long> allocs = new HashMap<>();
        for (AllocTarget t : allocMapper.selectList(Wrappers.<AllocTarget>lambdaQuery()
                .eq(AllocTarget::getSeasonId, seasonId)
                .eq(AllocTarget::getRoundNo, maxNo))) {
            allocs.merge(t.getOrgId(), t.getAllocValue() == null ? 0 : t.getAllocValue(), Long::sum);
        }
        List<AdminVo.ClassRow> rows = new ArrayList<>();
        for (Org org : participating(seasonId)) {
            long total = allocs.getOrDefault(org.getId(), 0L);
            String note;
            if (total == 0) {
                note = "分配目标未配置";
            } else if ("A".equals(org.getOrgClass())) {
                note = "门槛最高、可按 3 倍加投";
            } else if ("B".equals(org.getOrgClass())) {
                note = "门槛居中";
            } else {
                note = "门槛最低";
            }
            rows.add(new AdminVo.ClassRow(String.valueOf(org.getId()), org.getName(), org.getShortName(),
                    org.getOrgClass(), SeasonService.className(org.getOrgClass()),
                    total == 0 ? "—" : String.format("%,d", total), note));
        }
        return new AdminVo.ClassMatrix(seasonId, season.getName(), rows);
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminVo.ClassMatrix saveClasses(CurrentUser user, Long seasonId, AdminDto.ClassesReq req) {
        requireConfig(user);
        requireSeason(seasonId);
        if (req.items() == null || req.items().isEmpty()) {
            throw ErrorCode.PARAM_INVALID.ex("没有需要保存的类别调整");
        }
        int started = (int) seasonService.rounds(seasonId).stream()
                .filter(r -> !"NOT_STARTED".equals(r.getStatus())).count();
        for (AdminDto.ClassRowReq item : req.items()) {
            Org org = orgMapper.selectById(item.orgId());
            if (org == null) {
                throw ErrorCode.NOT_FOUND.ex("行社不存在");
            }
            String cls = item.orgClass() == null ? "" : item.orgClass().trim().toUpperCase();
            if (!List.of("A", "B", "C").contains(cls)) {
                throw ErrorCode.PARAM_INVALID.ex("机构类别只能是 A / B / C");
            }
            if (cls.equals(org.getOrgClass())) {
                continue;
            }
            opLogService.log(seasonId, "CLASS_CHANGE", "机构#" + org.getId() + " " + org.getName(),
                    "类别 " + org.getOrgClass() + " → " + cls + (started > 0
                            ? "（已有 " + started + " 轮开启，仅对未开始轮次生效）" : ""), user);
            org.setOrgClass(cls);
            org.setClassUpdateTime(LocalDateTime.now());
            orgMapper.updateById(org);
        }
        return classes(user, seasonId);
    }

    private Season requireSeason(Long id) {
        Season s = seasonMapper.selectById(id);
        if (s == null) {
            throw new com.bankBidding.common.BizException(ErrorCode.NOT_FOUND.code(), "赛季不存在");
        }
        return s;
    }

    private List<Round> roundsOf(Long seasonId) {
        return roundMapper.selectList(Wrappers.<Round>lambdaQuery()
                .eq(Round::getSeasonId, seasonId).orderByAsc(Round::getRoundNo));
    }

    private List<Org> participating(Long seasonId) {
        List<SeasonOrg> list = seasonOrgMapper.selectList(Wrappers.<SeasonOrg>lambdaQuery()
                .eq(SeasonOrg::getSeasonId, seasonId).orderByAsc(SeasonOrg::getSort));
        if (list.isEmpty()) {
            return orgMapper.selectList(Wrappers.<Org>lambdaQuery()
                    .orderByAsc(Org::getOrgClass).orderByAsc(Org::getOrgCode));
        }
        Map<Long, Org> all = new HashMap<>();
        orgMapper.selectList(null).forEach(o -> all.put(o.getId(), o));
        List<Org> out = new ArrayList<>();
        for (SeasonOrg so : list) {
            Org o = all.get(so.getOrgId());
            if (o != null) {
                out.add(o);
            }
        }
        out.sort(com.bankBidding.module.system.service.OrgService::compareByClassAndCode);
        return out;
    }

    private void requireConfig(CurrentUser user) {
        if (!user.canConfig()) {
            throw ErrorCode.FORBIDDEN.ex("仅总行竞赛办公室可操作");
        }
    }
}
