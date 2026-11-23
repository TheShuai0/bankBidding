import { get, post } from '@/utils/request'
import type { BidPanelVO, HistoryVO, SubmitReq, SubmitVO } from './types'

export function getBidPanel(roundNo?: number) {
  return get<BidPanelVO>('/api/bids/panel', roundNo ? { roundNo } : undefined)
}

export function getBidPanels() {
  return get<BidPanelVO[]>('/api/bids/panels')
}
export function saveDraft(req: SubmitReq) {
  return post<SubmitVO>('/api/bids/draft', req, { silent: true })
}

export function submitBid(req: SubmitReq) {
  return post<SubmitVO>('/api/bids/submit', req, { silent: true })
}

/** 撤回本轮申报（撤回后可修改重报；仅限本轮仍可申报） */
export function withdrawBid(roundNo: number) {
  return post<SubmitVO>(`/api/bids/withdraw?roundNo=${roundNo}`, {}, { silent: true })
}

export function getHistory() {
  return get<HistoryVO>('/api/bids/history')
}