<template>
  <div class="ip">
    <div class="hd">
      <span class="ht">费用激励配置</span>
      <span class="hs">按轮次与指标设定奖励费（元），单家支行单轮单项最多分得该项的 30%，按「本行本轮该项竞标量 ÷ 全行本轮该项总量」分摊，未分完的额度不补发</span>
    </div>

    <div class="acts">
      <div v-for="r in rounds" :key="r.roundNo" class="mini" :class="{ on: roundNo === r.roundNo }" @click="switchRound(r.roundNo)">
        第{{ cnNo(r.roundNo) }}轮
      </div>
    </div>

    <div v-if="!rounds.length" class="empty">还没有轮次</div>
    <template v-else>
      <table class="grid">
        <thead>
          <tr>
            <th>指标</th>
            <th>该轮奖励费（元）</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="m in metrics" :key="m.code">
            <td>{{ m.name }}</td>
            <td>
              <input v-model.number="map[m.code]" type="number" min="0" step="100" placeholder="0" />
            </td>
          </tr>
        </tbody>
      </table>
      <div class="acts">
        <div class="mini primary" @click="submit">保存本轮奖励费</div>
      </div>
      <div class="hint">当前轮合计：{{ total.toLocaleString('zh-CN') }} 元</div>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { listIncentiveFees, listMetrics, listRounds, saveIncentiveFees, type AdminMetric, type FeeItem } from '@/api/admin'
import { cnNo } from '@/utils/text'
import type { AdminRound } from '@/api/types'

const props = defineProps<{ seasonId: string | number }>()

const rounds = ref<AdminRound[]>([])
const metrics = ref<AdminMetric[]>([])
const roundNo = ref(1)
const map = reactive<Record<string, number | undefined>>({})
const all = ref<FeeItem[]>([])

const total = computed(() => metrics.value.reduce((s, m) => s + (Number(map[m.code]) || 0), 0))

function switchRound(no: number) {
  roundNo.value = no
  fill()
}

function fill() {
  Object.keys(map).forEach((k) => delete map[k])
  all.value
    .filter((f) => f.roundNo === roundNo.value)
    .forEach((f) => (map[f.metricCode] = Number(f.amount)))
}

async function load() {
  if (!props.seasonId) return
  try {
    metrics.value = await listMetrics(props.seasonId)
    rounds.value = await listRounds(props.seasonId)
    if (!rounds.value.some((r) => r.roundNo === roundNo.value)) {
      roundNo.value = rounds.value[0]?.roundNo || 1
    }
    all.value = await listIncentiveFees(props.seasonId)
    fill()
  } catch (e) {
    // 已提示
  }
}

async function submit() {
  const missing = metrics.value.filter((m) => map[m.code] === undefined || map[m.code] === null || String(map[m.code]) === '')
  if (missing.length) {
    uni.showToast({ title: '请填写全部指标的奖励费', icon: 'none', duration: 2600 })
    return
  }
  try {
    const keep = all.value.filter((f) => f.roundNo !== roundNo.value)
    const items: FeeItem[] = metrics.value.map((m) => ({
      roundNo: roundNo.value,
      metricCode: m.code,
      amount: Number(map[m.code]) || 0,
    }))
    all.value = await saveIncentiveFees(props.seasonId, [...keep, ...items])
    fill()
    uni.showToast({ title: '奖励费已保存', icon: 'success' })
  } catch (e: any) {
    uni.showToast({ title: e?.message || '保存失败', icon: 'none', duration: 2600 })
  }
}

watch(() => props.seasonId, load, { immediate: true })
</script>

<style lang="scss" scoped>
.hd {
  padding-bottom: 12px;
}
.ht {
  font-size: 16px;
  font-weight: 700;
  color: #102a43;
}
.hs {
  display: block;
  margin-top: 4px;
  font-size: 12px;
  color: #7b8794;
}
.acts {
  display: flex;
  gap: 10px;
  padding: 0 0 14px;
}
.mini {
  padding: 7px 14px;
  border: 1px solid #d5dde5;
  border-radius: 7px;
  background: #fff;
  color: #036db8;
  font-size: 13px;
  cursor: pointer;
  &.on {
    background: #036db8;
    border-color: #036db8;
    color: #fff;
    font-weight: 600;
  }
  &.primary {
    background: #036db8;
    border-color: #036db8;
    color: #fff;
    font-weight: 600;
  }
}
.grid {
  width: 100%;
  max-width: 720px;
  border-collapse: collapse;
  font-size: 13px;
  th,
  td {
    border: 1px solid #dfe5ec;
    padding: 8px 12px;
    text-align: left;
  }
  th {
    background: #f7f9fc;
    font-weight: 600;
    color: #334e68;
  }
  input {
    width: 180px;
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
}
.hint {
  font-size: 12px;
  color: #7b8794;
}
.empty {
  padding: 30px 0;
  color: #9aa5b1;
  font-size: 13px;
}
</style>