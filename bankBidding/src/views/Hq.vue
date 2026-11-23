<template>
  <div class="page">
    <div class="hero">
      <div class="ht">总行竞标管理台</div>
      <div class="hs">{{ seasonName }} · 第{{ cnNo(season?.roundNo || 1) }}轮 · 步长 {{ fmtInt(season?.stepValue) }} 万元</div>
      <div class="hbs">
        <div class="hb" @click="goTab('board')">
          <span class="hv">{{ stat.submitted }}/{{ stat.total }}</span>
          <span class="hl">本轮已投标</span>
        </div>
        <div class="hb" @click="goTab('public')">
          <span class="hv sm">{{ stat.pub ? '已公示' : '未公示' }}</span>
          <span class="hl">公示状态</span>
        </div>
      </div>
    </div>

    <div v-if="tabs.length > 1" class="tabs">
      <div v-for="t in tabs" :key="t.key" class="tab" :class="{ cur: tab === t.key }" @click="goTab(t.key)">
        <span>{{ t.label }}</span>
        <div v-if="tab === t.key" class="tabline"></div>
      </div>
    </div>

    <div v-if="!seasonId" class="loading">加载中…</div>
    <template v-else>
      <PublicPanel v-if="tab === 'public'" :season-id="seasonId" :can-audit="canAudit" @changed="reloadStats" />
      <BoardPanel v-else ref="boardRef" :season-id="seasonId" />
    </template>

    <div v-if="canConfig" class="cfg" @click="goAdmin">赛季与配置（赛季 / 目标 / 门槛 / 机构 / 实绩 / 机构维护） ›</div>
    <div style="height: 30rpx"></div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow } from '@/uni/lifecycle'
import PublicPanel from '@/components/hq/PublicPanel.vue'
import BoardPanel from '@/components/hq/BoardPanel.vue'
import { getAudits, getOverview, getPublicRound } from '@/api/hq'
import { getSeason } from '@/api/season'
import type { SeasonVO } from '@/api/types'
import { fmtInt } from '@/utils/format'
import { cnNo } from '@/utils/text'

const season = ref<SeasonVO | null>(null)
const seasonId = computed(() => season.value?.id || 0)
const seasonName = computed(() => season.value?.name || '')
const tab = ref<'public' | 'board'>('board')
const boardRef = ref<any>(null)
const stat = ref({ submitted: 0, total: 0, pending: 0, pub: false })

const user = computed(() => {
  try {
    return JSON.parse(String(uni.getStorageSync('lb_user') || '{}'))
  } catch (e) {
    return { role: '' }
  }
})
// 取消审批角色后，结果公示的发布/撤回由竞赛办公室执行
const canAudit = computed(() => true)
const canConfig = computed(() => user.value.role === 'HQ_ADMIN')

const tabs = computed(() => {
  if (!canConfig.value) {
    return [
      { key: 'board' as const, label: '全行看板' },
      { key: 'public' as const, label: '结果公示' },
    ]
  }
  return [{ key: 'board' as const, label: '全行看板' }]
})

function goTab(key: 'board' | 'public') {
  if (tabs.value.some((x) => x.key === key)) tab.value = key
}

async function reloadStats() {
  try {
    const ov = await getOverview()
    stat.value.submitted = ov.submittedOrgs
    stat.value.total = ov.orgTotal
    stat.value.pending = ov.pendingAudits
    try {
      const p = await getPublicRound(ov.roundNo)
      stat.value.pub = p.status === 'PUBLISHED'
    } catch (e) {
      stat.value.pub = false
    }
  } catch (e) {
    // 已提示
  }
}

async function load() {
  try {
    if (!season.value) season.value = await getSeason()
    await reloadStats()
  } catch (e) {
    // 已提示
  }
}

function goAdmin() {
  uni.navigateTo({ url: '/pages/admin/index' })
}

onShow(load)
</script>

<style lang="scss" scoped>
.page {
  min-height: 100%;
  background: $c-page-bg;
}
.hero {
  @include hero-decor;
  background: $g-hero;
  padding: 32rpx $page-padding 24rpx;
  color: #ffffff;
  border-radius: 0 0 $r-lg $r-lg;
  box-shadow: $sh-inset-top;
}
.ht {
  font-size: $fs-title;
  font-weight: $fw-black;
}
.hs {
  margin-top: 8rpx;
  font-size: $fs-xxs;
  color: $c-text-on-primary-dim;
}
.hbs {
  display: flex;
  margin-top: 20rpx;
  background: rgba(255, 255, 255, 0.14);
  border: 1rpx solid rgba(255, 255, 255, 0.2);
  border-radius: $r-lg;
  padding: 14rpx 0;
}
.hb {
  flex: 1;
  @include flex(center, center, column);
  .hv {
    font-size: 36rpx;
    font-weight: $fw-black;
    @include tnum;
    &.sm {
      font-size: $fs-lg;
    }
  }
  .hl {
    margin-top: 2rpx;
    font-size: 18rpx;
    color: $c-text-on-primary-dim;
  }
}
.tabs {
  display: flex;
  padding: 0 $page-padding;
  border-bottom: 1rpx solid $c-divider;
}
.tab {
  flex: 1;
  position: relative;
  padding: 22rpx 0 18rpx;
  text-align: center;
  font-size: $fs-xs;
  color: $c-text-4;
  &.cur {
    color: $c-primary;
    font-weight: $fw-black;
  }
}
.tabline {
  position: absolute;
  left: 50%;
  bottom: 0;
  width: 48rpx;
  height: 4rpx;
  margin-left: -24rpx;
  border-radius: 2rpx;
  background: $c-primary;
}
.loading {
  padding: 80rpx 0;
  text-align: center;
  font-size: $fs-xs;
  color: $c-text-3;
}
.cfg {
  margin: 16rpx $page-padding 0;
  padding: 22rpx 20rpx;
  background: $c-card-bg;
  border: 1rpx solid $c-border;
  border-radius: $r-md;
  font-size: $fs-xs;
  color: $c-primary;
  text-align: center;
}
</style>