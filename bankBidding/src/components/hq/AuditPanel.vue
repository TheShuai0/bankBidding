<template>
  <div class="audit">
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

    <div class="chips">
      <div v-for="c in chips" :key="c.key" class="chip" :class="{ cur: status === c.key }" @click="switchStatus(c.key)">
        <span>{{ c.label }}</span>
      </div>
    </div>

    <div class="sumline">
      <span>共 {{ total }} 家 · 待审 {{ pendingCount }} 家</span>
      <span class="refresh" @click="load()">刷新</span>
    </div>

    <div v-for="it in items" :key="it.orgId" class="acard">
      <div class="ah">
        <span class="an">{{ it.orgName }}</span>
        <span class="ac">{{ it.className }}</span>
        <span class="atag" :class="tagOf(it.status)">{{ it.statusText }}</span>
      </div>
      <div class="ad">
        <div v-for="m in metrics" :key="m.code" class="aline">
          <div class="fdot" :style="{ background: m.color }"></div>
          <span class="am">{{ m.name }} 加投</span>
          <span class="av">+{{ fmtInt(it.add?.[m.code]) }}</span>
          <span class="acu">／ 累计 {{ fmtInt(it.cum?.[m.code]) }}</span>
          <span class="atg" :class="gateCls(it, m.code)">
            {{ gateText(it, m.code) }}
          </span>
        </div>
        <div class="asum">
          <span>综合加投 {{ it.q.toFixed(2) }}× · {{ it.tierName }}</span>
          <span v-if="!it.advNeed || it.advPass >= 3" class="advok">三项晋级</span>
          <span v-else-if="it.advPass === 0" class="advno">全部止步</span>
          <span v-else class="advmid">{{ it.advPass }} 项晋级 · {{ 3 - it.advPass }} 项止步</span>
        </div>
        <span v-if="it.advFails && it.advFails.length" class="afail">
          止步：{{ it.advFails.join('、') }}（本轮需 ≥{{ fmtInt(it.advNeed) }} 万）
        </span>
        <span v-if="it.submitTime" class="atime">提交于 {{ fmtDateTime(it.submitTime) }}</span>
        <span v-if="it.remark && it.status === 'AUDIT_REJECT'" class="aremark">退回原因：{{ it.remark }}</span>
      </div>
      <div v-if="it.status === 'SUBMITTED' && props.canAudit" class="acts">
        <div class="ok" @click="pass(it)">审核通过</div>
        <div class="no" @click="reject(it)">退回补充</div>
      </div>
      <div v-else class="acts done">
        <span>已由 {{ it.auditorName || '总行' }} 于 {{ it.auditTime ? fmtDateTime(it.auditTime) : '—' }} 处理</span>
      </div>
    </div>

    <div v-if="!items.length" class="empty">该轮次暂无申报</div>

    <div v-if="total > items.length" class="morebtn" @click="loadMore">加载更多（{{ items.length }}/{{ total }}）</div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { getAudits, passAudit, rejectAudit } from '@/api/hq'
import { getGates } from '@/api/season'
import { getMetrics } from '@/api/season'
import type { AuditItem, GateVO, MetricVO } from '@/api/types'
import { fmtDateTime, fmtInt } from '@/utils/format'
import { cnNo } from '@/utils/text'

const props = withDefaults(defineProps<{ seasonId: string | number; canAudit?: boolean }>(), { canAudit: false })
const emit = defineEmits<{ (e: 'changed'): void }>()

const items = ref<AuditItem[]>([])
const total = ref(0)
const page = ref(1)
const status = ref('PENDING')
const roundNo = ref(1)
const metrics = ref<MetricVO[]>([])
const rounds = ref<GateVO[]>([])
const allForCount = ref<AuditItem[]>([])

const chips = [
  { key: 'PENDING', label: '待审核' },
  { key: 'AUDIT_PASS', label: '已通过' },
  { key: 'AUDIT_REJECT', label: '已退回' },
  { key: '', label: '全部' },
]

const pendingCount = computed(() => allForCount.value.filter((x) => x.status === 'SUBMITTED').length)

function tagOf(s: string) {
  return s === 'AUDIT_PASS' ? 'green' : s === 'AUDIT_REJECT' ? 'red' : 'gray'
}

function gateCls(it: AuditItem, code: string) {
  if (!it.advNeed) return 'gray'
  const add = Number(it.add?.[code] || 0)
  return add >= it.advNeed ? 'green' : 'red'
}

function gateText(it: AuditItem, code: string) {
  if (!it.advNeed) return '终轮'
  return Number(it.add?.[code] || 0) >= it.advNeed ? '晋级' : '止步'
}

async function load(reset = true) {
  if (!props.seasonId) return
  try {
    if (!metrics.value.length) metrics.value = await getMetrics()
    if (!rounds.value.length) rounds.value = await getGates()
    if (reset) page.value = 1
    const res = await getAudits(roundNo.value, status.value || undefined, page.value, 30)
    items.value = reset ? res.list : items.value.concat(res.list)
    total.value = res.total
    const all = await getAudits(roundNo.value, undefined, 1, 100)
    allForCount.value = all.list
  } catch (e) {
    // 已提示
  }
}

function loadMore() {
  page.value += 1
  load(false)
}

function switchRound(no: number) {
  roundNo.value = no
  load()
}

function switchStatus(k: string) {
  status.value = k
  load()
}

function pass(it: AuditItem) {
  uni.showModal({
    title: '审核通过',
    content: `${it.orgName} 第${cnNo(roundNo.value)}轮申报，确认通过？`,
    confirmText: '通过',
    success: async (res) => {
      if (!res.confirm) return
      try {
        await passAudit({ roundNo: roundNo.value, orgIds: [Number(it.orgId)] })
        uni.showToast({ title: '已通过', icon: 'success' })
        await load()
        emit('changed')
      } catch (e: any) {
        uni.showToast({ title: e?.message || '操作失败', icon: 'none', duration: 2600 })
      }
    },
  })
}

