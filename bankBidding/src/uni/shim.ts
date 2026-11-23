import router from '@/router'
import {
  hideLoading,
  hideToast,
  resolveDialog,
  showActionSheet,
  showLoading,
  showModal,
  showToast,
} from './feedback'

/** 小程序页面路径 → Web 路由 */
const ROUTES: Record<string, string> = {
  '/pages/login/index': '/login',
  '/pages/home/index': '/',
  '/pages/bid/index': '/bid',
  '/pages/rank/index': '/rank',
  '/pages/mine/index': '/mine',
  '/pages/hq/index': '/hq',
  '/pages/admin/index': '/admin',
}

function toLocation(url: string) {
  const raw = String(url || '')
  const cut = raw.indexOf('?')
  const rawPath = cut >= 0 ? raw.slice(0, cut) : raw
  const rawQuery = cut >= 0 ? raw.slice(cut + 1) : ''
  const path = ROUTES[rawPath] || rawPath || '/'
  const query: Record<string, string> = {}
  rawQuery
    .split('&')
    .filter(Boolean)
    .forEach((pair) => {
      const [k, v = ''] = pair.split('=')
      query[decodeURIComponent(k)] = decodeURIComponent(v)
    })
  return { path, query }
}

const storage = {
  getStorageSync(key: string) {
    try {
      return localStorage.getItem(key) || ''
    } catch (e) {
      return ''
    }
  },
  setStorageSync(key: string, value: any) {
    try {
      localStorage.setItem(key, typeof value === 'string' ? value : JSON.stringify(value))
    } catch (e) {
      /* 忽略隐私模式写入失败 */
    }
  },
  removeStorageSync(key: string) {
    try {
      localStorage.removeItem(key)
    } catch (e) {
      /* ignore */
    }
  },
}

const shim = {
  ...storage,
  showToast,
  hideToast,
  showLoading,
  hideLoading,
  showModal,
  showActionSheet,
  hideActionSheet() {
    resolveDialog({ errMsg: 'cancel', tapIndex: -1 })
  },
  navigateTo(o: any) {
    router.push(toLocation(o?.url))
  },
  redirectTo(o: any) {
    router.replace(toLocation(o?.url))
  },
  reLaunch(o: any) {
    router.replace(toLocation(o?.url))
  },
  switchTab(o: any) {
    router.push(toLocation(o?.url))
  },
  navigateBack(o: any) {
    const delta = (o && o.delta) || 1
    if (window.history.length > delta) router.back()
    else router.replace('/')
  },
  setTabBarItem() {
    /* Web 端底部导航由 TabBar 组件渲染 */
  },
  stopPullDownRefresh() {
    /* noop */
  },
  pageScrollTo() {
    /* noop */
  },
  getSystemInfoSync() {
    return {
      windowWidth: window.innerWidth,
      windowHeight: window.innerHeight,
      pixelRatio: window.devicePixelRatio || 2,
      platform: 'web',
    }
  },
}

;(globalThis as any).uni = shim
export default shim