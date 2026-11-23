import { get } from '@/utils/request'
import { cached } from '@/utils/cache'
import type { AllocVO, ClassVO, GateVO, MetricVO, SeasonVO, TierVO } from './types'

/** 配置类数据缓存时长：公网单次请求约 0.5s，靠缓存把重复请求降到 0 */
const TTL = {
  gates: 60 * 1000,
  tiers: 10 * 60 * 1000,
  metrics: 10 * 60 * 1000,
  classes: 10 * 60 * 1000,
}

export function getSeason() {
  return get<SeasonVO>('/api/season/current')
}

export function getMetrics() {
  return cached<MetricVO[]>('season:metrics', TTL.metrics, () => get<MetricVO[]>('/api/season/metrics'), true)
}

export function getTiers(opts?: { silent?: boolean }) {
  return cached<TierVO[]>('season:tiers', TTL.tiers, () => get<TierVO[]>('/api/season/tiers', undefined, opts), true)
}

export function getGates(opts?: { silent?: boolean }) {
  return cached<GateVO[]>('season:gates', TTL.gates, () => get<GateVO[]>('/api/season/gates', undefined, opts), true)
}

export function getMyAlloc() {
  return get<AllocVO>('/api/season/alloc-targets')
}

export function getClasses() {
  return cached<ClassVO[]>('season:classes', TTL.classes, () => get<ClassVO[]>('/api/season/classes'), true)
}