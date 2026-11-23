import { del, get, post, put } from '@/utils/request'
import type {
  AdminGateAmount,
  AdminRound,
  AdminSeason,
  AdminTier,
  AllocMatrix,
  ClassMatrix,
  OrgItem,
  OrgOption,
  PerfMeta,
  PerfRow,
  SeasonScoreVO,
} from './types'

// ==================== 赛季 ====================
export function listSeasons() {
  return get<AdminSeason[]>('/api/admin/seasons')
}

export function getSeasonDetail(id: string | number) {
  return get<AdminSeason>(`/api/admin/seasons/${id}`)
}

export function createSeason(body: { code?: string; name: string; startDate?: string; endDate?: string }) {
  return post<AdminSeason>('/api/admin/seasons', body, { silent: true })
}

export function updateSeason(id: string | number, body: { name?: string; startDate?: string; endDate?: string }) {
  return put<AdminSeason>(`/api/admin/seasons/${id}`, body, { silent: true })
}

export function deleteSeason(id: string | number) {
  return del<void>(`/api/admin/seasons/${id}`, { silent: true })
}

export function publishSeason(id: string | number) {
  return post<AdminSeason>(`/api/admin/seasons/${id}/publish`, {}, { silent: true })
}

export function finishSeason(id: string | number) {
  return post<AdminSeason>(`/api/admin/seasons/${id}/finish`, {}, { silent: true })
}

// ==================== 轮次 ====================
export function listRounds(seasonId: string | number) {
  return get<AdminRound[]>(`/api/admin/seasons/${seasonId}/rounds`)
}

export function createRound(
  seasonId: string | number,
  body: {
    roundNo?: number
    name?: string
    stepValue?: number
    gateA?: number | null
    gateB?: number | null
    gateC?: number | null
    capCoef?: number | null
    startTime?: string
    deadlineAt?: string
  }
) {
  return post<AdminRound>(`/api/admin/seasons/${seasonId}/rounds`, body, { silent: true })
}

export function updateRound(seasonId: string | number, roundNo: number, body: Record<string, any>) {
  return put<AdminRound>(`/api/admin/seasons/${seasonId}/rounds/${roundNo}`, body, { silent: true })
}

export function deleteRound(seasonId: string | number, roundNo: number) {
  return del<void>(`/api/admin/seasons/${seasonId}/rounds/${roundNo}`, { silent: true })
}

export function openRound(seasonId: string | number, roundNo: number) {
  return post<AdminRound>(`/api/admin/seasons/${seasonId}/rounds/${roundNo}/open`, {}, { silent: true })
}

export function closeRound(seasonId: string | number, roundNo: number) {
  return post<AdminRound>(`/api/admin/seasons/${seasonId}/rounds/${roundNo}/close`, {}, { silent: true })
}

// ==================== 参与行社 ====================
export function getOrgOptions(seasonId: string | number) {
  return get<OrgOption[]>(`/api/admin/seasons/${seasonId}/orgs`)
}

export function saveOrgOptions(seasonId: string | number, orgIds: number[]) {
  return put<OrgOption[]>(`/api/admin/seasons/${seasonId}/orgs`, { orgIds }, { silent: true })
}

// ==================== 目标分配（按轮次） ====================
function roundQuery(roundNo?: number) {
  return roundNo ? `?roundNo=${roundNo}` : ''
}

export function getAllocMatrix(seasonId: string | number, roundNo?: number) {
  return get<AllocMatrix>(`/api/admin/seasons/${seasonId}/alloc-targets${roundQuery(roundNo)}`)
}

export function saveAllocMatrix(
  seasonId: string | number,
  rows: { orgId: number; capCoef?: number | null; alloc: Record<string, number> }[],
  issue = false,
  roundNo?: number
) {
  return put<AllocMatrix>(`/api/admin/seasons/${seasonId}/alloc-targets${roundQuery(roundNo)}`, { rows, issue }, {
    silent: true,
  })
}

export function withdrawAlloc(seasonId: string | number, orgId: number, reason: string, roundNo?: number) {
  return post<AllocMatrix>(
    `/api/admin/seasons/${seasonId}/alloc-targets/withdraw${roundQuery(roundNo)}`,
    { orgId, reason },
    { silent: true }
  )
}

// ==================== 门槛与类别 ====================
export function getGates(seasonId: string | number) {
  return get<AdminRound[]>(`/api/admin/seasons/${seasonId}/gates`)
}

export function saveGates(
  seasonId: string | number,
  rounds: {
    roundNo: number
    stepValue: number
    gateA: number | null
    gateB: number | null
    gateC: number | null
    capCoef?: number | null
  }[],
  confirmed = false
) {
  return put<AdminRound[]>(`/api/admin/seasons/${seasonId}/gates`, { rounds, confirmed }, { silent: true })
}

// ==================== 项目（指标）配置：数量可配、名称可改、无简称 ====================
export interface AdminMetric {
  id: string | number
  code: string
  name: string
  color: string
  sort: number
}

export function listMetrics(seasonId: string | number) {
  return get<AdminMetric[]>(`/api/admin/seasons/${seasonId}/metrics`)
}

export function saveMetrics(seasonId: string | number, items: { code: string; name: string }[]) {
  return put<AdminMetric[]>(`/api/admin/seasons/${seasonId}/metrics`, items, { silent: true })
}

/** 新增项目：编码由后端生成（M4、M5…） */
export function createMetric(seasonId: string | number, payload: { name: string; color?: string }) {
  return post<AdminMetric[]>(`/api/admin/seasons/${seasonId}/metrics`, payload, { silent: true })
}

