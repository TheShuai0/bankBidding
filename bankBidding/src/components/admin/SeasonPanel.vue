<template>
  <div class="sp">
    <div class="bar">
      <span class="bt">赛季与轮次</span>
      <span class="bs">共 {{ seasons.length }} 个赛季 · 当前运营 {{ season?.name || '—' }}</span>
    </div>

    <div v-if="!hideList" class="slist">
      <div
        v-for="s in seasons"
        :key="s.id"
        class="scard"
        :class="{ cur: s.id === seasonId }"
        @click="pick(s.id)"
      >
        <span v-if="s.status !== 'RUNNING'" class="sdel" title="删除赛季" @click.stop="removeSeasonAt(s)">×</span>
        <div class="sh">
          <span class="sn">{{ s.name }}</span>
          <span class="stag" :class="s.status === 'RUNNING' ? 'green' : s.status === 'FINISHED' ? 'gray' : 'blue'">{{ statusText(s.status) }}</span>
        </div>
        <span class="sd">{{ s.startDate }} ~ {{ s.endDate }} · {{ s.roundTotal }} 轮 · {{ s.scoreStatusText }}</span>
      </div>
    </div>

    <div class="acts">
      <div v-if="!hideList" class="mini" @click="startCreate">+ 新建赛季</div>
      <div v-if="!hideList && season" class="mini" @click="startEditSeason">编辑赛季</div>
      <div v-if="season && season.status === 'DRAFT'" class="mini primary" @click="publishSeason">发布赛季</div>
      <div v-if="season && season.status === 'RUNNING'" class="mini danger" @click="finishSeason">结束赛季</div>
    </div>

    <div v-if="seasonEditing" class="cform">
      <div class="cfh">编辑赛季{{ season?.code ? `（编码 ${season.code}）` : '' }}</div>
      <div class="efield">
        <span class="el">名称</span>
        <input v-model="editForm.name" class="ei" placeholder="赛季名称" />
      </div>
      <div class="efield">
        <span class="el">开始</span>
        <ElDatePicker v-model="editForm.startDate" placeholder="必选，开始日期" :max="firstRoundStart" />
      </div>
      <div class="efield">
        <span class="el">结束</span>
        <ElDatePicker v-model="editForm.endDate" placeholder="必选，结束日期" :min="lastRoundEnd" />
      </div>
      <div class="cftip">修改后需满足：赛季开始时间 ≤ 第一轮开始时间 ＜ 最后一轮结束时间 ≤ 赛季结束时间。</div>
      <div class="eacts">
        <div class="mini primary" @click="submitEditSeason">保存</div>
        <div class="mini" @click="seasonEditing = false">取消</div>
      </div>
    </div>

    <div v-if="creating" class="cform">
      <div class="cfh">新建赛季</div>
      <div class="efield">
        <span class="el">编码</span>
        <input v-model="form.code" class="ei" placeholder="如 2027" />
      </div>
      <div class="efield">
        <span class="el">名称</span>
        <input v-model="form.name" class="ei" placeholder="如 2027 年度劳动竞赛" />
      </div>
      <div class="efield">
        <span class="el">开始</span>
        <ElDatePicker v-model="form.startDate" placeholder="必选，开始日期" :max="firstRoundStart" />
      </div>
      <div class="efield">
        <span class="el">结束</span>
        <ElDatePicker v-model="form.endDate" placeholder="必选，结束日期" :min="lastRoundEnd" />
      </div>
      <div class="cftip">
        新赛季会继承上季的指标、档位与参与机构；**固定 3 轮会自动生成，步长与门槛可在轮次「编辑」里改**，发布时进行中的旧赛季会被强制结束。
      </div>
      <div class="eacts">
        <div class="mini primary" @click="submitCreate">创建草稿</div>
        <div class="mini" @click="creating = false">取消</div>
      </div>
    </div>

    <div class="rh2">
      <span class="rt">轮次安排</span>
      <span class="rs">{{ rounds.length }} / 3 轮（固定 3 轮，不可删除）</span>
    </div>

    <div v-if="!rounds.length" class="empty">还没有轮次（新建赛季会自动生成 3 轮）。</div>

    <div v-for="r in rounds" :key="r.roundNo" class="rcard">
      <div class="rline">
        <span class="rn">第{{ cnNo(r.roundNo) }}轮</span>
        <span class="rst" :class="r.status === 'RUNNING' ? 'mid' : r.status === 'NOT_STARTED' ? '' : 'ok'">{{ r.statusText }}</span>
        <span class="rstep">步长 {{ fmtInt(r.stepValue) }} 万</span>
      </div>
      <span class="rd">{{ fmtDateTime(r.startTime) }} ~ {{ fmtDateTime(r.deadlineAt) }}</span>
      <span class="rg">目标 {{ r.allocOrgs ?? 0 }} 家已配置 · 合计 {{ fmtInt(r.allocTotal ?? 0) }} 万</span>
      <div class="racts">
        <span class="link" @click="startEditRound(r)">编辑</span>
        <span class="link" @click="allocRound = allocRound === r.roundNo ? 0 : r.roundNo">分配</span>
        <span v-if="r.status === 'NOT_STARTED'" class="link" @click="open(r)">开放本轮</span>
        <span v-if="r.status === 'CLOSED'" class="link" @click="open(r)">重新开放</span>
        <span v-if="r.status === 'RUNNING'" class="link danger" @click="closeIt(r)">截止本轮</span>
      </div>

      <div v-if="roundCreating && editingRound === r.roundNo" class="cform incard">
        <div class="cfh">编辑第{{ cnNo(editingRound) }}轮</div>
        <div class="efield">
          <span class="el">步长</span>
          <input v-model.number="roundForm.stepValue" class="ei" type="number" placeholder="必填，万元" />
        </div>
        <div class="efield">
          <span class="el">开放</span>
          <ElDatePicker v-model="roundForm.startTime" type="datetime" placeholder="必选，开放时间" />
        </div>
        <div class="efield">
          <span class="el">截止</span>
          <ElDatePicker v-model="roundForm.deadlineAt" type="datetime" placeholder="必选，截止时间" :min="roundForm.startTime" />
        </div>
        <div class="cftip">
          <span v-if="editingStarted">该轮已开始/已截止：只要还没有申报，步长与时间窗仍可修改。</span>
          <span v-else>步长与起止时间均为必填；晋级门槛在「晋级门槛」页按类别与指标配置。</span>
        </div>
        <div class="eacts">
          <div class="mini primary" @click="submitRound">保存修改</div>
          <div class="mini" @click="closeRoundForm">取消</div>
        </div>
      </div>

      <div v-if="allocRound === r.roundNo" class="allochost">
        <AllocPanel :season-id="seasonId" :round-no="0" :step="firstStep" @changed="onAllocChanged" />
      </div>
    </div>

  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import {
  closeRound,
  createRound,
  createSeason,
  deleteSeason as apiDeleteSeason,
  finishSeason as apiFinish,
  getAllocMatrix,
  listRounds,
  listSeasons,
  openRound,
  publishSeason as apiPublish,
  updateRound,
  updateSeason as apiUpdateSeason,
} from '@/api/admin'
import type { AdminRound, AdminSeason } from '@/api/types'
import { fmtDateTime, fmtInt } from '@/utils/format'
import { cnNo } from '@/utils/text'
import AllocPanel from '@/components/hq/AllocPanel.vue'
import ElDatePicker from '@/components/ui/ElDatePicker.vue'

