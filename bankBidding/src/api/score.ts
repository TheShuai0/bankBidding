import { get } from '@/utils/request'
import type { MyScoreVO } from './types'

export function getMyScore() {
  return get<MyScoreVO>('/api/score/mine')
}