<template>
  <div class="alloc">
    <div class="bar">
      <span class="bt">分配目标下达{{ props.roundNo ? ` · 第${cnNo(props.roundNo)}轮` : '' }}</span>
      <span class="bs">共 {{ data?.orgTotal || 0 }} 家 · 已下达 {{ data?.issuedOrgs || 0 }} 家 · 按 {{ fmtInt(stepValue) }} 万元向上取整</span>
    </div>

    <div v-if="!props.readonly" class="actions">
      <div class="act" @click="save(false)">
        <span class="act-t">保存草稿</span>
      </div>
      <div class="act primary" @click="save(true)">
        <span class="act-t">下达目标</span>
      </div>
    </div>

    <div v-if="!props.readonly && data && !data.orgTotal" class="tip">
      本赛季还没有参与行社，先加入行社才能配置分配目标。
      <span class="linkbtn" @click="syncAllOrgs">一键加入全部行社</span>
    </div>

    <div v-if="data?.allIssued" class="tip ok">全部行社分配目标已下达，支行端可见并可申报。</div>

    <div v-for="(row, ri) in rows" :key="row.orgId" class="orow">
      <div class="oh">
        <span class="on">{{ row.orgName }}</span>
        <span class="oc">{{ row.className }}</span>
        <span class="otag" :class="row.issued ? 'green' : 'gray'">{{ row.issued ? '已下达' : '未下达' }}</span>
        <span v-if="row.issued && !props.readonly" class="owd" @click="withdraw(row)">撤回</span>
      </div>
      <div class="ofields">
        <div v-for="m in metrics" :key="m.code" class="ofield">
          <div class="ofl">
            <div class="fdot" :style="{ background: m.color }"></div>
            <span class="ofn">{{ m.name || m.name }}</span>
          </div>
          <div class="ofv">
            <input
              class="oinput"
            placeholder="未配置"
              type="number"
              :value="row.alloc[m.code] ? String(row.alloc[m.code]) : ''"
              @input="onAlloc(ri, m.code, $event)"
              @blur="onAlloc(ri, m.code, $event)"
              @confirm="onAlloc(ri, m.code, $event)"
            />
            <span class="ou">万</span>
          </div>
        </div>
      </div>
    </div>

    <div v-if="!props.readonly" class="fh">下达后支行端即可见；已有申报的行社不可再改，需先撤回。</div>
    <div v-else class="tip">分配目标由总行竞赛办公室维护，此处为只读视图。</div>
  </div>
</template>

<script setup lang="ts">
import { inputValue } from '@/uni/event'
import { computed, ref, watch } from 'vue'
import { getAllocMatrix, listOrgs, saveAllocMatrix, saveOrgOptions, withdrawAlloc } from '@/api/admin'
import type { AllocMatrix, MetricRef } from '@/api/types'
import { fmtInt } from '@/utils/format'
import { ceilToStep } from '@/utils/alloc'
import { cnNo } from '@/utils/text'

const props = withDefaults(
  defineProps<{ seasonId: string | number; roundNo?: number; readonly?: boolean; step?: number }>(),
  { readonly: false, roundNo: 0, step: 1000 }
)
const emit = defineEmits<{ (e: 'changed', collapse?: boolean): void }>()

const data = ref<AllocMatrix | null>(null)
const rows = ref<{ orgId: number; orgName: string; className: string; issued: boolean; capCoef: number | null; alloc: Record<string, number> }[]>([])
const metrics = computed<MetricRef[]>(() => data.value?.metrics || [])

function hydrate(m: AllocMatrix) {
  data.value = m
  rows.value = m.rows.map((r) => {
    const alloc: Record<string, number> = {}
    m.metrics.forEach((x) => {
      alloc[x.code] = Number(r.items?.[x.code]?.alloc || 0)
    })
    return {
      orgId: Number(r.orgId),
      orgName: r.orgName || r.shortName,
      className: r.className,
      issued: r.issued,
      capCoef: r.capCoef === null || r.capCoef === undefined ? null : Number(r.capCoef),
      alloc,
    }
  })
}

async function load() {
  if (!props.seasonId) return
  try {
    hydrate(await getAllocMatrix(props.seasonId, props.roundNo || undefined))
  } catch (e) {
    // 已提示
  }
}

