import { onUnmounted, ref } from 'vue'

/**
 * 以服务端时间为基准的时钟。
 * 客户端时钟可能被用户改动，倒计时必须以 服务端时间 + 经过时长 计算。
 */
export function useServerClock(serverTimeIso: string | null | undefined) {
  const offset = ref(0)
  const parsed = serverTimeIso ? new Date(serverTimeIso.replace(' ', 'T')).getTime() : NaN
  if (!Number.isNaN(parsed)) {
    offset.value = parsed - Date.now()
  }
  const now = ref(Date.now() + offset.value)

  const timer = setInterval(() => {
    now.value = Date.now() + offset.value
  }, 1000)

  onUnmounted(() => clearInterval(timer))

  function sync(serverTimeIsoNew: string | null | undefined) {
    if (!serverTimeIsoNew) return
    const t = new Date(serverTimeIsoNew.replace(' ', 'T')).getTime()
    if (!Number.isNaN(t)) {
      offset.value = t - Date.now()
      now.value = Date.now() + offset.value
    }
  }

  return { now, sync }
}