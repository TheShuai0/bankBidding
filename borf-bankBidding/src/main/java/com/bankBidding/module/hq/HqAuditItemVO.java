package com.bankBidding.module.hq;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record HqAuditItemVO(
        Long orgId,
        String orgName,
        String status,
        String statusText,
        BigDecimal avgMult,
        String tierName,
        String tagClass,
        String remark,
        LocalDateTime auditTime,
        LocalDateTime submitTime,
        List<Item> items
) {

    public record Item(String metricCode, String shortName, long target, long add, BigDecimal mult) {
    }
}