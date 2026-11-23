package com.bankBidding.module.hq;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record HqOverviewVO(
        int roundNo,
        String roundName,
        String roundStatus,
        LocalDateTime deadlineAt,
        int branchTotal,
        int bidCount,
        int pendingCount,
        boolean published,
        BigDecimal upliftPct,
        List<MetricSum> metrics
) {

    public record MetricSum(String code, String name, String color, long sumBase, long sumTarget) {
    }
}