<template>
  <div class="page">
    <div class="hero">
      <div class="hero-t">全行竞标战况</div>
      <div class="hero-s">{{ cnNo(data?.roundNo || 1) }}轮 · 更新于 {{ updatedTime }}</div>
    </div>

    <div class="rhead">
      <div class="mtabs">
        <div
          v-for="m in metricTabs"
          :key="m.key"
          class="mtab"
          :class="{ cur: metric === m.key }"
          @click="switchMetric(m.key)"
        >
          {{ m.label }}
        </div>
      </div>
    </div>

    <div class="sumrow">
      <div class="sumcell">
        <span class="sv">{{ (data?.avgQ ?? 0).toFixed(2) }}×</span>
        <span class="sl">全行平均加投倍数</span>
      </div>
      <div class="sumcell">
        <span class="sv red">第 {{ data?.myRank || '—' }}</span>
        <span class="sl">本行排名 / {{ data?.total || 0 }}</span>
      </div>
      <div class="sumcell">
        <span class="sv">{{ data?.challengeCount ?? 0 }}</span>
        <span class="sl">挑战档(≥1.50×)</span>
      </div>
    </div>

    <div class="legend">
      <span class="lg"><i class="sq s4"></i>卓越 ≥2.00×</span>
      <span class="lg"><i class="sq s3"></i>挑战 ≥1.50×</span>
      <span class="lg"><i class="sq s2"></i>进阶 ≥1.00×</span>
      <span class="lg"><i class="sq s1"></i>保底 &lt;1.00×</span>
    </div>
    <div v-if="gatesMissing" class="note">
      首轮晋级门槛尚未配置，加投倍数暂按「本轮分配目标」计算；配好门槛后自动恢复「累计 ÷ 首轮门槛」口径。
    </div>

    <div class="list">
      <div v-for="row in rows" :key="row.orgId" class="row" :class="{ me: row.me }">
        <div class="rk" :class="[row.rank <= 3 ? 'rk' + row.rank : '', row.me ? 'rkme' : '']">{{ row.rank }}</div>
        <div class="body">
          <div class="l1">
            <span class="nm">{{ row.orgName }}</span>
            <span v-if="row.me" class="metag">本行</span>
            <span class="cls">{{ (row.className || '').replace(/\s+/g, '') }}</span>
            <span class="advpill" :class="{ bad: row.advPass === 0 }">{{ row.advText }}</span>
            <span class="q">{{ row.q.toFixed(2) }}×</span>
          </div>
          <div class="bar">
            <div class="fill" :class="'f-' + row.tagClass" :style="{ width: barWidth(row.q) }"></div>
          </div>
          <div class="l3">
            <span v-for="m in metrics" :key="m.code" class="qm">
              {{ metricAbbr(m) }} {{ qOf(row, m.code) }}
            </span>
          </div>
        </div>
      </div>
      <div v-if="!rows.length" class="empty">暂无战况数据</div>
    </div>
    <div style="height: 24rpx"></div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, ref } from 'vue'
import { onPullDownRefresh, onShow } from '@/uni/lifecycle'
import { getRank } from '@/api/rank'
import { getMetrics } from '@/api/season'
import type { MetricVO, RankRow, RankVO } from '@/api/types'
import { cnNo } from '@/utils/text'

const data = ref<RankVO | null>(null)
const metrics = ref<MetricVO[]>([])
const metric = ref('all')
let timer: ReturnType<typeof setInterval> | null = null

/** 口径与计分一致：Q ＝ 累计竞标量 ÷ 本类首轮门槛（后端 BidEngine 同一套算法） */
const metricTabs = computed(() => [
  { key: 'all', label: '综合日均' },
  ...metrics.value.map((m) => ({ key: m.code, label: `${m.name}日均` })),
])

const rows = computed(() => data.value?.rows || [])

/** 首轮门槛 A/B/C 都没配：倍数退化为「累计 ÷ 本轮分配目标」 */
const gatesMissing = computed(() => {
  const d = data.value
  if (!d) return false
  return d.firstGateA == null && d.firstGateB == null && d.firstGateC == null
})

const updatedTime = computed(() => {
  const s = data.value?.updatedAt || ''
  const t = s.slice(11, 16)
  return t || '—'
})

function barWidth(q: number) {
  return `${Math.min(100, Math.max(4, (q / 2.5) * 100))}%`
}

/** 指标简称取首字：存款→存、贷款→贷、财富→财 */
function metricAbbr(m: MetricVO) {
  return (m.name || m.name || '').slice(0, 1)
}

function qOf(row: RankRow, code: string) {
  const v = row.qByMetric?.[code]
  return (Number(v) || 0).toFixed(2)
}

async function load() {
  try {
    if (!metrics.value.length) metrics.value = await getMetrics()
    data.value = await getRank(metric.value)
  } catch (e) {
    // 已提示
  }
}

function switchMetric(key: string) {
  if (metric.value === key) return
  metric.value = key
  load()
}

/** 页面可见时每 20 秒拉一次，保证与库里数据实时一致 */
function startTimer() {
  stopTimer()
  timer = setInterval(load, 20000)
}

function stopTimer() {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
}

onShow(() => {
  load()
  startTimer()
})
onBeforeUnmount(stopTimer)
onPullDownRefresh(async () => {
  await load()
  uni.stopPullDownRefresh()
})
</script>

