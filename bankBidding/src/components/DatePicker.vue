<template>
  <div class="dp">
    <div class="dp-field" :class="{ ph: !modelValue }" @click="openSheet">
      <span class="dpv">{{ text || placeholder }}</span>
      <span v-if="clearable && modelValue" class="dpx" @click.stop="clear">×</span>
      <span class="dpi">▾</span>
    </div>

    <div v-if="show" class="dp-mask" @click="cancel">
      <div class="dp-panel" @click.stop>
        <div class="dp-hd">
          <span class="dp-act" @click="cancel">取消</span>
          <span class="dp-tt">{{ title }}</span>
          <span class="dp-act pri" @click="confirm">确定</span>
        </div>

        <div class="dp-wheels">
          <div ref="colY" class="wheel" @scroll="onScroll('y', $event)">
            <div class="spacer"></div>
            <div
              v-for="y in years"
              :key="'y' + y"
              class="wi"
              :class="{ cur: y === sel.y }"
              @click="tap('y', y)"
            >
              {{ y }}
            </div>
            <div class="spacer"></div>
          </div>

          <div ref="colM" class="wheel" @scroll="onScroll('m', $event)">
            <div class="spacer"></div>
            <div
              v-for="m in 12"
              :key="'m' + m"
              class="wi"
              :class="{ cur: m === sel.m, dis: monthBlocked(m) }"
              @click="tap('m', m)"
            >
              {{ m }} 月
            </div>
            <div class="spacer"></div>
          </div>

          <div ref="colD" class="wheel" @scroll="onScroll('d', $event)">
            <div class="spacer"></div>
            <div
              v-for="d in dayCount"
              :key="'d' + d"
              class="wi"
              :class="{ cur: d === sel.d, dis: dayBlocked(d) }"
              @click="tap('d', d)"
            >
              {{ d }}
            </div>
            <div class="spacer"></div>
          </div>

          <template v-if="withTime">
            <div ref="colH" class="wheel" @scroll="onScroll('h', $event)">
              <div class="spacer"></div>
              <div
                v-for="h in 24"
                :key="'h' + h"
                class="wi"
                :class="{ cur: h - 1 === sel.h }"
                @click="tap('h', h - 1)"
              >
                {{ pad(h - 1) }} 时
              </div>
              <div class="spacer"></div>
            </div>

            <div ref="colI" class="wheel" @scroll="onScroll('i', $event)">
              <div class="spacer"></div>
              <div
                v-for="i in 60"
                :key="'i' + i"
                class="wi"
                :class="{ cur: i - 1 === sel.i }"
                @click="tap('i', i - 1)"
              >
                {{ pad(i - 1) }} 分
              </div>
              <div class="spacer"></div>
            </div>
          </template>

          <div class="band"></div>
        </div>

        <div v-if="tip" class="dp-tip">{{ tip }}</div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, reactive, ref } from 'vue'

const props = withDefaults(
  defineProps<{
    modelValue: string
    title?: string
    placeholder?: string
    /** 日期模式的最早可选日（yyyy-MM-dd）：默认当天及以前禁选 */
    min?: string
    /** min 当天也可选（开始日期想要「今天」时用） */
    minInclusive?: boolean
    /** 自定义底部提示；传空串则不显示提示 */
    hint?: string
    /** 选到时分（年/月/日/时/分 五列），值为 yyyy-MM-dd HH:mm:ss；该模式允许选今天及以前的日期 */
    withTime?: boolean
    /** 允许清空：有值时字段右侧出现 × */
    clearable?: boolean
    /** 时间为空时，时间列默认停在 HH:mm */
    defaultTime?: string
  }>(),
  {
    title: '选择日期',
    placeholder: '请选择日期',
    min: '',
    minInclusive: false,
    hint: undefined,
    withTime: false,
    clearable: false,
    defaultTime: '09:00',
  },
)
const emit = defineEmits<{ (e: 'update:modelValue', v: string): void }>()

type Col = 'y' | 'm' | 'd' | 'h' | 'i'

const show = ref(false)
const colY = ref<HTMLElement>()
const colM = ref<HTMLElement>()
const colD = ref<HTMLElement>()
const colH = ref<HTMLElement>()
const colI = ref<HTMLElement>()

function pad(n: number) {
  return String(n).padStart(2, '0')
}

function fmtDate(y: number, m: number, d: number) {
  return `${y}-${pad(m)}-${pad(d)}`
}

/** 支持 yyyy-MM-dd 与 yyyy-MM-dd HH:mm[:ss] 两种取值 */
function parseValue(v: string) {
  const m = /^(\d{4})-(\d{2})-(\d{2})(?:[ T](\d{2}):(\d{2}))?/.exec(v || '')
  if (!m) return null
  return {
    y: Number(m[1]),
    m: Number(m[2]),
    d: Number(m[3]),
    h: m[4] === undefined ? -1 : Number(m[4]),
    i: m[5] === undefined ? -1 : Number(m[5]),
  }
}

function today() {
  const t = new Date()
  return { y: t.getFullYear(), m: t.getMonth() + 1, d: t.getDate() }
}

