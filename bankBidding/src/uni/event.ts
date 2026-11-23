/** 统一取输入值：原生 input 用 target.value，slider 组件用 detail.value */
export function inputValue(e: any): any {
  if (e === null || e === undefined) return ''
  if (e.detail && typeof e.detail === 'object' && 'value' in e.detail) return e.detail.value
  if (e.target && 'value' in e.target) return e.target.value
  return e.value !== undefined ? e.value : ''
}