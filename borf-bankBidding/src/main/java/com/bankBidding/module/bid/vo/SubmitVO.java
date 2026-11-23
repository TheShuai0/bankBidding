package com.bankBidding.module.bid.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 提交结果。 */
public record SubmitVO(
        int roundNo,
        String status,
        LocalDateTime submitTime,
        long totalAdd,
        long totalCum,
        long totalTarget,
        int advPass,
        List<String> advFails,
        BigDecimal avgQ
) {
}