/** 分配目标是赛季级一次配置，取整单位统一按第 1 轮步长（默认 1,000 万） */
const stepValue = computed(() => {
  const s = Number(props.step)
  return Number.isFinite(s) && s > 0 ? s : 1000
})

/** 目标金额一律「向上取整」：步长 1,000 时 1,200 → 2,000；步长 500 时 1,200 → 1,500 */
function snapUp(v: number | string) {
  return ceilToStep(v, stepValue.value)
}

function onAlloc(ri: number, code: string, e: any) {
  const txt = String(inputValue(e) || '').replace(/[^\d]/g, '')
  // 允许留空：留空 = 未配置（0），不再强行显示 0
  rows.value[ri].alloc[code] = txt === '' ? 0 : snapUp(Number(txt))
}

async function save(issue: boolean) {
  if (!props.seasonId) return
  // 提交前再统一向上取整一次：防止最后编辑的输入框还没失焦、值没被吸附
  rows.value.forEach((r) => {
    Object.keys(r.alloc).forEach((k) => {
      r.alloc[k] = snapUp(r.alloc[k])
    })
  })
  const payload = rows.value.map((r) => ({
    orgId: r.orgId,
    capCoef: null,
    alloc: r.alloc,
  }))
  if (issue) {
    const total = rows.value.reduce((s, r) => s + Object.values(r.alloc).reduce((a, b) => a + b, 0), 0)
    uni.showModal({
      title: '下达分配目标',
      content: `将向 ${rows.value.length} 家行社下达分配目标，合计 ${fmtInt(total)} 万元。下达后支行端立即可见。`,
      confirmText: '确认下达',
      success: async (res) => {
        if (res.confirm) await doSave(payload, true)
      },
    })
    return
  }
  await doSave(payload, false)
}

async function doSave(payload: any[], issue: boolean) {
  uni.showLoading({ title: '保存中' })
  try {
    hydrate(await saveAllocMatrix(props.seasonId, payload, issue, props.roundNo || undefined))
    uni.hideLoading()
    uni.showToast({ title: issue ? '已下达' : '已保存', icon: 'success' })
    // 下达后让外层收起目标分配面板；仅保存草稿时保持展开，方便继续改
    emit('changed', issue)
  } catch (e: any) {
    uni.hideLoading()
    uni.showToast({ title: e?.message || '保存失败', icon: 'none', duration: 2600 })
  }
}

/** 赛季创建早于机构建档时，参与行社为空：一键把现有行社全部加入本赛季 */
async function syncAllOrgs() {
  if (!props.seasonId) return
  try {
    const orgs = await listOrgs()
    if (!orgs.length) {
      uni.showToast({ title: '还没有行社，请先到「机构维护」新增', icon: 'none', duration: 2600 })
      return
    }
    await saveOrgOptions(props.seasonId, orgs.map((o) => Number(o.id)))
    await load()
    emit('changed')
    uni.showToast({ title: `已加入 ${orgs.length} 家行社`, icon: 'success' })
  } catch (e: any) {
    uni.showToast({ title: e?.message || '加入行社失败', icon: 'none', duration: 2600 })
  }
}

function withdraw(row: any) {
  uni.showModal({
    title: '撤回分配目标',
    editable: true,
    placeholderText: '请填写撤回原因',
    success: async (res: any) => {
      if (!res.confirm) return
      const reason = String(res.content || '').trim()
      if (!reason) {
        uni.showToast({ title: '请填写撤回原因', icon: 'none' })
        return
      }
      try {
        hydrate(await withdrawAlloc(props.seasonId, row.orgId, reason, props.roundNo || undefined))
        uni.showToast({ title: '已撤回', icon: 'none' })
        emit('changed', true)
      } catch (e: any) {
        uni.showToast({ title: e?.message || '撤回失败', icon: 'none', duration: 2600 })
      }
    },
  })
}

watch(() => [props.seasonId, props.roundNo], load, { immediate: true })
</script>

