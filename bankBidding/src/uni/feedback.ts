import { reactive } from 'vue'

/** 轻提示（替代 uni.showToast / showLoading） */
export const toast = reactive({
  visible: false,
  title: '',
  icon: 'none' as 'none' | 'success' | 'loading',
  timer: 0 as any,
})

export function showToast(o: any) {
  clearTimeout(toast.timer)
  toast.title = o?.title || ''
  toast.icon = o?.icon || 'none'
  toast.visible = true
  toast.timer = setTimeout(() => {
    toast.visible = false
  }, o?.duration || 1800)
}

export function hideToast() {
  clearTimeout(toast.timer)
  toast.visible = false
}

export function showLoading(o: any) {
  clearTimeout(toast.timer)
  toast.title = o?.title || '加载中'
  toast.icon = 'loading'
  toast.visible = true
}

export function hideLoading() {
  clearTimeout(toast.timer)
  toast.visible = false
}

/** 确认框 / 输入框 / 动作面板共用一个宿主组件 */
export const dialog = reactive({
  visible: false,
  kind: 'modal' as 'modal' | 'sheet',
  title: '',
  content: '',
  confirmText: '确定',
  cancelText: '取消',
  showCancel: true,
  editable: false,
  placeholder: '',
  value: '',
  items: [] as string[],
})

let pending: ((v: any) => void) | null = null

function open(o: any, kind: 'modal' | 'sheet') {
  return new Promise<any>((resolve) => {
    pending = resolve
    Object.assign(dialog, {
      visible: true,
      kind,
      title: o?.title || '',
      content: o?.content || '',
      confirmText: o?.confirmText || '确定',
      cancelText: o?.cancelText || '取消',
      showCancel: o?.showCancel !== false,
      editable: !!o?.editable,
      placeholder: o?.placeholderText || '请输入',
      value: o?.editable ? o?.content || '' : '',
      items: o?.itemList || [],
    })
  })
}

export function resolveDialog(payload: any) {
  dialog.visible = false
  const r = pending
  pending = null
  if (r) r(payload)
}

/** 同时支持 await uni.showModal() 与 { success } 回调两种写法 */
export function showModal(o: any) {
  const p = open(o, 'modal')
  if (o && typeof o.success === 'function') p.then((v) => o.success(v))
  if (o && typeof o.fail === 'function') p.catch((e) => o.fail(e))
  return p
}

export function showActionSheet(o: any) {
  const p = open(o, 'sheet')
  p.then((v: any) => {
    if (v && v.tapIndex >= 0) {
      if (o && typeof o.success === 'function') o.success({ tapIndex: v.tapIndex })
    } else if (o && typeof o.fail === 'function') {
      o.fail({ errMsg: 'cancel' })
    }
  })
  return p
}