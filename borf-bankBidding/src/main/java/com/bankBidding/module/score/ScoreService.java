package com.bankBidding.module.score;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bankBidding.auth.CurrentUser;
import com.bankBidding.common.ErrorCode;
import com.bankBidding.domain.BidEngine;
import com.bankBidding.module.bid.entity.AllocTarget;
import com.bankBidding.module.bid.entity.Bid;
import com.bankBidding.module.bid.entity.PerfActual;
import com.bankBidding.module.bid.entity.Score;
import com.bankBidding.module.bid.entity.ScoreOrg;
import com.bankBidding.module.bid.mapper.BidMapper;
import com.bankBidding.module.bid.mapper.PerfActualMapper;
import com.bankBidding.module.bid.mapper.ScoreMapper;
import com.bankBidding.module.bid.mapper.ScoreOrgMapper;
import com.bankBidding.module.bid.service.BidQuerySupport;
import com.bankBidding.module.system.entity.Metric;
import com.bankBidding.module.system.entity.Org;
import com.bankBidding.module.system.entity.Round;
import com.bankBidding.module.system.entity.Season;
import com.bankBidding.module.system.mapper.SeasonMapper;
import com.bankBidding.module.system.service.OrgService;
import com.bankBidding.module.system.service.SeasonService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 实绩与赛季计分。 */
@Service
public class ScoreService {

    private static final Logger log = LoggerFactory.getLogger(ScoreService.class);
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final SeasonService seasonService;
    private final OrgService orgService;
    private final BidQuerySupport support;
    private final ScoreMapper scoreMapper;
    private final ScoreOrgMapper scoreOrgMapper;
    private final PerfActualMapper perfMapper;
    private final BidMapper bidMapper;
    private final SeasonMapper seasonMapper;

    public ScoreService(SeasonService seasonService, OrgService orgService, BidQuerySupport support,
                        ScoreMapper scoreMapper, ScoreOrgMapper scoreOrgMapper,
                        PerfActualMapper perfMapper, BidMapper bidMapper, SeasonMapper seasonMapper) {
        this.seasonService = seasonService;
        this.orgService = orgService;
        this.support = support;
        this.scoreMapper = scoreMapper;
        this.scoreOrgMapper = scoreOrgMapper;
        this.perfMapper = perfMapper;
        this.bidMapper = bidMapper;
        this.seasonMapper = seasonMapper;
    }

    public static String scoreStatusText(String status) {
        if (status == null) {
            return "待计分";
        }
        return switch (status) {
            case "CALCULATED" -> "已计分（未发布）";
            case "PUBLISHED" -> "已发布";
            default -> "待计分";
        };
    }

    // ------------------------------------------------------------------
    // 实绩
    // ------------------------------------------------------------------

    public List<ScoreVO.PerfRow> perf(Long seasonId) {
        Season season = seasonService.byId(seasonId);
        List<PerfActual> all = perfMapper.selectList(Wrappers.<PerfActual>lambdaQuery()
                .eq(PerfActual::getSeasonId, season.getId()));
        Map<Long, Map<String, Long>> byOrg = new LinkedHashMap<>();
        Map<Long, String> times = new HashMap<>();
        for (PerfActual p : all) {
            byOrg.computeIfAbsent(p.getOrgId(), k -> new LinkedHashMap<>()).put(p.getMetricCode(), p.getActualValue());
            if (p.getFetchTime() != null) {
                times.put(p.getOrgId(), p.getFetchTime().format(DT));
            }
        }
        List<ScoreVO.PerfRow> rows = new ArrayList<>();
        for (Org org : orgService.participating(season.getId())) {
            rows.add(new ScoreVO.PerfRow(String.valueOf(org.getId()), org.getName(), org.getShortName(),
                    org.getOrgClass(), byOrg.getOrDefault(org.getId(), Map.of()), times.get(org.getId())));
        }
        return rows;
    }