function dayIn(y: number, m: number) {
  return new Date(y, m, 0).getDate()
}

/** 今天（yyyy-MM-dd） */
const todayStr = (() => {
  const t = today()
  return fmtDate(t.y, t.m, t.d)
})()

/**
 * 日期模式：今天及以前禁选（开始日期须晚于 min）。
 * 时间模式（轮次开放/截止时间）：允许回溯，便于补建已经开始的轮次。
 */
const minDate = computed(() => {
  if (props.withTime) return ''
  return props.min && props.min > todayStr ? props.min : todayStr
})

const now = today()

/** 时间列默认值（HH:mm） */
const dft = (() => {
  const [h, i] = String(props.defaultTime || '09:00').split(':')
  const hh = Number(h)
  const mm = Number(i)
  return {
    h: Number.isFinite(hh) ? Math.min(23, Math.max(0, hh)) : 9,
    i: Number.isFinite(mm) ? Math.min(59, Math.max(0, mm)) : 0,
  }
})()

function initial() {
  const v = parseValue(props.modelValue) || parseValue(minDate.value)
  if (!v) return { y: now.y, m: now.m, d: now.d, h: dft.h, i: dft.i }
  return { y: v.y, m: v.m, d: v.d, h: v.h >= 0 ? v.h : dft.h, i: v.i >= 0 ? v.i : dft.i }
}

const sel = reactive(initial())

const years = computed(() => {
  const y0 = minDate.value ? Number(minDate.value.slice(0, 4)) : now.y - 1
  const from = Math.min(y0, sel.y)
  const to = Math.max(now.y + 6, sel.y)
  const out: number[] = []
  for (let y = from; y <= to; y++) out.push(y)
  return out
})

const dayCount = computed(() => dayIn(sel.y, sel.m))

/** 某日是否早于可选下限（minInclusive 时下限当天可选） */
function belowMin(ds: string) {
  if (!minDate.value) return false
  return props.minInclusive ? ds < minDate.value : ds <= minDate.value
}

function dayBlocked(d: number) {
  return belowMin(fmtDate(sel.y, sel.m, d))
}

function monthBlocked(m: number) {
  return belowMin(fmtDate(sel.y, m, dayIn(sel.y, m)))
}

function firstOpenDay(y: number, m: number) {
  const total = dayIn(y, m)
  for (let d = 1; d <= total; d++) {
    if (!belowMin(fmtDate(y, m, d))) return d
  }
  return 1
}

/** 选中的年/月/日是否已失效（被 min 卡住或超出当月天数），失效则纠正 */
function normalize() {
  if (sel.d > dayIn(sel.y, sel.m)) sel.d = dayIn(sel.y, sel.m)
  sel.h = Math.min(23, Math.max(0, sel.h))
  sel.i = Math.min(59, Math.max(0, sel.i))
  if (!minDate.value) return
  if (monthBlocked(sel.m)) {
    const d = parseValue(minDate.value)
    if (d) {
      sel.y = d.y
      sel.m = d.m
      sel.d = firstOpenDay(d.y, d.m)
    }
    return
  }
  if (dayBlocked(sel.d)) sel.d = firstOpenDay(sel.y, sel.m)
}

const tip = computed(() => {
  if (props.hint !== undefined) return props.hint
  if (props.withTime) return ''
  if (!props.min) return '请选择日期'
  return `开始日期为 ${props.min}，结束日期最早只能选 ${nextDay(props.min)}`
})

/** 字段里展示的文本：时间模式补上时分（省略秒） */
const text = computed(() => {
  if (!props.modelValue) return ''
  if (!props.withTime) return props.modelValue
  const v = parseValue(props.modelValue)
  if (!v) return props.modelValue
  return `${fmtDate(v.y, v.m, v.d)} ${pad(v.h >= 0 ? v.h : dft.h)}:${pad(v.i >= 0 ? v.i : dft.i)}`
})

function nextDay(v: string) {
  const p = parseValue(v)
  if (!p) return ''
  const dt = new Date(p.y, p.m - 1, p.d + 1)
  return fmtDate(dt.getFullYear(), dt.getMonth() + 1, dt.getDate())
}

/** 单行高度（rpx 换算后从 DOM 实测，取不到时退回 44px） */
function itemH(el?: HTMLElement) {
  const first = el?.querySelector('.wi') as HTMLElement | null
  return first && first.clientHeight > 0 ? first.clientHeight : 44
}

function scrollTo(el: HTMLElement | undefined, index: number) {
  if (!el) return
  el.scrollTop = index * itemH(el)
}

function syncAll() {
  const yi = years.value.indexOf(sel.y)
  scrollTo(colY.value, yi < 0 ? 0 : yi)
  scrollTo(colM.value, sel.m - 1)
  scrollTo(colD.value, sel.d - 1)
  if (!props.withTime) return
  scrollTo(colH.value, sel.h)
  scrollTo(colI.value, sel.i)
}

