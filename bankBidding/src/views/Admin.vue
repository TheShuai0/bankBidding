<template>
  <div class="page">
    <div class="head">
      <div class="hl">
        <span class="ht">赛季与配置</span>
        <span class="hs">总行竞赛办公室 · 赛季 / 目标 / 规则 / 机构 / 实绩计分</span>
      </div>
      <span class="back" @click="back">返回 ›</span>
    </div>

    <div scroll-x class="tabs" :show-scrollbar="false">
      <div class="tabswrap">
        <div v-for="t in tabs" :key="t.key" class="tab" :class="{ cur: tab === t.key }" @click="tab = t.key as any">
          <span>{{ t.label }}</span>
        </div>
      </div>
    </div>

    <div v-if="loading" class="loading">加载中…</div>
    <template v-else>
      <SeasonPanel v-if="tab === 'season'" :season-id="seasonId" @pick="pickSeason" />
      <OrgPanel v-else-if="tab === 'org'" />
      <PerfPanel v-else :season-id="seasonId" />
    </template>
    <div style="height: 30rpx"></div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onLoad } from '@/uni/lifecycle'
import SeasonPanel from '@/components/admin/SeasonPanel.vue'
import OrgPanel from '@/components/admin/OrgPanel.vue'
import PerfPanel from '@/components/admin/PerfPanel.vue'
import { getSeason } from '@/api/season'

const tab = ref<'season' | 'org' | 'perf'>('season')
/** 0 = 还没有任何赛季（空库），此时仍要能建赛季，不能卡在加载中 */
const seasonId = ref<string | number>(0)
const loading = ref(true)

const tabs = [
  { key: 'season', label: '赛季轮次（含目标/步长/门槛）' },
  { key: 'org', label: '机构维护' },
  { key: 'perf', label: '实绩计分' },
]

function pickSeason(id: string | number) {
  seasonId.value = id
}

function back() {
  uni.navigateBack({ delta: 1 })
}

onLoad(async (query: any) => {
  const t = String(query?.tab || '')
  if (['season', 'org', 'perf'].indexOf(t) >= 0) tab.value = t as any
  try {
    const s = await getSeason()
    seasonId.value = s.id
  } catch (e) {
    // 没有任何赛季时后端返回 40400；保留 seasonId=0，让「新建赛季」可用
    seasonId.value = 0
  } finally {
    loading.value = false
  }
})
</script>

<style lang="scss" scoped>
.page {
  min-height: 100%;
  background: $c-page-bg;
}
.head {
  @include flex-between;
  padding: 28rpx $page-padding 18rpx;
  background: $g-hero;
  color: #ffffff;
}
.ht {
  display: block;
  font-size: $fs-lg;
  font-weight: $fw-black;
}
.hs {
  display: block;
  margin-top: 6rpx;
  font-size: 19rpx;
  color: $c-text-on-primary-dim;
}
.back {
  font-size: $fs-xs;
  color: rgba(255, 255, 255, 0.82);
}
.tabs {
  background: #ffffff;
  border-bottom: 1rpx solid $c-divider;
  white-space: nowrap;
  overflow-x: auto;
  -webkit-overflow-scrolling: touch;
  scrollbar-width: none;
  &::-webkit-scrollbar {
    display: none;
  }
}
.tabswrap {
  display: flex;
  width: max-content;
  min-width: 100%;
  padding: 0 $page-padding;
}
.tab {
  padding: 20rpx 18rpx;
  font-size: $fs-xs;
  color: $c-text-4;
  flex-shrink: 0;
  &.cur {
    color: $c-primary;
    font-weight: $fw-black;
    border-bottom: 4rpx solid $c-primary;
  }
}
.loading {
  padding: 80rpx 0;
  text-align: center;
  font-size: $fs-xs;
  color: $c-text-3;
}
</style>