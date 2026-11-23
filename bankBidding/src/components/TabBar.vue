<template>
  <nav class="tabbar">
    <button
      v-for="it in items"
      :key="it.path"
      class="tab"
      :class="{ on: isActive(it.path) }"
      type="button"
      @click="go(it.path)"
    >
      <img class="ico" :src="iconSrc(it)" alt="" />
      <span class="txt">{{ it.text }}</span>
    </button>
  </nav>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const user = useUserStore()

const items = computed(() => {
  if (user.isHq) {
    return [
      { path: '/hq', text: '管理台', icon: 'audit' },
      { path: '/rank', text: '战况', icon: 'rank' },
      { path: '/mine', text: '我的', icon: 'mine' },
    ]
  }
  return [
    { path: '/bid', text: '竞标', icon: 'bid' },
    { path: '/mine', text: '我的', icon: 'mine' },
  ]
})

/** 图标走部署前缀（/bankBidding/tabbar/xxx.png） */
const BASE = import.meta.env.BASE_URL || '/'
function iconSrc(it: { path: string; icon: string }) {
  const suffix = isActive(it.path) ? '-active' : ''
  return `${BASE}tabbar/${it.icon}${suffix}.png`
}
function isActive(path: string) {
  return route.path === path
}

function go(path: string) {
  if (route.path !== path) router.push(path)
}
</script>

<style lang="scss" scoped>
.tabbar {
  flex: none;
  display: flex;
  align-items: stretch;
  height: calc(100rpx + env(safe-area-inset-bottom));
  padding-bottom: env(safe-area-inset-bottom);
  background: rgba(255, 255, 255, 0.94);
  backdrop-filter: saturate(180%) blur(14px);
  border-top: 1rpx solid $c-border;
  box-shadow: 0 -6rpx 24rpx rgba(16, 32, 52, 0.05);
}

.tab {
  position: relative;
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4rpx;
  color: $c-text-3;
  @include tappable(0.94);

  /* 顶部短指示条：切换时横向生长，而不是整块变色 */
  &::after {
    content: '';
    position: absolute;
    top: 0;
    left: 50%;
    width: 0;
    height: 4rpx;
    border-radius: 0 0 4rpx 4rpx;
    background: $c-primary;
    transform: translateX(-50%);
    transition: width $dur-base $ease-out;
  }

  &.on {
    color: $c-primary;

    &::after {
      width: 44rpx;
    }

    .ico {
      transform: translateY(-2rpx) scale(1.05);
    }

    .txt {
      font-weight: $fw-bold;
    }
  }
}

.ico {
  width: 44rpx;
  height: 44rpx;
  transition: transform $dur-base $ease-out;
}

.txt {
  font-size: 22rpx;
  line-height: 28rpx;
  transition: color $dur-base $ease-out;
}
</style>