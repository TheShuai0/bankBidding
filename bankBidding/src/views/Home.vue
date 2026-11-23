<template>
  <div class="page">
    <div class="hero">
      <div class="hero-t">{{ seasonName || '劳动竞赛' }} · 竞标作战台</div>
      <div class="hero-s">总行分配目标 · 支行自主加价 · 多报多得</div>
      <div class="round-bar">
        <div class="rb-l">
          第{{ cnNo(data?.roundNo || 1) }}轮 {{ data?.roundStatusText || '—' }}
          <span class="rb-step">步长 {{ fmtInt(data?.stepValue) }} 万</span>
        </div>
        <div class="rb-r">
          <span class="clock">{{ clock }}</span>
        </div>
      </div>
    </div>

    <div class="sec-t">
      <div class="stl">
        <span class="sth">我本轮投标</span>
        <div class="redline"></div>
      </div>
      <span class="more" @click="go('bid')">{{ data?.submitted ? '已提交' : '待提交' }} ›</span>
    </div>

    <div class="pad">
      <div class="card">
        <div v-for="m in data?.metrics || []" :key="m.code" class="mrow">
          <div class="mdot" :style="{ background: m.color }"></div>
          <span class="mn">{{ m.name }}</span>
          <span class="mv">+{{ fmtInt(m.cum) }}<span class="mb">万累计</span></span>
          <span class="tag" :class="'tag-' + m.tagClass">{{ m.tierName }}</span>
        </div>
        <div class="kv sep">
          <span>累计申报目标合计</span>
          <span class="b red">{{ fmtInt(data?.totalTarget) }}<span class="unit">万元</span></span>
        </div>
        <div v-if="data && !data.finalRound" class="kv">
          <span>晋级判定<span class="hint">（各项需 ≥{{ fmtInt(data.myGate) }} 万）</span></span>
          <span class="b adv" :class="advCls">{{ advText }}</span>
        </div>
        <div v-else class="kv">
          <span>晋级判定</span>
          <span class="b adv ok">终轮 · 无门槛</span>
        </div>
      </div>
    </div>

    <div class="quick">
      <div class="qbtn" @click="go('bid')">
        <div class="qi">↑</div>
        <span>去竞标</span>
      </div>
      <div class="qbtn" @click="rules = true">
        <div class="qi">≡</div>
        <span>竞标规则</span>
      </div>
    </div>

    <div class="sec-t">
      <div class="stl">
        <span class="sth">总行公告</span>
        <div class="redline"></div>
      </div>
      <span class="more">{{ data?.noticeCount ?? 0 }} 条</span>
    </div>
    <div class="pad">
      <div v-for="n in notices" :key="n.id" class="card notice">
        <span class="nt">{{ n.title }}</span>
        <span class="nc">{{ n.content }}</span>
        <span class="nm">{{ fmtDateTime(n.publishTime) }} · {{ n.publisher }}</span>
      </div>
      <div v-if="!notices.length" class="card notice empty">暂无公告</div>
    </div>

    <RuleSheet v-model:show="rules" :class-code="data?.classCode || 'A'" />
    <div style="height: 24rpx"></div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onPullDownRefresh, onShow } from '@/uni/lifecycle'
import { getHomeSummary } from '@/api/home'
import type { HomeVO } from '@/api/types'
import { fmtDateTime, fmtInt } from '@/utils/format'
import { useServerClock } from '@/composables/useServerClock'
import RuleSheet from '@/components/RuleSheet.vue'
import { cnNo } from '@/utils/text'

const data = ref<HomeVO | null>(null)
const rules = ref(false)
const { now } = useServerClock(null)

const seasonName = computed(() => data.value?.seasonName || '')
const notices = computed(() => (data.value?.notices || []).slice(0, 3))

const clock = computed(() => {
  const dl = data.value?.deadlineAt
  if (!dl) return '--:--:--'
  const end = new Date(dl.replace(' ', 'T')).getTime()
  let diff = Math.floor((end - now.value) / 1000)
  if (diff <= 0) return '已截止'
  const d = Math.floor(diff / 86400)
  diff -= d * 86400
  const h = Math.floor(diff / 3600)
  diff -= h * 3600
  const m = Math.floor(diff / 60)
  const s = diff - m * 60
  const hms = [h, m, s].map((x) => String(x).padStart(2, '0')).join(':')
  return d > 0 ? `${d} 天 ${hms}` : hms
})

const advText = computed(() => {
  const d = data.value
  if (!d) return '—'
  const fails = d.advFails || []
  const total = (d.metrics || []).length || fails.length
  if (!fails.length) return `${total} 项全部达标`
  if (fails.length >= total) return `${total} 项均未达`
  return `${total - fails.length} 项达标 · ${fails.join('、')} 止步`
})
const advCls = computed(() => {
  const n = (data.value?.advFails || []).length
  return n === 0 ? 'ok' : n >= 3 ? 'bad' : 'mid'
})

async function load() {
  try {
    data.value = await getHomeSummary()
  } catch (e) {
    // 取不到真实数据时清空，避免把上一个赛季的内容当成当前赛季展示
    data.value = null
  }
}

function go(tab: 'bid' | 'rank') {
  uni.switchTab({ url: tab === 'bid' ? '/pages/bid/index' : '/pages/rank/index' })
}

onShow(load)
onPullDownRefresh(async () => {
  await load()
  uni.stopPullDownRefresh()
})
</script>