/** 删除项目：已有分配目标或竞标数据的项目会被后端拒绝 */
export function deleteMetric(seasonId: string | number, code: string) {
  return del<AdminMetric[]>(`/api/admin/seasons/${seasonId}/metrics/${code}`, { silent: true })
}

// ==================== 数据统计（桌面端） ====================
export interface StatsMetric { code: string; name: string }
/** 大屏右侧「赛季汇总」：多赛季激励费用按 A/B/C 三类行归集 */
export interface FeeSummarySeason {
  seasonId: string
  seasonName: string
  a: number
  b: number
  c: number
  total: number
}
export interface FeeSummaryOrg {
  orgId: string
  orgName: string
  orgClass: string
  bidTotal: number
  feeTotal: number
  cells: Array<{ seasonId: string; seasonName: string; bid: number; fee: number }>
}
export interface FeeSummary {
  seasons: FeeSummarySeason[]
  total: { a: number; b: number; c: number; total: number }
  orgs: FeeSummaryOrg[]
}
export function getFeeSummary(seasonIds: Array<string | number>) {
  return get<FeeSummary>('/api/admin/fee-summary', { seasonIds: seasonIds.join(',') })
}
export interface StatsRow {
  orgId: string
  orgName: string
  orgClass: string
  className: string
  values: number[]
  total: number
  advanced: boolean | null
  /** 激励费用表：截至本轮的累计费用（元），其它表为 null */
  feeCum: number | null
  /** 激励费用表：本轮最早提交时间（并列排序用），其它表为 null */
  submitTime: string | null
  notAdvanced?: boolean[] | null
}
export interface StatsTable {
  seasonId: string
  seasonName: string
  roundNo: number
  roundName: string | null
  type: string
  metrics: StatsMetric[]
  rows: StatsRow[]
}
export interface FeeItem { roundNo: number; metricCode: string; amount: number }

export function getStats(seasonId: string | number, roundNo: number, type: string) {
  return get<StatsTable>(`/api/admin/seasons/${seasonId}/stats?roundNo=${roundNo}&type=${type}`)
}

export function listIncentiveFees(seasonId: string | number) {
  return get<FeeItem[]>(`/api/admin/seasons/${seasonId}/incentive-fees`)
}

export function saveIncentiveFees(seasonId: string | number, items: FeeItem[]) {
  return put<FeeItem[]>(`/api/admin/seasons/${seasonId}/incentive-fees`, { items }, { silent: true })
}

// ==================== 晋级门槛（万元） ====================
export function listGateAmounts(seasonId: string | number) {
  return get<AdminGateAmount[]>(`/api/admin/seasons/${seasonId}/gate-amounts`)
}

export function saveGateAmounts(seasonId: string | number, items: AdminGateAmount[]) {
  return put<AdminGateAmount[]>(`/api/admin/seasons/${seasonId}/gate-amounts`, { items }, { silent: true })
}

// ==================== 档位与分数 ====================
export function listTiers(seasonId: string | number) {
  return get<AdminTier[]>(`/api/admin/seasons/${seasonId}/tiers`)
}

export function saveTiers(seasonId: string | number, items: AdminTier[]) {
  return put<AdminTier[]>(`/api/admin/seasons/${seasonId}/tiers`, { items }, { silent: true })
}

export function getClassMatrix(seasonId: string | number) {
  return get<ClassMatrix>(`/api/admin/seasons/${seasonId}/classes`)
}

export function saveClassMatrix(seasonId: string | number, items: { orgId: number; orgClass: string }[]) {
  return put<ClassMatrix>(`/api/admin/seasons/${seasonId}/classes`, { items }, { silent: true })
}

// ==================== 实绩与计分 ====================
export function getPerf(seasonId: string | number) {
  return get<PerfRow[]>(`/api/admin/seasons/${seasonId}/perf`)
}

export function getPerfMeta(seasonId: string | number) {
  return get<PerfMeta>(`/api/admin/seasons/${seasonId}/perf/meta`)
}

export function savePerf(seasonId: string | number, rows: { orgId: string; actual: Record<string, number> }[]) {
  return put<PerfRow[]>(`/api/admin/seasons/${seasonId}/perf`, { rows }, { silent: true })
}

export function getSeasonScore(seasonId: string | number) {
  return get<SeasonScoreVO>(`/api/admin/seasons/${seasonId}/score`)
}

export function generateScore(seasonId: string | number) {
  return post<SeasonScoreVO>(`/api/admin/seasons/${seasonId}/score/generate`, {}, { silent: true })
}

export function publishScore(seasonId: string | number) {
  return post<SeasonScoreVO>(`/api/admin/seasons/${seasonId}/score/publish`, {}, { silent: true })
}

export function withdrawScore(seasonId: string | number) {
  return post<SeasonScoreVO>(`/api/admin/seasons/${seasonId}/score/withdraw`, {}, { silent: true })
}

// ==================== 行社档案 ====================
export function listOrgs() {
  return get<OrgItem[]>('/api/admin/orgs')
}

export function createOrg(body: Record<string, any>) {
  return post<OrgItem>('/api/admin/orgs', body, { silent: true })
}

export function updateOrg(id: number, body: Record<string, any>) {
  return put<OrgItem>(`/api/admin/orgs/${id}`, body, { silent: true })
}

export function deleteOrg(id: number) {
  return del<void>(`/api/admin/orgs/${id}`, { silent: true })
}