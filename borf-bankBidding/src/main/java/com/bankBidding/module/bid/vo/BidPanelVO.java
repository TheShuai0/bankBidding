package com.bankBidding.module.bid.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 竞标申报页数据（V0.5）：分配目标 + 本轮竞标量 + 累计 + 逐项晋级判定 + 试算。
 */
public record BidPanelVO(
        Long seasonId,
        String seasonName,
        int roundNo,
        int roundTotal,
        String roundStatus,
        String roundStatusText,
        long stepValue,
        String classCode,
        String className,
        Long myGate,
        String gateText,
        String nextRoundName,
        boolean finalRound,
        boolean editable,
        boolean submitted,
        boolean rejected,
        boolean skipped,
        boolean notIssued,
        String rejectRemark,
        LocalDateTime rejectTime,
        LocalDateTime submitTime,
        LocalDateTime startAt,
        LocalDateTime deadlineAt,
        /** 上一轮未竞标 → 本轮不能参与 */
        boolean ineligible,
        String ineligibleReason,
        /** 只有「正在竞标中且未过截止」的本轮允许撤回修改 */
        boolean canWithdraw,
        long totalAlloc,
        long totalCum,
        long totalTarget,
        int advPass,
        List<String> advFails,
        BigDecimal avgQ,
        String tierName,
        String tagClass,
        List<Item> items
) {
    public record Item(
            String code,
            String name,
            String color,
            long alloc,
            BigDecimal capCoef,
            long capCum,
            long cumBefore,
            long minAdd,
            long maxAdd,
            long add,
            long cum,
            long target,
            BigDecimal q,
            String tierCode,
            String tierName,
            String tagClass,
            BigDecimal baseScore,
            BigDecimal scoreFull,
            BigDecimal scoreOnly,
            BigDecimal gainPerStep,
            boolean gateOk,
            Long gate,
            BigDecimal gatePct,
            long step,
            int steps,
            boolean atMax,
            boolean editable,
            /** 计算 Q 用的分母（首轮门槛缺失时兜底为本轮门槛/分配目标/步长），前端试算同口径 */
            long qBase,
            /** 本轮不可竞标的原因（上一轮该项未达门槛时为非空） */
            String lockReason
    ) {
    }
}