    @SuppressWarnings("unchecked")
    @Transactional(rollbackFor = Exception.class)
    public void savePerf(CurrentUser user, Long seasonId, List<Map<String, Object>> rows) {
        Season season = seasonService.byId(seasonId);
        LocalDate today = LocalDate.now();
        LocalDate start = season.getStartDate() == null ? today.minusDays(91) : season.getStartDate();
        for (Map<String, Object> row : rows) {
            Long orgId = Long.valueOf(String.valueOf(row.get("orgId")));
            Object actualObj = row.get("actual");
            if (!(actualObj instanceof Map<?, ?> actual)) {
                continue;
            }
            for (Map.Entry<?, ?> e : actual.entrySet()) {
                String code = String.valueOf(e.getKey()).toUpperCase();
                if (e.getValue() == null) {
                    continue;
                }
                long value = Long.parseLong(String.valueOf(e.getValue()));
                PerfActual exist = perfMapper.selectOne(Wrappers.<PerfActual>lambdaQuery()
                        .eq(PerfActual::getSeasonId, season.getId())
                        .eq(PerfActual::getOrgId, orgId)
                        .eq(PerfActual::getMetricCode, code)
                        .eq(PerfActual::getPeriodStart, start)
                        .eq(PerfActual::getPeriodEnd, today));
                if (exist == null) {
                    PerfActual p = new PerfActual();
                    p.setSeasonId(season.getId());
                    p.setOrgId(orgId);
                    p.setMetricCode(code);
                    p.setPeriodStart(start);
                    p.setPeriodEnd(today);
                    p.setActualValue(value);
                    p.setFetchTime(LocalDateTime.now());
                    perfMapper.insert(p);
                } else {
                    exist.setActualValue(value);
                    exist.setFetchTime(LocalDateTime.now());
                    perfMapper.updateById(exist);
                }
            }
        }
        log.info("perf saved season={} rows={} by={}", seasonId, rows.size(), user.userId());
    }

    // ------------------------------------------------------------------
    // 计分
    // ------------------------------------------------------------------

