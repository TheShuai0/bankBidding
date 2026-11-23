package com.bankBidding.module.bid.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bankBidding.module.bid.entity.AllocTarget;
import com.bankBidding.module.bid.entity.Bid;
import com.bankBidding.module.bid.entity.RoundSkip;
import com.bankBidding.module.bid.mapper.AllocTargetMapper;
import com.bankBidding.module.bid.mapper.BidMapper;
import com.bankBidding.module.bid.mapper.RoundSkipMapper;
import com.bankBidding.module.system.entity.Round;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 竞标查询支撑：分配目标、累计竞标量、本轮申报、不参与标记。 */
@Component
public class BidQuerySupport {

    /** 计入「累计竞标量」的申报状态：草稿与已退回不计。 */
    public static final List<String> EFFECTIVE = List.of(Bid.SUBMITTED, Bid.AUDIT_PASS);

    private final AllocTargetMapper allocMapper;
    private final BidMapper bidMapper;
    private final RoundSkipMapper skipMapper;

    public BidQuerySupport(AllocTargetMapper allocMapper, BidMapper bidMapper, RoundSkipMapper skipMapper) {
        this.allocMapper = allocMapper;
        this.bidMapper = bidMapper;
        this.skipMapper = skipMapper;
    }

    /** 兼容旧调用：取「最小轮」的分配目标。 */
    public List<AllocTarget> allocs(Long seasonId, Long orgId) {
        return allocs(seasonId, orgId, Integer.MIN_VALUE, true);
    }

    /**
     * 按轮次取分配目标，带回退：
     * <ol>
     *   <li>先取 round_no = roundNo 的行；</li>
     *   <li>为空则取该机构 round_no &lt; roundNo 的最大一轮（沿用前一轮的目标）；</li>
     *   <li>再为空取该机构 round_no 最小的一轮（兜底，兼容只配了第一轮的赛季）。</li>
     * </ol>
     */
    public List<AllocTarget> allocs(Long seasonId, Long orgId, int roundNo) {
        return allocs(seasonId, orgId, roundNo, false);
    }

    private List<AllocTarget> allocs(Long seasonId, Long orgId, int roundNo, boolean minRoundOnly) {
        List<AllocTarget> all = allocMapper.selectList(Wrappers.<AllocTarget>lambdaQuery()
                .eq(AllocTarget::getSeasonId, seasonId)
                .eq(AllocTarget::getOrgId, orgId)
                .orderByAsc(AllocTarget::getRoundNo));
        if (all.isEmpty()) {
            return List.of();
        }
        if (minRoundOnly) {
            int min = all.stream().mapToInt(BidQuerySupport::roundOf).min().orElse(1);
            return filterRound(all, min);
        }
        List<AllocTarget> exact = filterRound(all, roundNo);
        if (!exact.isEmpty()) {
            return exact;
        }
        int below = all.stream().mapToInt(BidQuerySupport::roundOf)
                .filter(n -> n < roundNo).max().orElse(Integer.MIN_VALUE);
        if (below != Integer.MIN_VALUE) {
            return filterRound(all, below);
        }
        int min = all.stream().mapToInt(BidQuerySupport::roundOf).min().orElse(1);
        return filterRound(all, min);
    }

    private static List<AllocTarget> filterRound(List<AllocTarget> all, int roundNo) {
        List<AllocTarget> out = new java.util.ArrayList<>();
        for (AllocTarget t : all) {
            if (roundOf(t) == roundNo) {
                out.add(t);
            }
        }
        return out;
    }

    private static int roundOf(AllocTarget t) {
        return t.getRoundNo() == null ? 1 : t.getRoundNo();
    }

    public Map<String, AllocTarget> allocMap(Long seasonId, Long orgId) {
        return toMap(allocs(seasonId, orgId));
    }

    public Map<String, AllocTarget> allocMap(Long seasonId, Long orgId, int roundNo) {
        return toMap(allocs(seasonId, orgId, roundNo));
    }