const props = withDefaults(defineProps<{ seasonId: string | number; hideList?: boolean }>(), { hideList: false })
const emit = defineEmits<{ (e: 'pick', id: string | number): void; (e: 'changed'): void }>()

const seasons = ref<AdminSeason[]>([])
const rounds = ref<AdminRound[]>([])
const creating = ref(false)
const form = reactive({
  code: String(new Date().getFullYear() + 1),
  name: '',
  startDate: '',
  endDate: '',
})

/* ---------- 编辑赛季 ---------- */
const seasonEditing = ref(false)
const editForm = reactive({ name: '', startDate: '', endDate: '' })

function startEditSeason() {
  const s = season.value
  if (!s) return
  creating.value = false
  seasonEditing.value = true
  editForm.name = s.name
  editForm.startDate = s.startDate || ''
  editForm.endDate = s.endDate || ''
}

function submitEditSeason() {
  if (!editForm.name.trim()) {
    uni.showToast({ title: '请填写赛季名称', icon: 'none' })
    return
  }
  if (editForm.startDate && editForm.endDate && editForm.endDate <= editForm.startDate) {
    uni.showToast({ title: '结束日期必须晚于开始日期', icon: 'none', duration: 2600 })
    return
  }
  const first = rounds.value.find((r) => r.roundNo === 1)
  const last = [...rounds.value].sort((a, b) => b.roundNo - a.roundNo)[0]
  if (editForm.startDate && first?.startTime && editForm.startDate > first.startTime.slice(0, 10)) {
    uni.showToast({ title: '赛季开始日期不能晚于第一轮开始时间', icon: 'none', duration: 3000 })
    return
  }
  if (editForm.endDate && last?.deadlineAt && editForm.endDate < last.deadlineAt.slice(0, 10)) {
    uni.showToast({ title: '赛季结束日期不能早于最后一轮结束时间', icon: 'none', duration: 3000 })
    return
  }
  uni.showModal({
    title: '保存赛季',
    content: '修改赛季名称或起止日期后会立即生效，确认保存？',
    success: async (res: any) => {
      if (!res.confirm) return
      try {
        await apiUpdateSeason(props.seasonId, {
          name: editForm.name.trim(),
          startDate: editForm.startDate || undefined,
          endDate: editForm.endDate || undefined,
        })
        seasonEditing.value = false
        await load()
        uni.showToast({ title: '已保存', icon: 'success' })
      } catch (e: any) {
        uni.showToast({ title: e?.message || '保存失败', icon: 'none', duration: 3000 })
      }
    },
  })
}

