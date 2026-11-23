<template>
  <div class="board">

    <div class="sec">
      <div class="sh"><span class="st">晋级漏斗</span><span class="sh2">投标 → 晋级 → 下一轮（家）</span></div>
      <div class="flow">
        <template v-for="(f, i) in flowSteps" :key="i">
          <div class="fstep" :class="{ adv: f.kind === 'adv', cur: f.cur }">
            <span class="fv">{{ f.value }}<span class="ft">/{{ ov?.orgTotal ?? 0 }}</span></span>
            <span class="fl">{{ f.label }}</span>
          </div>
          <span v-if="i < flowSteps.length - 1" class="farrow">›</span>
        </template>
      </div>
      <div v-if="!flowSteps.length" class="fempty">暂无轮次数据</div>
      <div class="fnote">
        各项目指标独立晋级：按项计 {{ maxItems }} 项为满额；未达门槛的项目保留当轮累计竞标量，但不再获得后续加投机会
      </div>
    </div>

    <div class="sec">
      <div class="sh"><span class="st">本轮基准与全行申报</span><span class="sh2">分配 / 累计加投</span></div>
      <div v-for="m in ov?.metrics || []" :key="m.code" class="planrow">
        <div class="prh">
          <div class="fdot" :style="{ background: m.color }"></div>
          <span class="prn">{{ m.name }}</span>
        </div>
        <div class="prv">{{ fmtInt(m.target) }}<span class="pru">万·申报合计</span></div>
        <div class="prd">
          分配 {{ fmtInt(m.alloc) }} ／ 累计加投 +{{ fmtInt(m.cum) }}<span class="prp">（{{ pctOf(m) }}）</span>
        </div>
      </div>
      <div class="plantotal">
        <span class="ptl">全行申报总额较分配目标</span>
        <span class="ptv">{{ upliftText }}</span>
      </div>
    </div>

    <div class="sec">
      <div class="sh"><span class="st">加投倍数分布</span><span class="sh2">全行平均 {{ (ov?.avgQ ?? 0).toFixed(2) }}×</span></div>
      <div v-for="b in ov?.tiers || []" :key="b.name" class="brow">
        <span class="bn">{{ b.name }}</span>
        <div class="bbar"><div class="bfill" :class="'f-' + b.tagClass" :style="{ width: Math.max(3, b.pct) + '%' }"></div></div>
        <span class="bc">{{ b.count }} 家</span>
        <span class="bp">{{ b.pct }}%</span>
      </div>
      <span v-if="ov?.qDelta !== null && ov?.qDelta !== undefined" class="delta">
        较上一轮 {{ ov.qDelta > 0 ? '上升' : '下降' }} {{ Math.abs(ov.qDelta).toFixed(2) }}×
      </span>
    </div>

    <div class="sec">
      <div class="sh"><span class="st">三项指标分布</span><span class="sh2">加投倍数 / 晋级机构</span></div>
      <div v-for="m in ov?.metrics || []" :key="m.code" class="mrow">
        <div class="fdot" :style="{ background: m.color }"></div>
        <span class="mn">{{ m.name }}</span>
        <span class="mv">{{ m.avgQ.toFixed(2) }}×</span>
        <span class="ma">{{ fmtInt(m.cum) }}<span class="mu">万累计</span></span>
        <span class="madv">{{ m.advanced }} 家晋级</span>
      </div>
    </div>

    <div class="sec">
      <div class="sh">
        <span class="st">未参与机构（{{ ov?.absentOrgs ?? 0 }} 家）</span>
      </div>
      <div class="absent">
        <span v-for="n in ov?.absentNames || []" :key="n" class="ab">{{ n }}</span>
        <span v-if="!(ov?.absentNames || []).length" class="abnone">全部参与</span>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { getOverview } from '@/api/hq'
import type { OverviewVO } from '@/api/types'
import { fmtInt } from '@/utils/format'
import { cnNo } from '@/utils/text'

const props = defineProps<{ seasonId: string | number }>()

const ov = ref<OverviewVO | null>(null)

function pctOf(m: { alloc: number; cum: number }) {
  const alloc = Number(m.alloc || 0)
  if (!alloc) return '—'
  const pct = (Number(m.cum || 0) / alloc) * 100
  return `+${pct.toFixed(1)}%`
}

const upliftText = computed(() => {
  const alloc = ov.value?.allocTotal || 0
  const target = ov.value?.targetTotal || 0
  if (!alloc) return '—'
  const pct = (target / alloc - 1) * 100
  return `${pct >= 0 ? '+' : ''}${pct.toFixed(1)}%`
})

const maxItems = computed(() => {
  const n = (ov.value?.orgTotal || 0) * (ov.value?.metrics?.length || 0)
  return n > 0 ? n : 36
})

const flowSteps = computed(() => {
  const list = ov.value?.roundFlow || []
  const out: { kind: 'bid' | 'adv'; label: string; value: number; cur: boolean }[] = []
  list.forEach((r) => {
    out.push({
      kind: 'bid',
      label: `第${cnNo(r.roundNo)}轮投标`,
      value: r.bidOrgs,
      cur: r.roundNo === ov.value?.roundNo,
    })
    if (!r.finalRound) {
      out.push({ kind: 'adv', label: `晋级第${cnNo(r.roundNo + 1)}轮`, value: r.advancedOrgs, cur: false })
    }
  })
  return out
})

async function load() {
  if (!props.seasonId) return
  try {
    ov.value = await getOverview()
  } catch (e) {
    // 已提示
  }
}

