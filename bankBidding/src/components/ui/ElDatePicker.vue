<template>
  <div class="eldp" ref="root">
    <div class="eldp-input" :class="{ focus: open, empty: !modelValue, disabled }" @click="!disabled && toggle()">
      <span class="ico">◷</span>
      <span class="val">{{ text || placeholder }}</span>
      <span v-if="modelValue && !disabled" class="clr" @click.stop="clear">×</span>
    </div>

    <Teleport to="body">
      <div v-if="open" class="eldp-pop" :style="popStyle" @click.stop>
        <div class="hd">
          <span class="nav" :class="{ off: !canPrev }" @click="canPrev && shiftMonth(-1)">‹</span>
          <span class="tt">{{ sel.y }} 年 {{ sel.m }} 月</span>
          <span class="nav" :class="{ off: !canNext }" @click="canNext && shiftMonth(1)">›</span>
        </div>

        <div class="wk">
          <span v-for="w in ['日', '一', '二', '三', '四', '五', '六']" :key="w">{{ w }}</span>
        </div>
        <div class="days">
          <span
            v-for="(d, i) in cells"
            :key="i"
            class="day"
            :class="{ blank: !d, cur: d && isSel(d), today: d && isToday(d), off: d && isOff(d) }"
            @click="d && !isOff(d) && pickDay(d)"
          >
            {{ d || '' }}
          </span>
        </div>

        <template v-if="type === 'datetime'">
          <div class="tline">
            <span class="tl">时间</span>
            <select v-model.number="sel.h">
              <option v-for="h in 24" :key="h" :value="h - 1">{{ pad(h - 1) }}</option>
            </select>
            <span class="tp">:</span>
            <select v-model.number="sel.i">
              <option v-for="m in 60" :key="m" :value="m - 1">{{ pad(m - 1) }}</option>
            </select>
            <span class="now" @click="pickNow">此刻</span>
          </div>
          <div class="presets">
            <span class="ps" @click="preset(9, 0)">今天 09:00</span>
            <span class="ps" @click="preset(18, 0)">今天 18:00</span>
            <span class="ps" @click="presetNext(9, 0)">明天 09:00</span>
          </div>
        </template>

        <div v-if="min || max" class="range">
          <span v-if="min">最早 {{ short(min) }}</span>
          <span v-if="max">最晚 {{ short(max) }}</span>
        </div>

        <div class="ft">
          <span class="btn link" @click="clear">清空</span>
          <span class="btn primary" @click="confirm">确定</span>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'

const props = withDefaults(
  defineProps<{
    modelValue: string
    type?: 'date' | 'datetime'
    placeholder?: string
    min?: string
    max?: string
    disabled?: boolean
  }>(),
  { type: 'date', placeholder: '请选择', min: '', max: '', disabled: false }
)
const emit = defineEmits<{ (e: 'update:modelValue', v: string): void }>()

const open = ref(false)
const root = ref<HTMLElement>()
const popStyle = reactive<Record<string, string>>({ top: '0px', left: '0px', width: '320px' })
const PANEL_H = 430

function pad(n: number) {
  return String(n).padStart(2, '0')
}
function nowParts() {
  const d = new Date()
  return { y: d.getFullYear(), m: d.getMonth() + 1, d: d.getDate(), h: d.getHours(), i: d.getMinutes() }
}
function parse(v: string) {
  const m = /^(\d{4})-(\d{2})-(\d{2})(?:[ T](\d{2}):(\d{2}))?/.exec(v || '')
  if (!m) return null
  return { y: +m[1], m: +m[2], d: +m[3], h: m[4] === undefined ? 0 : +m[4], i: m[5] === undefined ? 0 : +m[5] }
}

const sel = reactive(parse(props.modelValue) || { ...nowParts(), d: 1 })
const todayStart = (() => {
  const d = new Date()
  return { y: d.getFullYear(), m: d.getMonth() + 1, d: d.getDate(), h: 0, i: 0 }
})()
const minP = computed(() => {
  const p = parse(props.min || '')
  // 未显式指定下限时：日期不允许早于今天；日期时间不允许早于当前时刻
  if (!p) {
    const cur = props.type === 'datetime'
      ? (() => {
          const n = nowParts()
          return { y: n.y, m: n.m, d: n.d, h: n.h, i: n.i }
        })()
      : todayStart
    // 已有值早于当前时刻时，保留原值可编辑（避免打开就跳成现在）
    const own = parse(props.modelValue || '')
    if (own) {
      const a = new Date(own.y, own.m - 1, own.d, own.h, own.i).getTime()
      const b = new Date(cur.y, cur.m - 1, cur.d, cur.h, cur.i).getTime()
      if (a < b) return own
    }
    return cur
  }
  return p
})
const maxP = computed(() => parse(props.max || ''))

