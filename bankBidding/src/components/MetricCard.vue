<template>
  <div class="mcard" :class="{ disabled: !editable || submitted }">
    <div class="mc-h">
      <div class="mch-l">
        <div class="dot" :style="{ background: item.color }"></div>
        <span class="mname">{{ item.name }}</span>
        <span v-if="item.lockReason" class="locktag">本轮不可填报</span>
      </div>
    </div>

    <div class="mc-b">
      <div v-if="item.cumBefore > 0" class="kv">
        <span>此前已申报累计</span>
        <span class="b dim">+{{ fmtInt(item.cumBefore) }}<span class="unit">万元</span></span>
      </div>

      <div v-if="item.lockReason" class="lockbox">
        <span class="locktitle">上一轮未晋级，本轮不可填报</span>
        <span class="lockdesc">{{ item.lockReason }}</span>
      </div>

      <template v-else>
      <div class="stepper">
        <div class="stepbtn" :class="{ off: !canEdit || item.add <= item.minAdd }" @click="step(-1)">−</div>
        <div class="stepfield">
          <input
            class="sinput"
            type="number"
            :value="String(value)"
            :disabled="!canEdit"
            @blur="onInput"
            @confirm="onInput"
          />
          <span class="u">万／本轮</span>
        </div>
        <div class="stepbtn" :class="{ off: !canEdit }" @click="step(1)">＋</div>
      </div>

      <slider
        v-if="item.maxAdd > item.minAdd"
        class="mslider"
        :min="item.minAdd"
        :max="sliderMax"
        :step="item.step"
        :value="clamped"
        :disabled="!canEdit"
        activeColor="#036db8"
        backgroundColor="#dce6ef"
        block-size="18"
        @changing="onSlide"
        @change="onSlide"
      />
      <div v-else-if="item.maxAdd > 0" class="hintline">
        本指标可申报额度只有 {{ fmtInt(item.maxAdd) }} 万（1 个步长），没有滑动空间，直接提交即可
      </div>
      <div class="scale">
        <span>1 步 {{ fmtInt(item.step) }} 万元</span>
      </div>


      <div class="addline">
        <span>本轮 +{{ fmtInt(item.add) }} 万 · {{ item.steps }} 步</span>
        <span class="cum">累计 +{{ fmtInt(item.cum) }} 万</span>
      </div>
      <div class="hintline">
        步长 {{ fmtInt(item.step) }} 万元，须为其整数倍<span v-if="Number(item.gatePct) > 0"> · 门槛占本指标分配目标 {{ item.gatePct }}%</span>
      </div>

      <div class="advline">
        <template v-if="item.gate === null && finalRound">
          <span class="tag tag-gray">终轮</span>
          <span class="advtext">本轮无晋级门槛，加投直接计入申报目标</span>
        </template>
        <template v-else-if="item.gate === null">
          <span class="tag tag-gray">未设门槛</span>
          <span class="advtext">本轮该项未配置晋级门槛，加投直接计入申报目标</span>
        </template>
        <template v-else>
          <span class="tag" :class="item.gateOk ? 'tag-green' : 'tag-red'">{{ item.gateOk ? '该项晋级' : '该项止步' }}</span>
          <span class="advtext" :class="{ bad: !item.gateOk }">{{ advText }}</span>
        </template>
      </div>

      <div class="kv target">
        <span>累计申报目标</span>
        <span class="b" :style="{ color: item.color }">{{ fmtInt(item.target) }}<span class="unit">万元</span></span>
      </div>
      </template>


    </div>
  </div>
</template>

<script setup lang="ts">
import { inputValue } from '@/uni/event'
import { computed, ref, watch } from 'vue'
import type { BidItem } from '@/api/types'
import { fmtInt } from '@/utils/format'
import { snapAdd } from '@/utils/bidEngine'

const props = withDefaults(
  defineProps<{
    item: BidItem
    value: number
    editable?: boolean
    submitted?: boolean
    /** 是否终轮：终轮没有下一轮，门槛文案不同 */
    finalRound?: boolean
  }>(),
  { editable: true, submitted: false, finalRound: false }
)

