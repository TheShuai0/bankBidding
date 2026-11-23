package com.bankBidding.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;

/**
 * 竞标规则引擎（V0.5，纯函数，无 Spring 依赖）。
 *
 * <p>口径（PRD V1.3）：
 * <ul>
 *   <li>总行下达「分配目标」alloc，支行申报「本轮竞标量」add＝k×当轮步长（k≥1）；</li>
 *   <li>累计竞标量 cum＝各轮 add 之和，申报目标 target＝alloc＋cum；</li>
 *   <li>累计上限：cum ≤ alloc×系数（系数默认 1.0，即 target ≤ 2×alloc）；</li>
 *   <li>晋级门槛 gate 按「轮次×类别」，判定主体是<b>单项指标</b>：add ≥ gate 该项晋级，否则该项止步；</li>
 *   <li>档位 Q＝cum ÷ 本类别<b>首轮</b>门槛；档位分 100／115／135／160；</li>
 *   <li>得分＝档位基本分 ×（实绩 ÷ alloc）× 兑现系数（1.00／0.85／0.60）。</li>
 * </ul>
 *
 * <p>前端 {@code src/utils/bidEngine.ts} 必须与本类逐条一致，同一组输入差异 > 0.05 视为缺陷。
 */
public final class BidEngine {

    public static final int Q_SCALE = 4;
    /** 得分计算先保 10 位再四舍五入到 4 位，避免「比率先取整再相乘」的累计误差。 */
    public static final int RATIO_SCALE = 10;
    public static final int SCORE_SCALE = 4;

    private BidEngine() {
    }

    /** 档位定义：minQ 含、maxQ 不含（maxQ 为 null 表示无上限）。 */
    public record TierDef(String code, String name, BigDecimal minQ, BigDecimal maxQ,
                          BigDecimal baseScore, BigDecimal coefHit, BigDecimal coefBase,
                          BigDecimal coefBelow, String tagClass) {
    }

    /** 单指标试算结果。 */
    public record Calc(long alloc, long cumBefore, long add, long cum, long target,
                       BigDecimal q, TierDef tier, long minAdd, long maxAdd, int steps,
                       BigDecimal scoreFull, BigDecimal scoreOnlyAlloc, BigDecimal gainPerStep,
                       boolean gateOk, boolean atMax) {
    }

