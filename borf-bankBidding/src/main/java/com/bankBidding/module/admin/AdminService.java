package com.bankBidding.module.admin;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bankBidding.auth.CurrentUser;
import com.bankBidding.common.BizException;
import com.bankBidding.common.ErrorCode;
import com.bankBidding.module.bid.entity.AllocTarget;
import com.bankBidding.module.bid.entity.Bid;
import com.bankBidding.module.bid.mapper.AllocTargetMapper;
import com.bankBidding.module.bid.mapper.BidMapper;
import com.bankBidding.module.system.entity.Metric;
import com.bankBidding.module.system.entity.Org;
import com.bankBidding.module.system.entity.Round;
import com.bankBidding.module.system.entity.GateAmount;
import com.bankBidding.module.system.entity.IncentiveFee;
import com.bankBidding.module.system.entity.Season;
import com.bankBidding.module.system.entity.SeasonOrg;
import com.bankBidding.module.system.entity.SysUser;
import com.bankBidding.module.system.entity.Tier;
import com.bankBidding.module.system.mapper.MetricMapper;
import com.bankBidding.module.system.mapper.OrgMapper;
import com.bankBidding.module.system.mapper.RoundMapper;
import com.bankBidding.module.system.mapper.SeasonMapper;
import com.bankBidding.module.system.mapper.SeasonOrgMapper;
import com.bankBidding.module.system.mapper.SysUserMapper;
import com.bankBidding.module.system.mapper.TierMapper;
import com.bankBidding.module.system.service.NoticeService;
import com.bankBidding.module.system.service.SeasonService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** 竞赛配置：赛季、轮次、行社档案与参与范围。 */
@Service
public class AdminService {

    private static final Logger log = LoggerFactory.getLogger(AdminService.class);

    /** 赛季固定三轮 */
    private static final int FIXED_ROUNDS = 3;
    /** 一个赛季最多可配的项目（指标）数量 */
    private static final int MAX_METRICS = 12;
    /** 新增项目时按顺序取用的配色 */
    private static final String[] METRIC_COLORS = {
            "#0094D7", "#12A65A", "#036DB8", "#E6A23C", "#8E44AD", "#C0392B", "#16A085", "#2C3E50"
    };
    /** 新建机构时自动创建的支行账号默认口令 */
    private static final String DEFAULT_PASSWORD = "Borf@2026";

    private final SeasonMapper seasonMapper;
    private final RoundMapper roundMapper;
    private final SeasonOrgMapper seasonOrgMapper;
    private final OrgMapper orgMapper;
    private final MetricMapper metricMapper;
    private final TierMapper tierMapper;
    private final AllocTargetMapper allocMapper;
    private final BidMapper bidMapper;
    private final SeasonService seasonService;
    private final NoticeService noticeService;
    private final com.bankBidding.module.system.service.OpLogService opLogService;
    private final SysUserMapper userMapper;
    private final com.bankBidding.module.system.mapper.GateAmountMapper gateAmountMapper;
    private final com.bankBidding.module.system.mapper.IncentiveFeeMapper incentiveFeeMapper;

    public AdminService(SeasonMapper seasonMapper, RoundMapper roundMapper, SeasonOrgMapper seasonOrgMapper,
                        OrgMapper orgMapper, MetricMapper metricMapper, TierMapper tierMapper,
                        AllocTargetMapper allocMapper, BidMapper bidMapper,
                        SeasonService seasonService, NoticeService noticeService,
                        com.bankBidding.module.system.service.OpLogService opLogService,
                        SysUserMapper userMapper,
                        com.bankBidding.module.system.mapper.GateAmountMapper gateAmountMapper,
                        com.bankBidding.module.system.mapper.IncentiveFeeMapper incentiveFeeMapper) {
        this.seasonMapper = seasonMapper;
        this.roundMapper = roundMapper;
        this.seasonOrgMapper = seasonOrgMapper;
        this.orgMapper = orgMapper;
        this.metricMapper = metricMapper;
        this.tierMapper = tierMapper;
        this.allocMapper = allocMapper;
        this.bidMapper = bidMapper;
        this.seasonService = seasonService;
        this.noticeService = noticeService;
        this.opLogService = opLogService;
        this.userMapper = userMapper;
        this.gateAmountMapper = gateAmountMapper;
        this.incentiveFeeMapper = incentiveFeeMapper;
    }

    // ------------------------------------------------------------------
    // 赛季
    // ------------------------------------------------------------------

    public List<AdminVo.Season> seasons(CurrentUser user) {
        requireConfig(user);
        List<AdminVo.Season> out = new ArrayList<>();
        for (Season s : seasonMapper.selectList(Wrappers.<Season>lambdaQuery().orderByDesc(Season::getId))) {
            out.add(toSeasonVo(s));
        }
        return out;
    }

