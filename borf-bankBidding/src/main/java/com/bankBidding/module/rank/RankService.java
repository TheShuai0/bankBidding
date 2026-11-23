package com.bankBidding.module.rank;

import com.bankBidding.auth.CurrentUser;
import com.bankBidding.module.bid.entity.Bid;
import com.bankBidding.module.bid.service.BidQuerySupport;
import com.bankBidding.domain.BidEngine;
import com.bankBidding.module.system.entity.Metric;
import com.bankBidding.module.system.entity.Org;
import com.bankBidding.module.system.entity.Round;
import com.bankBidding.module.system.entity.Season;
import com.bankBidding.module.system.service.OrgService;
import com.bankBidding.module.system.service.SeasonService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 全行战况：加投倍数 Q、档位、逐项晋级。 */
@Service
public class RankService {

    private final SeasonService seasonService;
    private final OrgService orgService;
    private final BidQuerySupport support;

    public RankService(SeasonService seasonService, OrgService orgService, BidQuerySupport support) {
        this.seasonService = seasonService;
        this.orgService = orgService;
        this.support = support;
    }

    public RankVO rank(CurrentUser user, String metric, Integer roundNo) {
        Season season = seasonService.current();
        List<Round> rounds = seasonService.rounds(season.getId());
        Round round = roundNo != null
                ? rounds.stream().filter(r -> r.getRoundNo().intValue() == roundNo).findFirst().orElse(null)
                : seasonService.latestPublishedRound(season.getId());
        if (round == null) {
            round = seasonService.currentRound(season.getId());
        }
        String key = metric == null || metric.isBlank() ? "all" : metric.toUpperCase();
        List<RankVO.Row> rows = rows(season, round, user.orgId(), key);
        List<RankVO.Row> sorted = new ArrayList<>(rows);
        sorted.sort((a, b) -> {
            int cmp = b.q().compareTo(a.q());
            return cmp != 0 ? cmp : Long.compare(total(b), total(a));
        });
        List<RankVO.Row> ranked = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++) {
            RankVO.Row r = sorted.get(i);
            ranked.add(new RankVO.Row(i + 1, r.orgId(), r.orgName(), r.shortName(), r.orgClass(), r.className(),
                    r.me(), r.q(), r.tierName(), r.tagClass(), r.advPass(), r.advText(), r.cum(), r.target(),
                    r.qByMetric()));
        }
        int myRank = 0;
        for (RankVO.Row r : ranked) {
            if (r.me()) {
                myRank = r.rank();
            }
        }
        BigDecimal avg = rows.isEmpty() ? BigDecimal.ZERO
                : rows.stream().map(RankVO.Row::q).reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(rows.size()), 2, RoundingMode.HALF_UP);
        int challenge = (int) rows.stream().filter(r -> r.q().compareTo(new BigDecimal("1.50")) >= 0).count();
        Round first = rounds.stream().filter(r -> r.getRoundNo() == 1).findFirst().orElse(null);
        return new RankVO(round.getRoundNo(), round.getName(), round.getStatus(), LocalDateTime.now(),
                key, avg, myRank, rows.size(), challenge,
                first == null ? null : first.getGateA(), first == null ? null : first.getGateB(),
                first == null ? null : first.getGateC(), ranked);
    }

    private static long total(RankVO.Row r) {
        return r.cum() == null ? 0 : r.cum().values().stream().mapToLong(Long::longValue).sum();
    }

    /** 某轮全部参与机构的加投倍数与晋级情况（metric 维度用于排序由调用方处理）。 */
    public List<RankVO.Row> rows(Season season, Round round, Long myOrgId, String key) {
        List<Metric> metrics = seasonService.metrics(season.getId());
        List<BidEngine.TierDef> tiers = seasonService.tierDefs(season.getId());
        List<Round> rounds = seasonService.rounds(season.getId());
        Round first = rounds.stream().filter(r -> r.getRoundNo() == 1).findFirst().orElse(null);
        List<Bid> bids = support.roundBidsOfSeason(season.getId(), round.getRoundNo());
        Map<Long, Map<String, Bid>> byOrg = new LinkedHashMap<>();
        for (Bid b : bids) {
            if (!BidQuerySupport.EFFECTIVE.contains(b.getStatus())) {
                continue;
            }
            byOrg.computeIfAbsent(b.getOrgId(), k -> new LinkedHashMap<>()).put(b.getMetricCode(), b);
        }

        List<RankVO.Row> out = new ArrayList<>();
        for (Org org : orgService.participating(season.getId())) {
            Map<String, Bid> mine = byOrg.getOrDefault(org.getId(), Map.of());
            Map<String, Long> cum = support.cumAll(season.getId(), org.getId());
            Map<String, Long> target = new LinkedHashMap<>();
            Map<String, BigDecimal> qByMetric = new LinkedHashMap<>();
            java.util.Map<String, com.bankBidding.module.bid.entity.AllocTarget> allocs =
                    support.allocMap(season.getId(), org.getId(), round.getRoundNo());
            BigDecimal qSum = BigDecimal.ZERO;
            BigDecimal picked = BigDecimal.ZERO;
            int pass = 0;
            Long gate = round.gateOf(org.getOrgClass());
            for (Metric m : metrics) {
                long c = cum.getOrDefault(m.getCode(), 0L);
                long alloc = 0;
                Bid b = mine.get(m.getCode());
                if (b != null && b.getAllocSnapshot() != null) {
                    alloc = b.getAllocSnapshot();
                }
                target.put(m.getCode(), alloc + c);
                // 分母优先级：首轮门槛 → 本轮门槛 → 本轮该指标分配目标 → 步长；
                // 门槛没配置时不能让倍数恒为 0，否则榜单看起来「没更新」
                Long g1 = first == null ? null : first.gateOf(org.getOrgClass());
                long denom = g1 != null && g1 > 0 ? g1 : 0;
                if (denom <= 0 && gate != null && gate > 0) {
                    denom = gate;
                }
                if (denom <= 0) {
                    com.bankBidding.module.bid.entity.AllocTarget at = allocs.get(m.getCode());
                    long a = at == null || at.getAllocValue() == null ? 0 : at.getAllocValue();
                    if (a <= 0 && alloc > 0) {
                        a = alloc;
                    }
                    denom = a > 0 ? a : (round.getStepValue() == null || round.getStepValue() <= 0
                            ? 1000L : round.getStepValue());
                }
                BigDecimal qm = BidEngine.q(c, denom);
                qByMetric.put(m.getCode(), qm);
                qSum = qSum.add(qm);
                if (key != null && key.equals(m.getCode())) {
                    picked = qm;
                }
                if (gate == null || (b != null && b.getAddValue() != null && b.getAddValue() >= gate)) {
                    pass++;
                }
            }
            BigDecimal q = "all".equalsIgnoreCase(key) || key == null
                    ? (metrics.isEmpty() ? BigDecimal.ZERO
                        : qSum.divide(BigDecimal.valueOf(metrics.size()), 2, RoundingMode.HALF_UP))
                    : picked;
            BidEngine.TierDef tier = BidEngine.tierOf(q, tiers);
            String advText = round.isFinal() ? "终轮"
                    : (mine.isEmpty() ? "未参与"
                        : pass + "/" + metrics.size() + " 项进第" + (round.getRoundNo() + 1) + "轮");
            out.add(new RankVO.Row(0, String.valueOf(org.getId()), org.getName(), org.getShortName(),
                    org.getOrgClass(), SeasonService.className(org.getOrgClass()),
                    myOrgId != null && myOrgId.equals(org.getId()), q, tier.name(), tier.tagClass(),
                    round.isFinal() ? metrics.size() : pass, advText, cum, target, qByMetric));
        }
        return out;
    }
}