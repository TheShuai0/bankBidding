/**
 * 轻量缓存：内存命中 → localStorage 兜底 → 网络请求。
 *
 * 目的：支行端走公网隧道时单次请求约 500ms，重复请求太多会明显“卡”。
 * 约定：
 *  - 配置类数据（门槛/档位/项目/赛季列表）缓存 1~10 分钟；
 *  - 面板数据（竞标页）先渲染旧值再后台刷新（stale-while-revalidate），切轮次基本无感；
 *  - 同一 key 的并发请求自动合并，避免重复打网络。
 */
const mem = new Map<string, { v: any; at: number }>()
const pending = new Map<string, Promise<any>>()
const LS_PREFIX = 'lb_cache:'

export function peek<T>(key: string): { v: T; at: number } | undefined {
  const hit = mem.get(key)
  if (hit) return hit as { v: T; at: number }
  try {
    const raw = localStorage.getItem(LS_PREFIX + key)
    if (!raw) return undefined
    const parsed = JSON.parse(raw) as { v: T; at: number }
    if (!parsed || typeof parsed.at !== 'number') return undefined
    mem.set(key, parsed)
    return parsed
  } catch (e) {
    return undefined
  }
}

export function put<T>(key: string, v: T, persist = false) {
  const entry = { v, at: Date.now() }
  mem.set(key, entry)
  if (persist) {
    try {
      localStorage.setItem(LS_PREFIX + key, JSON.stringify(entry))
    } catch (e) {
      /* 存储满了就只放内存 */
    }
  }
}

export function clear(key: string) {
  mem.delete(key)
  try {
    localStorage.removeItem(LS_PREFIX + key)
  } catch (e) {
    /* ignore */
  }
}

/** 命中未过期缓存则直接返回；否则请求（并发去重）并写入缓存。 */
export async function cached<T>(key: string, ttlMs: number, loader: () => Promise<T>, persist = false): Promise<T> {
  const hit = peek<T>(key)
  if (hit && Date.now() - hit.at < ttlMs) return hit.v
  const inflight = pending.get(key)
  if (inflight) return inflight as Promise<T>
  const p = loader()
    .then((v) => {
      put(key, v, persist)
      return v
    })
    .finally(() => pending.delete(key))
  pending.set(key, p)
  return p
}

/** 先给旧值（可能为空），再后台刷新；返回刷新后的最新值。 */
export async function staleWhileRevalidate<T>(
  key: string,
  loader: () => Promise<T>,
  onFresh: (v: T) => void,
  persist = false
): Promise<T | undefined> {
  const hit = peek<T>(key)
  if (hit) onFresh(hit.v)
  try {
    const fresh = await cached(key, 0, loader, persist)
    return fresh
  } catch (e) {
    if (hit) return hit.v
    throw e
  }
}

/** 登录/切换账号时清掉本地缓存，避免串数据。 */
export function clearAll() {
  mem.clear()
  try {
    Object.keys(localStorage)
      .filter((k) => k.startsWith(LS_PREFIX))
      .forEach((k) => localStorage.removeItem(k))
  } catch (e) {
    /* ignore */
  }
}