<style lang="scss" scoped>
.alloc {
  padding: 0 $page-padding 24rpx;
}
.bar {
  padding: 8rpx 0 12rpx;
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
/* 两个操作按钮：等宽、整行、主次分明 */
.actions {
  display: flex;
  gap: 14rpx;
  padding: 2rpx 0 16rpx;
}
.act {
  flex: 1 1 0;
  min-width: 0;
  height: 76rpx;
  border-radius: $r-pill;
  border: 1rpx solid $c-border-strong;
  background: #ffffff;
  @include flex(center, center);
  transition: transform $dur-fast $ease-out, box-shadow $dur-fast $ease-out;
  &:active {
    transform: scale(0.98);
  }
  &.primary {
    background: $g-button;
    border-color: transparent;
    box-shadow: 0 8rpx 20rpx rgba(3, 109, 184, 0.22);
    .act-t {
      color: #ffffff;
      font-weight: $fw-black;
    }
  }
}
.act-t {
  font-size: $fs-sm;
  font-weight: $fw-bold;
  color: $c-primary;
  letter-spacing: 1rpx;
}
.tip {
  padding: 12rpx 16rpx;
  border-radius: $r-sm;
  font-size: 19rpx;
  line-height: 1.7;
  margin-bottom: 14rpx;
  background: $c-locked-bg;
  border: 1rpx dashed $c-border-neutral;
  color: $c-text-4;
  &.ok {
    background: $c-success-bg;
    border: 1rpx solid $c-success-border;
    color: $c-success-text;
  }
}
.linkbtn {
  display: inline-block;
  margin-top: 4rpx;
  font-size: 19rpx;
  font-weight: $fw-bold;
  color: $c-primary;
  text-decoration: underline;
}
.orow {
  @include card(#ffffff, $c-border);
  padding: 18rpx 20rpx;
  margin-bottom: 12rpx;
}
.oh {
  @include flex(flex-start, center);
  padding-bottom: 12rpx;
  border-bottom: 1rpx solid $c-divider;
}
.on {
  font-size: $fs-sm;
  font-weight: $fw-bold;
  color: $c-text-1;
  max-width: 280rpx;
  @include ellipsis;
}
.oc {
  margin-left: 8rpx;
  font-size: 19rpx;
  color: $c-text-3;
}
.otag {
  margin-left: 10rpx;
  padding: 2rpx 10rpx;
  border-radius: $r-xs;
  font-size: 19rpx;
  font-weight: $fw-bold;
  &.green {
    background: $c-tag-green-bg;
    color: $c-success-text;
  }
  &.gray {
    background: $c-tag-gray-bg;
    color: $c-tag-gray-text;
  }
}
.owd {
  margin-left: auto;
  font-size: 19rpx;
  color: $c-danger;
}
.ofields {
  display: flex;
  flex-direction: column;
  padding-top: 12rpx;
  gap: 8rpx;
}
.ofield {
  width: 100%;
  @include flex-between;
  background: #ffffff;
  border: 1rpx solid $c-border-strong;
  border-radius: $r-sm;
  padding: 10rpx 14rpx;
}
.ofl {
  @include flex(flex-start, center);
  flex-shrink: 0;
  width: 300rpx;
  font-size: 19rpx;
  line-height: 1.3;
  color: $c-text-2;
  font-weight: $fw-bold;
}
.ofn {
  @include ellipsis;
}
.fdot {
  width: 12rpx;
  height: 12rpx;
  border-radius: 50%;
  margin-right: 10rpx;
}
.ofv {
  @include flex(flex-end, center);
  flex: 1 1 0;
  min-width: 0;
}
.oinput {
  flex: 1 1 0;
  width: 0;
  min-width: 0;
  height: 52rpx;
  padding: 0 12rpx;
  background: $c-locked-bg;
  border: 1rpx solid $c-border;
  border-radius: $r-xs;
  text-align: right;
  font-size: $fs-base;
  font-weight: $fw-black;
  color: $c-text-1;
  @include tnum;
}

.ou {
  margin-left: 4rpx;
  font-size: 19rpx;
  color: $c-text-3;
}
.ph {
  color: $c-text-3;
}
.fh {
  display: block;
  padding-top: 6rpx;
  text-align: center;
  font-size: 19rpx;
  line-height: 1.6;
  color: $c-text-3;
}
</style>