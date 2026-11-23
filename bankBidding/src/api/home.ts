import { get } from '@/utils/request'
import type { HomeVO } from './types'

export function getHomeSummary() {
  return get<HomeVO>('/api/home/summary')
}