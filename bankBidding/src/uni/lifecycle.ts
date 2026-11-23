import { onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'

/** uni 的 onLoad(query) → Web 路由 query（挂载时执行一次） */
export function onLoad(cb: (query: Record<string, any>) => void) {
  const route = useRoute()
  onMounted(() => cb(route.query as Record<string, any>))
}

/** uni 的 onShow → 首次挂载 + 页面重新可见时执行 */
export function onShow(cb: () => void) {
  onMounted(() => cb())
  if (typeof document !== 'undefined') {
    const handler = () => {
      if (document.visibilityState === 'visible') cb()
    }
    document.addEventListener('visibilitychange', handler)
    onUnmounted(() => document.removeEventListener('visibilitychange', handler))
  }
}

/** Web 端没有下拉刷新，保留空实现让页面代码原样编译 */
export function onPullDownRefresh(_cb?: () => void) {
  /* noop */
}

export function onReachBottom(_cb?: () => void) {
  /* noop */
}

export function onLaunch(cb: () => void) {
  cb()
}

export function onError(_cb?: (e: any) => void) {
  /* noop */
}