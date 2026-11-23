package com.bankBidding.module.admin;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 总行配置台视图。 */
public final class AdminVo {

    private AdminVo() {
    }

    public record Season(Long id, String code, String name, String status, LocalDate startDate, LocalDate endDate,
                         int roundTotal, String scoreStatus, String scoreStatusText) {
    }

    public record Round(Long id, Integer roundNo, String name, String status, String statusText,
                        Long stepValue, Long gateA, Long gateB, Long gateC, BigDecimal capCoef,
                        LocalDateTime startTime, LocalDateTime deadlineAt,
                        LocalDateTime auditTime, LocalDateTime publicTime, boolean finalRound,
                        int allocOrgs, long allocTotal) {
    }

    public record OrgOption(String orgId, String name, String shortName, String orgClass,
                            String className, boolean selected) {
    }

    /** 档位配置（晋档所需的 Q 区间与基本分）。 */
    public record TierItem(String code, String name, BigDecimal minQ, BigDecimal maxQ,
                           BigDecimal baseScore, String tagClass, Integer sort) {
    }

    /** 晋级门槛（万元，轮次 × 类别 × 指标）。 */
    public record GateAmountItem(Integer roundNo, String orgClass, String metricCode, BigDecimal amount) {
    }

    public record OrgItem(String id, String orgCode, String name, String shortName,
                          String orgLevel, String orgClass, String className, Integer sort, long participants,
                          String account, String accountName) {
    }

    /** 分配目标矩阵（按轮次：一个赛季每轮各一套）。 */
    public record AllocMatrix(Long seasonId, Integer roundNo, String seasonName, boolean allIssued,
                              int orgTotal, int issuedOrgs,
                              List<MetricRef> metrics, List<AllocRow> rows) {
    }

    public record Metric(Long id, String code, String name, String color, Integer sort) {
    }

    public record MetricRef(String code, String name, String color) {
    }

    public record AllocRow(String orgId, String orgName, String shortName, String orgClass, String className,
                           BigDecimal capCoef, boolean issued, Map<String, AllocCell> items) {
    }

    public record AllocCell(String code, long alloc, String status, String statusText,
                            LocalDateTime issueTime, String issuer, String withdrawReason, BigDecimal capCoef) {
    }

    /** 机构类别维护。 */
    public record ClassMatrix(Long seasonId, String seasonName, List<ClassRow> rows) {
    }

    public record ClassRow(String orgId, String orgName, String shortName, String orgClass,
                           String className, String allocTotal, String note) {
    }
}