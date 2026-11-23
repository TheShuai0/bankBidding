<template>
  <div class="pp">
    <div class="bar">
      <span class="bt">实绩录入与赛季计分</span>
      <span class="bs">{{ meta?.seasonName }} · {{ meta?.startDate }} ~ {{ meta?.endDate }} · 实绩单位：万元</span>
    </div>

    <div v-if="!seasonId" class="empty">还没有赛季，请先在「赛季轮次」里新建赛季，再来录入实绩</div>

    <div class="scorebar">
      <span class="sst">计分状态</span>
      <span class="stag" :class="statusCls">{{ meta?.scoreStatusText || '未开始' }}</span>
      <span v-if="meta?.calcTime" class="stime">生成 {{ fmtDateTime(meta.calcTime) }}</span>
      <span v-if="meta?.publishTime" class="stime">发布 {{ fmtDateTime(meta.publishTime) }}</span>
    </div>

    <div class="acts">
      <div class="mini" @click="savePerfRows">保存实绩</div>
      <div class="mini primary" @click="generate">生成计分</div>
      <div v-if="canWithdraw" class="mini danger" @click="withdraw">撤回发布</div>
      <div v-else-if="canPublish" class="mini" @click="publish">发布结果</div>
    </div>

    <div v-for="(row, i) in rows" :key="row.orgId" class="orow">
      <div class="oh">
        <span class="on">{{ row.orgName }}</span>
        <span class="oc">{{ row.orgClass }} 类</span>
      </div>
      <div class="ofields">
        <div v-for="m in metrics" :key="m.code" class="ofield">
          <div class="ofl">
            <div class="fdot" :style="{ background: m.color }"></div>
            <span>{{ m.name }}</span>
          </div>
          <div class="ofv">
            <input
              class="oinput"
              type="number"
              :value="String(row.actual[m.code] ?? 0)"
              @blur="onActual(i, m.code, $event)"
            />
            <span class="ou">万</span>
          </div>
        </div>
      </div>
    </div>

    <div v-if="score && score.rows.length" class="result">
      <div class="rh">
        <span class="rt">计分结果</span>
        <span class="rs">{{ score.rows.length }} 家</span>
      </div>
      <div v-for="r in score.rows.slice(0, 12)" :key="r.orgId" class="rrow">
        <span class="rk">{{ r.rankNo }}</span>
        <span class="rname">{{ r.orgName }}</span>
        <span class="rq">{{ (r.items[0]?.q ?? 0).toFixed(2) }}×</span>
        <span class="rs2">{{ r.totalScore.toFixed(2) }}</span>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { inputValue } from '@/uni/event'
import { fmtDateTime, fmtInt } from '@/utils/format'
import { computed, ref, watch } from 'vue'
import {
  generateScore,
  getPerf,
  getPerfMeta,
  getSeasonScore,
  publishScore,
  savePerf,
  withdrawScore,
} from '@/api/admin'
import type { MetricVO, PerfMeta, PerfRow, SeasonScoreVO } from '@/api/types'

const props = defineProps<{ seasonId: string | number }>()

const rows = ref<{ orgId: string; orgName: string; shortName: string; orgClass: string; actual: Record<string, number> }[]>([])
const meta = ref<PerfMeta | null>(null)
const score = ref<SeasonScoreVO | null>(null)
const metrics = computed<MetricVO[]>(() => meta.value?.metrics || [])

// 计分状态机与后端 ScoreService 对齐：CALCULATED（已生成待发布）→ PUBLISHED（已发布）；
// 撤回发布后回到 CALCULATED。此前误写成 GENERATED，导致「发布结果」按钮永远不出现。
const canPublish = computed(() => meta.value?.scoreStatus === 'CALCULATED')
const canWithdraw = computed(() => meta.value?.scoreStatus === 'PUBLISHED')

const statusCls = computed(() => {
  const s = meta.value?.scoreStatus
  if (s === 'PUBLISHED') return 'green'
  if (s === 'CALCULATED') return 'blue'
  return 'gray'
})

async function load() {
  if (!props.seasonId) return
  try {
    const [m, list, s] = await Promise.all([
      getPerfMeta(props.seasonId),
      getPerf(props.seasonId),
      getSeasonScore(props.seasonId),
    ])
    meta.value = m
    score.value = s
    rows.value = list.map((r: PerfRow) => ({
      orgId: r.orgId,
      orgName: r.orgName,
      shortName: r.shortName,
      orgClass: r.orgClass,
      actual: { ...r.actual },
    }))
  } catch (e) {
    // 已提示
  }
}

function onActual(i: number, code: string, e: any) {
  const raw = String(inputValue(e) || '').replace(/[^\d]/g, '')
  rows.value[i].actual[code] = Number(raw) || 0
}