/* ---------- 轮次：手动创建 ---------- */
const roundCreating = ref(false)
const allocRound = ref(0)
/** 分配目标取整单位：按第一轮步长（赛季级一次配置，与后两轮步长无关） */
const firstStep = computed(() => Number(rounds.value[0]?.stepValue) || 1000)
const editingRound = ref(0)
const editingStarted = ref(false)

/** 时间链约束：赛季开始 ≤ 第一轮开始 < 第一轮结束 < … < 最后一轮结束 ≤ 赛季结束 */
const seasonEnd = computed(() => {
  const s = season.value
  return s && s.endDate ? s.endDate : ''
})
const firstRoundStart = computed(() => {
  const r = rounds.value.find((x) => x.roundNo === 1)
  return r && r.startTime ? r.startTime : ''
})
const lastRoundEnd = computed(() => {
  const list = rounds.value.filter((x) => x.deadlineAt)
  if (!list.length) return ''
  return list[list.length - 1].deadlineAt
})
const prevRoundEnd = computed(() => {
  const prev = rounds.value.find((x) => x.roundNo === editingRound.value - 1)
  if (prev && prev.deadlineAt) return prev.deadlineAt
  const s = season.value
  return s && s.startDate ? s.startDate : ''
})
const nextRoundStart = computed(() => {
  const next = rounds.value.find((x) => x.roundNo === editingRound.value + 1)
  return next && next.startTime ? next.startTime : ''
})
const roundForm = reactive({
  stepValue: '' as number | string,
  gateA: 4000 as number | string,
  gateB: 3000 as number | string,
  gateC: 2000 as number | string,
  startTime: '',
  deadlineAt: '',
})

const nextRoundNo = computed(() => {
  const max = rounds.value.reduce((m, r) => Math.max(m, r.roundNo), 0)
  return max + 1
})

async function reloadRounds() {
  try {
    rounds.value = await listRounds(props.seasonId)
  } catch (e) {
    // 已提示
  }
}