    @Transactional(rollbackFor = Exception.class)
    public ScoreVO.SeasonScore generate(CurrentUser user, Long seasonId) {
        Season season = seasonService.byId(seasonId);
        if ("PUBLISHED".equals(season.getScoreStatus())) {
            throw ErrorCode.PARAM_INVALID.ex("计分结果已发布，请先撤回发布再重新生成");
        }
        List<Bid> bids = bidMapper.selectList(Wrappers.<Bid>lambdaQuery()
                .eq(Bid::getSeasonId, season.getId())
                .ne(Bid::getStatus, Bid.DRAFT));
        long pending = bids.stream().filter(b -> Bid.SUBMITTED.equals(b.getStatus())).count();
        if (pending > 0) {
            throw ErrorCode.PARAM_INVALID.ex("尚有 " + pending + " 条申报未完成审核，无法计分");
        }
        long unpublic = bids.stream().filter(b -> Bid.AUDIT_PASS.equals(b.getStatus())).count();
        if (unpublic > 0) {
            throw ErrorCode.PARAM_INVALID.ex("尚有 " + unpublic + " 条申报已通过但未公示，无法计分");
        }
        for (Round r : seasonService.rounds(season.getId())) {
            if ("RUNNING".equals(r.getStatus())) {
                throw ErrorCode.PARAM_INVALID.ex("第 " + r.getRoundNo() + " 轮仍在申报中，无法计分");
            }
        }

        List<Metric> metrics = seasonService.metrics(season.getId());
        List<BidEngine.TierDef> tiers = seasonService.tierDefs(season.getId());
        Round first = seasonService.rounds(season.getId()).stream()
                .filter(r -> r.getRoundNo() != null && r.getRoundNo() == 1)
                .findFirst().orElse(null);
        List<Org> orgs = orgService.participating(season.getId());
        Map<Long, Map<String, Long>> perf = perfMap(season.getId());

        scoreMapper.delete(Wrappers.<Score>lambdaQuery().eq(Score::getSeasonId, season.getId()));
        scoreOrgMapper.delete(Wrappers.<ScoreOrg>lambdaQuery().eq(ScoreOrg::getSeasonId, season.getId()));

        Map<Long, BigDecimal> totals = new LinkedHashMap<>();
        BigDecimal weightSum = metrics.stream().map(Metric::getWeight)
                .filter(w -> w != null && w.compareTo(BigDecimal.ZERO) > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (weightSum.compareTo(BigDecimal.ZERO) <= 0) {
            weightSum = BigDecimal.ONE;
        }

        for (Org org : orgs) {
            Map<String, Long> cum = support.cumAll(season.getId(), org.getId());
            Map<String, Long> actuals = perf.getOrDefault(org.getId(), Map.of());
            Long gate1 = first == null ? null : first.gateOf(org.getOrgClass());
            BigDecimal total = BigDecimal.ZERO;
            for (Metric m : metrics) {
                long alloc = allocOf(season.getId(), org.getId(), m.getCode());
                long c = cum.getOrDefault(m.getCode(), 0L);
                long target = alloc + c;
                long actual = actuals.getOrDefault(m.getCode(), 0L);
                BigDecimal q = BidEngine.q(c, gate1 == null ? 0 : gate1);
                BidEngine.TierDef tier = BidEngine.tierOf(q, tiers);
                BigDecimal coef = BidEngine.coef(tier, actual, target, alloc);
                BigDecimal score = BidEngine.score(tier, alloc, target, actual);

                Score s = new Score();
                s.setSeasonId(season.getId());
                s.setOrgId(org.getId());
                s.setMetricCode(m.getCode());
                s.setClassCode(org.getOrgClass());
                s.setAllocValue(alloc);
                s.setCumValue(c);
                s.setTargetValue(target);
                s.setActualValue(actual);
                s.setGateValue(gate1 == null ? 0L : gate1);
                s.setQValue(q);
                s.setTierCode(tier.code());
                s.setBaseScore(tier.baseScore());
                s.setCoef(coef);
                s.setScore(score);
                s.setCalcTime(LocalDateTime.now());
                scoreMapper.insert(s);

                BigDecimal w = m.getWeight() == null || m.getWeight().compareTo(BigDecimal.ZERO) <= 0
                        ? BigDecimal.ONE : m.getWeight();
                total = total.add(score.multiply(w));
            }
            totals.put(org.getId(), total.divide(weightSum, 2, RoundingMode.HALF_UP));
        }

        List<Map.Entry<Long, BigDecimal>> ordered = new ArrayList<>(totals.entrySet());
        ordered.sort((a, b) -> b.getValue().compareTo(a.getValue()));
        int rank = 0;
        int same = 0;
        BigDecimal prev = null;
        for (Map.Entry<Long, BigDecimal> e : ordered) {
            if (prev == null || e.getValue().compareTo(prev) != 0) {
                rank = rank + same + 1;
                same = 0;
            } else {
                same++;
            }
            prev = e.getValue();
            ScoreOrg so = new ScoreOrg();
            so.setSeasonId(season.getId());
            so.setOrgId(e.getKey());
            so.setTotalScore(e.getValue());
            so.setRankNo(rank);
            so.setCalcTime(LocalDateTime.now());
            scoreOrgMapper.insert(so);
        }

        season.setScoreStatus("CALCULATED");
        season.setScoreCalcTime(LocalDateTime.now());
        seasonMapper.updateById(season);
        log.info("score generated season={} orgs={} by={}", seasonId, orgs.size(), user.userId());
        return seasonScore(seasonId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void publish(CurrentUser user, Long seasonId) {
        Season season = seasonService.byId(seasonId);
        if (!"CALCULATED".equals(season.getScoreStatus())) {
            throw ErrorCode.PARAM_INVALID.ex("请先生成计分结果");
        }
        season.setScoreStatus("PUBLISHED");
        season.setScorePublishTime(LocalDateTime.now());
        seasonMapper.updateById(season);
        log.info("score published season={} by={}", seasonId, user.userId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void withdraw(CurrentUser user, Long seasonId) {
        Season season = seasonService.byId(seasonId);
        if (!"PUBLISHED".equals(season.getScoreStatus())) {
            throw ErrorCode.PARAM_INVALID.ex("计分结果未发布，无需撤回");
        }
        season.setScoreStatus("CALCULATED");
        season.setScoreWithdrawTime(LocalDateTime.now());
        seasonMapper.updateById(season);
    }

    public ScoreVO.SeasonScore seasonScore(Long seasonId) {
        Season season = seasonService.byId(seasonId);
        List<Score> scores = scoreMapper.selectList(Wrappers.<Score>lambdaQuery()
                .eq(Score::getSeasonId, seasonId));
        Map<Long, List<Score>> byOrg = new LinkedHashMap<>();
        scores.forEach(s -> byOrg.computeIfAbsent(s.getOrgId(), k -> new ArrayList<>()).add(s));
        List<ScoreOrg> orgs = scoreOrgMapper.selectList(Wrappers.<ScoreOrg>lambdaQuery()
                .eq(ScoreOrg::getSeasonId, seasonId).orderByAsc(ScoreOrg::getRankNo));
        Map<String, Metric> metricMap = new HashMap<>();
        seasonService.metrics(seasonId).forEach(m -> metricMap.put(m.getCode(), m));
        Map<String, String> tierNames = new HashMap<>();
        seasonService.tiers(seasonId).forEach(t -> tierNames.put(t.getCode(), t.getName()));

        List<ScoreVO.OrgRow> rows = new ArrayList<>();
        for (ScoreOrg so : orgs) {
            Org org = orgService.byId(so.getOrgId());
            List<ScoreVO.Item> items = new ArrayList<>();
            long allocTotal = 0;
            long cumTotal = 0;
            long targetTotal = 0;
            long actualTotal = 0;
            for (Score s : byOrg.getOrDefault(so.getOrgId(), List.of())) {
                Metric m = metricMap.get(s.getMetricCode());
                items.add(new ScoreVO.Item(s.getMetricCode(),
                        m == null ? s.getMetricCode() : m.getName(),
                        m == null ? "#036DB8" : m.getColor(),
                        s.getAllocValue(), s.getCumValue(), s.getTargetValue(), s.getActualValue(),
                        s.getQValue(), tierNames.getOrDefault(s.getTierCode(), s.getTierCode()),
                        s.getBaseScore(), s.getCoef(), s.getScore()));
                allocTotal += s.getAllocValue();
                cumTotal += s.getCumValue();
                targetTotal += s.getTargetValue();
                actualTotal += s.getActualValue();
            }
            rows.add(new ScoreVO.OrgRow(String.valueOf(org.getId()), org.getName(), org.getShortName(),
                    org.getOrgClass(), SeasonService.className(org.getOrgClass()),
                    so.getTotalScore(), so.getRankNo(), allocTotal, cumTotal, targetTotal, actualTotal, items));
        }
        return new ScoreVO.SeasonScore(season.getScoreStatus(), scoreStatusText(season.getScoreStatus()),
                season.getScoreCalcTime(), season.getScorePublishTime(), rows.size(), rows);
    }

    /** 我的成绩：仅在赛季计分已发布时可见。 */
    public ScoreVO.MyScore myScore(CurrentUser user) {
        Season season = seasonService.current();
        boolean published = "PUBLISHED".equals(season.getScoreStatus());
        if (user.orgId() == null) {
            return new ScoreVO.MyScore(false, season.getScoreStatus(), season.getName(), "", null,
                    null, null, null, 0, "仅支行账号可查看本人成绩", List.of());
        }
        Org org = orgService.byId(user.orgId());
        List<ScoreVO.Item> items = new ArrayList<>();
        BigDecimal total = null;
        Integer rank = null;
        int orgTotal = (int) (long) scoreOrgMapper.selectCount(Wrappers.<ScoreOrg>lambdaQuery()
                .eq(ScoreOrg::getSeasonId, season.getId()));
        if (published) {
            Map<String, Metric> metricMap = new HashMap<>();
            seasonService.metrics(season.getId()).forEach(m -> metricMap.put(m.getCode(), m));
            Map<String, String> tierNames = new HashMap<>();
            seasonService.tiers(season.getId()).forEach(t -> tierNames.put(t.getCode(), t.getName()));
            for (Score s : scoreMapper.selectList(Wrappers.<Score>lambdaQuery()
                    .eq(Score::getSeasonId, season.getId())
                    .eq(Score::getOrgId, org.getId()))) {
                Metric m = metricMap.get(s.getMetricCode());
                items.add(new ScoreVO.Item(s.getMetricCode(),
                        m == null ? s.getMetricCode() : m.getName(),
                        m == null ? "#036DB8" : m.getColor(),
                        s.getAllocValue(), s.getCumValue(), s.getTargetValue(), s.getActualValue(),
                        s.getQValue(), tierNames.getOrDefault(s.getTierCode(), s.getTierCode()),
                        s.getBaseScore(), s.getCoef(), s.getScore()));
            }
            ScoreOrg so = scoreOrgMapper.selectOne(Wrappers.<ScoreOrg>lambdaQuery()
                    .eq(ScoreOrg::getSeasonId, season.getId())
                    .eq(ScoreOrg::getOrgId, org.getId()).last("limit 1"));
            if (so != null) {
                total = so.getTotalScore();
                rank = so.getRankNo();
            }
        }
        return new ScoreVO.MyScore(published, season.getScoreStatus(), season.getName(), org.getName(),
                org.getOrgClass(), SeasonService.className(org.getOrgClass()),
                total, rank, orgTotal,
                published ? "计分结果已发布" : "竞赛周期结束后生成", items);
    }

    private Map<Long, Map<String, Long>> perfMap(Long seasonId) {
        Map<Long, Map<String, Long>> map = new LinkedHashMap<>();
        for (PerfActual p : perfMapper.selectList(Wrappers.<PerfActual>lambdaQuery()
                .eq(PerfActual::getSeasonId, seasonId))) {
            map.computeIfAbsent(p.getOrgId(), k -> new LinkedHashMap<>()).put(p.getMetricCode(), p.getActualValue());
        }
        return map;
    }

    private long allocOf(Long seasonId, Long orgId, String code) {
        AllocTarget t = support.allocMapLastRound(seasonId, orgId).get(code);
        return t == null || t.getAllocValue() == null ? 0L : t.getAllocValue();
    }

    /** 实绩录入页表头：指标与赛季区间。 */
    public java.util.Map<String, Object> perfMeta(Long seasonId) {
        Season season = seasonService.byId(seasonId);
        java.util.List<java.util.Map<String, Object>> metrics = new ArrayList<>();
        for (Metric m : seasonService.metrics(seasonId)) {
            java.util.Map<String, Object> row = new LinkedHashMap<>();
            row.put("code", m.getCode());
            row.put("name", m.getName());
            row.put("shortName", m.getName());
            row.put("color", m.getColor());
            row.put("unit", m.getUnit());
            metrics.add(row);
        }
        java.util.Map<String, Object> out = new LinkedHashMap<>();
        out.put("seasonId", season.getId());
        out.put("seasonName", season.getName());
        out.put("scoreStatus", season.getScoreStatus());
        out.put("scoreStatusText", scoreStatusText(season.getScoreStatus()));
        out.put("startDate", season.getStartDate());
        out.put("endDate", season.getEndDate());
        out.put("calcTime", season.getScoreCalcTime());
        out.put("publishTime", season.getScorePublishTime());
        out.put("metrics", metrics);
        return out;
    }

    public ScoreVO.SeasonScore ofSeason(Long seasonId) {
        return seasonScore(seasonId);
    }
}