    public AdminVo.Season season(CurrentUser user, Long id) {
        requireConfig(user);
        return toSeasonVo(requireSeason(id));
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminVo.Season createSeason(CurrentUser user, AdminDto.SeasonReq req) {
        requireConfig(user);
        String code = req.code() == null || req.code().isBlank()
                ? String.valueOf(LocalDate.now().getYear()) : req.code().trim();
        if (seasonMapper.selectCount(Wrappers.<Season>lambdaQuery().eq(Season::getCode, code)) > 0) {
            throw ErrorCode.PARAM_INVALID.ex("赛季编码 " + code + " 已存在");
        }
        validateDates(req.startDate(), req.endDate());
        // 新赛季的开始日期不得早于今天（结束日期自然也晚于今天）
        if (req.startDate() != null && req.startDate().isBefore(LocalDate.now())) {
            throw ErrorCode.PARAM_INVALID.ex("开始日期不能早于今天");
        }
        Season s = new Season();
        s.setCode(code);
        s.setName(req.name() == null || req.name().isBlank() ? code + " 年度劳动竞赛" : req.name().trim());
        s.setStatus("DRAFT");
        s.setStartDate(req.startDate());
        s.setEndDate(req.endDate());
        seasonMapper.insert(s);
        // 轮次与分配目标不再随赛季克隆：轮次手动新建，目标在该轮里配置
        cloneConfig(s.getId());
        seedDefaultConfig(s.getId());
        cloneOrgs(s.getId());
        createDefaultRounds(s);
        return toSeasonVo(s);
    }

    /** 赛季的项目（指标）列表：数量可配置，名称可改。 */
    public List<AdminVo.Metric> metrics(CurrentUser user, Long seasonId) {
        requireConfig(user);
        requireSeason(seasonId);
        return metricsOf(seasonId).stream()
                .map(m -> new AdminVo.Metric(m.getId(), m.getCode(), m.getName(), m.getColor(), m.getSort()))
                .toList();
    }

    /** 修改项目名称（编码固定不可改）。 */
    @Transactional(rollbackFor = Exception.class)
    public List<AdminVo.Metric> saveMetrics(CurrentUser user, Long seasonId, List<AdminDto.MetricReq> req) {
        requireConfig(user);
        requireSeason(seasonId);
        if (req == null || req.isEmpty()) {
            throw ErrorCode.PARAM_INVALID.ex("没有需要保存的项目");
        }
        for (AdminDto.MetricReq it : req) {
            if (it.code() == null || it.code().isBlank()) {
                continue;
            }
            if (it.name() == null || it.name().isBlank()) {
                throw ErrorCode.PARAM_INVALID.ex("项目名称不能为空");
            }
            String name = it.name().trim();
            if (name.length() > 20) {
                throw ErrorCode.PARAM_INVALID.ex("项目名称最多 20 字");
            }
            Metric m = metricMapper.selectOne(Wrappers.<Metric>lambdaQuery()
                    .eq(Metric::getSeasonId, seasonId).eq(Metric::getCode, it.code().trim().toUpperCase()));
            if (m == null) {
                continue;
            }
            if (metricMapper.selectCount(Wrappers.<Metric>lambdaQuery()
                    .eq(Metric::getSeasonId, seasonId).eq(Metric::getName, name)
                    .ne(Metric::getId, m.getId())) > 0) {
                throw ErrorCode.PARAM_INVALID.ex("项目名称「" + name + "」已存在");
            }
            m.setName(name);
            metricMapper.updateById(m);
        }
        return metrics(user, seasonId);
    }

    /** 新增项目：编码由后端生成（M4、M5…），随后可在门槛/激励/分配目标里逐项配置。 */
    @Transactional(rollbackFor = Exception.class)
    public List<AdminVo.Metric> addMetric(CurrentUser user, Long seasonId, AdminDto.MetricCreateReq req) {
        requireConfig(user);
        Season season = requireSeason(seasonId);
        if ("FINISHED".equals(season.getStatus())) {
            throw ErrorCode.PARAM_INVALID.ex("已结束的赛季不能再新增项目");
        }
        if (req == null || req.name() == null || req.name().isBlank()) {
            throw ErrorCode.PARAM_INVALID.ex("项目名称不能为空");
        }
        String name = req.name().trim();
        if (name.length() > 20) {
            throw ErrorCode.PARAM_INVALID.ex("项目名称最多 20 字");
        }
        List<Metric> list = metricsOf(seasonId);
        if (list.size() >= MAX_METRICS) {
            throw ErrorCode.PARAM_INVALID.ex("一个赛季最多 " + MAX_METRICS + " 个项目");
        }
        if (list.stream().anyMatch(m -> name.equals(m.getName()))) {
            throw ErrorCode.PARAM_INVALID.ex("项目名称「" + name + "」已存在");
        }
        int sort = list.stream().map(Metric::getSort).filter(java.util.Objects::nonNull)
                .max(Integer::compareTo).orElse(0) + 1;
        String color = req.color() == null || req.color().isBlank()
                ? METRIC_COLORS[(sort - 1) % METRIC_COLORS.length] : req.color().trim();
        Metric m = newMetric(seasonId, nextMetricCode(list), name, color, sort);
        metricMapper.insert(m);
        opLogService.log(seasonId, "METRIC_ADD", season.getName(),
                "新增项目「" + name + "」（" + m.getCode() + "）", user);
        return metrics(user, seasonId);
    }

    /** 删除项目：已有分配目标或竞标数据的项目禁止删除，只清理由配置产生的门槛/激励费用。 */
    @Transactional(rollbackFor = Exception.class)
    public List<AdminVo.Metric> deleteMetric(CurrentUser user, Long seasonId, String code) {
        requireConfig(user);
        Season season = requireSeason(seasonId);
        if (code == null || code.isBlank()) {
            throw ErrorCode.PARAM_INVALID.ex("缺少项目编码");
        }
        String c = code.trim().toUpperCase();
        Metric m = metricMapper.selectOne(Wrappers.<Metric>lambdaQuery()
                .eq(Metric::getSeasonId, seasonId).eq(Metric::getCode, c));
        if (m == null) {
            throw ErrorCode.PARAM_INVALID.ex("项目不存在或已被删除");
        }
        if (metricsOf(seasonId).size() <= 1) {
            throw ErrorCode.PARAM_INVALID.ex("至少要保留一个项目");
        }
        long allocCount = allocMapper.selectCount(Wrappers.<AllocTarget>lambdaQuery()
                .eq(AllocTarget::getSeasonId, seasonId).eq(AllocTarget::getMetricCode, c));
        long bidCount = bidMapper.selectCount(Wrappers.<Bid>lambdaQuery()
                .eq(Bid::getSeasonId, seasonId).eq(Bid::getMetricCode, c));
        if (allocCount > 0 || bidCount > 0) {
            throw ErrorCode.PARAM_INVALID.ex("项目「" + m.getName() + "」已有分配目标或竞标数据，不能删除；"
                    + "如需调整请新建赛季");
        }
        gateAmountMapper.delete(Wrappers.<GateAmount>lambdaQuery()
                .eq(GateAmount::getSeasonId, seasonId).eq(GateAmount::getMetricCode, c));
        incentiveFeeMapper.delete(Wrappers.<IncentiveFee>lambdaQuery()
                .eq(IncentiveFee::getSeasonId, seasonId).eq(IncentiveFee::getMetricCode, c));
        metricMapper.purgeById(m.getId());
        opLogService.log(seasonId, "METRIC_DELETE", season.getName(),
                "删除项目「" + m.getName() + "」（" + c + "）", user);
        return metrics(user, seasonId);
    }

    /** 新项目编码：从 M4 起找第一个没被占用的（内置三项是 DEP/LOAN/WLTH）。 */
    private String nextMetricCode(List<Metric> list) {
        // 唯一键 (season_id, code) 不含 deleted，逻辑删除的行同样占位，必须一起排除
        Set<String> used = new java.util.HashSet<>();
        if (!list.isEmpty()) {
            used.addAll(metricMapper.allCodes(list.get(0).getSeasonId()));
        }
        for (int i = 4; i <= MAX_METRICS + 3; i++) {
            String c = "M" + i;
            if (!used.contains(c)) {
                return c;
            }
        }
        throw ErrorCode.PARAM_INVALID.ex("项目数量已达上限");
    }

    /**
     * 固定三轮：建赛季时直接生成第 1/2/3 轮，时间窗按赛季起止日等分，
     * 步长给默认值（1000/500/200 万元），门槛留空，由管理员在轮次「编辑」里再改。
     */
    private void createDefaultRounds(Season s) {
        for (int no = 1; no <= FIXED_ROUNDS; no++) {
            Round r = new Round();
            r.setSeasonId(s.getId());
            r.setRoundNo(no);
            r.setName("第" + no + "轮");
            r.setStatus("NOT_STARTED");
            /** 默认步长：第 1 轮 1,000 / 第 2 轮 500 / 第 3 轮 300（万元），可在轮次「编辑」里改 */
            r.setStepValue(no == 1 ? 1000L : no == 2 ? 500L : 300L);
            r.setGatePublished(0);
            r.setSort(no);
            roundMapper.insert(r);
        }
        applySeasonWindows(s, true);
    }

    /**
     * 库里没有任何可继承的指标/档位时（全新库的第一个赛季），写入内置默认配置：
     * 三项等权指标 + 四档 Q。默认配置是业务口径本身，不依赖任何演示种子脚本，
     * 因此生产库即使不跑 V2 演示数据也能正常建赛季、申报与计分。
     */
    private void seedDefaultConfig(Long seasonId) {
        if (metricMapper.selectCount(Wrappers.<Metric>lambdaQuery()
                .eq(Metric::getSeasonId, seasonId)) == 0) {
            metricMapper.insert(newMetric(seasonId, "DEP", "存款日均新增", "#0094D7", 1));
            metricMapper.insert(newMetric(seasonId, "LOAN", "贷款日均新增", "#12A65A", 2));
            metricMapper.insert(newMetric(seasonId, "WLTH", "客户财富管理规模日均新增", "#036DB8", 3));
        }
        if (tierMapper.selectCount(Wrappers.<Tier>lambdaQuery()
                .eq(Tier::getSeasonId, seasonId)) == 0) {
            tierMapper.insert(newTier(seasonId, "P1", "保底档", "0.0000", "1.0000", "100.00", "gray", 1));
            tierMapper.insert(newTier(seasonId, "P2", "进阶档", "1.0000", "1.5000", "115.00", "blue", 2));
            tierMapper.insert(newTier(seasonId, "P3", "挑战档", "1.5000", "2.0000", "135.00", "deep", 3));
            tierMapper.insert(newTier(seasonId, "P4", "卓越档", "2.0000", null, "160.00", "red", 4));
        }
    }

    private Metric newMetric(Long seasonId, String code, String name,
                             String color, int sort) {
        Metric m = new Metric();
        m.setSeasonId(seasonId);
        m.setCode(code);
        m.setName(name);
        m.setUnit("万元");
        m.setWeight(BigDecimal.ONE);
        m.setColor(color);
        m.setSort(sort);
        return m;
    }

    private Tier newTier(Long seasonId, String code, String name, String minQ, String maxQ,
                         String baseScore, String tagClass, int sort) {
        Tier t = new Tier();
        t.setSeasonId(seasonId);
        t.setCode(code);
        t.setName(name);
        t.setMinQ(new BigDecimal(minQ));
        t.setMaxQ(maxQ == null ? null : new BigDecimal(maxQ));
        t.setBaseScore(new BigDecimal(baseScore));
        t.setCoefHit(new BigDecimal("1.00"));
        t.setCoefBase(new BigDecimal("0.85"));
        t.setCoefBelow(new BigDecimal("0.60"));
        t.setTagClass(tagClass);
        t.setSort(sort);
        return t;
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminVo.Season updateSeason(CurrentUser user, Long id, AdminDto.SeasonReq req) {
        requireConfig(user);
        Season s = requireSeason(id);
        validateDates(req.startDate(), req.endDate());
        if (req.name() != null && !req.name().isBlank()) {
            s.setName(req.name().trim());
        }
        boolean dateChanged = !java.util.Objects.equals(s.getStartDate(), req.startDate())
                || !java.util.Objects.equals(s.getEndDate(), req.endDate());
        s.setStartDate(req.startDate());
        s.setEndDate(req.endDate());
        seasonMapper.updateById(s);
        if (dateChanged) {
            // 赛季起止日期变了 → 三轮时间窗按新赛季区间重新等分（每轮结束后留 1 分钟，保证严格递增）
            applySeasonWindows(s, true);
        }
        // 赛季时间窗必须包容轮次时间窗：赛季开始 ≤ 第一轮开始 < 最后一轮结束 ≤ 赛季结束
        validateChain(s, roundsOf(id));
        seasonService.refreshNotices(id);
        return toSeasonVo(s);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteSeason(CurrentUser user, Long id) {
        requireConfig(user);
        Season s = requireSeason(id);
        // 只拦「进行中」的赛季；已结束/草稿都可以删（连同该赛季的申报、成绩、公示等数据一起物理删除）
        if ("RUNNING".equals(s.getStatus())) {
            throw ErrorCode.PARAM_INVALID.ex("进行中的赛季不可删除，请先结束赛季");
        }
        seasonMapper.purgeScoreOrg(id);
        seasonMapper.purgeScore(id);
        seasonMapper.purgePerf(id);
        seasonMapper.purgePublic(id);
        seasonMapper.purgeBidAudit(id);
        seasonMapper.purgeRoundSkip(id);
        seasonMapper.purgeBid(id);
        seasonMapper.purgeIncentiveFee(id);
        seasonMapper.purgeGateAmount(id);
        roundMapper.delete(Wrappers.<Round>lambdaQuery().eq(Round::getSeasonId, id));
        seasonOrgMapper.delete(Wrappers.<SeasonOrg>lambdaQuery().eq(SeasonOrg::getSeasonId, id));
        allocMapper.delete(Wrappers.<AllocTarget>lambdaQuery().eq(AllocTarget::getSeasonId, id));
        // 指标/赛季行必须物理删除：uk_season_code 只按 code 建索引，逻辑删除会占住编码
        metricMapper.purgeBySeason(id);
        tierMapper.delete(Wrappers.<Tier>lambdaQuery().eq(Tier::getSeasonId, id));
        noticeService.removeBySeason(id);
        seasonMapper.purgeById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminVo.Season publishSeason(CurrentUser user, Long id) {
        requireConfig(user);
        Season s = requireSeason(id);
        if (!"DRAFT".equals(s.getStatus())) {
            throw ErrorCode.PARAM_INVALID.ex("仅草稿赛季可发布");
        }
        List<Round> seasonRounds = roundsOf(id);
        if (seasonRounds.isEmpty()) {
            throw ErrorCode.PARAM_INVALID.ex("请先新建至少一轮竞标规则再发布");
        }
        if (seasonRounds.size() < 3) {
            // 不再拦截：不足三轮只是提示
            log.warn("season {} published with only {} round(s)", id, seasonRounds.size());
        }
        // 分配目标允许为 0 / 未配置：发布不再拦截，支行端也能照常竞标（每轮 0~12 步）
        for (Round r : seasonRounds) {
            long noTarget = 0;
            for (Org org : participating(id)) {
                boolean has = false;
                for (Metric m : metricsOf(id)) {
                    AllocTarget t = allocOfRound(id, r.getRoundNo(), org.getId(), m.getCode());
                    if (t != null && t.getAllocValue() != null && t.getAllocValue() > 0) {
                        has = true;
                        break;
                    }
                }
                if (!has) {
                    noTarget++;
                }
            }
            if (noTarget > 0) {
                log.info("season {} round {} published, {} org(s) without allocation target",
                        id, r.getRoundNo(), noTarget);
            }
        }
        int forced = 0;
        for (Season other : seasonMapper.selectList(Wrappers.<Season>lambdaQuery()
                .ne(Season::getId, id).eq(Season::getStatus, "RUNNING"))) {
            other.setStatus("FINISHED");
            seasonMapper.updateById(other);
            closeRounds(other.getId());
            seasonService.refreshNotices(other.getId());
            forced++;
            opLogService.log(other.getId(), "SEASON_AUTO_FINISH", other.getName(),
                    "发布新赛季「" + s.getName() + "」时被强制结束（轮次已关闭）", user);
            log.info("season auto finished id={} by publish {}", other.getId(), id);
        }
        applySeasonWindows(s);
        s.setStatus("RUNNING");
        seasonMapper.updateById(s);
        seasonService.refreshNotices(id);
        log.info("season published id={} forcedFinished={} by={}", id, forced, user.userId());
        return toSeasonVo(s);
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminVo.Season finishSeason(CurrentUser user, Long id) {
        requireConfig(user);
        Season s = requireSeason(id);
        s.setStatus("FINISHED");
        seasonMapper.updateById(s);
        closeRounds(id);
        seasonService.refreshNotices(id);
        return toSeasonVo(s);
    }

    /**
     * 给尚未配置时间窗的轮次按赛季起止日切分（每轮一段，起 09:00、止 18:00）。
     * 用于新建赛季继承来的轮次：发布时若赛季已开始，第一轮立即进入可申报状态。
     */
    private void applySeasonWindows(Season s) {
        applySeasonWindows(s, false);
    }

    /**
     * 把赛季 [开始日 09:00, 结束日 18:00] 的时长均分给各轮次，保证严格递增：
     * 第 i 轮结束比第 i+1 轮开始早 1 分钟；最后一轮结束 = 赛季结束日 18:00。
     *
     * @param force true 时覆盖已有时间窗（建赛季时用），false 时只补空值（发布时用）
     */
    private void applySeasonWindows(Season s, boolean force) {
        List<Round> list = roundsOf(s.getId());
        if (list.isEmpty()) {
            return;
        }
        LocalDate sd = s.getStartDate() == null ? LocalDate.now() : s.getStartDate();
        LocalDate ed = s.getEndDate() == null ? sd.plusDays(list.size() * 10L) : s.getEndDate();
        LocalDateTime from = LocalDateTime.of(sd, java.time.LocalTime.of(9, 0));
        LocalDateTime to = LocalDateTime.of(ed, java.time.LocalTime.of(18, 0));
        int n = list.size();
        long totalMin = java.time.Duration.between(from, to).toMinutes();
        if (totalMin < n * 60L) {
            totalMin = n * 60L; // 至少每轮 1 小时
        }
        for (int i = 0; i < n; i++) {
            Round r = list.get(i);
            LocalDateTime segStart = from.plusMinutes(totalMin * i / n);
            LocalDateTime segEnd = from.plusMinutes(totalMin * (i + 1) / n);
            LocalDateTime start = segStart;
            LocalDateTime end = (i == n - 1) ? to : segEnd.minusMinutes(1);
            boolean dirty = false;
            if (force || r.getStartTime() == null) {
                r.setStartTime(start);
                dirty = true;
            }
            if (force || r.getDeadlineAt() == null) {
                r.setDeadlineAt(end);
                dirty = true;
            }
            if (dirty) {
                roundMapper.updateById(r);
            }
        }
    }

    /** 结束赛季时关闭其下所有未关闭轮次（公示过的轮次保持 PUBLISHED）。 */
    private void closeRounds(Long seasonId) {
        for (Round r : roundsOf(seasonId)) {
            if (!"CLOSED".equals(r.getStatus()) && !"PUBLISHED".equals(r.getStatus())) {
                r.setStatus("CLOSED");
                roundMapper.updateById(r);
            }
        }
    }

    private void cloneConfig(Long seasonId) {
        Season prev = seasonMapper.selectOne(Wrappers.<Season>lambdaQuery()
                .ne(Season::getId, seasonId).orderByDesc(Season::getId).last("limit 1"));
        if (prev == null) {
            return;
        }
        for (Metric m : metricsOf(prev.getId())) {
            Metric copy = new Metric();
            copy.setSeasonId(seasonId);
            copy.setCode(m.getCode());
            copy.setName(m.getName());
            copy.setUnit(m.getUnit());
            copy.setWeight(m.getWeight());
            copy.setColor(m.getColor());
            copy.setSort(m.getSort());
            metricMapper.insert(copy);
        }
        for (Tier t : tierMapper.selectList(Wrappers.<Tier>lambdaQuery().eq(Tier::getSeasonId, prev.getId()))) {
            Tier copy = new Tier();
            copy.setSeasonId(seasonId);
            copy.setCode(t.getCode());
            copy.setName(t.getName());
            copy.setMinQ(t.getMinQ());
            copy.setMaxQ(t.getMaxQ());
            copy.setBaseScore(t.getBaseScore());
            copy.setCoefHit(t.getCoefHit());
            copy.setCoefBase(t.getCoefBase());
            copy.setCoefBelow(t.getCoefBelow());
            copy.setTagClass(t.getTagClass());
            copy.setSort(t.getSort());
            tierMapper.insert(copy);
        }
        // 轮次不再继承：新赛季轮次为空，由「新建轮次」逐轮创建
    }

    private void cloneOrgs(Long seasonId) {
        for (Org org : orgMapper.selectList(Wrappers.<Org>lambdaQuery().orderByAsc(Org::getSort))) {
            SeasonOrg so = new SeasonOrg();
            so.setSeasonId(seasonId);
            so.setOrgId(org.getId());
            so.setSort(org.getSort());
            seasonOrgMapper.insert(so);
        }
    }

    /**
     * 新建轮次时克隆整套分配目标：
     * 优先取本季「上一轮」，本季还没有上一轮时取上一赛季的最后一轮，状态一律 DRAFT（未下达）。
     * 「上一轮」按「确实配过目标数据的最大轮次」取，兼容只配了第 1 轮、后面轮次沿用回退的赛季。
     */
    private void cloneAllocsFrom(Long seasonId, int roundNo) {
        Long sourceSeason = seasonId;
        Integer sourceRound = null;
        for (AllocTarget t : allocMapper.selectList(Wrappers.<AllocTarget>lambdaQuery()
                .eq(AllocTarget::getSeasonId, seasonId).orderByDesc(AllocTarget::getRoundNo))) {
            int no = t.getRoundNo() == null ? 1 : t.getRoundNo();
            if (no < roundNo) {
                sourceRound = no;
                break;
            }
        }
        if (sourceRound == null) {
            Season prev = seasonMapper.selectOne(Wrappers.<Season>lambdaQuery()
                    .ne(Season::getId, seasonId).orderByDesc(Season::getId).last("limit 1"));
            if (prev == null) {
                return;
            }
            for (AllocTarget t : allocMapper.selectList(Wrappers.<AllocTarget>lambdaQuery()
                    .eq(AllocTarget::getSeasonId, prev.getId()).orderByDesc(AllocTarget::getRoundNo))) {
                sourceSeason = prev.getId();
                sourceRound = t.getRoundNo() == null ? 1 : t.getRoundNo();
                break;
            }
            if (sourceRound == null) {
                return;
            }
        }
        for (AllocTarget t : allocMapper.selectList(Wrappers.<AllocTarget>lambdaQuery()
                .eq(AllocTarget::getSeasonId, sourceSeason)
                .eq(AllocTarget::getRoundNo, sourceRound))) {
            AllocTarget copy = new AllocTarget();
            copy.setSeasonId(seasonId);
            copy.setRoundNo(roundNo);
            copy.setOrgId(t.getOrgId());
            copy.setMetricCode(t.getMetricCode());
            copy.setAllocValue(t.getAllocValue());
            copy.setCapCoef(t.getCapCoef());
            copy.setStatus("DRAFT");
            allocMapper.insert(copy);
        }
    }

    /** 按轮次取某机构某指标的分配目标（缺失时回退到更早轮次，再兜底最小轮）。 */
    private AllocTarget allocOfRound(Long seasonId, Integer roundNo, Long orgId, String metricCode) {
        List<AllocTarget> all = allocMapper.selectList(Wrappers.<AllocTarget>lambdaQuery()
                .eq(AllocTarget::getSeasonId, seasonId)
                .eq(AllocTarget::getOrgId, orgId)
                .eq(AllocTarget::getMetricCode, metricCode)
                .orderByAsc(AllocTarget::getRoundNo));
        if (all.isEmpty()) {
            return null;
        }
        int target = roundNo == null ? 1 : roundNo;
        for (AllocTarget t : all) {
            if (t.getRoundNo() != null && t.getRoundNo() == target) {
                return t;
            }
        }
        AllocTarget fallback = null;
        for (AllocTarget t : all) {
            int no = t.getRoundNo() == null ? 1 : t.getRoundNo();
            if (no < target) {
                fallback = t;
            }
        }
        return fallback != null ? fallback : all.get(0);
    }

    // ------------------------------------------------------------------
    // 轮次
    // ------------------------------------------------------------------

    public List<AdminVo.Round> rounds(CurrentUser user, Long seasonId) {
        requireConfig(user);
        requireSeason(seasonId);
        List<AdminVo.Round> out = new ArrayList<>();
        for (Round r : seasonService.rounds(seasonId)) {
            out.add(toRoundVo(r));
        }
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminVo.Round createRound(CurrentUser user, Long seasonId, AdminDto.RoundReq req) {
        requireConfig(user);
        Season season = requireSeason(seasonId);
        List<Round> exist = roundsOf(seasonId);
        if (exist.size() >= FIXED_ROUNDS) {
            throw ErrorCode.PARAM_INVALID.ex("每个赛季固定 " + FIXED_ROUNDS + " 轮，不能再新增");
        }
        int nextNo = exist.stream().map(Round::getRoundNo).max(Comparator.naturalOrder()).orElse(0) + 1;
        int roundNo = req.roundNo() == null || req.roundNo() <= 0 ? nextNo : req.roundNo();
        if (exist.stream().anyMatch(x -> x.getRoundNo() != null && x.getRoundNo() == roundNo)) {
            throw ErrorCode.PARAM_INVALID.ex("第 " + roundNo + " 轮已存在");
        }
        Round r = new Round();
        r.setSeasonId(seasonId);
        r.setRoundNo(roundNo);
        r.setName(req.name() == null || req.name().isBlank() ? "第" + roundNo + "轮" : req.name().trim());
        r.setStatus("NOT_STARTED");
        applyRoundConfig(r, req, true);
        r.setGatePublished(0);
        r.setSort(roundNo);
        roundMapper.insert(r);
        // 自动克隆上一轮（本季没有上一轮则取上季最后一轮）的整套分配目标，状态为未下达
        cloneAllocsFrom(seasonId, roundNo);
        noticeService.remove(seasonId, roundNo, "第" + NoticeService.cn(roundNo) + "轮竞标预告");
        seasonService.refreshNotices(season.getId());
        opLogService.log(seasonId, "ROUND_CREATE", "第" + roundNo + "轮",
                "新建轮次，克隆上一轮分配目标（未下达），步长 " + r.getStepValue() + " 万元", user);
        return toRoundVo(r);
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminVo.Round updateRound(CurrentUser user, Long seasonId, Integer roundNo, AdminDto.RoundReq req) {
        requireConfig(user);
        Season season = requireSeason(seasonId);
        Round r = requireRound(seasonId, roundNo);
        // 草稿赛季还没对外，怎么改都不影响支行；已发布赛季只允许改「未开始且无申报」的轮次
        boolean hasBid = bidMapper.selectCount(Wrappers.<Bid>lambdaQuery()
                .eq(Bid::getSeasonId, seasonId).eq(Bid::getRoundNo, roundNo)) > 0;
        // 只要该轮还没有申报，步长/门槛/时间窗都可以改（含已开始、已截止的轮次）
        boolean editable = !hasBid;
        if (!editable && (req.stepValue() != null || req.gateA() != null || req.gateB() != null
                || req.gateC() != null || req.capCoef() != null)) {
            throw ErrorCode.PARAM_INVALID.ex("第 " + roundNo + " 轮已开启或已有申报，步长与门槛不可修改");
        }
        if (req.name() != null && !req.name().isBlank()) {
            r.setName(req.name().trim());
        }
        boolean reopen = false;
        if (editable) {
            applyRoundConfig(r, req, false);
        }
        if (req.startTime() != null) {
            r.setStartTime(req.startTime());
        }
        if (req.deadlineAt() != null) {
            if (req.deadlineAt().isBefore(LocalDateTime.now()) && !r.isPublished()) {
                throw ErrorCode.PARAM_INVALID.ex("截止时间必须晚于当前时间，否则轮次一建出来就是已截止");
            }
            boolean extended = r.getDeadlineAt() != null && req.deadlineAt().isAfter(r.getDeadlineAt());
            r.setDeadlineAt(req.deadlineAt());
            if (extended && "CLOSED".equals(r.getStatus()) && !r.isPublished()
                    && req.deadlineAt().isAfter(LocalDateTime.now())) {
                r.setStatus("RUNNING");
                reopen = true;
            }
        }
        if (r.getStartTime() != null && r.getDeadlineAt() != null
                && !r.getStartTime().isBefore(r.getDeadlineAt())) {
            throw ErrorCode.PARAM_INVALID.ex("开始时间必须早于截止时间");
        }
        if (reopen) {
            noticeService.remove(seasonId, roundNo, "第" + NoticeService.cn(roundNo) + "轮竞标已结束");
            Round next = roundsOf(seasonId).stream().filter(x -> x.getRoundNo() > roundNo)
                    .min(Comparator.comparing(Round::getRoundNo)).orElse(null);
            if (next != null) {
                noticeService.remove(seasonId, next.getRoundNo(),
                        "第" + NoticeService.cn(next.getRoundNo()) + "轮竞标预告");
            }
        }
        // 只校验「当前这一轮」是否落在赛季区间内，其他轮次不参与判定
        validateRoundWindow(season, r);
        roundMapper.updateById(r);
        seasonService.refreshNotices(season.getId());
        return toRoundVo(r);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteRound(CurrentUser user, Long seasonId, Integer roundNo) {
        requireConfig(user);
        requireSeason(seasonId);
        requireRound(seasonId, roundNo);
        // 轮次固定 3 轮，不允许删除
        throw ErrorCode.PARAM_INVALID.ex("轮次固定 3 轮，不可删除；如需调整请在「编辑」里修改步长、门槛与时间");
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminVo.Round openRound(CurrentUser user, Long seasonId, Integer roundNo) {
        requireConfig(user);
        Season season = requireSeason(seasonId);
        Round r = requireRound(seasonId, roundNo);
        // 未开始的轮次可直接开放；已截止但未公示的轮次允许「重新开放」（便于测试与补投）
        if ("PUBLISHED".equals(r.getStatus())) {
            throw ErrorCode.PARAM_INVALID.ex("本轮已公示，不能重新开放");
        }
        if ("RUNNING".equals(r.getStatus())) {
            throw ErrorCode.PARAM_INVALID.ex("本轮已在竞标中");
        }
        if (r.getStartTime() == null || r.getDeadlineAt() == null) {
            throw ErrorCode.PARAM_INVALID.ex("请先配置本轮起止时间");
        }
        if (!r.getDeadlineAt().isAfter(LocalDateTime.now())) {
            throw ErrorCode.PARAM_INVALID.ex("截止时间已过，请先调整截止时间");
        }
        r.setStatus("RUNNING");
        r.setStartTime(LocalDateTime.now());
        roundMapper.updateById(r);
        seasonService.refreshNotices(season.getId());
        return toRoundVo(r);
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminVo.Round closeRound(CurrentUser user, Long seasonId, Integer roundNo) {
        requireConfig(user);
        Season season = requireSeason(seasonId);
        Round r = requireRound(seasonId, roundNo);
        if ("PUBLISHED".equals(r.getStatus())) {
            throw ErrorCode.PARAM_INVALID.ex("本轮已公示，不能重复截止");
        }
        r.setStatus("CLOSED");
        if (r.getDeadlineAt() == null || r.getDeadlineAt().isAfter(LocalDateTime.now())) {
            r.setDeadlineAt(LocalDateTime.now());
        }
        roundMapper.updateById(r);
        seasonService.refreshNotices(season.getId());
        return toRoundVo(r);
    }

    private void applyRoundConfig(Round r, AdminDto.RoundReq req, boolean creating) {
        long step = req.stepValue() == null ? 0 : req.stepValue();
        if (step <= 0) {
            if (creating) {
                step = switch (r.getRoundNo()) {
                    case 1 -> 1000L;
                    case 2 -> 500L;
                    default -> 300L;
                };
            } else {
                step = r.getStepValue() == null ? 1000L : r.getStepValue();
            }
        }
        r.setStepValue(step);
        r.setGateA(checkGate(req.gateA(), step, r.getRoundNo()));
        r.setGateB(checkGate(req.gateB(), step, r.getRoundNo()));
        r.setGateC(checkGate(req.gateC(), step, r.getRoundNo()));
        if (req.capCoef() != null) {
            if (req.capCoef().compareTo(new BigDecimal("0.1")) < 0
                    || req.capCoef().compareTo(new BigDecimal("5.0")) > 0) {
                throw ErrorCode.PARAM_INVALID.ex("累计上限系数需在 0.1–5.0 之间");
            }
            r.setCapCoef(req.capCoef());
        } else if (r.getCapCoef() == null) {
            r.setCapCoef(BigDecimal.ONE);
        }
        if (req.startTime() != null) {
            r.setStartTime(req.startTime());
        }
        if (req.deadlineAt() != null) {
            r.setDeadlineAt(req.deadlineAt());
        }
        if (creating) {
            if (r.getStartTime() == null) {
                r.setStartTime(LocalDateTime.now());
            }
            // 未指定截止时间时，以开放时间为起点顺延 7 天（只选了开放时间也能建轮次）
            if (r.getDeadlineAt() == null) {
                r.setDeadlineAt(r.getStartTime().plusDays(7));
            }
            if (!r.getDeadlineAt().isAfter(LocalDateTime.now())) {
                throw ErrorCode.PARAM_INVALID.ex("截止时间必须晚于当前时间，否则轮次一建出来就是已截止");
            }
            if (!r.getStartTime().isBefore(r.getDeadlineAt())) {
                throw ErrorCode.PARAM_INVALID.ex("开始时间必须早于截止时间");
            }
        }
    }

    /**
     * 晋级门槛只要求大于 0：不再要求是步长的整数倍（业务上允许任意门槛），
     * 轮次也固定为 3 轮，末轮同样可以填门槛。
     */
    private Long checkGate(Long gate, long step, int roundNo) {
        if (gate == null) {
            return null;
        }
        if (gate <= 0) {
            throw ErrorCode.PARAM_INVALID.ex("晋级门槛必须大于 0");
        }
        return gate;
    }

    // ------------------------------------------------------------------
    // 档位与分数
    // ------------------------------------------------------------------

    public List<AdminVo.TierItem> tiers(CurrentUser user, Long seasonId) {
        requireConfig(user);
        requireSeason(seasonId);
        return tierMapper.selectList(Wrappers.<Tier>lambdaQuery()
                        .eq(Tier::getSeasonId, seasonId).orderByAsc(Tier::getMinQ)).stream()
                .map(t -> new AdminVo.TierItem(t.getCode(), t.getName(), t.getMinQ(), t.getMaxQ(),
                        t.getBaseScore(), t.getTagClass(), t.getSort()))
                .toList();
    }

    /** 保存档位：Q 区间必须连续递增（最低档从 0 起、最高档不设上限），基本分 > 0。 */
    @Transactional(rollbackFor = Exception.class)
    public List<AdminVo.TierItem> saveTiers(CurrentUser user, Long seasonId, AdminDto.TiersReq req) {
        requireConfig(user);
        Season season = requireSeason(seasonId);
        if ("FINISHED".equals(season.getStatus())) {
            throw ErrorCode.PARAM_INVALID.ex("赛季已结束，档位不可修改");
        }
        List<AdminDto.TierRowReq> items = req.items() == null ? List.of() : req.items();
        if (items.size() < 2) {
            throw ErrorCode.PARAM_INVALID.ex("至少需要 2 个档位");
        }
        BigDecimal prevMax = BigDecimal.ZERO;
        for (int i = 0; i < items.size(); i++) {
            AdminDto.TierRowReq t = items.get(i);
            String name = t.name() == null ? "" : t.name().trim();
            if (name.isEmpty()) {
                throw ErrorCode.PARAM_INVALID.ex("第 " + (i + 1) + " 档的档位名称不能为空");
            }
            BigDecimal min = t.minQ() == null ? BigDecimal.ZERO : t.minQ();
            if (min.compareTo(prevMax) != 0) {
                throw ErrorCode.PARAM_INVALID.ex("第 " + (i + 1) + " 档（" + name + "）的 Q 下限必须等于上一档的 Q 上限");
            }
            boolean last = i == items.size() - 1;
            BigDecimal max = t.maxQ();
            if (!last) {
                if (max == null || max.compareTo(min) <= 0) {
                    throw ErrorCode.PARAM_INVALID.ex("第 " + (i + 1) + " 档（" + name + "）的 Q 上限必须大于下限");
                }
                prevMax = max;
            } else if (max != null) {
                throw ErrorCode.PARAM_INVALID.ex("最高档不设上限，Q 上限请留空");
            }
            if (t.baseScore() == null || t.baseScore().compareTo(BigDecimal.ZERO) <= 0) {
                throw ErrorCode.PARAM_INVALID.ex("第 " + (i + 1) + " 档（" + name + "）的基本分必须大于 0");
            }
        }
        tierMapper.delete(Wrappers.<Tier>lambdaQuery().eq(Tier::getSeasonId, seasonId));
        int sort = 1;
        for (AdminDto.TierRowReq t : items) {
            Tier tier = new Tier();
            tier.setSeasonId(seasonId);
            tier.setCode(t.code() == null || t.code().isBlank() ? "P" + sort : t.code().trim());
            tier.setName(t.name().trim());
            tier.setMinQ(t.minQ() == null ? BigDecimal.ZERO : t.minQ());
            tier.setMaxQ(t.maxQ());
            tier.setBaseScore(t.baseScore());
            tier.setCoefHit(BigDecimal.ONE);
            tier.setCoefBase(new BigDecimal("0.85"));
            tier.setCoefBelow(new BigDecimal("0.60"));
            tier.setTagClass(t.tagClass() == null || t.tagClass().isBlank() ? "gray" : t.tagClass().trim());
            tier.setSort(sort++);
            tierMapper.insert(tier);
        }
        return tiers(user, seasonId);
    }

    // ------------------------------------------------------------------
    // 晋级门槛（万元，轮次 × 类别 × 指标）
    // ------------------------------------------------------------------

    public List<AdminVo.GateAmountItem> gateAmounts(CurrentUser user, Long seasonId) {
        requireConfig(user);
        requireSeason(seasonId);
        return gateAmountMapper.selectList(Wrappers.<GateAmount>lambdaQuery()
                        .eq(GateAmount::getSeasonId, seasonId)
                        .orderByAsc(GateAmount::getRoundNo)
                        .orderByAsc(GateAmount::getOrgClass)).stream()
                .map(g -> new AdminVo.GateAmountItem(g.getRoundNo(), g.getOrgClass(), g.getMetricCode(), g.getAmount()))
                .toList();
    }

    /** 覆盖式保存：门槛（万元）≥ 0；轮次只能是 1 / 2（最后一轮没有下一轮）。 */
    @Transactional(rollbackFor = Exception.class)
    public List<AdminVo.GateAmountItem> saveGateAmounts(CurrentUser user, Long seasonId, AdminDto.GateAmountsReq req) {
        requireConfig(user);
        Season season = requireSeason(seasonId);
        if ("FINISHED".equals(season.getStatus())) {
            throw ErrorCode.PARAM_INVALID.ex("赛季已结束，晋级门槛不可修改");
        }
        List<AdminDto.GateAmountRowReq> items = req.items() == null ? List.of() : req.items();
        Set<String> metrics = metricsOf(seasonId).stream().map(Metric::getCode).collect(Collectors.toSet());
        for (AdminDto.GateAmountRowReq row : items) {
            if (row.roundNo() == null || row.roundNo() < 1 || row.roundNo() > 2) {
                throw ErrorCode.PARAM_INVALID.ex("只有第 1、2 轮需要配置晋级门槛");
            }
            if (!List.of("A", "B", "C").contains(String.valueOf(row.orgClass()))) {
                throw ErrorCode.PARAM_INVALID.ex("机构类别只能是 A / B / C");
            }
            if (!metrics.contains(row.metricCode())) {
                throw ErrorCode.PARAM_INVALID.ex("未知指标 " + row.metricCode());
            }
            if (row.amount() == null || row.amount().compareTo(BigDecimal.ZERO) < 0) {
                throw ErrorCode.PARAM_INVALID.ex("门槛金额不能小于 0");
            }
        }
        gateAmountMapper.delete(Wrappers.<GateAmount>lambdaQuery().eq(GateAmount::getSeasonId, seasonId));
        for (AdminDto.GateAmountRowReq row : items) {
            GateAmount g = new GateAmount();
            g.setSeasonId(seasonId);
            g.setRoundNo(row.roundNo());
            g.setOrgClass(row.orgClass());
            g.setMetricCode(row.metricCode());
            g.setAmount(row.amount());
            gateAmountMapper.insert(g);
        }
        return gateAmounts(user, seasonId);
    }

    // ------------------------------------------------------------------
    // 参与范围
    // ------------------------------------------------------------------

    public List<AdminVo.OrgOption> orgOptions(CurrentUser user, Long seasonId) {
        requireConfig(user);
        requireSeason(seasonId);
        Map<Long, SeasonOrg> sel = new HashMap<>();
        for (SeasonOrg so : seasonOrgMapper.selectList(Wrappers.<SeasonOrg>lambdaQuery()
                .eq(SeasonOrg::getSeasonId, seasonId))) {
            sel.put(so.getOrgId(), so);
        }
        List<Org> all = orgMapper.selectList(Wrappers.<Org>lambdaQuery()
                .orderByAsc(Org::getOrgClass).orderByAsc(Org::getOrgCode));
        boolean defaultAll = sel.isEmpty();
        List<AdminVo.OrgOption> out = new ArrayList<>();
        for (Org o : all) {
            out.add(new AdminVo.OrgOption(String.valueOf(o.getId()), o.getName(), o.getShortName(),
                    o.getOrgClass(), SeasonService.className(o.getOrgClass()),
                    defaultAll || sel.containsKey(o.getId())));
        }
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public List<AdminVo.OrgOption> saveOrgs(CurrentUser user, Long seasonId, AdminDto.OrgsReq req) {
        requireConfig(user);
        requireSeason(seasonId);
        seasonOrgMapper.delete(Wrappers.<SeasonOrg>lambdaQuery().eq(SeasonOrg::getSeasonId, seasonId));
        List<Long> ids = req.orgIds() == null ? List.of() : req.orgIds();
        int sort = 1;
        for (Long id : ids) {
            SeasonOrg so = new SeasonOrg();
            so.setSeasonId(seasonId);
            so.setOrgId(id);
            so.setSort(sort++);
            seasonOrgMapper.insert(so);
        }
        return orgOptions(user, seasonId);
    }

    // ------------------------------------------------------------------
    // 行社档案
    // ------------------------------------------------------------------

    public List<AdminVo.OrgItem> allOrgs(CurrentUser user) {
        requireConfig(user);
        Map<Long, Long> counts = new HashMap<>();
        for (SeasonOrg so : seasonOrgMapper.selectList(Wrappers.<SeasonOrg>lambdaQuery())) {
            counts.merge(so.getOrgId(), 1L, Long::sum);
        }
        List<AdminVo.OrgItem> out = new ArrayList<>();
        Map<Long, SysUser> accounts = orgAccounts();
        for (Org o : orgMapper.selectList(Wrappers.<Org>lambdaQuery()
                .orderByAsc(Org::getOrgClass).orderByAsc(Org::getOrgCode))) {
            out.add(toOrgItem(o, counts.getOrDefault(o.getId(), 0L), accounts.get(o.getId())));
        }
        return out;
    }

    /** 机构 → 支行账号（一对一：一个机构最多一个 BRANCH_BIDDER 账号） */
    private Map<Long, SysUser> orgAccounts() {
        Map<Long, SysUser> map = new HashMap<>();
        for (SysUser u : userMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getRole, "BRANCH_BIDDER").isNotNull(SysUser::getOrgId))) {
            map.putIfAbsent(u.getOrgId(), u);
        }
        return map;
    }

    /** 机构 ↔ 支行账号一对一绑定：账号不存在则新建（默认口令 Borf@2026）；已被别家占用则拒绝 */
    private void bindAccount(Long orgId, String account, String accountName, Org org) {
        String acc = account == null ? "" : account.trim();
        if (acc.isEmpty()) {
            return;
        }
        SysUser u = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, acc).last("limit 1"));
        if (u == null) {
            u = new SysUser();
            u.setUsername(acc);
            u.setWecomUserid(acc);
            u.setName(accountName == null || accountName.isBlank() ? org.getName() : accountName.trim());
            u.setOrgId(orgId);
            u.setRole("BRANCH_BIDDER");
            u.setStatus(1);
            u.setPasswordHash(com.bankBidding.auth.PasswordHasher.hash(DEFAULT_PASSWORD));
            userMapper.insert(u);
            return;
        }
        if (!"BRANCH_BIDDER".equals(u.getRole())) {
            throw ErrorCode.PARAM_INVALID.ex("账号「" + acc + "」不是支行账号，不能绑定机构");
        }
        if (u.getOrgId() != null && !u.getOrgId().equals(orgId)) {
            throw ErrorCode.PARAM_INVALID.ex("账号「" + acc + "」已被其他机构绑定");
        }
        u.setOrgId(orgId);
        if (accountName != null && !accountName.isBlank()) {
            u.setName(accountName.trim());
        }
        userMapper.updateById(u);
    }

    /** 解除机构上的账号绑定（换绑前先解绑旧的） */
    private void unbindAccount(Long orgId, String exceptUsername) {
        for (SysUser u : userMapper.selectList(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getOrgId, orgId))) {
            if (exceptUsername != null && exceptUsername.equals(u.getUsername())) {
                continue;
            }
            u.setOrgId(null);
            userMapper.updateById(u);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminVo.OrgItem createOrg(CurrentUser user, AdminDto.OrgReq req) {
        requireConfig(user);
        if (req.name() == null || req.name().isBlank()) {
            throw ErrorCode.PARAM_INVALID.ex("行社名称不能为空");
        }
        requireOrgNameFree(req.name().trim(), null);
        Org o = new Org();
        o.setId(orgMapper.nextId());
        String orgCode = req.orgCode() == null || req.orgCode().isBlank()
                ? nextOrgCode() : req.orgCode().trim();
        if (orgCode.length() > 32) {
            throw ErrorCode.PARAM_INVALID.ex("机构编码最长 32 位");
        }
        requireOrgCodeFree(orgCode, null);
        o.setOrgCode(orgCode);
        o.setName(req.name().trim());
        o.setShortName(blank(req.shortName()) ? req.name().trim() : req.shortName().trim());
        o.setOrgLevel(blank(req.orgLevel()) ? "支行" : req.orgLevel().trim());
        String cls = blank(req.orgClass()) ? "C" : req.orgClass().trim().toUpperCase();
        if (!java.util.List.of("A", "B", "C").contains(cls)) {
            throw ErrorCode.PARAM_INVALID.ex("机构类别只能是 A / B / C");
        }
        o.setOrgClass(cls);
        o.setSort(req.sort() == null ? nextOrgSort() : req.sort());
        o.setClassUpdateTime(LocalDateTime.now());
        orgMapper.insert(o);
        bindAccount(o.getId(), req.account(), req.accountName(), o);
        return toOrgItem(o, 0, orgAccounts().get(o.getId()));
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminVo.OrgItem updateOrg(CurrentUser user, Long id, AdminDto.OrgReq req) {
        requireConfig(user);
        Org o = orgMapper.selectById(id);
        if (o == null) {
            throw ErrorCode.NOT_FOUND.ex("该行社不存在");
        }
        if (req.name() != null && !req.name().isBlank()) {
            requireOrgNameFree(req.name().trim(), id);
            o.setName(req.name().trim());
        }
        if (req.shortName() != null) {
            o.setShortName(req.shortName().trim());
        }
        if (req.orgCode() != null && !req.orgCode().isBlank()) {
            String orgCode = req.orgCode().trim();
            if (orgCode.length() > 32) {
                throw ErrorCode.PARAM_INVALID.ex("机构编码最长 32 位");
            }
            if (!orgCode.equals(o.getOrgCode())) {
                requireOrgCodeFree(orgCode, id);
                o.setOrgCode(orgCode);
            }
        }
        if (req.orgLevel() != null && !req.orgLevel().isBlank()) {
            o.setOrgLevel(req.orgLevel().trim());
        }
        if (req.orgClass() != null && !req.orgClass().isBlank()) {
            String cls = req.orgClass().trim().toUpperCase();
            if (!java.util.List.of("A", "B", "C").contains(cls)) {
                throw ErrorCode.PARAM_INVALID.ex("机构类别只能是 A / B / C");
            }
            if (!cls.equals(o.getOrgClass())) {
                o.setOrgClass(cls);
                o.setClassUpdateTime(LocalDateTime.now());
            }
        }
        if (req.sort() != null) {
            o.setSort(req.sort());
        }
        orgMapper.updateById(o);
        if (req.account() != null) {
            String acc = req.account().trim();
            if (acc.isEmpty()) {
                unbindAccount(id, null);
            } else {
                unbindAccount(id, acc);
                bindAccount(id, acc, req.accountName(), o);
            }
        }
        return toOrgItem(o, 0, orgAccounts().get(id));
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteOrg(CurrentUser user, Long id) {
        requireConfig(user);
        Org o = orgMapper.selectById(id);
        if (o == null) {
            throw ErrorCode.NOT_FOUND.ex("该行社不存在");
        }
        if (bidMapper.selectCount(Wrappers.<Bid>lambdaQuery().eq(Bid::getOrgId, id)) > 0) {
            throw ErrorCode.PARAM_INVALID.ex("该行社已有竞标记录，不能删除");
        }
        seasonOrgMapper.delete(Wrappers.<SeasonOrg>lambdaQuery().eq(SeasonOrg::getOrgId, id));
        allocMapper.delete(Wrappers.<AllocTarget>lambdaQuery().eq(AllocTarget::getOrgId, id));
        // 机构删除后解除其账号绑定（账号保留，可再绑到其他机构）
        unbindAccount(id, null);
        orgMapper.deletePhysically(id);
    }

    private void requireOrgNameFree(String name, Long excludeId) {
        var q = Wrappers.<Org>lambdaQuery().eq(Org::getName, name);
        if (excludeId != null) {
            q.ne(Org::getId, excludeId);
        }
        if (orgMapper.selectCount(q) > 0) {
            throw ErrorCode.PARAM_INVALID.ex("行社名称「" + name + "」已存在");
        }
    }

    private void requireOrgCodeFree(String code, Long excludeId) {
        var q = Wrappers.<Org>lambdaQuery().eq(Org::getOrgCode, code);
        if (excludeId != null) {
            q.ne(Org::getId, excludeId);
        }
        if (orgMapper.selectCount(q) > 0) {
            throw ErrorCode.PARAM_INVALID.ex("机构编码「" + code + "」已存在");
        }
    }

    private String nextOrgCode() {
        long n = orgMapper.countAll() + 1;
        String code = String.format("3306%03d", n);
        while (orgMapper.selectCount(Wrappers.<Org>lambdaQuery().eq(Org::getOrgCode, code)) > 0) {
            n++;
            code = String.format("3306%03d", n);
        }
        return code;
    }

    private int nextOrgSort() {
        return orgMapper.selectList(Wrappers.<Org>lambdaQuery().orderByDesc(Org::getSort).last("limit 1"))
                .stream().findFirst().map(o -> (o.getSort() == null ? 0 : o.getSort()) + 10).orElse(10);
    }

    private AdminVo.OrgItem toOrgItem(Org o, long participants, SysUser account) {
        return new AdminVo.OrgItem(String.valueOf(o.getId()), o.getOrgCode(), o.getName(), o.getShortName(),
                o.getOrgLevel(), o.getOrgClass(), SeasonService.className(o.getOrgClass()),
                o.getSort(), participants,
                account == null ? null : account.getUsername(),
                account == null ? null : account.getName());
    }

    // ------------------------------------------------------------------
    // 工具
    // ------------------------------------------------------------------

    private AdminVo.Season toSeasonVo(Season s) {
        int roundTotal = (int) (long) roundMapper.selectCount(Wrappers.<Round>lambdaQuery()
                .eq(Round::getSeasonId, s.getId()));
        return new AdminVo.Season(s.getId(), s.getCode(), s.getName(), s.getStatus(),
                s.getStartDate(), s.getEndDate(), roundTotal, s.getScoreStatus(),
                com.bankBidding.module.score.ScoreService.scoreStatusText(s.getScoreStatus()));
    }

    private AdminVo.Round toRoundVo(Round r) {
        int maxNo = roundsOf(r.getSeasonId()).stream()
                .mapToInt(x -> x.getRoundNo() == null ? 0 : x.getRoundNo()).max().orElse(0);
        boolean finalRound = r.getRoundNo() != null && r.getRoundNo() == maxNo;
        long[] stat = allocStats(r.getSeasonId(), r.getRoundNo());
        return new AdminVo.Round(r.getId(), r.getRoundNo(), r.getName(), r.getStatus(),
                com.bankBidding.module.bid.service.BidService.roundStatusText(r),
                r.getStepValue(), r.getGateA(), r.getGateB(), r.getGateC(), r.getCapCoef(),
                r.getStartTime(), r.getDeadlineAt(), r.getAuditTime(), r.getPublicTime(), finalRound,
                (int) stat[0], stat[1]);
    }


    /** 某轮的目标汇总：已配置机构数 + 分配目标合计（1,000 万口径）。 */
    private long[] allocStats(Long seasonId, Integer roundNo) {
        List<AllocTarget> list = allocMapper.selectList(Wrappers.<AllocTarget>lambdaQuery()
                .eq(AllocTarget::getSeasonId, seasonId)
                .eq(AllocTarget::getRoundNo, roundNo == null ? 1 : roundNo));
        java.util.Set<Long> orgs = new java.util.HashSet<>();
        long total = 0;
        for (AllocTarget a : list) {
            if (a.getAllocValue() != null && a.getAllocValue() > 0) {
                orgs.add(a.getOrgId());
                total += a.getAllocValue();
            }
        }
        return new long[]{orgs.size(), total};
    }

    private List<Round> roundsOf(Long seasonId) {
        return roundMapper.selectList(Wrappers.<Round>lambdaQuery()
                .eq(Round::getSeasonId, seasonId).orderByAsc(Round::getRoundNo));
    }

    private List<Org> participating(Long seasonId) {
        List<SeasonOrg> list = seasonOrgMapper.selectList(Wrappers.<SeasonOrg>lambdaQuery()
                .eq(SeasonOrg::getSeasonId, seasonId).orderByAsc(SeasonOrg::getSort));
        if (list.isEmpty()) {
            return orgMapper.selectList(Wrappers.<Org>lambdaQuery().orderByAsc(Org::getSort));
        }
        List<Org> out = new ArrayList<>();
        Map<Long, Org> all = new HashMap<>();
        orgMapper.selectList(null).forEach(o -> all.put(o.getId(), o));
        for (SeasonOrg so : list) {
            Org o = all.get(so.getOrgId());
            if (o != null) {
                out.add(o);
            }
        }
        out.sort(com.bankBidding.module.system.service.OrgService::compareByClassAndCode);
        return out;
    }

    private List<Metric> metricsOf(Long seasonId) {
        return metricMapper.selectList(Wrappers.<Metric>lambdaQuery()
                .eq(Metric::getSeasonId, seasonId).orderByAsc(Metric::getSort));
    }

    private Season requireSeason(Long id) {
        Season s = seasonMapper.selectById(id);
        if (s == null) {
            throw new BizException(ErrorCode.NOT_FOUND.code(), "赛季不存在");
        }
        return s;
    }

    private Round requireRound(Long seasonId, Integer roundNo) {
        Round r = roundMapper.selectOne(Wrappers.<Round>lambdaQuery()
                .eq(Round::getSeasonId, seasonId).eq(Round::getRoundNo, roundNo).last("limit 1"));
        if (r == null) {
            throw new BizException(ErrorCode.NOT_FOUND.code(), "轮次不存在");
        }
        return r;
    }

    private void requireConfig(CurrentUser user) {
        if (!user.canConfig()) {
            throw ErrorCode.FORBIDDEN.ex("仅总行竞赛办公室可操作");
        }
    }

    private static void validateDates(LocalDate start, LocalDate end) {
        if (start != null && end != null && !end.isAfter(start)) {
            throw ErrorCode.PARAM_INVALID.ex("结束日期必须晚于开始日期");
        }
    }

    /**
     * 单轮校验：本轮必须在「赛季起止 + 相邻轮次」之间，且满足完整时间链：
     * 赛季开始 ≤ 第一轮开始 < 第一轮结束 < … < 最后一轮结束 ≤ 赛季结束。
     * 相邻轮次还没配时间窗（null）时跳过该边界。
     */
    private void validateRoundWindow(Season s, Round r) {
        LocalDateTime start = r.getStartTime();
        LocalDateTime end = r.getDeadlineAt();
        if (start != null && end != null && !end.isAfter(start)) {
            throw ErrorCode.PARAM_INVALID.ex("本轮截止时间必须晚于开放时间");
        }
        if (start != null && s.getStartDate() != null && start.toLocalDate().isBefore(s.getStartDate())) {
            throw ErrorCode.PARAM_INVALID.ex("本轮开放时间（" + start.toLocalDate()
                    + "）不能早于赛季开始日期（" + s.getStartDate() + "）");
        }
        if (end != null && s.getEndDate() != null && end.toLocalDate().isAfter(s.getEndDate())) {
            throw ErrorCode.PARAM_INVALID.ex("本轮截止时间（" + end.toLocalDate()
                    + "）不能晚于赛季结束日期（" + s.getEndDate() + "）");
        }

        List<Round> all = roundsOf(s.getId());
        Round prev = null;
        Round next = null;
        for (Round x : all) {
            if (x.getRoundNo() == null || r.getRoundNo() == null || x.getRoundNo().equals(r.getRoundNo())) {
                continue;
            }
            if (x.getRoundNo() < r.getRoundNo() && (prev == null || x.getRoundNo() > prev.getRoundNo())) {
                prev = x;
            }
            if (x.getRoundNo() > r.getRoundNo() && (next == null || x.getRoundNo() < next.getRoundNo())) {
                next = x;
            }
        }
        if (prev != null && prev.getDeadlineAt() != null && start != null
                && !start.isAfter(prev.getDeadlineAt())) {
            throw ErrorCode.PARAM_INVALID.ex("第" + prev.getRoundNo() + "轮结束时间（" + fmtTime(prev.getDeadlineAt())
                    + "）必须早于第" + r.getRoundNo() + "轮开始时间（" + fmtTime(start) + "）");
        }
        if (next != null && next.getStartTime() != null && end != null
                && !end.isBefore(next.getStartTime())) {
            throw ErrorCode.PARAM_INVALID.ex("第" + r.getRoundNo() + "轮结束时间（" + fmtTime(end)
                    + "）必须早于第" + next.getRoundNo() + "轮开始时间（" + fmtTime(next.getStartTime()) + "）");
        }
    }

    private static String fmtTime(LocalDateTime t) {
        return t == null ? "—" : t.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
    }

    /**
     * 赛季时间窗约束：赛季开始 ≤ 第一轮开始 ＜ 最后一轮结束 ≤ 赛季结束。
     * 轮次还没配时间窗（null）时不校验对应边界。
     */
    private void validateChain(Season s, List<Round> rounds) {
        if (rounds == null || rounds.isEmpty()) {
            return;
        }
        Round first = rounds.stream().filter(r -> r.getRoundNo() != null)
                .min(Comparator.comparing(Round::getRoundNo)).orElse(null);
        Round last = rounds.stream().filter(r -> r.getRoundNo() != null)
                .max(Comparator.comparing(Round::getRoundNo)).orElse(null);
        if (first != null && first.getStartTime() != null && s.getStartDate() != null
                && first.getStartTime().toLocalDate().isBefore(s.getStartDate())) {
            throw ErrorCode.PARAM_INVALID.ex("第一轮开始时间（" + first.getStartTime().toLocalDate()
                    + "）不能早于赛季开始日期（" + s.getStartDate() + "）");
        }
        if (last != null && last.getDeadlineAt() != null && s.getEndDate() != null
                && last.getDeadlineAt().toLocalDate().isAfter(s.getEndDate())) {
            throw ErrorCode.PARAM_INVALID.ex("最后一轮结束时间（" + last.getDeadlineAt().toLocalDate()
                    + "）不能晚于赛季结束日期（" + s.getEndDate() + "）");
        }
        if (first != null && last != null && first.getStartTime() != null && last.getDeadlineAt() != null
                && !first.getStartTime().isBefore(last.getDeadlineAt())) {
            throw ErrorCode.PARAM_INVALID.ex("第一轮开始时间必须早于最后一轮结束时间");
        }
        // 相邻轮次：上一轮结束 < 下一轮开始
        List<Round> ordered = rounds.stream().filter(r -> r.getRoundNo() != null)
                .sorted(Comparator.comparing(Round::getRoundNo)).toList();
        for (int i = 1; i < ordered.size(); i++) {
            Round a = ordered.get(i - 1);
            Round b = ordered.get(i);
            if (a.getDeadlineAt() != null && b.getStartTime() != null
                    && !b.getStartTime().isAfter(a.getDeadlineAt())) {
                throw ErrorCode.PARAM_INVALID.ex("第" + a.getRoundNo() + "轮结束时间（" + fmtTime(a.getDeadlineAt())
                        + "）必须早于第" + b.getRoundNo() + "轮开始时间（" + fmtTime(b.getStartTime()) + "）");
            }
        }
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