function startCreateRound() {
  roundCreating.value = true
  editingRound.value = 0
  editingStarted.value = false
  const prev = rounds.value.length ? rounds.value[rounds.value.length - 1] : null
  roundForm.stepValue = prev ? prev.stepValue : 1000
  roundForm.gateA = prev && prev.gateA ? Math.round(prev.gateA / 2) : 4000
  roundForm.gateB = prev && prev.gateB ? Math.round(prev.gateB / 2) : 3000
  roundForm.gateC = prev && prev.gateC ? Math.round(prev.gateC / 2) : 2000
  roundForm.startTime = ''
  roundForm.deadlineAt = ''
}

/** 编辑轮次：回填步长 / 门槛 / 时间窗；已开始/已截止的轮次只允许改时间窗 */
function startEditRound(r: AdminRound) {
  roundCreating.value = true
  editingRound.value = r.roundNo
  editingStarted.value = r.status !== 'NOT_STARTED'
  roundForm.stepValue = r.stepValue
  roundForm.gateA = r.gateA ?? ''
  roundForm.gateB = r.gateB ?? ''
  roundForm.gateC = r.gateC ?? ''
  roundForm.startTime = (r.startTime || '').slice(0, 16)
  roundForm.deadlineAt = (r.deadlineAt || '').slice(0, 16)
}

/** datetime-local 的值是 yyyy-MM-ddTHH:mm，后端要 yyyy-MM-dd HH:mm:ss */
function toMinute(v: string) {
  return (v || '').replace('T', ' ').slice(0, 16)
}

function withSeconds(v: string) {
  const s = (v || '').trim()
  if (!s) return undefined
  const t = s.replace('T', ' ').slice(0, 19)
  return t.length === 16 ? t + ':00' : t
}

function closeRoundForm() {
  roundCreating.value = false
  editingRound.value = 0
  editingStarted.value = false
}

async function submitRound() {
  const step = Number(roundForm.stepValue)
  if (!step || step <= 0) {
    uni.showToast({ title: '请填写步长（万元）', icon: 'none' })
    return
  }
  if (roundForm.startTime && roundForm.deadlineAt && roundForm.deadlineAt <= roundForm.startTime) {
    uni.showToast({ title: '截止时间必须晚于开放时间', icon: 'none', duration: 2600 })
    return
  }
  // 保存时统一校验：赛季边界 + 上一轮结束 < 本轮开始 < 本轮结束 < 下一轮开始
  const startT = roundForm.startTime
  const endT = roundForm.deadlineAt
  const se = seasons.value.find((x) => String(x.id) === String(props.seasonId))
  if (se) {
    if (se.startDate && startT.slice(0, 10) < se.startDate) {
      uni.showToast({ title: `开放时间不能早于赛季开始（${se.startDate}）`, icon: 'none', duration: 2800 })
      return
    }
    if (se.endDate && endT.slice(0, 10) > se.endDate) {
      uni.showToast({ title: `截止时间不能晚于赛季结束（${se.endDate}）`, icon: 'none', duration: 2800 })
      return
    }
  }
  const prevR = rounds.value.find((x) => x.roundNo === editingRound.value - 1)
  if (prevR && prevR.deadlineAt && startT <= toMinute(prevR.deadlineAt)) {
    uni.showToast({
      title: `开始时间必须晚于第${prevR.roundNo}轮结束（${fmtDateTime(prevR.deadlineAt)}）`,
      icon: 'none',
      duration: 3000,
    })
    return
  }
  const nextR = rounds.value.find((x) => x.roundNo === editingRound.value + 1)
  if (nextR && nextR.startTime && endT >= toMinute(nextR.startTime)) {
    uni.showToast({
      title: `结束时间必须早于第${nextR.roundNo}轮开始（${fmtDateTime(nextR.startTime)}）`,
      icon: 'none',
      duration: 3000,
    })
    return
  }
  // 只要该轮还没有申报，步长/门槛/时间窗都允许修改（后端同口径）
  const payload = {
    stepValue: step,
    gateA: roundForm.gateA === '' || roundForm.gateA === null ? null : Number(roundForm.gateA),
    gateB: roundForm.gateB === '' || roundForm.gateB === null ? null : Number(roundForm.gateB),
    gateC: roundForm.gateC === '' || roundForm.gateC === null ? null : Number(roundForm.gateC),
    startTime: withSeconds(roundForm.startTime),
    deadlineAt: withSeconds(roundForm.deadlineAt),
  }
  try {
    if (editingRound.value) {
      await updateRound(props.seasonId, editingRound.value, payload)
    } else {
      await createRound(props.seasonId, { roundNo: nextRoundNo.value, ...payload })
    }
    closeRoundForm()
    await reloadRounds()
    uni.showToast({ title: editingRound.value ? '已保存' : '已创建轮次', icon: 'success' })
  } catch (e: any) {
    uni.showToast({ title: e?.message || '保存失败', icon: 'none', duration: 3000 })
  }
}

