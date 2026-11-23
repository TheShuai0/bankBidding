<template>
  <input
    class="ui-slider"
    type="range"
    :min="min"
    :max="max"
    :step="step"
    :value="value"
    :disabled="disabled"
    :style="{ '--track': backgroundColor, '--fill': activeColor }"
    @input="onInput"
    @change="onChange"
  />
</template>

<script setup lang="ts">
const props = defineProps({
  min: { type: Number, default: 0 },
  max: { type: Number, default: 100 },
  step: { type: Number, default: 1 },
  value: { type: Number, default: 0 },
  disabled: { type: Boolean, default: false },
  activeColor: { type: String, default: '#036db8' },
  backgroundColor: { type: String, default: '#dce6ef' },
  blockSize: { type: [Number, String], default: 18 },
})

const emit = defineEmits(['changing', 'change'])

function pick(e: Event) {
  const v = Number((e.target as HTMLInputElement).value)
  return { detail: { value: v } }
}

function onInput(e: Event) {
  emit('changing', pick(e))
}

function onChange(e: Event) {
  emit('changing', pick(e))
  emit('change', pick(e))
}
</script>

<style lang="scss" scoped>
.ui-slider {
  -webkit-appearance: none;
  appearance: none;
  width: 100%;
  height: 26rpx;
  background: transparent;
  margin: 0;

  &::-webkit-slider-runnable-track {
    height: 8rpx;
    border-radius: 8rpx;
    background: var(--track);
  }

  &::-webkit-slider-thumb {
    -webkit-appearance: none;
    appearance: none;
    width: 36rpx;
    height: 36rpx;
    margin-top: -14rpx;
    border-radius: 50%;
    background: #fff;
    border: 3rpx solid var(--fill);
    box-shadow: 0 2rpx 8rpx rgba(15, 40, 70, 0.25);
  }

  &::-moz-range-track {
    height: 8rpx;
    border-radius: 8rpx;
    background: var(--track);
  }

  &::-moz-range-thumb {
    width: 30rpx;
    height: 30rpx;
    border-radius: 50%;
    background: #fff;
    border: 3rpx solid var(--fill);
  }
}
</style>