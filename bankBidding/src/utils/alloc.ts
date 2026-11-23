/**
 * 分配目标金额的取整口径：按当轮步长「向上取整」。
 *   ceilToStep(1200, 500) → 1500
 *   ceilToStep(1900, 200) → 2000
 *   ceilToStep(1500, 500) → 1500（已是整数倍，不变）
 *   ceilToStep(0, 200)    → 0
 */
export function ceilToStep(value: number | string, step: number | string): number {
  const rawStep = Number(step)
  const s = Number.isFinite(rawStep) && rawStep > 0 ? rawStep : 1000
  const n = Number(value)
  if (!Number.isFinite(n) || n <= 0) return 0
  return Math.ceil(n / s) * s
}