    /** Q ＝ 累计竞标量 ÷ 本类别首轮门槛（首轮门槛缺失时返回 0，避免除零）。 */
    public static BigDecimal q(long cum, long firstGate) {
        if (firstGate <= 0) {
            return BigDecimal.ZERO.setScale(Q_SCALE, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(cum)
                .divide(BigDecimal.valueOf(firstGate), Q_SCALE, RoundingMode.HALF_UP);
    }

    /** 档位判定：按 minQ 降序取第一个 q ≥ minQ 的档位；档位未配置时退回内置默认四档（不再抛错阻断页面）。 */
    public static TierDef tierOf(BigDecimal q, List<TierDef> tiers) {
        List<TierDef> list = (tiers == null || tiers.isEmpty()) ? defaultTiers() : tiers;
        BigDecimal v = q == null ? BigDecimal.ZERO : q;
        return list.stream()
                .sorted(Comparator.comparing(TierDef::minQ).reversed())
                .filter(t -> v.compareTo(t.minQ()) >= 0)
                .findFirst()
                .orElseGet(() -> list.stream()
                        .min(Comparator.comparing(TierDef::minQ))
                        .orElseThrow());
    }

    /** 内置默认档位（P1～P4：0／1.0／1.5／2.0 倍首轮门槛，基本分 100／115／135／160）。 */
    public static List<TierDef> defaultTiers() {
        return List.of(
                new TierDef("P1", "保底档", new BigDecimal("0.0000"), new BigDecimal("1.0000"),
                        new BigDecimal("100.00"), new BigDecimal("1.00"), new BigDecimal("0.85"),
                        new BigDecimal("0.60"), "gray"),
                new TierDef("P2", "进阶档", new BigDecimal("1.0000"), new BigDecimal("1.5000"),
                        new BigDecimal("115.00"), new BigDecimal("1.00"), new BigDecimal("0.85"),
                        new BigDecimal("0.60"), "blue"),
                new TierDef("P3", "挑战档", new BigDecimal("1.5000"), new BigDecimal("2.0000"),
                        new BigDecimal("135.00"), new BigDecimal("1.00"), new BigDecimal("0.85"),
                        new BigDecimal("0.60"), "deep"),
                new TierDef("P4", "卓越档", new BigDecimal("2.0000"), null,
                        new BigDecimal("160.00"), new BigDecimal("1.00"), new BigDecimal("0.85"),
                        new BigDecimal("0.60"), "red"));
    }

    /** 某指标累计加投上限（万元）＝ alloc × 系数，向下取整到步长无关的整数。 */
    public static long capCum(long alloc, BigDecimal capCoef) {
        BigDecimal coef = capCoef == null ? BigDecimal.ONE : capCoef;
        if (coef.compareTo(BigDecimal.ZERO) <= 0) {
            coef = BigDecimal.ONE;
        }
        return BigDecimal.valueOf(alloc).multiply(coef)
                .setScale(0, RoundingMode.FLOOR).longValueExact();
    }

    /** 单轮可加投的步数上限：业务上不设限（1000 步只是防溢出的保险丝） */
    public static final int MAX_STEPS = 1000;

    /**
     * 本轮最大可投：固定 12 步（滑块范围 0~12 步），不再受分配目标限制。
     * 累计竞标量允许超过分配目标，档位与得分按累计量 ÷ 首轮门槛计算。
     */
    public static long maxAdd(long alloc, BigDecimal capCoef, long cumBefore, long step) {
        requirePositive(step, "step");
        return step * MAX_STEPS;
    }

    /** 从 0 步起投：允许本轮加投 0（不强制至少一步），滑块最左端即 0 步。 */
    public static long minAdd(long step, long maxAdd) {
        return 0L;
    }

    /**
     * 把任意输入吸附到最近的步长整数倍，并夹进 [minAdd, maxAdd]。
     * <p>吸附规则：四舍五入到最近整数倍（原型约定 2,300 → 2,500，步长 500）。
     */
    public static long snapAdd(long raw, long minAdd, long maxAdd, long step) {
        requirePositive(step, "step");
        long k = Math.floorDiv(raw + step / 2, step);
        long v = k * step;
        if (v < minAdd) {
            v = minAdd;
        }
        if (v > maxAdd) {
            v = maxAdd;
        }
        return v;
    }

    /** 晋级判定：终轮（gate == null）恒为 true。 */
    public static boolean gateOk(long add, Long gate) {
        return gate == null || add >= gate;
    }

    /** 达标分：基本分 × target ÷ alloc（实绩恰好等于申报目标，系数 1.00）。 */
    public static BigDecimal scoreFull(TierDef tier, long target, long alloc) {
        requirePositive(alloc, "alloc");
        return tier.baseScore()
                .multiply(BigDecimal.valueOf(target))
                .divide(BigDecimal.valueOf(alloc), RATIO_SCALE, RoundingMode.HALF_UP)
                .setScale(SCORE_SCALE, RoundingMode.HALF_UP);
    }

    /** 仅达分配目标：基本分 × 1.00 × 0.85。 */
    public static BigDecimal scoreOnlyAlloc(TierDef tier) {
        return tier.baseScore().multiply(tier.coefBase()).setScale(SCORE_SCALE, RoundingMode.HALF_UP);
    }

    /** 兑现系数：实绩 ≥ 申报目标 1.00；≥ 分配目标 0.85；否则 0.60。 */
    public static BigDecimal coef(TierDef tier, long actual, long target, long alloc) {
        if (actual >= target) {
            return tier.coefHit();
        }
        if (actual >= alloc) {
            return tier.coefBase();
        }
        return tier.coefBelow();
    }

    /** 结算得分：基本分 × (实绩 ÷ alloc) × 兑现系数。 */
    public static BigDecimal score(TierDef tier, long alloc, long target, long actual) {
        requirePositive(alloc, "alloc");
        BigDecimal ratio = BigDecimal.valueOf(actual)
                .divide(BigDecimal.valueOf(alloc), RATIO_SCALE, RoundingMode.HALF_UP);
        return tier.baseScore().multiply(ratio).multiply(coef(tier, actual, target, alloc))
                .setScale(SCORE_SCALE, RoundingMode.HALF_UP);
    }

    /** 试算卡主入口：给定 alloc / 此前累计 / 本轮拟投 / 步长 / 门槛 / 档位表。 */
    public static Calc calc(long alloc, BigDecimal capCoef, long cumBefore, long rawAdd, long step,
                            Long gate, long firstGate, List<TierDef> tiers) {
        long maxAdd = maxAdd(alloc, capCoef, cumBefore, step);
        long minAdd = minAdd(step, maxAdd);
        long add = snapAdd(rawAdd, minAdd, maxAdd, step);
        long cum = cumBefore + add;
        long target = alloc + cum;
        BigDecimal q = q(cum, firstGate);
        TierDef tier = tierOf(q, tiers);
        long nextAdd = Math.min(add + step, maxAdd);
        BigDecimal gain = nextAdd > add
                ? scoreFull(tierOf(q(cumBefore + nextAdd, firstGate), tiers), alloc + cumBefore + nextAdd, alloc)
                        .subtract(scoreFull(tier, target, alloc))
                : BigDecimal.ZERO;
        return new Calc(alloc, cumBefore, add, cum, target, q, tier, minAdd, maxAdd,
                (int) (add / step), scoreFull(tier, target, alloc), scoreOnlyAlloc(tier),
                gain, gateOk(add, gate), add >= maxAdd);
    }

    private static void requirePositive(long v, String name) {
        if (v <= 0) {
            throw new IllegalArgumentException(name + " 必须 > 0，实际 " + v);
        }
    }
}