watch(() => props.seasonId, load, { immediate: true })
defineExpose({ load })
</script>

<style lang="scss" scoped>
.board {
  padding: 0 $page-padding 24rpx;
}

.sec {
  margin-top: 18rpx;
  @include card(#ffffff, $c-border);
  padding: 16rpx 18rpx;
}
.sh {
  @include flex-between;
  padding-bottom: 10rpx;
  border-bottom: 1rpx solid $c-divider;
}
.st {
  font-size: $fs-sm;
  font-weight: $fw-black;
  color: $c-text-1;
}
.sh2 {
  font-size: 18rpx;
  color: $c-text-3;
}
.flow {
  display: flex;
  align-items: stretch;
  gap: 4rpx;
  padding-top: 14rpx;
  overflow-x: auto;
  -webkit-overflow-scrolling: touch;
}
.fstep {
  flex: 0 0 auto;
  min-width: 118rpx;
  padding: 10rpx 8rpx;
  border-radius: $r-sm;
  background: rgba(3, 109, 184, 0.06);
  @include flex(center, center, column);
  .fv {
    font-size: 32rpx;
    font-weight: $fw-black;
    color: $c-text-1;
    @include tnum;
    line-height: 1.1;
    .ft {
      font-size: 19rpx;
      font-weight: $fw-regular;
      color: $c-text-3;
    }
  }
  .fl {
    margin-top: 4rpx;
    font-size: 17rpx;
    color: $c-text-3;
    white-space: nowrap;
  }
  &.adv {
    background: rgba(18, 166, 90, 0.1);
    .fv {
      color: #12a65a;
    }
  }
  &.cur {
    outline: 1rpx solid rgba(3, 109, 184, 0.35);
  }
}
.farrow {
  flex: 0 0 auto;
  align-self: center;
  font-size: 26rpx;
  color: $c-text-4;
}
.fempty {
  padding: 18rpx 0 6rpx;
  font-size: 19rpx;
  color: $c-text-3;
}
.fnote {
  margin-top: 10rpx;
  font-size: 19rpx;
  line-height: 1.7;
  color: $c-text-3;
}
.brow {
  @include flex(flex-start, center);
  padding: 8rpx 0;
}
.bn {
  width: 110rpx;
  font-size: 19rpx;
  color: $c-text-2;
}
.bbar {
  flex: 1;
  height: 12rpx;
  border-radius: $r-pill;
  background: $c-divider;
  overflow: hidden;
}
.bfill {
  height: 12rpx;
  border-radius: $r-pill;
  background: $c-tier-2;
  &.f-blue {
    background: $c-primary-light;
  }
  &.f-deep {
    background: $c-primary;
  }
  &.f-red {
    background: $c-indigo;
  }
  &.f-gray {
    background: $c-tier-2;
  }
  &.f-green {
    background: $c-success;
  }
}
.bc {
  width: 80rpx;
  text-align: right;
  font-size: 19rpx;
  color: $c-text-2;
  @include tnum;
}
.bp {
  width: 80rpx;
  text-align: right;
  font-size: 19rpx;
  color: $c-text-3;
  @include tnum;
}
.delta {
  display: block;
  margin-top: 6rpx;
  font-size: 18rpx;
  color: $c-text-3;
}
.mrow {
  @include flex(flex-start, center);
  padding: 8rpx 0;
}
.fdot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
  margin-right: 8rpx;
}
.mn {
  width: 100rpx;
  font-size: 19rpx;
  color: $c-text-2;
}
.mv {
  width: 110rpx;
  font-size: $fs-sm;
  font-weight: $fw-black;
  color: $c-text-1;
  @include tnum;
}
.ma {
  flex: 1;
  font-size: 19rpx;
  color: $c-text-3;
  @include tnum;
  .mu {
    margin-left: 2rpx;
    font-size: 17rpx;
    color: $c-text-3;
  }
}
.madv {
  font-size: 18rpx;
  color: $c-success-text;
}
.planrow {
  padding: 16rpx 0 14rpx;
  border-bottom: 1rpx dashed $c-divider;
  &:last-of-type {
    border-bottom: 0;
  }
  .prh {
    @include flex(flex-start, center);
  }
  .prn {
    font-size: 20rpx;
    color: $c-text-2;
  }
  .prv {
    margin-top: 6rpx;
    font-size: 40rpx;
    font-weight: $fw-black;
    color: $c-text-1;
    line-height: 1.1;
    @include tnum;
    .pru {
      margin-left: 6rpx;
      font-size: 19rpx;
      font-weight: $fw-regular;
      color: $c-text-3;
    }
  }
  .prd {
    margin-top: 6rpx;
    font-size: 19rpx;
    color: $c-text-3;
    @include tnum;
    .prp {
      color: $c-danger;
      font-weight: $fw-bold;
    }
  }
}
.plantotal {
  @include flex-between;
  margin-top: 12rpx;
  padding-top: 14rpx;
  border-top: 1rpx solid $c-divider;
  .ptl {
    font-size: 19rpx;
    color: $c-text-3;
  }
  .ptv {
    font-size: 24rpx;
    font-weight: $fw-black;
    color: $c-danger;
    @include tnum;
  }
}
.absent {
  display: flex;
  flex-wrap: wrap;
  gap: 8rpx;
  padding-top: 12rpx;
}
.ab {
  padding: 4rpx 12rpx;
  border-radius: $r-xs;
  background: $c-tag-gray-bg;
  color: $c-tag-gray-text;
  font-size: 18rpx;
}
.abnone {
  font-size: 19rpx;
  color: $c-success-text;
}
</style>