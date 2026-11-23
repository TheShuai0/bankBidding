package com.bankBidding.module.bid.vo;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/** 提交/暂存本轮申报。 */
public record SubmitReq(
        @NotNull Integer roundNo,
        @NotNull List<Item> items,
        String requestId,
        Boolean acknowledged
) {
    public record Item(@NotNull String metricCode, Long addValue) {
    }
}