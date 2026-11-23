import { describe, expect, it } from 'vitest'
import {
  calcItem,
  coefOf,
  gateOk,
  maxAdd,
  minAdd,
  qOf,
  scoreFull,
  scoreOf,
  scoreOnlyAlloc,
  snapAdd,
  tierOf,
  type TierDef,
} from './bidEngine'

/**
 * 与后端 BidEngineTest 使用同一组数字。
 * 前端只做展示与试算，最终以服务端复算为准；两边差异 > 0.05 视为缺陷。
 */

const FIRST_GATE = 4000
const STEP = 500

const TIERS: TierDef[] = [
  { code: 'P1', name: '保底', minQ: 0, maxQ: 1, baseScore: 100, coefHit: 1, coefBase: 0.85, coefBelow: 0.6, tagClass: 'gray' },
  { code: 'P2', name: '进阶', minQ: 1, maxQ: 1.5, baseScore: 115, coefHit: 1, coefBase: 0.85, coefBelow: 0.6, tagClass: 'blue' },
  { code: 'P3', name: '挑战', minQ: 1.5, maxQ: 2, baseScore: 135, coefHit: 1, coefBase: 0.85, coefBelow: 0.6, tagClass: 'deep' },
  { code: 'P4', name: '卓越', minQ: 2, maxQ: null, baseScore: 160, coefHit: 1, coefBase: 0.85, coefBelow: 0.6, tagClass: 'red' },
]

describe('Q 值与档位', () => {
  it('Q = 累计 ÷ 本类首轮门槛，4 位小数', () => {
    expect(qOf(4000, FIRST_GATE)).toBe(1)
    expect(qOf(6000, FIRST_GATE)).toBe(1.5)
    expect(qOf(9000, FIRST_GATE)).toBe(2.25)
    expect(qOf(5000, 0)).toBe(0)
  })

  it('档位按 minQ 降序命中', () => {
    expect(tierOf(0.99, TIERS).name).toBe('保底')
    expect(tierOf(1, TIERS).name).toBe('进阶')
    expect(tierOf(1.5, TIERS).name).toBe('挑战')
    expect(tierOf(2, TIERS).name).toBe('卓越')
    expect(tierOf(3, TIERS).name).toBe('卓越')
  })
})

describe('累计上限与步长吸附', () => {
  it('maxAdd 固定 12 步（与分配目标无关）', () => {
    expect(maxAdd(12000, 1, 4000, STEP)).toBe(500000)
    expect(maxAdd(12000, 1, 11800, STEP)).toBe(500000)
    expect(maxAdd(12000, 1.5, 4000, STEP)).toBe(500000)
    expect(minAdd(STEP, 0)).toBe(0)
    expect(minAdd(STEP, 6000)).toBe(0)
  })

  it('snapAdd 吸附到最近倍数并夹紧', () => {
    expect(snapAdd(2300, 500, 8000, STEP)).toBe(2500)
    expect(snapAdd(2200, 500, 8000, STEP)).toBe(2000)
    expect(snapAdd(100, 500, 8000, STEP)).toBe(500)
    expect(snapAdd(99000, 500, 8000, STEP)).toBe(8000)
  })
})

describe('晋级与兑现系数', () => {
  it('gateOk：未达门槛为 false，终轮恒 true', () => {
    expect(gateOk(1500, 1500)).toBe(true)
    expect(gateOk(1000, 1500)).toBe(false)
    expect(gateOk(0, null)).toBe(true)
  })

  it('coefOf 三档', () => {
    const t = TIERS[2]
    expect(coefOf(t, 18000, 18000, 12000)).toBe(1)
    expect(coefOf(t, 15000, 18000, 12000)).toBe(0.85)
    expect(coefOf(t, 11000, 18000, 12000)).toBe(0.6)
  })
})

describe('得分', () => {
  it('基本分 × 实绩/alloc × 系数', () => {
    const t = TIERS[2]
    expect(scoreOf(t, 12000, 18000, 18000)).toBe(202.5)
    expect(scoreOf(t, 12000, 18000, 15000)).toBe(143.4375)
    expect(scoreOf(t, 12000, 18000, 11000)).toBe(74.25)
    expect(scoreFull(t, 18000, 12000)).toBe(202.5)
    expect(scoreOnlyAlloc(t)).toBe(114.75)
  })
})

describe('试算卡', () => {
  it('alloc 12,000、已投 4,000、拟投 5,000', () => {
    const c = calcItem(12000, 1, 4000, 5000, STEP, 1500, FIRST_GATE, TIERS)
    expect(c.add).toBe(5000)
    expect(c.cum).toBe(9000)
    expect(c.target).toBe(21000)
    expect(c.q).toBe(2.25)
    expect(c.tier.name).toBe('卓越')
    expect(c.steps).toBe(10)
    expect(c.scoreFull).toBe(280)
    expect(c.scoreOnly).toBe(136)
    expect(c.gateOk).toBe(true)
    expect(c.atMax).toBe(false)
  })

  it('未达门槛仍出结果', () => {
    const c = calcItem(12000, 1, 0, 1000, STEP, 1500, FIRST_GATE, TIERS)
    expect(c.gateOk).toBe(false)
    expect(c.tier.name).toBe('保底')
  })

  it('单轮 12 步上限：即使已投很多也能继续加投', () => {
    const c = calcItem(12000, 1, 12000, 5000, STEP, 1500, FIRST_GATE, TIERS)
    expect(c.maxAdd).toBe(500000)
    expect(c.add).toBe(5000)
    expect(c.atMax).toBe(false)
  })
})