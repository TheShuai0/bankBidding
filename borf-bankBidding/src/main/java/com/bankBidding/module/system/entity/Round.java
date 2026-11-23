package com.bankBidding.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("biz_round")
public class Round {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long seasonId;
    private Integer roundNo;
    private String name;
    private String status;
    /** 本轮步长（万元）：1,000 / 500 / 200 */
    private Long stepValue;
    /** 晋级门槛 A/B/C（万元），终轮为 null */
    private Long gateA;
    private Long gateB;
    private Long gateC;
    /** 累计加投上限系数（全局默认），单机构可覆盖 */
    private BigDecimal capCoef;
    private Integer gatePublished;
    private LocalDateTime startTime;
    private LocalDateTime deadlineAt;
    private LocalDateTime auditTime;
    private LocalDateTime publicTime;
    private Integer sort;

    public boolean isRunning() {
        return "RUNNING".equals(status);
    }

    public boolean isPublished() {
        return "PUBLISHED".equals(status) || publicTime != null;
    }

    /** 固定三轮：第 3 轮是终轮，不参与晋级判定（前两轮即使没填门槛也允许晋级）。 */
    public boolean isFinal() {
        return roundNo != null && roundNo >= 3;
    }

    /** 按机构类别取本类晋级门槛；终轮返回 null。 */
    public Long gateOf(String orgClass) {
        if (orgClass == null) {
            return gateA;
        }
        return switch (orgClass) {
            case "A" -> gateA;
            case "B" -> gateB;
            case "C" -> gateC;
            default -> gateA;
        };
    }
}