/** 目标分配保存/下达/撤回之后：刷新轮次汇总；下达或撤回后自动收起面板 */
async function onAllocChanged(collapse?: boolean) {
  if (collapse) allocRound.value = 0
  await reloadRounds()
}

/** 今天（yyyy-MM-dd）：开始、结束都不得早于今天 */
const today = (() => {
  const d = new Date()
  const p = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
})()

/** 结束日期下限：今天与开始日期取较晚者（且必须晚于开始） */
const endMin = computed(() => (form.startDate && form.startDate > today ? form.startDate : today))

const runningSeason = computed(() => seasons.value.find((s) => s.status === 'RUNNING' && s.id !== props.seasonId) || null)

const season = computed(() => seasons.value.find((s) => s.id === props.seasonId) || null)

function statusText(s: string) {
  return s === 'RUNNING' ? '进行中' : s === 'FINISHED' ? '已结束' : '草稿'
}

async function load() {
  try {
    seasons.value = await listSeasons()
    const sel = seasons.value.find((x) => String(x.id) === String(props.seasonId))
    if (sel) {
      rounds.value = await listRounds(props.seasonId)
      return
    }
    // 选中的赛季不存在（首次进入 / 刚被删除）：清空轮次并自动选中第一个
    rounds.value = []
    allocRound.value = 0
    emit('pick', seasons.value.length ? seasons.value[0].id : 0)
  } catch (e) {
    // 已提示
  }
}

function pick(id: string | number) {
  if (id === props.seasonId) return
  emit('pick', id)
}

/** 开始日期变了：原结束日期若不在开始之后，直接清空，避免提交时被后端拒绝 */
function onStartChange(v: string) {
  form.startDate = v
  if (v && form.endDate && form.endDate <= v) form.endDate = ''
}

function startCreate() {
  creating.value = true
  form.code = nextFreeCode()
  form.name = form.code + ' 年度劳动竞赛'
  form.startDate = ''
  form.endDate = ''
}

/** 默认编码取「明年」，跳过已被占用的编码，避免一提交就撞 uk_season_code */
function nextFreeCode() {
  const used = new Set(seasons.value.map((s) => String(s.code)))
  let year = new Date().getFullYear() + 1
  while (used.has(String(year))) year += 1
  return String(year)
}

async function submitCreate() {
  if (!form.code.trim()) {
    uni.showToast({ title: '请填写赛季编码', icon: 'none' })
    return
  }
  if (!form.name.trim()) {
    uni.showToast({ title: '请填写赛季名称', icon: 'none' })
    return
  }
  if (form.startDate && form.endDate && form.endDate <= form.startDate) {
    uni.showToast({ title: '结束日期必须晚于开始日期', icon: 'none', duration: 3000 })
    return
  }
  try {
    const s = await createSeason({
      code: form.code.trim(),
      name: form.name.trim(),
      startDate: form.startDate.trim() || undefined,
      endDate: form.endDate.trim() || undefined,
    })
    creating.value = false
    await load()
    emit('pick', s.id)
    uni.showToast({ title: '已创建草稿赛季', icon: 'success' })
  } catch (e: any) {
    uni.showToast({ title: e?.message || '创建失败', icon: 'none', duration: 3000 })
  }
}