    /** 取该赛季最大一轮（计分口径：以最后一轮的分配目标为准）。 */
    public Map<String, AllocTarget> allocMapLastRound(Long seasonId, Long orgId) {
        List<AllocTarget> all = allocMapper.selectList(Wrappers.<AllocTarget>lambdaQuery()
                .eq(AllocTarget::getSeasonId, seasonId)
                .eq(AllocTarget::getOrgId, orgId)
                .orderByDesc(AllocTarget::getRoundNo));
        if (all.isEmpty()) {
            return Map.of();
        }
        int max = all.stream().mapToInt(BidQuerySupport::roundOf).max().orElse(1);
        return toMap(filterRound(all, max));
    }

    private static Map<String, AllocTarget> toMap(List<AllocTarget> list) {
        Map<String, AllocTarget> map = new HashMap<>();
        for (AllocTarget t : list) {
            map.put(t.getMetricCode(), t);
        }
        return map;
    }

    /** 该机构的累计加投上限系数：单机构配置优先，否则用轮次全局值。 */
    public BigDecimal capCoef(AllocTarget target, Round round) {
        if (target != null && target.getCapCoef() != null) {
            return target.getCapCoef();
        }
        return round.getCapCoef() == null ? BigDecimal.ONE : round.getCapCoef();
    }

    /** 本轮之前的累计竞标量（按指标）。 */
    public Map<String, Long> cumBefore(Long seasonId, Long orgId, int roundNo) {
        Map<String, Long> map = new HashMap<>();
        for (Bid b : bidMapper.selectList(Wrappers.<Bid>lambdaQuery()
                .eq(Bid::getSeasonId, seasonId)
                .eq(Bid::getOrgId, orgId)
                .lt(Bid::getRoundNo, roundNo)
                .in(Bid::getStatus, EFFECTIVE))) {
            map.merge(b.getMetricCode(), nz(b.getAddValue()), Long::sum);
        }
        return map;
    }

    public long cumBefore(Long seasonId, Long orgId, String metricCode, int roundNo) {
        Long v = cumBefore(seasonId, orgId, roundNo).get(metricCode);
        return v == null ? 0L : v;
    }

    /** 全部轮次累计竞标量（按指标，仅计生效申报）。 */
    public Map<String, Long> cumAll(Long seasonId, Long orgId) {
        Map<String, Long> map = new HashMap<>();
        for (Bid b : bidMapper.selectList(Wrappers.<Bid>lambdaQuery()
                .eq(Bid::getSeasonId, seasonId)
                .eq(Bid::getOrgId, orgId)
                .in(Bid::getStatus, EFFECTIVE))) {
            map.merge(b.getMetricCode(), nz(b.getAddValue()), Long::sum);
        }
        return map;
    }

    public long cumAll(Long seasonId, Long orgId, String metricCode) {
        Long v = cumAll(seasonId, orgId).get(metricCode);
        return v == null ? 0L : v;
    }

    public List<Bid> roundBids(Long seasonId, Long orgId, int roundNo) {
        return bidMapper.selectList(Wrappers.<Bid>lambdaQuery()
                .eq(Bid::getSeasonId, seasonId)
                .eq(Bid::getOrgId, orgId)
                .eq(Bid::getRoundNo, roundNo));
    }

    public List<Bid> allBids(Long seasonId) {
        return bidMapper.selectList(Wrappers.<Bid>lambdaQuery().eq(Bid::getSeasonId, seasonId));
    }

    public List<Bid> roundBidsOfSeason(Long seasonId, int roundNo) {
        return bidMapper.selectList(Wrappers.<Bid>lambdaQuery()
                .eq(Bid::getSeasonId, seasonId)
                .eq(Bid::getRoundNo, roundNo));
    }

    public boolean skipped(Long seasonId, Long orgId, int roundNo) {
        return skipMapper.selectCount(Wrappers.<RoundSkip>lambdaQuery()
                .eq(RoundSkip::getSeasonId, seasonId)
                .eq(RoundSkip::getOrgId, orgId)
                .eq(RoundSkip::getRoundNo, roundNo)) > 0;
    }

    public void clearSkip(Long seasonId, Long orgId, int roundNo) {
        skipMapper.delete(Wrappers.<RoundSkip>lambdaQuery()
                .eq(RoundSkip::getSeasonId, seasonId)
                .eq(RoundSkip::getOrgId, orgId)
                .eq(RoundSkip::getRoundNo, roundNo));
    }

    private static long nz(Long v) {
        return v == null ? 0L : v;
    }
}