const emit = defineEmits<{ (e: 'change', code: string, add: number): void }>()

const local = ref(props.value)
watch(
  () => props.value,
  (v) => {
    local.value = v
  }
)

const canEdit = computed(() => props.editable && !props.submitted && props.item.maxAdd > 0 && !props.item.lockReason)
const clamped = computed(() => Math.min(Math.max(local.value, props.item.minAdd), Math.max(props.item.maxAdd, props.item.minAdd)))
/** 滑块只看当前值附近的一段区间：想要更多可直接输入或点 ＋（不设步数上限） */
const sliderMax = computed(() => {
  const cur = props.value || 0
  return Math.max(props.item.step * 12, cur + props.item.step * 6)
})

const advText = computed(() => {
  if (props.item.gate === null) return ''
  return props.item.gateOk
    ? `本轮 ${fmtInt(props.item.add)} 万 ≥ 门槛 ${fmtInt(props.item.gate)} 万，可继续加投本项`
    : `本轮需 ≥${fmtInt(props.item.gate)} 万，当前 ${fmtInt(props.item.add)} 万，本项止步本轮`
})

function apply(raw: number) {
  if (!canEdit.value && props.item.maxAdd > 0) return
  const v = snapAdd(raw, props.item.minAdd, Number.MAX_SAFE_INTEGER, props.item.step)
  // 值没变就不触发父组件重算，拖动时不产生多余渲染
  if (v === local.value && v === props.value) return
  local.value = v
  emit('change', props.item.code, v)
}

function step(dir: number) {
  apply((props.value || props.item.minAdd) + dir * props.item.step)
}

/** 滑块节流：首次立即响应，连续拖动时每帧最多更新一次（不卡顿、也不延迟） */
let slideRaf = 0
let slidePending: number | null = null
let lastSlideAt = 0
function onSlide(e: any) {
  const v = Number(inputValue(e))
  const now = typeof performance !== 'undefined' ? performance.now() : Date.now()
  if (now - lastSlideAt >= 16) {
    lastSlideAt = now
    apply(v)
    return
  }
  slidePending = v
  if (slideRaf) return
  const flush = () => {
    slideRaf = 0
    if (slidePending !== null) {
      apply(slidePending)
      slidePending = null
      lastSlideAt = typeof performance !== 'undefined' ? performance.now() : Date.now()
    }
  }
  slideRaf = typeof requestAnimationFrame === 'function' ? requestAnimationFrame(flush) : window.setTimeout(flush, 16)
}

function onInput(e: any) {
  const raw = String(inputValue(e) || '').replace(/[,，\s]/g, '')
  apply(Number(raw) || 0)
}
</script>

