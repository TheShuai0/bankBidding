<template>
  <transition name="toast-fade">
    <div v-if="toast.visible" class="toast-mask">
      <div class="toast-box">
        <div v-if="toast.icon === 'loading'" class="spinner" />
        <div v-else-if="toast.icon === 'success'" class="check">✓</div>
        <div class="toast-text">{{ toast.title }}</div>
      </div>
    </div>
  </transition>
</template>

<script setup lang="ts">
import { toast } from '@/uni/feedback'
</script>

<style lang="scss" scoped>
.toast-mask {
  position: fixed;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  pointer-events: none;
  z-index: 4000;
}

.toast-box {
  max-width: 560rpx;
  padding: 24rpx 34rpx;
  border-radius: 16rpx;
  background: rgba(20, 32, 46, 0.88);
  color: #fff;
  text-align: center;
}

.toast-text {
  font-size: 26rpx;
  line-height: 38rpx;
}

.spinner {
  width: 40rpx;
  height: 40rpx;
  margin: 0 auto 12rpx;
  border-radius: 50%;
  border: 4rpx solid rgba(255, 255, 255, 0.25);
  border-top-color: #fff;
  animation: spin 0.8s linear infinite;
}

.check {
  font-size: 40rpx;
  line-height: 1;
  margin-bottom: 8rpx;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.toast-fade-enter-active {
  transition: opacity $dur-fast $ease-out;
  .toast-box {
    animation: toast-in $dur-base $ease-out both;
  }
}

.toast-fade-leave-active {
  transition: opacity 120ms $ease-out;
}

.toast-fade-enter-from,
.toast-fade-leave-to {
  opacity: 0;
}

@keyframes toast-in {
  from {
    opacity: 0;
    transform: translateY(10rpx) scale(0.96);
  }
  to {
    opacity: 1;
    transform: none;
  }
}
</style>