<style lang="scss" scoped>
.page {
  min-height: 100%;
  background: $c-page-bg;
  padding-bottom: 24rpx;
}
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
}
.round-bar {
  @include flex-between;
  margin-top: 24rpx;
  padding: 18rpx 20rpx;
  background: rgba(255, 255, 255, 0.14);
  border: 1rpx solid rgba(255, 255, 255, 0.22);
  border-radius: $r-lg;
  backdrop-filter: blur(6px);
  transition: background-color $dur-base $ease-out, border-color $dur-base $ease-out;
}
.rb-l {
  font-size: $fs-base;
  font-weight: $fw-bold;
}
.rb-step {
  margin-left: 12rpx;
  font-size: $fs-xxs;
  font-weight: $fw-regular;
  color: $c-text-on-primary-dim;
}
.clock {
  font-size: $fs-lg;
  font-weight: $fw-black;
  @include tnum;
}
.sec-t {
  @include flex-between;
  padding: 30rpx $page-padding 14rpx;
}
.stl {
  @include flex(flex-start, center);
}
.sth {
  font-size: $fs-base;
  font-weight: $fw-black;
  color: $c-text-1;
}
.redline {
  width: 6rpx;
  height: 26rpx;
  margin-left: 10rpx;
  border-radius: 3rpx;
  background: $c-danger;
}
.more {
  font-size: $fs-xs;
  color: $c-text-3;
}
.pad {
  padding: 0 $page-padding;
}
.card {
  @include card(#ffffff, $c-border);
  padding: 18rpx $card-pad-h;
}
.mrow {
  @include flex(flex-start, center);
  padding: 12rpx 0;
}
.mdot {
  width: 14rpx;
  height: 14rpx;
  border-radius: 50%;
  margin-right: 14rpx;
}
.mn {
  flex: 1;
  font-size: $fs-sm;
  color: $c-text-2;
}
.mv {
  font-size: $fs-value;
  font-weight: $fw-black;
  color: $c-text-1;
  @include tnum;
}
.mb {
  margin-left: 6rpx;
  font-size: $fs-xxs;
  font-weight: $fw-regular;
  color: $c-text-3;
}
.kv {
  @include flex-between;
  padding-top: 14rpx;
  font-size: $fs-sm;
  color: $c-text-2;
  &.sep {
    margin-top: 8rpx;
    border-top: 1rpx dashed rgba(3, 109, 184, 0.14);
  }
  .b {
    font-size: $fs-lg;
    font-weight: $fw-black;
    color: $c-text-1;
    @include tnum;
    &.red {
      color: $c-danger;
    }
    &.adv {
      font-size: $fs-xs;
    }
    &.ok {
      color: $c-success-text;
    }
    &.bad {
      color: $c-danger;
    }
    &.mid {
      color: #b26a00;
    }
  }
  .unit {
    font-size: $fs-xxs;
    font-weight: $fw-regular;
    color: $c-text-3;
    margin-left: 4rpx;
  }
  .hint {
    color: $c-text-3;
    font-size: $fs-xxs;
  }
}
.quick {
  display: flex;
  padding: 24rpx $page-padding 6rpx;
  gap: 18rpx;
}
.qbtn {
  flex: 1;
  @include flex(center, center, column);
  padding: 20rpx 0;
  background: $c-card-bg;
  border: 1rpx solid $c-border;
  border-radius: $r-lg;
  font-size: $fs-xs;
  color: $c-primary;
  font-weight: $fw-bold;
  @include tappable;
  .qi {
    font-size: 32rpx;
    line-height: 1;
    margin-bottom: 8rpx;
  }
}
.sumrow {
  display: flex;
  margin: 0 $page-padding;
  background: $c-card-bg;
  border: 1rpx solid $c-border;
  border-radius: $r-lg;
}
.sumcell {
  flex: 1;
  @include flex(center, center, column);
  padding: 22rpx 6rpx;
  border-right: 1rpx dashed rgba(3, 109, 184, 0.14);
  &:last-child {
    border-right: 0;
  }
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
  margin-top: 6rpx;
  font-size: $fs-xxs;
  color: $c-text-3;
  text-align: center;
}
.notice {
  margin-bottom: 14rpx;
  padding: 20rpx $card-pad-h;
  .nt {
    display: block;
    font-size: $fs-sm;
    font-weight: $fw-bold;
    color: $c-primary;
    margin-bottom: 8rpx;
  }
  .nc {
    display: block;
    font-size: $fs-xs;
    color: $c-text-2;
    line-height: 1.8;
  }
  .nm {
    display: block;
    margin-top: 10rpx;
    font-size: $fs-xxs;
    color: $c-text-3;
  }
  &.empty {
    text-align: center;
    color: $c-text-3;
    font-size: $fs-xs;
  }
}
.tag {
  padding: 4rpx 12rpx;
  border-radius: $r-xs;
  font-size: $fs-xxs;
  font-weight: $fw-bold;
  margin-left: 10rpx;
}
.tag-gray {
  background: $c-tag-gray-bg;
  color: $c-tag-gray-text;
}
.tag-blue {
  background: $c-tag-blue-bg;
  color: $c-primary;
}
.tag-deep {
  background: $c-tag-deep-bg;
  color: $c-indigo;
}
.tag-red {
  background: $c-tag-red-bg;
  color: $c-danger;
}
.tag-green {
  background: $c-tag-green-bg;
  color: $c-success-text;
}
</style>