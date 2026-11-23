import { get } from '@/utils/request'
import type { RankVO } from './types'

export function getRank(metric?: string, roundNo?: number) {
  return get<RankVO>('/api/rank', {
    metric: metric && metric !== 'all' ? metric : undefined,
    roundNo: roundNo || undefined,
  })
}