package com.bankBidding.module.admin;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 总行配置台入参。 */
public final class AdminDto {

    private AdminDto() {
    }

    public record SeasonReq(String code, String name, LocalDate startDate, LocalDate endDate) {
    }

    public record RoundReq(Integer roundNo, String name, Long stepValue, Long gateA, Long gateB, Long gateC,
                           BigDecimal capCoef, LocalDateTime startTime, LocalDateTime deadlineAt) {
    }

    /** 项目（指标）名称：编码固定不可改，只改名称 */
    public record MetricReq(String code, String name) {
    }

    /** 新增项目：只给名称，编码由后端按顺序生成（M4、M5…） */
    public record MetricCreateReq(String name, String color) {
    }

    public record OrgsReq(List<Long> orgIds) {
    }

    public record OrgReq(String orgCode, String name, String shortName, String orgLevel,
                         String orgClass, Integer sort, String account, String accountName) {
    }

    /** 分配目标：一次提交多家机构，alloc 为 指标编码 → 万元。 */
    public record AllocReq(List<AllocRowReq> rows, Boolean issue) {
    }

    public record AllocRowReq(Long orgId, BigDecimal capCoef, Map<String, Long> alloc) {
    }

    public record WithdrawReq(Long orgId, String orgCode, String metricCode, String reason) {
    }

    /** 门槛配置：按轮次整体提交，需二次确认时 confirmed=true。 */
    public record GatesReq(List<GateRowReq> rounds, Boolean confirmed) {
    }

    public record GateRowReq(Integer roundNo, Long stepValue, Long gateA, Long gateB, Long gateC,
                             BigDecimal capCoef, LocalDateTime startTime, LocalDateTime deadlineAt) {
    }

    public record ClassesReq(List<ClassRowReq> items) {
    }

    public record ClassRowReq(Long orgId, String orgClass, String note) {
    }

    public record PerfReq(List<Map<String, Object>> rows) {
    }

    /** 档位与分数：每个档位一段 Q 区间 + 基本分。 */
    public record TiersReq(List<TierRowReq> items) {
    }

    public record TierRowReq(String code, String name, BigDecimal minQ, BigDecimal maxQ,
                             BigDecimal baseScore, String tagClass) {
    }

    /** 晋级门槛（万元）：按 轮次 × 类别 × 指标 提交（整体覆盖）。 */
    public record GateAmountsReq(List<GateAmountRowReq> items) {
    }

    public record GateAmountRowReq(Integer roundNo, String orgClass, String metricCode, BigDecimal amount) {
    }

    public record ScoreReq(Long seasonId) {
    }
}