async function savePerfRows() {
  try {
    const list = await savePerf(
      props.seasonId,
      rows.value.map((r) => ({ orgId: r.orgId, actual: r.actual }))
    )
    uni.showToast({ title: '实绩已保存', icon: 'success' })
    rows.value = list.map((r: PerfRow) => ({
      orgId: r.orgId,
      orgName: r.orgName,
      shortName: r.shortName,
      orgClass: r.orgClass,
      actual: { ...r.actual },
    }))
  } catch (e: any) {
    uni.showToast({ title: e?.message || '保存失败', icon: 'none', duration: 2800 })
  }
}

async function generate() {
  uni.showModal({
    title: '生成赛季计分',
    content: '将按各机构实绩与各轮申报计算得分，需先完成全部审核与公示。',
    confirmText: '生成',
    success: async (res) => {
      if (!res.confirm) return
      try {
        score.value = await generateScore(props.seasonId)
        await load()
        uni.showToast({ title: '已生成', icon: 'success' })
      } catch (e: any) {
        uni.showToast({ title: e?.message || '生成失败', icon: 'none', duration: 3000 })
      }
    },
  })
}

async function publish() {
  uni.showModal({
    title: '发布计分结果',
    content: '发布后各支行可在「我的成绩」查看总分与全行排名；需要调整时可再撤回发布。',
    confirmText: '发布',
    success: async (res) => {
      if (!res.confirm) return
      try {
        score.value = await publishScore(props.seasonId)
        await load()
        uni.showToast({ title: '已发布', icon: 'success' })
      } catch (e: any) {
        uni.showToast({ title: e?.message || '发布失败', icon: 'none', duration: 2800 })
      }
    },
  })
}

async function withdraw() {
  try {
    score.value = await withdrawScore(props.seasonId)
    await load()
    uni.showToast({ title: '已撤回', icon: 'none' })
  } catch (e: any) {
    uni.showToast({ title: e?.message || '撤回失败', icon: 'none', duration: 2800 })
  }
}

watch(() => props.seasonId, load, { immediate: true })
</script>

<style lang="scss" scoped>
.pp {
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
.empty {
  padding: 60rpx 24rpx;
  text-align: center;
  font-size: $fs-xs;
  color: $c-text-3;
  line-height: 1.7;
}
.scorebar {
  @include flex(flex-start, center);
  padding: 12rpx 16rpx;
  background: $c-card-bg;
  border: 1rpx solid $c-border;
  border-radius: $r-sm;
}
.sst {
  font-size: 19rpx;
  color: $c-text-4;
}
.stag {
  margin-left: 10rpx;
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
.stime {
  margin-left: 10rpx;
  font-size: 18rpx;
  color: $c-text-3;
}
.acts {
  display: flex;
  gap: 10rpx;
  padding: 12rpx 0;
  flex-wrap: wrap;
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
.orow {
  @include card(#ffffff, $c-border);
  padding: 14rpx 18rpx;
  margin-bottom: 10rpx;
}
.oh {
  @include flex(flex-start, center);
  padding-bottom: 8rpx;
  border-bottom: 1rpx solid $c-divider;
}
.on {
  font-size: $fs-sm;
  font-weight: $fw-bold;
  color: $c-text-1;
  max-width: 320rpx;
  @include ellipsis;
}
.oc {
  margin-left: 8rpx;
  font-size: 18rpx;
  color: $c-text-3;
}
.ofields {
  display: flex;
  gap: 6rpx;
  padding-top: 10rpx;
}
.ofield {
  flex: 1 1 0;
  min-width: 0;
  background: $c-locked-bg;
  border: 1rpx solid $c-divider;
  border-radius: $r-sm;
  padding: 6rpx 7rpx;
}
.ofl {
  @include flex(flex-start, center);
  font-size: 18rpx;
  color: $c-text-4;
}
.fdot {
  width: 9rpx;
  height: 9rpx;
  border-radius: 50%;
  margin-right: 6rpx;
}
.ofv {
  @include flex(flex-end, center);
  min-width: 0;
}
.oinput {
  flex: 1 1 0;
  width: 0;
  min-width: 0;
  text-align: right;
  font-size: $fs-sm;
  font-weight: $fw-black;
  color: $c-text-1;
  @include tnum;
}
.ou {
  margin-left: 2rpx;
  font-size: 18rpx;
  color: $c-text-3;
}
.result {
  margin-top: 14rpx;
  @include card($c-locked-bg, $c-border);
  padding: 14rpx 18rpx;
}
.rh {
  @include flex-between;
  padding-bottom: 8rpx;
  border-bottom: 1rpx dashed rgba(3, 109, 184, 0.14);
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
.rrow {
  @include flex(flex-start, center);
  padding: 7rpx 0;
}
.rk {
  width: 44rpx;
  font-size: $fs-xs;
  font-weight: $fw-black;
  color: $c-text-3;
  @include tnum;
}
.rname {
  flex: 1;
  font-size: 19rpx;
  color: $c-text-2;
  @include ellipsis;
}
.rq {
  width: 90rpx;
  text-align: right;
  font-size: 18rpx;
  color: $c-text-3;
  @include tnum;
}
.rs2 {
  width: 110rpx;
  text-align: right;
  font-size: $fs-sm;
  font-weight: $fw-black;
  color: $c-danger;
  @include tnum;
}
</style>