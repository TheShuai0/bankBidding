<template>
  <div class="pub">
    <div class="rtabs">
      <div
        v-for="r in rounds"
        :key="r.roundNo"
        class="rt"
        :class="{ cur: r.roundNo === roundNo }"
        @click="switchRound(r.roundNo)"
      >
        <span class="rn">第{{ cnNo(r.roundNo) }}轮</span>
        <span class="rs">{{ r.statusText }}</span>
      </div>
    </div>

    <div class="statcard">
      <div class="sh">
        <span class="st">公示状态</span>
        <span class="stag" :class="statusCls">{{ data?.statusText || '未公示' }}</span>
      </div>
      <div class="sumrow">
        <div class="sc">
          <span class="sv">{{ data?.orgTotal ?? 0 }}</span>
          <span class="sl">参与机构</span>
        </div>
        <div class="sc">
          <span class="sv">{{ data?.submitCount ?? 0 }}</span>
          <span class="sl">已申报</span>
        </div>
        <div class="sc">
          <span class="sv green">{{ data?.passCount ?? 0 }}</span>
          <span class="sl">审核通过</span>
        </div>
        <div class="sc">
          <span class="sv">{{ data?.absentCount ?? 0 }}</span>
          <span class="sl">未参与</span>
        </div>
      </div>
      <span v-if="data?.publicTime" class="ptime">发布于 {{ fmtDateTime(data.publicTime) }} · {{ data.publicBy }}</span>
      <span v-if="data?.cancelReason" class="preason">撤销原因：{{ data.cancelReason }}</span>
    </div>

    <div v-if="props.canAudit" class="acts">
      <div v-if="data?.status !== 'PUBLISHED'" class="btn primary" @click="publish">发布本轮公示</div>
      <div v-else class="btn danger" @click="cancel">撤销公示</div>
    </div>
    <div v-else class="tip">公示发布由行领导操作，此处为只读视图。</div>
    <span class="hint">
      公示仅对支行可见「审核通过」的申报；发布后本轮进入已公示状态，公示结果作为赛季计分依据。
    </span>

    <div v-for="row in data?.rows || []" :key="row.orgId" class="prow">
      <div class="ph">
        <span class="pn">{{ row.orgName }}</span>
        <span class="pc">{{ row.className }}</span>
        <span class="ptag" :class="'tag-' + row.tagClass">{{ row.tierName }}</span>
        <span class="pq">{{ row.q.toFixed(2) }}×</span>
      </div>
      <div class="pbody">
        <div v-for="m in metrics" :key="m.code" class="pline">
          <div class="fdot" :style="{ background: m.color }"></div>
          <span class="pm">{{ m.name }}</span>
          <span class="pv">+{{ fmtInt(row.add?.[m.code]) }}</span>
          <span class="pt">目标 {{ fmtInt(row.target?.[m.code]) }}</span>
        </div>
      </div>
    </div>
    <div v-if="!(data?.rows || []).length" class="empty">本轮暂无已通过的申报</div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { cancelPublic, getPublicRound, publishRound } from '@/api/hq'
import { getGates, getMetrics } from '@/api/season'
import type { GateVO, MetricVO, PublicRound } from '@/api/types'
import { fmtDateTime, fmtInt } from '@/utils/format'
import { cnNo } from '@/utils/text'

const props = withDefaults(defineProps<{ seasonId: string | number; canAudit?: boolean }>(), { canAudit: false })
const emit = defineEmits<{ (e: 'changed'): void }>()

const data = ref<PublicRound | null>(null)
const roundNo = ref(1)
const rounds = ref<GateVO[]>([])
const metrics = ref<MetricVO[]>([])

const statusCls = computed(() => {
  const s = data.value?.status
  if (s === 'PUBLISHED') return 'green'
  if (s === 'PUBLISHING') return 'blue'
  return 'gray'
})

async function load() {
  if (!props.seasonId) return
  try {
    if (!metrics.value.length) metrics.value = await getMetrics()
    data.value = await getPublicRound(roundNo.value)
  } catch (e) {
    // 已提示
  }
}

function switchRound(no: number) {
  roundNo.value = no
  load()
}

function publish() {
  uni.showModal({
    title: '发布本轮公示',
    content: `第${cnNo(roundNo.value)}轮将向全行公示已审核通过的申报，确认发布？`,
    confirmText: '确认发布',
    success: async (res) => {
      if (!res.confirm) return
      try {
        data.value = await publishRound(roundNo.value)
        uni.showToast({ title: '已发布', icon: 'success' })
        emit('changed')
        await load()
      } catch (e: any) {
        uni.showToast({ title: e?.message || '发布失败', icon: 'none', duration: 2800 })
      }
    },
  })
}

function cancel() {
  uni.showModal({
    title: '撤销公示',
    editable: true,
    placeholderText: '请填写撤销原因',
    success: async (res: any) => {
      if (!res.confirm) return
      const reason = String(res.content || '').trim()
      if (!reason) {
        uni.showToast({ title: '请填写撤销原因', icon: 'none' })
        return
      }
      try {
        data.value = await cancelPublic(roundNo.value, reason)
        uni.showToast({ title: '已撤销', icon: 'none' })
        emit('changed')
        await load()
      } catch (e: any) {
        uni.showToast({ title: e?.message || '撤销失败', icon: 'none', duration: 2800 })
      }
    },
  })
}