function reject(it: AuditItem) {
  uni.showModal({
    title: '退回补充',
    editable: true,
    placeholderText: '请填写退回原因（支行可见）',
    success: async (res: any) => {
      if (!res.confirm) return
      const remark = String(res.content || '').trim()
      if (!remark) {
        uni.showToast({ title: '请填写退回原因', icon: 'none' })
        return
      }
      try {
        await rejectAudit({ roundNo: roundNo.value, orgIds: [Number(it.orgId)], remark })
        uni.showToast({ title: '已退回', icon: 'none' })
        await load()
        emit('changed')
      } catch (e: any) {
        uni.showToast({ title: e?.message || '操作失败', icon: 'none', duration: 2600 })
      }
    },
  })
}

watch(
  () => props.seasonId,
  async () => {
    if (!props.seasonId) return
    if (!rounds.value.length) rounds.value = await getGates()
    roundNo.value = rounds.value.find((r) => r.status === 'RUNNING')?.roundNo || rounds.value[0]?.roundNo || 1
    load()
  },
  { immediate: true }
)
</script>

<style lang="scss" scoped>
.audit {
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
.chips {
  display: flex;
  gap: 10rpx;
  padding-bottom: 12rpx;
}
.chip {
  padding: 8rpx 22rpx;
  border-radius: $r-pill;
  background: $c-locked-bg;
  border: 1rpx solid $c-divider;
  font-size: $fs-xxs;
  color: $c-text-4;
  &.cur {
    background: $c-tag-blue-bg;
    border-color: $c-border-strong;
    color: $c-primary;
    font-weight: $fw-bold;
  }
}
.sumline {
  @include flex-between;
  padding: 4rpx 0 12rpx;
  font-size: 19rpx;
  color: $c-text-3;
  .refresh {
    color: $c-primary;
  }
}
.acard {
  @include card(#ffffff, $c-border);
  padding: 18rpx 20rpx;
  margin-bottom: 12rpx;
}
.ah {
  @include flex(flex-start, center);
  padding-bottom: 10rpx;
  border-bottom: 1rpx solid $c-divider;
}
.an {
  font-size: $fs-sm;
  font-weight: $fw-black;
  color: $c-text-1;
  max-width: 300rpx;
  @include ellipsis;
}
.ac {
  margin-left: 8rpx;
  font-size: 19rpx;
  color: $c-text-3;
}
.atag {
  margin-left: auto;
  padding: 2rpx 12rpx;
  border-radius: $r-xs;
  font-size: 19rpx;
  font-weight: $fw-bold;
  &.green {
    background: $c-tag-green-bg;
    color: $c-success-text;
  }
  &.red {
    background: $c-tag-red-bg;
    color: $c-danger;
  }
  &.gray {
    background: $c-tag-gray-bg;
    color: $c-tag-gray-text;
  }
}
.ad {
  padding-top: 10rpx;
}
.aline {
  @include flex(flex-start, center);
  padding: 4rpx 0;
}
.fdot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
  margin-right: 8rpx;
}
.am {
  font-size: 19rpx;
  color: $c-text-3;
  width: 140rpx;
}
.av {
  font-size: $fs-xs;
  font-weight: $fw-bold;
  color: $c-text-1;
  @include tnum;
}
.acu {
  margin-left: 6rpx;
  font-size: 19rpx;
  color: $c-text-3;
}
.atg {
  margin-left: auto;
  padding: 1rpx 8rpx;
  border-radius: $r-xs;
  font-size: 18rpx;
  &.green {
    background: $c-tag-green-bg;
    color: $c-success-text;
  }
  &.red {
    background: $c-tag-red-bg;
    color: $c-danger;
  }
  &.gray {
    background: $c-tag-gray-bg;
    color: $c-tag-gray-text;
  }
}
.asum {
  @include flex-between;
  margin-top: 8rpx;
  padding-top: 8rpx;
  border-top: 1rpx dashed rgba(3, 109, 184, 0.12);
  font-size: 19rpx;
  color: $c-text-2;
  .advok {
    color: $c-success-text;
    font-weight: $fw-bold;
  }
  .advno {
    color: $c-danger;
    font-weight: $fw-bold;
  }
  .advmid {
    color: #b26a00;
    font-weight: $fw-bold;
  }
}
.afail {
  display: block;
  margin-top: 4rpx;
  font-size: 19rpx;
  color: $c-danger-deep;
}
.atime {
  display: block;
  margin-top: 4rpx;
  font-size: 18rpx;
  color: $c-text-3;
}
.aremark {
  display: block;
  margin-top: 4rpx;
  font-size: 18rpx;
  color: $c-danger-deep;
}
.acts {
  display: flex;
  gap: 12rpx;
  margin-top: 14rpx;
  .ok,
  .no {
    flex: 1;
    height: 72rpx;
    border-radius: $r-md;
    @include flex(center, center);
    font-size: $fs-sm;
    font-weight: $fw-bold;
  }
  .ok {
    background: $g-button;
    color: #ffffff;
  }
  .no {
    background: #ffffff;
    border: 1rpx solid rgba(230, 0, 57, 0.4);
    color: $c-danger;
  }
  &.done {
    font-size: 19rpx;
    color: $c-text-3;
  }
}
.empty {
  padding: 60rpx 0;
  text-align: center;
  font-size: $fs-xs;
  color: $c-text-3;
}
.morebtn {
  margin-top: 8rpx;
  padding: 20rpx 0;
  text-align: center;
  font-size: $fs-xs;
  color: $c-primary;
}
</style>