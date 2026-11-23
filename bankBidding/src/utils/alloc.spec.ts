import { describe, expect, it } from 'vitest'
import { ceilToStep } from './alloc'

describe('分配目标按当轮步长向上取整', () => {
  it('第一轮步长 1000：不足 1000 的部分进到下一个 1000', () => {
    expect(ceilToStep(1200, 1000)).toBe(2000)
    expect(ceilToStep(1000, 1000)).toBe(1000)
    expect(ceilToStep(1, 1000)).toBe(1000)
  })

  it('第二轮步长 500：1200 → 1500', () => {
    expect(ceilToStep(1200, 500)).toBe(1500)
    expect(ceilToStep(1500, 500)).toBe(1500)
    expect(ceilToStep(1501, 500)).toBe(2000)
  })

  it('第三轮步长 300：1900 → 2100', () => {
    expect(ceilToStep(1900, 300)).toBe(2100)
    expect(ceilToStep(1800, 300)).toBe(1800)
    expect(ceilToStep(1, 300)).toBe(300)
  })

  it('0 / 空 / 非法步长兜底', () => {
    expect(ceilToStep(0, 300)).toBe(0)
    expect(ceilToStep('', 500)).toBe(0)
    expect(ceilToStep(1200, 0)).toBe(2000) // 步长非法时按 1000
    expect(ceilToStep('1200', '500')).toBe(1500)
  })
})