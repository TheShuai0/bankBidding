package com.bankBidding.module.rank;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 战况看板。 */
public record RankVO(
        int roundNo,
        String roundName,
        String roundStatus,
        LocalDateTime updatedAt,
        String metric,
        BigDecimal avgQ,
        int myRank,
        int total,
        int challengeCount,
        Long firstGateA,
        Long firstGateB,
        Long firstGateC,
        List<Row> rows
) {
    public record Row(
            int rank,
            String orgId,
            String orgName,
            String shortName,
            String orgClass,
            String className,
            boolean me,
            BigDecimal q,
            String tierName,
            String tagClass,
            int advPass,
            String advText,
            Map<String, Long> cum,
            Map<String, Long> target,
            /** 各指标自己的加投倍数 Q（指标编码 → Q），用于榜单「存 x / 贷 y / 财 z」 */
            Map<String, BigDecimal> qByMetric
    ) {
    }
}