import { post } from '@/utils/request'
import type { LoginVO } from './types'

export interface LoginReq {
  username: string
  password: string
}

/** 账号密码登录 */
export function login(username: string, password: string) {
  return post<LoginVO>('/api/auth/login', { username, password } as LoginReq, {
    noAuthRetry: true,
    silent: true,
  })
}

/** 修改当前账号密码 */
export function changePassword(oldPassword: string, newPassword: string) {
  return post<void>('/api/auth/password', { oldPassword, newPassword }, { silent: true })
}