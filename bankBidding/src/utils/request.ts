import { ErrorCode, SILENT_CODES } from '@/constants/errorCode'
import type { ApiResult } from '@/api/types'
import { TOKEN_KEY } from './keys'

// 与 vite base 一致：/bankBidding；接口路径 = /bankBidding/api/**
const BASE = (import.meta.env.VITE_API_BASE || import.meta.env.BASE_URL || '/').replace(/\/+$/, '')

export class BizError extends Error {
  readonly code: number
  constructor(code: number, message: string) {
    super(message)
    this.name = 'BizError'
    this.code = code
  }
}

export class AuthError extends Error {
  constructor(message = '登录已失效，请重新登录') {
    super(message)
    this.name = 'AuthError'
  }
}

export function getToken(): string {
  try {
    return localStorage.getItem(TOKEN_KEY) || ''
  } catch (e) {
    return ''
  }
}

export function setToken(token: string) {
  localStorage.setItem(TOKEN_KEY, token)
}

export function clearToken() {
  localStorage.removeItem(TOKEN_KEY)
}

type Method = 'GET' | 'POST' | 'PUT' | 'DELETE'

interface RequestOptions {
  silent?: boolean
  noAuthRetry?: boolean
}

function redirectLogin() {
  clearToken()
  if (location.pathname !== '/login') {
    location.href = (import.meta.env.BASE_URL || '/') + 'login'
  }
}

async function raw<T>(method: Method, url: string, data: any, token: string): Promise<ApiResult<T>> {
  const headers: Record<string, string> = { 'Content-Type': 'application/json' }
  if (token) headers.Authorization = `Bearer ${token}`

  let res: Response
  try {
    // GET 统一禁用缓存：大屏每秒轮询必须拿到最新数据
    const isGet = method === 'GET' || method === 'DELETE'
    const finalUrl = isGet
      ? BASE + url + (url.includes('?') ? '&' : '?') + '_t=' + Date.now()
      : BASE + url
    res = await fetch(finalUrl, {
      method,
      headers: { ...headers, 'Cache-Control': 'no-cache', Pragma: 'no-cache' },
      cache: 'no-store',
      body: isGet ? undefined : JSON.stringify(data || {}),
    })
  } catch (e) {
    throw new Error('网络异常，请检查网络或后端服务是否已启动')
  }

  let body: any = null
  try {
    body = await res.json()
  } catch (e) {
    body = null
  }
  if (!body || typeof body.code !== 'number') {
    throw new Error(res.status === 502 || res.status === 504 ? '服务暂不可用，请稍后重试' : `服务异常(${res.status})`)
  }
  return body as ApiResult<T>
}

async function request<T>(method: Method, url: string, data?: any, opts: RequestOptions = {}): Promise<T> {
  const body = await raw<T>(method, url, data, getToken())

  if (body.code === ErrorCode.OK) return body.data as T

  if (body.code === ErrorCode.UNAUTHORIZED) {
    if (!opts.noAuthRetry) {
      uni.showToast({ title: body.message || '登录已失效，请重新登录', icon: 'none' })
      setTimeout(redirectLogin, 600)
    }
    throw new AuthError(body.message)
  }

  const err = new BizError(body.code, body.message || '请求失败')
  if (!opts.silent && SILENT_CODES.indexOf(body.code) < 0) {
    uni.showToast({ title: err.message, icon: 'none', duration: 2200 })
  }
  throw err
}

export function get<T>(url: string, params?: Record<string, any>, opts?: RequestOptions): Promise<T> {
  let query = ''
  if (params) {
    const parts: string[] = []
    Object.keys(params).forEach((k) => {
      const v = params[k]
      if (v !== undefined && v !== null && v !== '') parts.push(`${encodeURIComponent(k)}=${encodeURIComponent(v)}`)
    })
    if (parts.length) query = (url.indexOf('?') >= 0 ? '&' : '?') + parts.join('&')
  }
  return request<T>('GET', url + query, undefined, opts)
}

export function post<T>(url: string, body?: any, opts?: RequestOptions): Promise<T> {
  return request<T>('POST', url, body || {}, opts)
}

export function put<T>(url: string, body?: any, opts?: RequestOptions): Promise<T> {
  return request<T>('PUT', url, body || {}, opts)
}

export function del<T>(url: string, opts?: RequestOptions): Promise<T> {
  return request<T>('DELETE', url, undefined, opts)
}
