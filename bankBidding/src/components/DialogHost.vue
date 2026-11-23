<template>
  <transition name="dlg-fade">
    <div v-if="dialog.visible" class="dlg-mask" @click.self="onCancel">
      <div v-if="dialog.kind === 'modal'" class="dlg-box">
        <div class="dlg-title">{{ dialog.title }}</div>
        <div v-if="dialog.content" class="dlg-content">{{ dialog.content }}</div>
        <input
          v-if="dialog.editable"
          v-model="dialog.value"
          class="dlg-input"
          :placeholder="dialog.placeholder"
          @keyup.enter="onConfirm"
        />
        <div class="dlg-actions">
          <button v-if="dialog.showCancel" class="dlg-btn ghost" type="button" @click="onCancel">
            {{ dialog.cancelText }}
          </button>
          <button class="dlg-btn primary" type="button" @click="onConfirm">{{ dialog.confirmText }}</button>
        </div>
      </div>

      <div v-else class="dlg-sheet">
        <div class="sheet-title">{{ dialog.title }}</div>
        <button
          v-for="(it, i) in dialog.items"
          :key="i"
          class="sheet-item"
          type="button"
          @click="resolveDialog({ tapIndex: i })"
        >
          {{ it }}
        </button>
        <button class="sheet-item cancel" type="button" @click="onCancel">取消</button>
      </div>
    </div>
  </transition>
</template>

<script setup lang="ts">
import { dialog, resolveDialog } from '@/uni/feedback'

function onConfirm() {
  resolveDialog({ confirm: true, cancel: false, content: dialog.value || '' })
}

function onCancel() {
  resolveDialog({ confirm: false, cancel: true, content: dialog.value || '', errMsg: 'cancel', tapIndex: -1 })
}
</script>

<style lang="scss" scoped>
.dlg-mask {
  position: fixed;
  inset: 0;
  z-index: 3000;
  background: rgba(12, 24, 38, 0.55);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40rpx;
}

.dlg-box {
  width: 100%;
  max-width: 620rpx;
  background: #fff;
  border-radius: 20rpx;
  padding: 40rpx 36rpx 24rpx;
}

.dlg-title {
  font-size: 32rpx;
  font-weight: 600;
  color: $c-text-1;
  text-align: center;
}

.dlg-content {
  margin-top: 18rpx;
  font-size: 26rpx;
  line-height: 40rpx;
  color: $c-text-2;
  text-align: center;
}

.dlg-input {
  width: 100%;
  margin-top: 26rpx;
  padding: 20rpx 24rpx;
  font-size: 28rpx;
  border: 1rpx solid $c-border;
  border-radius: 12rpx;
  background: $c-field-bg;
  outline: none;
}

.dlg-actions {
  display: flex;
  gap: 20rpx;
  margin-top: 34rpx;
}

.dlg-btn {
  flex: 1;
  height: 84rpx;
  line-height: 84rpx;
  text-align: center;
  border-radius: 12rpx;
  font-size: 30rpx;

  &.ghost {
    background: $c-field-bg;
    color: $c-text-2;
  }

  &.primary {
    background: $c-primary;
    color: #fff;
    font-weight: 600;
  }
}

.dlg-sheet {
  position: fixed;
  left: 50%;
  bottom: 0;
  transform: translateX(-50%);
  width: 420px;
  max-width: 100vw;
  padding: 20rpx 24rpx calc(24rpx + env(safe-area-inset-bottom));
  background: #fff;
  border-radius: 24rpx 24rpx 0 0;
}

.sheet-title {
  padding: 16rpx 0 20rpx;
  font-size: 26rpx;
  color: $c-text-3;
  text-align: center;
}

.sheet-item {
  display: block;
  width: 100%;
  height: 96rpx;
  line-height: 96rpx;
  text-align: center;
  font-size: 30rpx;
  color: $c-text-1;
  border-top: 1rpx solid $c-border;

  &.cancel {
    color: $c-text-2;
    border-top: 12rpx solid $c-field-bg;
  }
}

.dlg-fade-enter-active {
  transition: opacity $dur-base $ease-out;

  .dlg-box {
    animation: dlg-in $dur-slow $ease-out both;
  }

  .dlg-sheet {
    animation: sheet-in $dur-slow $ease-out both;
  }
}

.dlg-fade-leave-active {
  transition: opacity 140ms $ease-out;
}

.dlg-fade-enter-from,
.dlg-fade-leave-to {
  opacity: 0;
}

@keyframes dlg-in {
  from {
    opacity: 0;
    transform: translateY(12rpx) scale(0.94);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

@keyframes sheet-in {
  from {
    opacity: 0;
    transform: translateY(40rpx);
  }
  to {
    opacity: 1;
    transform: none;
  }
}
</style>