<style lang="scss" scoped>
.page {
  min-height: 100%;
  background: $c-page-bg;
}
/* 顶部蓝色区域：与工作台（Home）的头图完全一致 */
.hero {
  @include hero-decor;
  background: $g-hero;
  padding: 36rpx $page-padding 30rpx;
  color: $c-text-on-primary;
  border-radius: 0 0 $r-lg $r-lg;
  box-shadow: $sh-inset-top;
}
.hero-t {
  font-size: $fs-title;
  font-weight: $fw-black;
  letter-spacing: 0.5rpx;
}
.hero-s {
  margin-top: 8rpx;
  font-size: $fs-xs;
  color: $c-text-on-primary-dim;
  @include tnum;
}
.rhead {
  background: #ffffff;
  padding: 18rpx $page-padding 16rpx;
}
.mtabs {
  display: flex;
  gap: 12rpx;
  margin-top: 18rpx;
}
.mtab {
  flex: 1 1 0;
  min-width: 0;
  padding: 12rpx 0;
  text-align: center;
  border-radius: $r-pill;
  background: #ffffff;
  border: 1rpx solid $c-border;
  font-size: 19rpx;
  color: $c-text-3;
  @include ellipsis;
  &.cur {
    background: $c-primary;
    border-color: $c-primary;
    color: #ffffff;
    font-weight: $fw-bold;
  }
}
.sumrow {
  display: flex;
  gap: 12rpx;
  margin: 16rpx $page-padding 0;
}
.sumcell {
  flex: 1 1 0;
  min-width: 0;
  @include flex(center, center, column);
  padding: 18rpx 6rpx;
  background: #ffffff;
  border: 1rpx solid $c-border;
  border-radius: $r-md;
}
.sv {
  font-size: 40rpx;
  font-weight: $fw-black;
  color: $c-text-1;
  @include tnum;
  &.red {
    color: $c-danger;
  }
}
.sl {
  margin-top: 4rpx;
  font-size: 19rpx;
  color: $c-text-3;
  text-align: center;
}
.legend {
  @include flex(flex-start, center);
  flex-wrap: wrap;
  gap: 10rpx 18rpx;
  margin: 14rpx $page-padding 0;
}
.lg {
  @include flex(flex-start, center);
  font-size: 19rpx;
  color: $c-text-3;
}
.sq {
  width: 14rpx;
  height: 14rpx;
  border-radius: 3rpx;
  margin-right: 6rpx;
  &.s4 {
    background: $c-tier-4;
  }
  &.s3 {
    background: $c-tier-3;
  }
  &.s2 {
    background: $c-tier-2;
  }
  &.s1 {
    background: $c-tier-1;
  }
}
.note {
  margin: 10rpx $page-padding 0;
  padding: 10rpx 14rpx;
  border-radius: $r-sm;
  background: #fff8e8;
  border: 1rpx solid #f0dcae;
  color: #8a6a1f;
  font-size: 19rpx;
  line-height: 1.6;
}
.list {
  padding: 12rpx $page-padding 0;
}
.row {
  display: flex;
  padding: 16rpx 16rpx 14rpx;
  margin-bottom: 10rpx;
  background: #ffffff;
  border: 1rpx solid $c-divider;
  border-radius: $r-md;
  &.me {
    background: $c-me-row-bg;
    border-color: rgba(230, 0, 57, 0.24);
  }
}
.rk {
  width: 46rpx;
  flex-shrink: 0;
  font-size: 36rpx;
  font-weight: $fw-black;
  color: $c-text-3;
  @include tnum;
  line-height: 1.15;
  &.rk1 {
    color: $c-primary;
  }
  &.rk2 {
    color: $c-primary;
  }
  &.rk3 {
    color: $c-primary;
  }
  &.rkme {
    color: $c-danger;
  }
}
.body {
  flex: 1;
  min-width: 0;
}
.l1 {
  @include flex(flex-start, center);
  gap: 8rpx;
  .nm {
    font-size: $fs-sm;
    font-weight: $fw-bold;
    color: $c-text-1;
    max-width: 220rpx;
    @include ellipsis;
  }
  .cls {
    font-size: 19rpx;
    color: $c-text-3;
    flex-shrink: 0;
  }
  .q {
    margin-left: auto;
    font-size: $fs-sm;
    font-weight: $fw-black;
    color: $c-primary;
    @include tnum;
  }
}
.metag {
  padding: 2rpx 8rpx;
  border-radius: $r-xs;
  background: $c-danger-soft-bg;
  color: $c-danger;
  font-size: 17rpx;
  font-weight: $fw-bold;
  flex-shrink: 0;
}
.advpill {
  padding: 2rpx 10rpx;
  border-radius: $r-xs;
  background: $c-tag-green-bg;
  color: $c-success-text;
  font-size: 17rpx;
  font-weight: $fw-bold;
  flex-shrink: 0;
  &.bad {
    background: $c-tag-red-bg;
    color: $c-danger;
  }
}
.bar {
  height: 10rpx;
  margin: 10rpx 0 8rpx;
  border-radius: $r-pill;
  background: $c-divider;
  overflow: hidden;
}
.fill {
  height: 10rpx;
  border-radius: $r-pill;
  background: $c-primary;
  transition: width $dur-slow $ease-out;
  &.f-gray {
    background: $c-tier-1;
  }
  &.f-blue {
    background: $c-tier-2;
  }
  &.f-deep {
    background: $c-tier-3;
  }
  &.f-red {
    background: $c-tier-4;
  }
}
.l3 {
  @include flex(flex-start, center);
  gap: 16rpx;
  font-size: 19rpx;
  color: $c-text-3;
  @include tnum;
}
.empty {
  padding: 60rpx 0;
  text-align: center;
  font-size: $fs-xs;
  color: $c-text-3;
}
</style>