<template>
  <div class="gap">
    <div class="hd">
      <span class="ht">晋级门槛（万元）</span>
      <span class="hs">{{ gateRound === 1 ? '第1轮进第2轮' : '第2轮进第3轮' }} · A/B/C 三类行 × {{ metrics.length }} 个项目（随「项目配置」自动增减）</span>
    </div>
    <div class="acts">
      <div class="mini" :class="{ on: gateRound === 1 }" @click="gateRound = 1">第1轮 → 第2轮</div>
      <div class="mini" :class="{ on: gateRound === 2 }" @click="gateRound = 2">第2轮 → 第3轮</div>
    </div>

    <div v-for="cls in ['A', 'B', 'C']" :key="cls" class="gscard">
      <div class="gsh"><span class="gsn">{{ cls }} 类行</span><span class="gst">达额晋级</span></div>
      <div v-for="m in metrics" :key="m.code" class="gsrow">
        <span class="gsl">{{ m.name }}</span>
        <input v-model.number="map[key(cls, m.code)]" class="gsi" type="number" step="100" placeholder="未配置" />
        <span class="gsu">万</span>
      </div>
    </div>

    <div class="acts">
      <div class="mini primary" @click="submit">保存门槛</div>
    </div>
    <div class="hint">
      每一项按「本轮该项加投量 ≥ 门槛金额」判定晋级；留空表示该项沿用该轮该类行的统一门槛（轮次卡片上的 A/B/C）。
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { listGateAmounts, listMetrics, saveGateAmounts, type AdminMetric } from '@/api/admin'
import type { AdminGateAmount } from '@/api/types'

const props = defineProps<{ seasonId: string | number }>()

const gateRound = ref(1)
const metrics = ref<AdminMetric[]>([])
const map = reactive<Record<string, number | undefined>>({})

function key(cls: string, code: string) {
  return `${gateRound.value}|${cls}|${code}`
}

function mk(round: number, cls: string, code: string) {
  return `${round}|${cls}|${code}`
}

async function load() {
  if (!props.seasonId) return
  try {
    metrics.value = await listMetrics(props.seasonId)
    const list = await listGateAmounts(props.seasonId)
    Object.keys(map).forEach((k) => delete map[k])
    list.forEach((g: AdminGateAmount) => {
      map[mk(g.roundNo, g.orgClass, g.metricCode)] = Number(g.amount)
    })
  } catch (e) {
    // 已提示
  }
}

async function submit() {
  const items: AdminGateAmount[] = []
  let missing = 0
  ;[1, 2].forEach((round) => {
    ;['A', 'B', 'C'].forEach((cls) => {
      metrics.value.forEach((m) => {
        const v = map[mk(round, cls, m.code)]
        if (v === undefined || v === null || String(v) === '') {
          missing++
        } else {
          items.push({ roundNo: round, orgClass: cls, metricCode: m.code, amount: Number(v) })
        }
      })
    })
  })
  if (missing > 0) {
    uni.showToast({ title: '还有 ' + missing + ' 项门槛未填写', icon: 'none', duration: 2600 })
    return
  }
  try {
    await saveGateAmounts(props.seasonId, items)
    await load()
    uni.showToast({ title: '门槛已保存', icon: 'success' })
  } catch (e: any) {
    uni.showToast({ title: e?.message || '保存失败', icon: 'none', duration: 2600 })
  }
}

watch(() => props.seasonId, load, { immediate: true })
</script>

<style lang="scss" scoped>
.gap {
  padding: 4px 0;
}
.hd {
  display: flex;
  align-items: baseline;
  gap: 10px;
  padding-bottom: 12px;
}
.ht {
  font-size: 16px;
  font-weight: 700;
  color: #102a43;
}
.hs {
  font-size: 12px;
  color: #7b8794;
}
.acts {
  display: flex;
  gap: 12px;
  padding-bottom: 18px;
}
.acts .mini {
  height: 38px;
  padding: 0 20px;
  display: inline-flex;
  align-items: center;
  border: 1px solid #cfe0f2;
  border-radius: 10px;
  background: #fff;
  color: #036db8;
  font-size: 14px;
  font-weight: 700;
  letter-spacing: 0.3px;
  cursor: pointer;
  box-shadow: 0 2px 6px rgba(3, 109, 184, 0.06);
  transition: all 0.16s;
  &:hover {
    border-color: #2aa7ff;
    background: #f2f9ff;
    transform: translateY(-1px);
  }
  &.on {
    background: linear-gradient(135deg, #2aa7ff, #036db8);
    border-color: transparent;
    color: #fff;
    box-shadow: 0 6px 18px rgba(3, 109, 184, 0.35);
  }
  &.primary {
    height: 42px;
    padding: 0 30px;
    font-size: 15px;
    background: linear-gradient(135deg, #2aa7ff, #0b6fd0);
    border-color: transparent;
    color: #fff;
    box-shadow: 0 8px 22px rgba(11, 111, 208, 0.38);
    &:hover {
      filter: brightness(1.06);
      transform: translateY(-1px);
    }
  }
}
.gscard {
  border: 1px solid #e6ebf1;
  border-radius: 10px;
  padding: 12px 14px;
  margin-bottom: 12px;
  max-width: 720px;
}
.gsh {
  display: flex;
  justify-content: space-between;
  padding-bottom: 8px;
  border-bottom: 1px solid #eef2f6;
  margin-bottom: 6px;
}
.gsn {
  font-size: 14px;
  font-weight: 700;
  color: #102a43;
}
.gst {
  font-size: 12px;
  color: #7b8794;
}
.gsrow {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 6px 0;
}
.gsl {
  flex: 1;
  font-size: 13px;
  color: #52606d;
}
.gsi {
  width: 150px;
  height: 32px;
  padding: 0 10px;
  border: 1px solid #d5dde5;
  border-radius: 6px;
  font-size: 13px;
  text-align: right;
  &:focus {
    border-color: #036db8;
    outline: none;
  }
}
.gsu {
  font-size: 12px;
  color: #7b8794;
}
.hint {
  padding-top: 6px;
  font-size: 12px;
  color: #9aa5b1;
  line-height: 1.7;
}
</style>