async function openSheet() {
  const v = parseValue(props.modelValue) || parseValue(minDate.value)
  if (v) {
    sel.y = v.y
    sel.m = v.m
    sel.d = v.d
  }
  sel.h = v && v.h >= 0 ? v.h : dft.h
  sel.i = v && v.i >= 0 ? v.i : dft.i
  normalize()
  show.value = true
  await nextTick()
  syncAll()
}

function cancel() {
  show.value = false
}

function confirm() {
  normalize()
  show.value = false
  const d = fmtDate(sel.y, sel.m, sel.d)
  emit('update:modelValue', props.withTime ? `${d} ${pad(sel.h)}:${pad(sel.i)}:00` : d)
}

/** 清空（时间可空的场景） */
function clear() {
  emit('update:modelValue', '')
}

function tap(kind: Col, v: number) {
  if (kind === 'y') {
    sel.y = v
  } else if (kind === 'm') {
    if (monthBlocked(v)) return
    sel.m = v
  } else if (kind === 'd') {
    if (dayBlocked(v)) return
    sel.d = v
  } else if (kind === 'h') {
    sel.h = v
  } else {
    sel.i = v
  }
  normalize()
  syncAll()
}

const timers: Record<string, number> = {}

function onScroll(kind: Col, e: Event) {
  const el = e.target as HTMLElement
  const h = itemH(el)
  const raw = Math.round(el.scrollTop / h)
  const max =
    kind === 'y'
      ? years.value.length - 1
      : kind === 'm'
        ? 11
        : kind === 'd'
          ? dayCount.value - 1
          : kind === 'h'
            ? 23
            : 59
  const idx = Math.max(0, Math.min(max, raw))
  if (timers[kind]) window.clearTimeout(timers[kind])
  timers[kind] = window.setTimeout(() => {
    if (kind === 'y') {
      sel.y = years.value[idx]
    } else if (kind === 'm') {
      sel.m = idx + 1
    } else if (kind === 'd') {
      sel.d = idx + 1
    } else if (kind === 'h') {
      sel.h = idx
    } else {
      sel.i = idx
    }
    normalize()
    // 纠正后回到合法位置（避免停在灰掉的日期上）
    if (kind === 'd' || kind === 'm') syncAll()
  }, 90)
}
</script>

<style lang="scss" scoped>
.dp {
  flex: 1 1 0;
  min-width: 0;
}

.dp-field {
  @include flex-between;
  height: 54rpx;
  padding: 0 12rpx;
  border: 1rpx solid $c-border;
  border-radius: $r-sm;
  background: $c-locked-bg;
  font-size: $fs-sm;
  color: $c-text-1;
  @include tnum;
  &.ph {
    color: $c-text-4;
  }
  .dpv {
    flex: 1 1 auto;
    min-width: 0;
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
  }
  .dpx {
    flex: 0 0 auto;
    padding: 0 10rpx;
    font-size: 22rpx;
    line-height: 1;
    color: $c-text-4;
  }
  .dpi {
    flex: 0 0 auto;
    font-size: 17rpx;
    color: $c-text-3;
  }
}

.dp-mask {
  @include sheet-mask;
}

.dp-panel {
  @include sheet-panel(70%);
  padding-bottom: 0;
}

.dp-hd {
  @include flex-between;
  padding-bottom: 8rpx;
}

.dp-tt {
  font-size: $fs-base;
  font-weight: $fw-black;
  color: $c-text-1;
}

.dp-act {
  font-size: 23rpx;
  color: $c-text-3;
  padding: 6rpx 10rpx;
  &.pri {
    color: $c-primary;
    font-weight: $fw-bold;
  }
}

/* 三列滚轮：中间一栏为选中值，上下淡出 */
.dp-wheels {
  position: relative;
  display: flex;
  gap: 6rpx;
  height: 440rpx;
  overflow: hidden;
  mask-image: linear-gradient(180deg, transparent 0%, #000 26%, #000 74%, transparent 100%);
  -webkit-mask-image: linear-gradient(180deg, transparent 0%, #000 26%, #000 74%, transparent 100%);
}

.wheel {
  flex: 1;
  height: 100%;
  overflow-y: auto;
  scroll-snap-type: y mandatory;
  -webkit-overflow-scrolling: touch;
  scrollbar-width: none;
  &::-webkit-scrollbar {
    display: none;
  }
}

.spacer {
  height: 176rpx;
}

.wi {
  height: 88rpx;
  line-height: 88rpx;
  text-align: center;
  font-size: 23rpx;
  color: $c-text-3;
  white-space: nowrap;
  scroll-snap-align: center;
  @include tnum;
  &.cur {
    color: $c-primary;
    font-weight: $fw-black;
  }
  &.dis {
    color: $c-text-4;
    opacity: 0.4;
    text-decoration: line-through;
  }
}

.band {
  position: absolute;
  left: 0;
  right: 0;
  top: 50%;
  height: 88rpx;
  transform: translateY(-50%);
  border-top: 1rpx solid $c-divider;
  border-bottom: 1rpx solid $c-divider;
  background: rgba(3, 109, 184, 0.04);
  pointer-events: none;
}

.dp-tip {
  padding: 4rpx 0 18rpx;
  font-size: 18rpx;
  color: $c-text-3;
  text-align: center;
}
</style>
