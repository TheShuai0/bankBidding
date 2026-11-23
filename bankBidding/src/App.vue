<template>
  <div class="app-root">
    <div v-if="desktop" class="desktop-shell">
      <router-view />
    </div>

    <div v-else class="phone-shell">
      <div class="phone-body">
        <router-view v-slot="{ Component, route: r }">
          <transition name="page">
            <component :is="Component" :key="r.path" />
          </transition>
        </router-view>
      </div>
      <TabBar v-if="showTab" />
    </div>
    <ToastHost />
    <DialogHost />
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import TabBar from '@/components/TabBar.vue'
import ToastHost from '@/components/ToastHost.vue'
import DialogHost from '@/components/DialogHost.vue'
import { useUserStore } from '@/store/user'

const route = useRoute()
const user = useUserStore()
const showTab = computed(() => route.meta.tab === true)
/** 管理端（总行）一律网页版布局；支行仍用 420px 手机壳 */
const desktop = computed(() => route.meta.desktop === true || user.role === 'HQ_ADMIN')
</script>

<style lang="scss">
.app-root {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: radial-gradient(circle at 50% 0%, #1d3f66 0%, #0d1b2a 55%, #070d14 100%);
}

/* PC 上是一个 420px 宽的手机壳，手机上铺满整屏 */
.phone-shell {
  position: relative;
  width: 420px;
  height: min(880px, 100vh);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: $c-page-bg;
  border-radius: 20px;
  box-shadow: 0 24px 60px rgba(0, 0, 0, 0.45);
}

.phone-body {
  position: relative;
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  -webkit-overflow-scrolling: touch;
}

.desktop-shell {
  width: 100%;
  min-height: 100vh;
  background: #f4f6f9;
}

@media (max-width: 520px) {
  .phone-shell {
    width: 100vw;
    height: 100vh;
    border-radius: 0;
    box-shadow: none;
  }
}
</style>