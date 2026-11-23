import { describe, expect, it } from 'vitest'
import { fmtDate, fmtDateTime, fmtFullTime } from './format'

describe('时间格式统一为 yyyy-MM-dd HH:mm:ss', () => {
  it('ISO 带时区', () => {
    expect(fmtDateTime('2026-11-16T16:06:47+08:00')).toBe('2026-11-16 16:06:47')
  })

  it('带空格的朴素时间也能解析', () => {
    expect(fmtDateTime('2026-01-01 09:05:03')).toBe('2026-01-01 09:05:03')
  })

  it('秒不丢：整点补零', () => {
    expect(fmtDateTime('2026-03-08T05:00:00+08:00')).toBe('2026-03-08 05:00:00')
  })

  it('空值给占位符', () => {
    expect(fmtDateTime(null)).toBe('--')
    expect(fmtDateTime('not-a-date')).toBe('--')
  })

  it('fmtFullTime 与 fmtDateTime 同格式', () => {
    expect(fmtFullTime('2026-11-16T16:06:47+08:00')).toBe('2026-11-16 16:06:47')
  })

  it('纯日期字段用 yyyy-MM-dd', () => {
    expect(fmtDate('2026-01-01')).toBe('2026-01-01')
  })
})