<style lang="scss" scoped>
.locktag {
  margin-left: auto;
  padding: 2px 10rpx;
  border-radius: 20rpx;
  background: rgba(192, 57, 43, 0.12);
  color: #c0392b;
  font-size: 19rpx;
  font-weight: 700;
  border: 1rpx solid rgba(192, 57, 43, 0.35);
}
.lockbox {
  display: flex;
  flex-direction: column;
  gap: 6rpx;
  margin: 12rpx 0 4rpx;
  padding: 18rpx 20rpx;
  border-radius: $r-sm;
  background: #fdeaea;
  border: 1rpx solid rgba(192, 57, 43, 0.28);
}
.locktitle {
  font-size: 22rpx;
  font-weight: 700;
  color: #c0392b;
}
.lockdesc {
  font-size: 19rpx;
  color: #a93226;
  line-height: 1.6;
}
.mcard {
  @include card(#ffffff, $c-border);
  overflow: hidden;
  margin-bottom: $sp-md;
  &.disabled {
    opacity: 0.96;
  }
}
.mc-h {
  @include flex-between;
  padding: 22rpx $card-pad-h 18rpx;
  border-bottom: 1rpx solid $c-divider;
}
.mch-l {
  @include flex(flex-start, center);
}
.dot {
  width: 8rpx;
  height: 30rpx;
  border-radius: 4rpx;
  margin-right: 12rpx;
  flex-shrink: 0;
}
.mname {
  font-size: $fs-base;
  font-weight: $fw-bold;
  color: $c-text-1;
}
.mc-b {
  padding: 18rpx $card-pad-h 24rpx;
}
.kv {
  @include flex-between;
  padding: 6rpx 0;
  font-size: $fs-sm;
  color: $c-text-2;
  .b {
    font-size: $fs-value;
    font-weight: $fw-black;
    color: $c-text-1;
    @include tnum;
    &.dim {
      font-size: $fs-sm;
      color: $c-text-3;
      font-weight: $fw-medium;
    }
  }
  .unit {
    font-size: $fs-xxs;
    font-weight: $fw-regular;
    color: $c-text-3;
    margin-left: 4rpx;
  }
  &.target {
    margin-top: 18rpx;
    padding-top: 16rpx;
    border-top: 1rpx dashed rgba(3, 109, 184, 0.14);
  }
}
.stepper {
  @include flex(space-between, center);
  margin-top: $sp-md;
  background: $c-locked-bg;
  border: 1rpx solid $c-border;
  border-radius: $r-lg;
  padding: 8rpx;
}
.stepbtn {
  width: $stepper-btn;
  height: 76rpx;
  border-radius: $r-md;
  background: #ffffff;
  border: 1rpx solid $c-border;
  color: $c-primary;
  font-size: 40rpx;
  font-weight: $fw-bold;
  @include flex(center, center);
  @include tappable;
  &.off {
    color: $c-disabled-text;
    background: $c-disabled-bg;
  }
}
.stepfield {
  flex: 1;
  @include flex(center, center);
}
.sinput {
  min-width: 220rpx;
  text-align: center;
  font-size: 40rpx;
  font-weight: $fw-black;
  color: $c-text-1;
  @include tnum;
}
.u {
  font-size: $fs-xxs;
  color: $c-text-3;
  margin-left: 6rpx;
}
.mslider {
  margin: 18rpx 4rpx 0;
}
.scale {
  @include flex-between;
  font-size: $fs-xxs;
  color: $c-text-3;
  @include tnum;
  
}
.addline {
  @include flex-between;
  margin-top: 16rpx;
  font-size: $fs-sm;
  color: $c-text-2;
  .cum {
    font-weight: $fw-bold;
    color: $c-primary;
    @include tnum;
  }
}
.locknote {
  margin: 12rpx 0 0;
  padding: 12rpx 16rpx;
  background: #fdeaea;
  border: 1rpx solid rgba(192, 57, 43, 0.25);
  border-radius: -sm;
  font-size: 20rpx;
  color: #c0392b;
  line-height: 1.6;
}
.hintline {
  margin-top: 6rpx;
  font-size: $fs-xxs;
  color: $c-text-3;
  line-height: 1.6;
}
.advline {
  @include flex(flex-start, flex-start);
  margin-top: 14rpx;
  padding: 12rpx 14rpx;
  background: $c-card-bg;
  border-radius: $r-sm;
  .tag {
    flex-shrink: 0;
  }
}
.advtext {
  margin-left: 10rpx;
  font-size: $fs-xxs;
  color: $c-text-2;
  line-height: 1.6;
  &.bad {
    color: $c-danger-deep;
  }
}

.calc {
  margin-top: 20rpx;
  padding: 16rpx 18rpx;
  background: $c-locked-bg;
  border: 1rpx solid $c-divider;
  border-radius: $r-sm;
}
.cl {
  @include flex-between;
  padding: 4rpx 0;
  font-size: $fs-xxs;
  color: $c-text-4;
  .b {
    color: $c-text-1;
    font-weight: $fw-bold;
    @include tnum;
  }
  &.hl .b {
    color: $c-success-text;
  }
}

.tag {
  display: inline-flex;
  align-items: center;
  padding: 4rpx 12rpx;
  border-radius: $r-xs;
  font-size: $fs-xxs;
  font-weight: $fw-bold;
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
</style>