const text = computed(() => {
  const p = parse(props.modelValue)
  if (!p) return ''
  const date = `${p.y}-${pad(p.m)}-${pad(p.d)}`
  return props.type === 'datetime' ? `${date} ${pad(p.h)}:${pad(p.i)}` : date
})
function short(v: string) {
  const p = parse(v)
  return p ? `${p.m}-${pad(p.d)}${props.type === 'datetime' ? ' ' + pad(p.h) + ':' + pad(p.i) : ''}` : v
}

const cells = computed(() => {
  const first = new Date(sel.y, sel.m - 1, 1).getDay()
  const total = new Date(sel.y, sel.m, 0).getDate()
  const out: (number | null)[] = []
  for (let i = 0; i < first; i++) out.push(null)
  for (let d = 1; d <= total; d++) out.push(d)
  return out
})

const monthStart = computed(() => new Date(sel.y, sel.m - 1, 1))
const monthEnd = computed(() => new Date(sel.y, sel.m, 0))
const canPrev = computed(() => {
  const mp = minP.value
  if (!mp) return true
  return monthStart.value > new Date(mp.y, mp.m - 1, 1)
})
const canNext = computed(() => {
  const mp = maxP.value
  if (!mp) return true
  return monthEnd.value < new Date(mp.y, mp.m - 1, 1)
})

function isSel(d: number) {
  const p = parse(props.modelValue)
  return !!p && p.y === sel.y && p.m === sel.m && p.d === d
}
function isToday(d: number) {
  const t = nowParts()
  return sel.y === t.y && sel.m === t.m && t.d === d
}
function isOff(d: number) {
  const t = new Date(sel.y, sel.m - 1, d).getTime()
  const lo = minP.value ? new Date(minP.value.y, minP.value.m - 1, minP.value.d).getTime() : null
  const hi = maxP.value ? new Date(maxP.value.y, maxP.value.m - 1, maxP.value.d).getTime() : null
  return (lo !== null && t < lo) || (hi !== null && t > hi)
}
function shiftMonth(n: number) {
  let m = sel.m + n
  let y = sel.y
  if (m < 1) {
    m = 12
    y -= 1
  } else if (m > 12) {
    m = 1
    y += 1
  }
  sel.m = m
  sel.y = y
}
function pickDay(d: number) {
  sel.d = d
  if (props.type === 'date') {
    emit('update:modelValue', clamp(`${sel.y}-${pad(sel.m)}-${pad(d)}`))
    open.value = false
  }
}
function preset(h: number, i: number) {
  const t = nowParts()
  sel.y = t.y
  sel.m = t.m
  sel.d = t.d
  sel.h = h
  sel.i = i
}
function presetNext(h: number, i: number) {
  const d = new Date()
  d.setDate(d.getDate() + 1)
  sel.y = d.getFullYear()
  sel.m = d.getMonth() + 1
  sel.d = d.getDate()
  sel.h = h
  sel.i = i
}
function pickNow() {
  const t = nowParts()
  Object.assign(sel, t)
}
/** 结果夹到 [min, max] */
function clamp(v: string) {
  const p = parse(v)
  if (!p) return v
  const toStr = (x: { y: number; m: number; d: number; h: number; i: number }) =>
    props.type === 'datetime'
      ? `${x.y}-${pad(x.m)}-${pad(x.d)} ${pad(x.h)}:${pad(x.i)}`
      : `${x.y}-${pad(x.m)}-${pad(x.d)}`
  let out = v
  const at = (x: { y: number; m: number; d: number; h: number; i: number }) =>
    new Date(x.y, x.m - 1, x.d, x.h, x.i).getTime()
  if (minP.value && at(p) < at(minP.value)) out = toStr(minP.value)
  const q = parse(out)
  if (maxP.value && q && at(q) > at(maxP.value)) out = toStr(maxP.value)
  return out
}
function confirm() {
  const date = `${sel.y}-${pad(sel.m)}-${pad(sel.d)}`
  const v = props.type === 'datetime' ? `${date} ${pad(sel.h)}:${pad(sel.i)}` : date
  emit('update:modelValue', clamp(v))
  open.value = false
}
function clear() {
  emit('update:modelValue', '')
  open.value = false
}
function place() {
  const el = root.value
  if (!el) return
  const r = el.getBoundingClientRect()
  const width = Math.max(300, Math.min(340, window.innerWidth - 16))
  const h = Math.min(PANEL_H, Math.max(260, window.innerHeight - 16))
  let top = r.bottom + 6
  if (top + h > window.innerHeight - 8) top = r.top - h - 6
  if (top < 8) top = 8
  popStyle.top = top + 'px'
  popStyle.maxHeight = h + 'px'
  popStyle.width = width + 'px'
  popStyle.left = Math.min(r.left, Math.max(8, window.innerWidth - width - 8)) + 'px'
}
function toggle() {
  if (props.disabled) return
  open.value = !open.value
  if (open.value) {
    place()
    const p = parse(props.modelValue)
    if (p) Object.assign(sel, p)
  }
}
function onDoc(e: MouseEvent) {
  if (!open.value) return
  const t = e.target as Node
  if (root.value && root.value.contains(t)) return
  const pop = document.querySelector('.eldp-pop')
  if (pop && pop.contains(t)) return
  open.value = false
}
onMounted(() => {
  document.addEventListener('click', onDoc, true)
  window.addEventListener('resize', place)
  window.addEventListener('scroll', place, true)
})
onBeforeUnmount(() => {
  document.removeEventListener('click', onDoc, true)
  window.removeEventListener('resize', place)
  window.removeEventListener('scroll', place, true)
})
</script>

