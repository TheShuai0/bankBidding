package com.bankBidding.domain;

import com.bankBidding.domain.BidEngine.Calc;
import com.bankBidding.domain.BidEngine.TierDef;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 规则引擎单测（V0.5）。断言值取自 v0.5 原型 calcItem() 与 PRD V1.3 的算例。
 * 前端 src/utils/bidEngine.spec.ts 使用同一组数字，两边结果差异 > 0.05 视为缺陷。
 */
class BidEngineTest {

    private static final long STEP = 500L;
    private static final long FIRST_GATE = 4000L;

    /** 档位：Q &lt; 1.00 保底 100；1.00–1.49 进阶 115；1.50–1.99 挑战 135；≥2.00 卓越 160。 */
    private static final List<TierDef> TIERS = List.of(
            new TierDef("P1", "保底", new BigDecimal("0.00"), new BigDecimal("1.00"),
                    new BigDecimal("100"), new BigDecimal("1.00"), new BigDecimal("0.85"),
                    new BigDecimal("0.60"), "gray"),
            new TierDef("P2", "进阶", new BigDecimal("1.00"), new BigDecimal("1.50"),
                    new BigDecimal("115"), new BigDecimal("1.00"), new BigDecimal("0.85"),
                    new BigDecimal("0.60"), "blue"),
            new TierDef("P3", "挑战", new BigDecimal("1.50"), new BigDecimal("2.00"),
                    new BigDecimal("135"), new BigDecimal("1.00"), new BigDecimal("0.85"),
                    new BigDecimal("0.60"), "deep"),
            new TierDef("P4", "卓越", new BigDecimal("2.00"), null,
                    new BigDecimal("160"), new BigDecimal("1.00"), new BigDecimal("0.85"),
                    new BigDecimal("0.60"), "red")
    );

    @Test
    @DisplayName("Q 值 = 累计竞标量 ÷ 本类首轮门槛，保留 4 位")
    void qValue() {
        assertEquals(0, new BigDecimal("1.0000").compareTo(BidEngine.q(4000, FIRST_GATE)));
        assertEquals(0, new BigDecimal("1.5000").compareTo(BidEngine.q(6000, FIRST_GATE)));
        assertEquals(0, new BigDecimal("2.2500").compareTo(BidEngine.q(9000, FIRST_GATE)));
        assertEquals(0, BigDecimal.ZERO.compareTo(BidEngine.q(5000, 0)), "首轮门槛缺失时 Q=0，不能除零");
    }

    @Test
    @DisplayName("档位按 minQ 降序命中：0.99 保底 / 1.00 进阶 / 1.50 挑战 / 2.00 卓越")
    void tierOf() {
        assertEquals("保底", BidEngine.tierOf(new BigDecimal("0.99"), TIERS).name());
        assertEquals("进阶", BidEngine.tierOf(new BigDecimal("1.00"), TIERS).name());
        assertEquals("挑战", BidEngine.tierOf(new BigDecimal("1.50"), TIERS).name());
        assertEquals("卓越", BidEngine.tierOf(new BigDecimal("2.00"), TIERS).name());
        assertEquals("卓越", BidEngine.tierOf(new BigDecimal("3.00"), TIERS).name());
    }

    @Test
    @DisplayName("单轮可投固定 0~12 步（与分配目标无关）")
    void capAndMaxAdd() {
        // 单轮固定 12 步上限：步长 500 → 6,000 万元
        assertEquals(500000L, BidEngine.maxAdd(12000, BigDecimal.ONE, 4000, STEP));
        // 已投很多也不影响本轮上限（不再受累计目标限制）
        assertEquals(500000L, BidEngine.maxAdd(12000, BigDecimal.ONE, 11800, STEP));
        // 系数不再影响本轮上限
        assertEquals(18000L, BidEngine.capCum(12000, new BigDecimal("1.5")));
        assertEquals(500000L, BidEngine.maxAdd(12000, new BigDecimal("1.5"), 4000, STEP));
        // 从 0 步起投
        assertEquals(0L, BidEngine.minAdd(STEP, 0L), "无剩余空间时最小可投为 0");
        assertEquals(0L, BidEngine.minAdd(STEP, 6000L), "滑块最左端即 0 步");
    }

    @Test
    @DisplayName("输入吸附：最近的步长整数倍，并夹在 [min, max]")
    void snapAdd() {
        assertEquals(2500L, BidEngine.snapAdd(2300, 500, 8000, STEP), "2,300 吸附到 2,500");
        assertEquals(2000L, BidEngine.snapAdd(2200, 500, 8000, STEP));
        assertEquals(500L, BidEngine.snapAdd(100, 500, 8000, STEP), "低于下限夹到 1 步");
        assertEquals(8000L, BidEngine.snapAdd(99000, 500, 8000, STEP), "超过上限夹到最大可投");
    }

