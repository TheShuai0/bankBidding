import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { TOKEN_KEY, USER_KEY } from '@/utils/keys'

function roleOf(): string {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || '{}').role || ''
  } catch (e) {
    return ''
  }
}

/** 总行（管理端）不设工作台：登录/根路径直接落管理台 */
export function homeOf(role: string): string {
  return role === 'HQ_ADMIN' ? '/console' : '/bid'
}

const routes: RouteRecordRaw[] = [
  { path: '/login', name: 'login', component: () => import('@/views/Login.vue'), meta: { public: true } },
  {
    path: '/',
    name: 'home',
    component: () => import('@/views/Home.vue'),
    meta: { tab: true, roles: ['BRANCH_BIDDER'] },
  },
  {
    path: '/bid',
    name: 'bid',
    component: () => import('@/views/Bid.vue'),
    meta: { tab: true, roles: ['BRANCH_BIDDER'] },
  },
  { path: '/rank', name: 'rank', component: () => import('@/views/Rank.vue'), meta: { tab: true, roles: ['HQ_ADMIN'] } },
  { path: '/mine', name: 'mine', component: () => import('@/views/Mine.vue'), meta: { tab: true } },
  {
    path: '/hq',
    name: 'hq',
    component: () => import('@/views/Hq.vue'),
    meta: { tab: true, roles: ['HQ_ADMIN'] },
  },
  {
    path: '/console/:section?',
    name: 'console',
    component: () => import('@/views/Console.vue'),
    meta: { desktop: true, roles: ['HQ_ADMIN'] },
  },
  {
    path: '/admin',
    name: 'admin',
    component: () => import('@/views/Admin.vue'),
    meta: { desktop: true, roles: ['HQ_ADMIN'] },
  },
  { path: '/:pathMatch(.*)*', redirect: '/' },
]

const router = createRouter({
  // 部署在 /bankBidding/ 下，路由也带前缀
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach((to) => {
  const token = localStorage.getItem(TOKEN_KEY)
  const role = roleOf()
  const home = homeOf(role)

  if (to.meta.public) {
    return token ? { path: home } : true
  }
  if (!token) {
    return { path: '/login', query: to.fullPath === home ? {} : { redirect: to.fullPath } }
  }
  // 管理端没有工作台；支行也不再有工作台，统一落业务首页
  if (to.path === '/' && home !== '/') return { path: home }
  // 总行账号一律走桌面管理端：个人页 / 看板等移动端页面重定向到管理端对应模块
  if (role === 'HQ_ADMIN' && to.path === '/mine') return { path: '/console/mine' }
  if (role === 'HQ_ADMIN' && to.path === '/hq') return { path: '/console' }
  const roles = to.meta.roles as string[] | undefined
  if (roles && roles.length && roles.indexOf(role) < 0) return { path: home }
  return true
})

export default router