<style lang="scss" scoped>
.eldp {
  position: relative;
  width: 100%;
}
.eldp-input {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 38px;
  padding: 0 10px;
  border: 1px solid #dcdfe6;
  border-radius: 6px;
  background: #fff;
  font-size: 14px;
  color: #303133;
  cursor: pointer;
  transition: border-color 0.18s, box-shadow 0.18s;
  &:hover {
    border-color: #c0c4cc;
  }
  &.focus {
    border-color: #409eff;
    box-shadow: 0 0 0 3px rgba(64, 158, 255, 0.14);
  }
  &.empty .val {
    color: #a8abb2;
  }
  &.disabled {
    background: #f5f7fa;
    color: #a8abb2;
    cursor: not-allowed;
  }
  .ico {
    color: #409eff;
    font-size: 15px;
  }
  .val {
    flex: 1;
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
  }
  .clr {
    color: #c0c4cc;
    font-size: 15px;
    &:hover {
      color: #909399;
    }
  }
}
.eldp-pop {
  position: fixed;
  z-index: 3000;
  width: 320px;
  padding: 12px 14px 10px;
  background: #fff;
  border: 1px solid #e4e7ed;
  border-radius: 10px;
  box-shadow: 0 16px 44px rgba(16, 42, 67, 0.18);
  overflow-y: auto;
}
.hd {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 2px 10px;
  font-size: 14px;
  font-weight: 600;
  color: #102a43;
}
.nav {
  width: 26px;
  height: 26px;
  line-height: 24px;
  text-align: center;
  border-radius: 6px;
  color: #606266;
  font-size: 16px;
  cursor: pointer;
  &:hover {
    background: #f2f6fc;
  }
  &.off {
    color: #dcdfe6;
    cursor: not-allowed;
    &:hover {
      background: transparent;
    }
  }
}
.wk {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  font-size: 12px;
  color: #909399;
  text-align: center;
  padding-bottom: 6px;
}
.days {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 3px;
}
.day {
  height: 34px;
  line-height: 34px;
  text-align: center;
  font-size: 13px;
  color: #606266;
  border-radius: 6px;
  cursor: pointer;
  font-variant-numeric: tabular-nums;
  &:hover {
    background: #ecf5ff;
    color: #409eff;
  }
  &.blank {
    cursor: default;
    background: transparent;
  }
  &.today {
    color: #409eff;
    font-weight: 700;
    box-shadow: inset 0 0 0 1px #b3d8ff;
  }
  &.cur {
    background: linear-gradient(135deg, #409eff, #2b7cd3);
    color: #fff;
    font-weight: 700;
    box-shadow: 0 4px 12px rgba(64, 158, 255, 0.4);
  }
  &.off {
    color: #d4d7de;
    cursor: not-allowed;
    &:hover {
      background: transparent;
      color: #d4d7de;
    }
  }
}
.tline {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 10px 2px 0;
  font-size: 13px;
  color: #606266;
  select {
    height: 30px;
    padding: 0 4px;
    border: 1px solid #dcdfe6;
    border-radius: 6px;
    font-size: 13px;
    background: #fff;
  }
  .tl {
    margin-right: 2px;
    color: #909399;
  }
  .now {
    margin-left: auto;
    color: #409eff;
    cursor: pointer;
    &:hover {
      text-decoration: underline;
    }
  }
}
.presets {
  display: flex;
  gap: 8px;
  padding: 8px 2px 0;
  flex-wrap: wrap;
}
.ps {
  padding: 3px 10px;
  border-radius: 20px;
  background: #f2f6fc;
  color: #52606d;
  font-size: 12px;
  cursor: pointer;
  &:hover {
    background: #ecf5ff;
    color: #409eff;
  }
}
.range {
  display: flex;
  gap: 12px;
  padding: 8px 2px 0;
  font-size: 11px;
  color: #a8abb2;
}
.ft {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 10px;
  margin-top: 8px;
  border-top: 1px solid #f2f6fc;
}
.btn {
  padding: 5px 14px;
  border-radius: 6px;
  font-size: 13px;
  cursor: pointer;
  &.link {
    color: #909399;
    &:hover {
      color: #409eff;
    }
  }
  &.primary {
    background: linear-gradient(135deg, #409eff, #2b7cd3);
    color: #fff;
    &:hover {
      filter: brightness(1.06);
    }
  }
}
</style>