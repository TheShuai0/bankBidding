import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { login as apiLogin } from '@/api/auth'
import { clearToken, getToken, setToken } from '@/utils/request'
import { PERM_KEY, USER_KEY } from '@/utils/keys'
import type { Role, UserInfo } from '@/api/types'

function readJson<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key)
    return raw ? (JSON.parse(raw) as T) : fallback
  } catch (e) {
    return fallback
  }
}

export const useUserStore = defineStore('user', () => {
  const userInfo = ref<UserInfo | null>(readJson<UserInfo | null>(USER_KEY, null))
  const permissions = ref<string[]>(readJson<string[]>(PERM_KEY, []))

  const isLogin = computed(() => !!userInfo.value && !!getToken())
  const role = computed<Role | ''>(() => (userInfo.value?.role as Role) || '')
  const isHq = computed(() => role.value === 'HQ_ADMIN')
  const canConfig = computed(() => role.value === 'HQ_ADMIN')
  const canSubmit = computed(() => role.value === 'BRANCH_BIDDER')
  const orgName = computed(() => userInfo.value?.orgName || '总行本部')
  const roleName = computed(() => userInfo.value?.roleName || '')
  const nickname = computed(() => userInfo.value?.name || '')
  const hasPerm = (p: string) => permissions.value.indexOf(p) >= 0

  async function login(username: string, password: string) {
    const data = await apiLogin(username, password)
    setToken(data.token)
    userInfo.value = data.userInfo
    permissions.value = data.permissions || []
    localStorage.setItem(USER_KEY, JSON.stringify(data.userInfo))
    localStorage.setItem(PERM_KEY, JSON.stringify(data.permissions || []))
  }

  function logout() {
    clearToken()
    userInfo.value = null
    permissions.value = []
    localStorage.removeItem(USER_KEY)
    localStorage.removeItem(PERM_KEY)
  }

  return {
    userInfo,
    permissions,
    nickname,
    isLogin,
    role,
    isHq,
    canConfig,
    canSubmit,
    orgName,
    roleName,
    hasPerm,
    login,
    logout,
  }
})