async function publishSeason() {
  const forced = runningSeason.value
  let pending = 0
  try {
    const m = await getAllocMatrix(props.seasonId, rounds.value[0]?.roundNo)
    pending = Math.max(0, (m.orgTotal || 0) - (m.issuedOrgs || 0))
  } catch (e) {
    pending = 0
  }
  uni.showModal({
    title: '发布赛季',
    content:
      '发布后本赛季立即开始，共 ' + rounds.value.length + ' 轮。' +
      (forced ? '进行中的「' + forced.name + '」将被强制结束（轮次关闭，支行不可再申报）。' : '') +
      (pending > 0 ? '另有 ' + pending + ' 家行社的分配目标尚未下达，发布后要先下达支行才能申报。' : '') +
      '确认发布？',
    confirmText: '发布',
    success: async (res: any) => {
      if (!res.confirm) return
      try {
        await apiPublish(props.seasonId)
        await load()
        emit('changed')
        uni.showToast({ title: forced ? '新赛季已发布，旧赛季已结束' : '赛季已发布', icon: 'none', duration: 2400 })
      } catch (e: any) {
        uni.showToast({ title: e?.message || '发布失败', icon: 'none', duration: 2800 })
      }
    },
  })
}

/** 删除某个赛季（卡片右上角 ×）：连带清理轮次、目标、指标档位与公告；进行中的赛季不显示该按钮 */
function removeSeasonAt(s: AdminSeason) {
  uni.showModal({
    title: '删除赛季',
    content: `确认删除「${s.name}」？该赛季的轮次、分配目标、指标档位与公告会一并删除，不可恢复。`,
    confirmText: '删除',
    success: async (res: any) => {
      if (!res.confirm) return
      try {
        await apiDeleteSeason(s.id)
        await load()
        emit('changed')
        uni.showToast({ title: '已删除赛季', icon: 'none' })
      } catch (e: any) {
        uni.showToast({ title: e?.message || '删除失败', icon: 'none', duration: 2800 })
      }
    },
  })
}

async function finishSeason() {
  uni.showModal({
    title: '结束赛季',
    content: '结束后不再接受申报，确认结束？',
    success: async (res) => {
      if (!res.confirm) return
      try {
        await apiFinish(props.seasonId)
        await load()
        emit('changed')
        uni.showToast({ title: '赛季已结束', icon: 'none' })
      } catch (e: any) {
        uni.showToast({ title: e?.message || '操作失败', icon: 'none', duration: 2800 })
      }
    },
  })
}

async function open(r: AdminRound) {
  try {
    await openRound(props.seasonId, r.roundNo)
    rounds.value = await listRounds(props.seasonId)
    uni.showToast({ title: '已开放', icon: 'none' })
  } catch (e: any) {
    uni.showToast({ title: e?.message || '操作失败', icon: 'none', duration: 2800 })
  }
}

async function closeIt(r: AdminRound) {
  uni.showModal({
    title: '截止本轮',
    content: `第${cnNo(r.roundNo)}轮将停止接受申报，确认？`,
    success: async (res) => {
      if (!res.confirm) return
      try {
        await closeRound(props.seasonId, r.roundNo)
        rounds.value = await listRounds(props.seasonId)
        uni.showToast({ title: '已截止', icon: 'none' })
      } catch (e: any) {
        uni.showToast({ title: e?.message || '操作失败', icon: 'none', duration: 2800 })
      }
    },
  })
}

watch(() => props.seasonId, load, { immediate: true })
</script>