watch(
  () => props.seasonId,
  async () => {
    if (!props.seasonId) return
    if (!rounds.value.length) rounds.value = await getGates()
    roundNo.value = rounds.value.find((r) => r.status === 'CLOSED' || r.status === 'PUBLISHED')?.roundNo || 1
    load()
  },
  { immediate: true }
)
</script>

<style lang="scss" scoped>
.pub {
  padding: 0 $page-padding 24rpx;
}
.rtabs {
  display: flex;
  gap: 10rpx;
  padding: 6rpx 0 14rpx;
}
.rt {
  flex: 1;
  padding: 12rpx 8rpx;
  border-radius: $r-md;
  background: $c-locked-bg;
  border: 1rpx solid $c-border;
  @include flex(center, center, column);
  &.cur {
    background: $c-primary;
    border-color: $c-primary;
    .rn,
    .rs {
      color: #ffffff;
    }
  }
}
.rn {
  font-size: $fs-xs;
  font-weight: $fw-bold;
  color: $c-text-2;
}
.rs {
  margin-top: 2rpx;
  font-size: 19rpx;
  color: $c-text-3;
}
.statcard {
  @include card($c-card-bg, $c-border);
  padding: 18rpx 20rpx;
}
.sh {
  @include flex-between;
  padding-bottom: 12rpx;
  border-bottom: 1rpx dashed rgba(3, 109, 184, 0.16);
}
.st {
  font-size: $fs-sm;
  font-weight: $fw-black;
  color: $c-text-1;
}
.stag {
  padding: 2rpx 14rpx;
  border-radius: $r-xs;
  font-size: 19rpx;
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
.sumrow {
  display: flex;
  padding-top: 12rpx;
}
.sc {
  flex: 1;
  @include flex(center, center, column);
}
.sv {
  font-size: 36rpx;
  font-weight: $fw-black;
  color: $c-text-1;
  @include tnum;
  &.green {
    color: $c-success-text;
  }
}
.sl {
  margin-top: 2rpx;
  font-size: 18rpx;
  color: $c-text-3;
}
.ptime {
  display: block;
  margin-top: 10rpx;
  font-size: 18rpx;
  color: $c-text-3;
}
.preason {
  display: block;
  margin-top: 4rpx;
  font-size: 18rpx;
  color: $c-danger-deep;
}
.acts {
  padding: 16rpx 0 0;
}
.btn {
  height: 88rpx;
  border-radius: $r-md;
  @include flex(center, center);
  font-size: $fs-base;
  font-weight: $fw-bold;
  &.primary {
    background: $g-button;
    color: #ffffff;
    box-shadow: $sh-button;
  }
  &.danger {
    background: #ffffff;
    border: 1rpx solid rgba(230, 0, 57, 0.42);
    color: $c-danger;
  }
}
.tip {
  margin-top: 12rpx;
  padding: 12rpx 16rpx;
  border-radius: $r-sm;
  background: $c-locked-bg;
  border: 1rpx dashed $c-border-neutral;
  font-size: 19rpx;
  color: $c-text-4;
  line-height: 1.7;
}
.hint {
  display: block;
  padding: 10rpx 2rpx 16rpx;
  font-size: 18rpx;
  color: $c-text-3;
  line-height: 1.7;
}
.prow {
  @include card(#ffffff, $c-border);
  padding: 14rpx 18rpx;
  margin-bottom: 10rpx;
}
.ph {
  @include flex(flex-start, center);
  .pn {
    font-size: $fs-sm;
    font-weight: $fw-bold;
    color: $c-text-1;
    max-width: 260rpx;
    @include ellipsis;
  }
  .pc {
    margin-left: 8rpx;
    font-size: 18rpx;
    color: $c-text-3;
  }
  .pq {
    margin-left: auto;
    font-size: $fs-sm;
    font-weight: $fw-black;
    color: $c-primary;
    @include tnum;
  }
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
.ptag {
  margin-left: 10rpx;
  padding: 1rpx 8rpx;
  border-radius: $r-xs;
  font-size: 18rpx;
  font-weight: $fw-bold;
}
.pbody {
  padding-top: 6rpx;
}
.pline {
  @include flex(flex-start, center);
  padding: 2rpx 0;
}
.fdot {
  width: 9rpx;
  height: 9rpx;
  border-radius: 50%;
  margin-right: 8rpx;
}
.pm {
  width: 110rpx;
  font-size: 18rpx;
  color: $c-text-4;
}
.pv {
  font-size: $fs-xs;
  font-weight: $fw-bold;
  color: $c-text-1;
  @include tnum;
}
.pt {
  margin-left: 10rpx;
  font-size: 18rpx;
  color: $c-text-3;
  @include tnum;
}
.empty {
  padding: 50rpx 0;
  text-align: center;
  font-size: $fs-xs;
  color: $c-text-3;
}
</style>