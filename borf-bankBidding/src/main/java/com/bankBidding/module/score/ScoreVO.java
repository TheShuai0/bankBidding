package com.bankBidding.module.score;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 计分相关视图。 */
public final class ScoreVO {

    private ScoreVO() {
    }

    /** 我的成绩（支行端）。 */
    public record MyScore(
            boolean visible,
            String scoreStatus,
            String seasonName,
            String orgName,
            String orgClass,
            String className,
            BigDecimal totalScore,
            Integer rankNo,
            int orgTotal,
            String tip,
            List<Item> items
    ) {
    }

    public record Item(
            String code,
            String name,
            String color,
            long alloc,
            long cum,
            long target,
            long actual,
            BigDecimal q,
            String tierName,
            BigDecimal baseScore,
            BigDecimal coef,
            BigDecimal score
    ) {
    }

    /** 赛季计分结果（总行端）。 */
    public record SeasonScore(
            String scoreStatus,
            String scoreStatusText,
            LocalDateTime calcTime,
            LocalDateTime publishTime,
            int orgTotal,
            List<OrgRow> rows
    ) {
    }

    public record OrgRow(
            String orgId,
            String orgName,
            String shortName,
            String orgClass,
            String className,
            BigDecimal totalScore,
            int rankNo,
            long allocTotal,
            long cumTotal,
            long targetTotal,
            long actualTotal,
            List<Item> items
    ) {
    }

    /** 实绩录入。 */
    public record PerfRow(
            String orgId,
            String orgName,
            String shortName,
            String orgClass,
            Map<String, Long> actual,
            String fetchTime
    ) {
    }
}