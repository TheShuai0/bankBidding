/**
 * 竞标规则引擎（V0.5，纯函数），与后端 com.bankBidding.domain.BidEngine 逐条一致。
 *
 * 口径：
 * - 总行下达「分配目标」alloc，支行申报「本轮竞标量」add = k × 当轮步长（k ≥ 1）
 * - 累计竞标量 cum = 各轮 add 之和，申报目标 target = alloc + cum
 * - 累计上限 cum ≤ alloc × 系数（默认 1.0，即 target ≤ 2 × alloc）
 * - 晋升门槛按「轮次 × 类别」，主体是单项指标：add ≥ gate 该项晋级，否则该项止步
 * - 档位 Q = cum ÷ 本类别首轮门槛；基本分 100 / 115 / 135 / 160
 * - 得分 = 档位基本分 × (实绩 ÷ alloc) × 兑现系数（1.00 / 0.85 / 0.60）
 *
 * 与后端同一组输入差异 > 0.05 视为缺陷（见 bidEngine.spec.ts）。
 */

export const CAP_TIMES = 3

export interface TierDef {
  code: string
  name: string
  minQ: number
  maxQ: number | null
  baseScore: number
  coefHit: number
  coefBase: number
  coefBelow: number
  tagClass: string
}

export interface Range {
  min: number
  max: number
  step: number
  cap: number
  cumBefore: number
}

export interface CalcItem {
  alloc: number
  cumBefore: number
  add: number
  cum: number
  target: number
  q: number
  tier: TierDef
  minAdd: number
  maxAdd: number
  steps: number
  scoreFull: number
  scoreOnly: number
  gainPerStep: number
  gateOk: boolean
  atMax: boolean
}

function round(n: number, digits = 4): number {
  const p = Math.pow(10, digits)
  return Math.round(n * p) / p
}

/** Q = 累计竞标量 ÷ 本类别首轮门槛（首轮门槛缺失时返回 0，避免除零） */
export function qOf(cum: number, firstGate: number | null | undefined): number {
  if (!firstGate || firstGate <= 0) return 0
  return round(cum / firstGate, 4)
}

/** 档位：按 minQ 降序取第一个 q ≥ minQ 的档位 */
export function tierOf(q: number, tiers: TierDef[]): TierDef {
  if (!tiers.length) throw new Error('档位配置为空')
  const sorted = [...tiers].sort((a, b) => b.minQ - a.minQ)
  const v = q || 0
  const hit = sorted.find((t) => v >= t.minQ)
  return hit || sorted[sorted.length - 1]
}

    /** 步数上限：业务上不设限（1000 步只是防溢出的保险丝） */
export const MAX_STEPS = 1000

/** 累计加投上限 = alloc × 系数（向下取整） */
export function capCum(alloc: number, coef = 1): number {
  const c = coef && coef > 0 ? coef : 1
  return Math.floor(alloc * c)
}

    /** 本轮最大可投：不设步数上限，也不再受分配目标限制 */
export function maxAdd(_alloc: number, _capCoef: number, _cumBefore: number, step: number): number {
  return step * MAX_STEPS
}

/** 从 0 步起投：滑块最左端即 0 步 */
export function minAdd(_step: number, _maxAddValue: number): number {
  return 0
}

/** 吸附到最近的步长整数倍，并夹进 [lo, hi]（2,300 → 2,500，步长 500） */
export function snapAdd(raw: number, lo: number, hi: number, step: number): number {
  const k = Math.floor((raw + step / 2) / step)
  let v = k * step
  if (v < lo) v = lo
  if (v > hi) v = hi
  return v
}

/** 晋级判定：终轮（gate 为空）恒通过 */
export function gateOk(add: number, gate: number | null | undefined): boolean {
  return gate === null || gate === undefined || add >= gate
}

/** 兑现系数：实绩 ≥ 申报目标 1.00；≥ 分配目标 0.85；否则 0.60 */
export function coefOf(tier: TierDef, actual: number, target: number, alloc: number): number {
  if (actual >= target) return tier.coefHit
  if (actual >= alloc) return tier.coefBase
  return tier.coefBelow
}

/** 达标分：基本分 × target ÷ alloc */
export function scoreFull(tier: TierDef, target: number, alloc: number): number {
  if (alloc <= 0) return 0
  return round((tier.baseScore * target) / alloc, 4)
}

/** 仅达分配目标：基本分 × 0.85 */
export function scoreOnlyAlloc(tier: TierDef): number {
  return round(tier.baseScore * tier.coefBase, 4)
}

/** 结算得分：基本分 × (实绩 ÷ alloc) × 系数 */
export function scoreOf(tier: TierDef, alloc: number, target: number, actual: number): number {
  if (alloc <= 0) return 0
  return round(tier.baseScore * (actual / alloc) * coefOf(tier, actual, target, alloc), 4)
}

/** 当前轮可选区间 */
export function rangeOf(alloc: number, capCoef: number, cumBefore: number, step: number): Range {
  const cap = capCum(alloc, capCoef)
  const max = Math.floor(Math.max(0, cap - cumBefore) / step) * step
  return { min: Math.min(step, max), max, step, cap, cumBefore }
}

/** 试算：给定分配目标、此前累计、本轮拟投、步长、门槛与档位表 */
export function calcItem(
  alloc: number,
  capCoef: number,
  cumBefore: number,
  rawAdd: number,
  step: number,
  gate: number | null | undefined,
  firstGate: number | null | undefined,
  tiers: TierDef[]
): CalcItem {
  const maxAddValue = maxAdd(alloc, capCoef, cumBefore, step)
  const lo = minAdd(step, maxAddValue)
  const add = snapAdd(rawAdd, lo, maxAddValue, step)
  const cum = cumBefore + add
  const target = alloc + cum
  const q = qOf(cum, firstGate)
  const tier = tierOf(q, tiers)
  const nextAdd = Math.min(add + step, maxAddValue)
  const nextQ = qOf(cumBefore + nextAdd, firstGate)
  const gain =
    nextAdd > add ? round(scoreFull(tierOf(nextQ, tiers), alloc + cumBefore + nextAdd, alloc) - scoreFull(tier, target, alloc), 4) : 0
  return {
    alloc,
    cumBefore,
    add,
    cum,
    target,
    q,
    tier,
    minAdd: lo,
    maxAdd: maxAddValue,
    steps: step > 0 ? add / step : 0,
    scoreFull: scoreFull(tier, target, alloc),
    scoreOnly: scoreOnlyAlloc(tier),
    gainPerStep: gain,
    gateOk: gateOk(add, gate),
    atMax: add >= maxAddValue,
  }
}

/** 三项加权总分（权重按总和归一，默认等权） */
export function totalScore(items: { score: number; weight: number }[]): number {
  const wSum = items.reduce((s, x) => s + (x.weight > 0 ? x.weight : 1), 0) || 1
  return round(items.reduce((s, x) => s + x.score * (x.weight > 0 ? x.weight : 1), 0) / wSum, 2)
}
