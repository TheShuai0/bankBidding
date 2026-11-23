package com.bankBidding.module.home;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 工作台首页（V0.5）。 */
public record HomeVO(
        Long seasonId,
        String seasonName,
        int roundNo,
        int roundTotal,
        String roundStatus,
        String roundStatusText,
        long stepValue,
        LocalDateTime startAt,
        LocalDateTime deadlineAt,
        long remainingSeconds,
        String classCode,
        String className,
        Long myGate,
        String nextRoundName,
        boolean finalRound,
        boolean submitted,
        boolean skipped,
        boolean editable,
        String tip,
        List<MetricBrief> metrics,
        long totalAlloc,
        long totalCum,
        long totalTarget,
        int advPass,
        List<String> advFails,
        long myRank,
        int orgTotal,
        BigDecimal avgQ,
        String tierName,
        String tagClass,
        int challengeCount,
        long noticeCount,
        List<NoticeItem> notices
) {
    public record MetricBrief(String code, String name, String color,
                              long alloc, long add, long cum, long target,
                              BigDecimal q, String tierName, String tagClass, boolean gateOk) {
    }

    public record NoticeItem(Long id, String title, String content, String publisher, LocalDateTime publishTime) {
    }
}