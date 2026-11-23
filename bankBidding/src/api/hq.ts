import { get, post } from '@/utils/request'
import type {
  AuditItem,
  AuditReq,
  OverviewVO,
  PageResult,
  PublicRound,
} from './types'

export function getAudits(roundNo: number, status?: string, page = 1, size = 30) {
  return get<PageResult<AuditItem>>('/api/hq/audits', { roundNo, status, page, size })
}

export function passAudit(req: AuditReq) {
  return post<void>('/api/hq/audits/pass', req, { silent: true })
}

export function rejectAudit(req: AuditReq) {
  return post<void>('/api/hq/audits/reject', req, { silent: true })
}

export function getPublicRound(roundNo: number) {
  return get<PublicRound>('/api/hq/publics', { roundNo })
}

export function publishRound(roundNo: number) {
  return post<PublicRound>(`/api/hq/publics/publish?roundNo=${roundNo}`, {}, { silent: true })
}

export function cancelPublic(roundNo: number, reason: string) {
  return post<PublicRound>('/api/hq/publics/cancel', { roundNo, reason }, { silent: true })
}

export function getOverview(roundNo?: number) {
  return get<OverviewVO>('/api/hq/overview', { roundNo })
}