    @Test
    @DisplayName("晋级判定：终轮无门槛恒通过；未达门槛不抛异常（只提示）")
    void gate() {
        assertTrue(BidEngine.gateOk(1500, 1500L));
        assertTrue(BidEngine.gateOk(2000, 1500L));
        assertFalse(BidEngine.gateOk(1000, 1500L));
        assertTrue(BidEngine.gateOk(0, null), "终轮 gate=null 恒晋级");
    }

    @Test
    @DisplayName("兑现系数：达标 1.00 / 仅达 alloc 0.85 / 未达 alloc 0.60")
    void coef() {
        TierDef challenge = TIERS.get(2);
        assertEquals(0, new BigDecimal("1.00").compareTo(BidEngine.coef(challenge, 18000, 18000, 12000)));
        assertEquals(0, new BigDecimal("1.00").compareTo(BidEngine.coef(challenge, 19000, 18000, 12000)));
        assertEquals(0, new BigDecimal("0.85").compareTo(BidEngine.coef(challenge, 15000, 18000, 12000)));
        assertEquals(0, new BigDecimal("0.60").compareTo(BidEngine.coef(challenge, 11000, 18000, 12000)));
    }

    @Test
    @DisplayName("得分：基本分 ×（实绩 ÷ alloc）× 系数")
    void score() {
        TierDef challenge = TIERS.get(2);
        // 135 × (18,000/12,000) × 1.00 = 202.5
        assertEquals(0, new BigDecimal("202.5000").compareTo(
                BidEngine.score(challenge, 12000, 18000, 18000)));
        // 135 × (15,000/12,000) × 0.85 = 143.4375
        assertEquals(0, new BigDecimal("143.4375").compareTo(
                BidEngine.score(challenge, 12000, 18000, 15000)));
        // 135 × (11,000/12,000) × 0.60 = 74.25（先算比值再乘，不能把比值取整到 4 位）
        assertEquals(0, new BigDecimal("74.2500").compareTo(
                BidEngine.score(challenge, 12000, 18000, 11000)));
    }

    @Test
    @DisplayName("达标分与仅达 alloc：135 × 1.5 = 202.5 / 135 × 0.85 = 114.75")
    void derivedScores() {
        TierDef challenge = TIERS.get(2);
        assertEquals(0, new BigDecimal("202.5000").compareTo(BidEngine.scoreFull(challenge, 18000, 12000)));
        assertEquals(0, new BigDecimal("114.7500").compareTo(BidEngine.scoreOnlyAlloc(challenge)));
    }

    @Test
    @DisplayName("试算卡：柯桥第二轮流贷 alloc 12,000、已投 4,000、拟投 5,000")
    void calcScenario() {
        Calc c = BidEngine.calc(12000, BigDecimal.ONE, 4000, 5000, STEP, 1500L, FIRST_GATE, TIERS);
        assertEquals(4000L, c.cumBefore());
        assertEquals(5000L, c.add());
        assertEquals(9000L, c.cum());
        assertEquals(21000L, c.target(), "target = alloc + cum = 12,000 + 9,000");
        assertEquals(0, new BigDecimal("2.2500").compareTo(c.q()));
        assertEquals("卓越", c.tier().name());
        assertEquals(10, c.steps());
        assertEquals(0, new BigDecimal("280.0000").compareTo(c.scoreFull()), "160 × 21,000/12,000 = 280");
        assertEquals(0, new BigDecimal("136.0000").compareTo(c.scoreOnlyAlloc()), "160 × 0.85 = 136");
        assertTrue(c.gateOk());
        assertFalse(c.atMax());
    }

    @Test
    @DisplayName("试算卡：未达门槛仍返回结果，gateOk=false")
    void calcBelowGate() {
        Calc c = BidEngine.calc(12000, BigDecimal.ONE, 0, 1000, STEP, 1500L, FIRST_GATE, TIERS);
        assertEquals(1000L, c.add());
        assertFalse(c.gateOk());
        assertEquals(0, new BigDecimal("0.2500").compareTo(c.q()));
        assertEquals("保底", c.tier().name());
    }

    @Test
    @DisplayName("单轮 12 步上限：即使已投很多，本轮仍可继续加投（不再夹到 0）")
    void calcAtCap() {
        Calc c = BidEngine.calc(12000, BigDecimal.ONE, 12000, 5000, STEP, 1500L, FIRST_GATE, TIERS);
        // 单轮固定 12 步（500 × 12 = 6,000），与已累计无关
        assertEquals(500000L, c.maxAdd());
        assertEquals(5000L, c.add());
        assertEquals(17000L, c.cum());
        assertEquals(29000L, c.target());
        assertFalse(c.atMax());
    }

    @Test
    @DisplayName("参数防御：步长必须为正")
    void stepMustBePositive() {
        assertThrows(IllegalArgumentException.class,
                () -> BidEngine.maxAdd(12000, BigDecimal.ONE, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> BidEngine.score(TIERS.get(0), 0, 0, 0));
    }
}