package com.bankBidding.module.hq;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 总行端视图。 */
public final class HqVO {

    private HqVO() {
    }

    /** 申报审核列表的一行（一机构一轮）。 */
    public record AuditItem(
            String orgId,
            String orgName,
            String shortName,
            String orgClass,
            String className,
            Integer roundNo,
            Map<String, Long> add,
            Map<String, Long> cum,
            Map<String, Long> target,
            BigDecimal q,
            String tierName,
            String tagClass,
            int advPass,
            int advNeed,
            List<String> advFails,
            long totalAdd,
            long totalTarget,
            String status,
            String statusText,
            String submitTime,
            String auditorName,
            String auditTime,
            String remark
    ) {
    }

    /** 结果公示。 */
    public record PublicRound(
            int roundNo,
            String roundName,
            String roundStatus,
            String status,
            String statusText,
            int orgTotal,
            int submitCount,
            int passCount,
            int absentCount,
            LocalDateTime publicTime,
            String publicBy,
            String cancelReason,
            List<Row> rows
    ) {
    }

    public record Row(
            String orgId,
            String orgName,
            String shortName,
            String orgClass,
            String className,
            String status,
            String statusText,
            Map<String, Long> add,
            Map<String, Long> cum,
            Map<String, Long> target,
            BigDecimal q,
            String tierName,
            String tagClass,
            int advPass,
            int advNeed,
            List<String> advFails
    ) {
    }

    /** 全行看板。 */
    public record Overview(
            Long seasonId,
            String seasonName,
            int roundNo,
            String roundName,
            String roundStatus,
            int orgTotal,
            int submittedOrgs,
            int passedOrgs,
            int absentOrgs,
            int pendingAudits,
            int advItems,
            int advOrgCount,
            BigDecimal avgQ,
            BigDecimal lastAvgQ,
            BigDecimal qDelta,
            long allocTotal,
            long cumTotal,
            long targetTotal,
            List<Funnel> funnel,
            List<RoundFlow> roundFlow,
            List<TierBucket> tiers,
            List<MetricStat> metrics,
            List<String> absentNames
    ) {
    }

    /** 按轮次的流程：第 N 轮投标家数 → 晋级第 N+1 轮家数（三项全部达标） */
    public record RoundFlow(int roundNo, String name, String status, int bidOrgs, int advancedOrgs,
                            boolean finalRound) {
    }

    public record Funnel(String label, long value, String hint) {
    }

    public record TierBucket(String name, String tagClass, int count, BigDecimal pct) {
    }

    public record MetricStat(String code, String name, String color, long alloc, long cum, long target,
                             BigDecimal avgQ, int advanced) {
    }
}