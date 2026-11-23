package com.bankBidding.module.admin;

import java.math.BigDecimal;
import java.util.List;

/** 管理端数据统计（桌面端三张表）与激励费用配置。 */
public final class StatsDto {

    private StatsDto() {
    }

    /** 统计表的一行：类别 + 支行 + 各指标 + 汇总（+ 是否晋级 / 激励费用）。 */
    public record Row(
            String orgId,
            String orgName,
            String orgClass,
            String className,
            List<BigDecimal> values,
            BigDecimal total,
            Boolean advanced,
            /** 激励费用表：该行截至本轮的累计分摊费用（元，含前几轮 + 本轮）；其它表为 null */
            BigDecimal feeCum,
            /** 激励费用表：该行本轮最早一次提交时间（用于并列时排序）；其它表为 null */
            java.time.LocalDateTime submitTime,
            /** 第 2/3 轮：上一轮该项未达门槛 → true，前端显示"未晋级" */
            List<Boolean> notAdvanced
    ) {
    }

    /** 一张统计表：表头指标 + 行。 */
    public record Table(
            Long seasonId,
            String seasonName,
            Integer roundNo,
            String roundName,
            String type,
            List<Metric> metrics,
            List<Row> rows
    ) {
    }

    public record Metric(String code, String name) {
    }

    /** 激励费用配置项。 */
    public record FeeItem(Integer roundNo, String metricCode, BigDecimal amount) {
    }

    public record FeesReq(List<FeeItem> items) {
    }

    /** 多赛季激励费用汇总（大屏「赛季汇总」）：按 A/B/C 三类行分别归集，并给出每家支行明细。 */
    public record FeeSummary(List<SeasonFee> seasons, Total total, List<OrgFee> orgs) {
        public record SeasonFee(Long seasonId, String seasonName,
                                BigDecimal a, BigDecimal b, BigDecimal c, BigDecimal total) {
        }

        public record Total(BigDecimal a, BigDecimal b, BigDecimal c, BigDecimal total) {
        }

        /** 一家支行在所选赛季里的汇总：投标金额合计（万元）+ 激励费用合计（元），cells 为各赛季明细。 */
        public record OrgFee(String orgId, String orgName, String orgClass,
                             BigDecimal bidTotal, BigDecimal feeTotal, List<Cell> cells) {
        }

        public record Cell(Long seasonId, String seasonName, BigDecimal bid, BigDecimal fee) {
        }
    }
}