<style lang="scss" scoped>
.sp {
  padding: 0 $page-padding 24rpx;
}
.bar {
  padding: 6rpx 0 12rpx;
}
.bt {
  display: block;
  font-size: $fs-base;
  font-weight: $fw-black;
  color: $c-text-1;
}
.bs {
  display: block;
  margin-top: 4rpx;
  font-size: 19rpx;
  color: $c-text-3;
}
.slist {
  padding-bottom: 6rpx;
}
.scard {
  @include card(#ffffff, $c-border);
  position: relative;
  padding: 14rpx 18rpx;
  margin-bottom: 10rpx;
  &.cur {
    border-color: $c-primary;
    background: $c-card-bg;
  }
}
/* 卡片右上角的删除符号（进行中的赛季不显示） */
.sdel {
  position: absolute;
  top: 4rpx;
  right: 8rpx;
  width: 44rpx;
  height: 44rpx;
  line-height: 40rpx;
  text-align: center;
  font-size: 30rpx;
  color: $c-text-3;
  border-radius: 50%;
  cursor: pointer;
  &:active {
    background: $c-tag-gray-bg;
    color: $c-danger;
  }
}
.sh {
  @include flex-between;
  padding-right: 40rpx;
}
.sn {
  font-size: $fs-sm;
  font-weight: $fw-black;
  color: $c-text-1;
}
.stag {
  padding: 2rpx 12rpx;
  border-radius: $r-xs;
  font-size: 18rpx;
  font-weight: $fw-bold;
  &.green {
    background: $c-tag-green-bg;
    color: $c-success-text;
  }
  &.blue {
    background: $c-tag-blue-bg;
    color: $c-primary;
  }
  &.gray {
    background: $c-tag-gray-bg;
    color: $c-tag-gray-text;
  }
}
.sd {
  display: block;
  margin-top: 6rpx;
  font-size: 18rpx;
  color: $c-text-3;
}
.acts {
  display: flex;
  gap: 10rpx;
  padding: 4rpx 0 12rpx;
}
.mini {
  padding: 10rpx 20rpx;
  border-radius: $r-pill;
  border: 1rpx solid $c-border-strong;
  font-size: 19rpx;
  color: $c-primary;
  background: #ffffff;
  &.primary {
    background: $g-button;
    border-color: transparent;
    color: #ffffff;
    font-weight: $fw-bold;
  }
  &.danger {
    border-color: rgba(230, 0, 57, 0.4);
    color: $c-danger;
  }
}
.cform {
  @include card(#ffffff, $c-border-strong);
  padding: 14rpx 18rpx;
  margin-bottom: 12rpx;
}
.cfh {
  font-size: $fs-sm;
  font-weight: $fw-black;
  color: $c-text-1;
  padding-bottom: 8rpx;
  border-bottom: 1rpx solid $c-divider;
}
.efield {
  @include flex(flex-start, center);
  gap: 10rpx;
  padding: 9rpx 0;
}
.el {
  width: 72rpx;
  flex-shrink: 0;
  font-size: 19rpx;
  color: $c-text-3;
}
.ei {
  flex: 1 1 0;
  width: 0;
  min-width: 0;
  height: 54rpx;
  padding: 0 12rpx;
  border: 1rpx solid $c-border;
  border-radius: $r-sm;
  background: $c-locked-bg;
  font-size: $fs-sm;
  color: $c-text-1;
  outline: none;
  &:focus {
    border-color: $c-primary;
    background: #ffffff;
  }
}
.cftip {
  font-size: 17rpx;
  color: $c-text-4;
  line-height: 1.7;
  padding: 4rpx 0 8rpx;
}
.eacts {
  display: flex;
  gap: 10rpx;
}
.rh2 {
  @include flex-between;
  padding: 10rpx 0 10rpx;
}
.rt {
  font-size: $fs-sm;
  font-weight: $fw-black;
  color: $c-text-1;
}
.rs {
  font-size: 18rpx;
  color: $c-text-3;
}
.rcard {
  @include card(#ffffff, $c-border);
  padding: 14rpx 18rpx;
  margin-bottom: 10rpx;
}
.rline {
  @include flex(flex-start, center);
}
.rn {
  font-size: $fs-sm;
  font-weight: $fw-black;
  color: $c-text-1;
}
.rst {
  margin-left: 10rpx;
  padding: 2rpx 10rpx;
  border-radius: $r-xs;
  font-size: 18rpx;
  background: $c-tag-gray-bg;
  color: $c-tag-gray-text;
  &.mid {
    background: $c-tag-blue-bg;
    color: $c-primary;
    font-weight: $fw-bold;
  }
  &.ok {
    background: $c-tag-green-bg;
    color: $c-success-text;
  }
}
.rstep {
  margin-left: auto;
  font-size: 18rpx;
  color: $c-text-3;
}
.rd {
  display: block;
  margin-top: 6rpx;
  font-size: 18rpx;
  color: $c-text-3;
}
.rg {
  display: block;
  margin-top: 2rpx;
  font-size: 18rpx;
  color: $c-text-4;
}
.racts {
  @include flex(flex-end, center);
  gap: 20rpx;
  margin-top: 8rpx;
}
.link {
  font-size: 19rpx;
  color: $c-primary;
  &.danger {
    color: $c-danger;
  }
}
.empty {
  margin: 6rpx 0 10rpx;
  padding: 18rpx 20rpx;
  border: 1rpx dashed $c-border;
  border-radius: $r-sm;
  font-size: 19rpx;
  line-height: 1.7;
  color: $c-text-3;
}
.allochost {
  margin-top: 14rpx;
  padding-top: 12rpx;
  border-top: 1rpx dashed $c-divider;
}/* 晋级门槛（万元） */
.gscard {
  @include card(#ffffff, $c-border);
  padding: 14rpx 16rpx;
  margin-bottom: 10rpx;
}
.gsh {
  @include flex-between;
  padding-bottom: 8rpx;
  border-bottom: 1rpx solid $c-divider;
}
.gsn {
  font-size: $fs-sm;
  font-weight: $fw-black;
  color: $c-text-1;
}
.gst {
  font-size: 19rpx;
  color: $c-text-3;
}
.gsrow {
  @include flex(flex-start, center);
  gap: 10rpx;
  padding: 8rpx 0;
}
.gsl {
  flex: 1 1 0;
  min-width: 0;
  font-size: 19rpx;
  color: $c-text-2;
  @include ellipsis;
}
.gsi {
  width: 150rpx;
  height: 52rpx;
  padding: 0 12rpx;
  border: 1rpx solid $c-border;
  border-radius: $r-sm;
  background: $c-locked-bg;
  font-size: $fs-sm;
  text-align: right;
  color: $c-text-1;
  @include tnum;
  &:focus {
    border-color: $c-primary;
    background: #ffffff;
  }
}
.gsu {
  font-size: 19rpx;
  color: $c-text-3;
}
.fhint {
  padding: 6rpx 0 10rpx;
  font-size: 19rpx;
  line-height: 1.7;
  color: $c-text-3;
}/* ===== 桌面端（宽屏）分配面板：卡片网格，避免整行拉满 ===== */
@media (min-width: 900px) {
  .rcard {
    padding: 16px 18px;
  }
  .allochost {
    margin-top: 12px;
    border: 1px solid #e6ebf1;
    border-radius: 10px;
    background: #fbfcfe;
    padding: 14px 16px;
  }
  .allochost :deep(.orow) {
    padding: 12px 14px;
    margin-bottom: 10px;
    border-radius: 8px;
  }
  .allochost :deep(.ofields) {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 10px;
    padding-top: 10px;
  }
  .allochost :deep(.ofield) {
    width: auto;
    padding: 8px 12px;
  }
  .allochost :deep(.ofl) {
    width: auto;
    flex: 0 0 auto;
    min-width: 0;
    font-size: 12px;
  }
  .allochost :deep(.oinput) {
    flex: 0 0 96px;
    width: 96px;
    height: 30px;
    font-size: 14px;
  }
  .allochost :deep(.caprow) {
    max-width: 340px;
  }
  .allochost :deep(.capinput) {
    width: 80px;
    height: 30px;
  }
  .allochost :deep(.actions .act) {
    height: 40px;
  }
  .allochost :deep(.bs) {
    font-size: 12px;
  }
}
</style>
