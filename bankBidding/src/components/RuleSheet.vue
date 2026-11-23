<template>
  <div v-if="show" class="mask" @click="close">
    <div class="panel" @click.stop>
      <div class="hd">
        <span class="tt">竞标规则</span>
        <span class="x" @click="close">✕</span>
      </div>
      <div scroll-y class="bd">
        <div v-for="(s, i) in sections" :key="i" class="sec">
          <div class="sec-hd">
            <span class="no">{{ i + 1 }}</span>
            <span class="sec-tt">{{ s.title }}</span>
          </div>
          <span class="sec-tx">{{ s.body }}</span>
        </div>
        <div class="hint">
          <span>本页为规则摘要，具体以总行竞赛办公室下发的正式办法为准。</span>
        </div>
      </div>
      <div class="ft">
        <div class="btn" @click="close"><span>我知道了</span></div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { getGates, getMetrics, getTiers } from '@/api/season'
import type { TierVO } from '@/api/types'
import { fmtInt } from '@/utils/format'

const props = withDefaults(defineProps<{ show: boolean; classCode?: string }>(), { classCode: 'A' })
const emit = defineEmits<{ (e: 'update:show', v: boolean): void }>()

/**
 * 规则口径全部取自服务端配置（/api/season/gates、/api/season/tiers）：
 * 竞赛办改了轮数、步长、门槛或档位，这里跟着变，不再写死。
 * 下面的兜底值仅在接口失败时使用，与 V0.5 默认口径一致。
 */
const FALLBACK_STEPS = [1000, 500, 300]
const FALLBACK_GATES = [
  { gateA: 4000, gateB: 3000, gateC: 2000 },
  { gateA: 1500, gateB: 1000, gateC: 500 },
  { gateA: null, gateB: null, gateC: null },
]
const FALLBACK_TIERS: TierVO[] = [
  { code: 'P1', name: '保底档', minQ: 0, maxQ: 1, baseScore: 100, tagClass: 'gray' },
  { code: 'P2', name: '进阶档', minQ: 1, maxQ: 1.5, baseScore: 115, tagClass: 'blue' },
  { code: 'P3', name: '挑战档', minQ: 1.5, maxQ: 2, baseScore: 135, tagClass: 'deep' },
  { code: 'P4', name: '卓越档', minQ: 2, maxQ: null, baseScore: 160, tagClass: 'red' },
]

interface RuleRound {
  roundNo: number
  step: number
  gateA: number | null
  gateB: number | null
  gateC: number | null
  finalRound: boolean
  capCoef: number
}

const gates = ref<RuleRound[]>([])
const tiers = ref<TierVO[]>([])
const metricNames = ref<string[]>([])
const loaded = ref(false)

watch(
  () => props.show,
  (v) => {
    if (v) void load()
  },
  { immediate: true }
)

/** 首次打开时拉一次配置；失败静默回退（不弹错误提示），下次打开再试。 */
async function load() {
  if (loaded.value) return
  try {
    const [g, t] = await Promise.all([getGates({ silent: true }), getTiers({ silent: true })])
    try {
      metricNames.value = ((await getMetrics()) || []).map((m) => m.name)
    } catch (e) {
      metricNames.value = []
    }
    gates.value = (g || []).map((x) => ({
      roundNo: x.roundNo,
      step: x.stepValue,
      gateA: x.gateA,
      gateB: x.gateB,
      gateC: x.gateC,
      finalRound: !!x.finalRound,
      capCoef: Number(x.capCoef) > 0 ? Number(x.capCoef) : 1,
    }))
    tiers.value = t || []
    loaded.value = true
  } catch (e) {
    /* 保留兜底口径 */
  }
}

const rounds = computed<RuleRound[]>(() => {
  if (gates.value.length) return gates.value
  return FALLBACK_STEPS.map((step, i) => ({
    roundNo: i + 1,
    step,
    ...FALLBACK_GATES[i],
    finalRound: i === FALLBACK_STEPS.length - 1,
    capCoef: 1,
  }))
})

/** 设了门槛的轮次（终轮不设）。 */
const advancing = computed(() => rounds.value.filter((r) => !r.finalRound))
const finalRound = computed(() => rounds.value.find((r) => r.finalRound) || null)

const stepText = computed(() => rounds.value.map((r) => fmtInt(r.step)).join(' ／ '))

/** 本行类别（A/B/C）对应的门槛。 */
function gateOf(r: RuleRound): number | null {
  switch (props.classCode) {
    case 'B':
      return r.gateB
    case 'C':
      return r.gateC
    default:
      return r.gateA
  }
}

const gateText = computed(() => {
  const parts = advancing.value.map(
    (r) =>
      `第 ${r.roundNo} 轮某项竞标量达 A ${fmtInt(r.gateA)}／B ${fmtInt(r.gateB)}／C ${fmtInt(r.gateC)} 万元（含）可进第 ${r.roundNo + 1} 轮`
  )
  if (finalRound.value) parts.push(`第 ${finalRound.value.roundNo} 轮为终轮，不设门槛`)
  const head = parts.length ? parts.join('；') + '。' : ''
  const mine = advancing.value.length
    ? `本行属 ${props.classCode} 类，各轮门槛依次为 ${advancing.value.map((r) => fmtInt(gateOf(r))).join('／')} 万元（含）。`
    : ''
  return head + mine
})

const capText = computed(() => {
  const coefs = Array.from(new Set(rounds.value.map((r) => Number(r.capCoef.toFixed(2)))))
  if (coefs.length === 1) {
    const c = coefs[0]
    return `${c.toFixed(2)} 倍（申报目标 ≤ ${(1 + c).toFixed(2)} × 分配目标）`
  }
  return '按轮次分别配置，以该轮配置为准'
})

const tierList = computed<TierVO[]>(() => (tiers.value.length ? tiers.value : FALLBACK_TIERS))

const tierText = computed(() =>
  tierList.value
    .map((t) => {
      const min = Number(t.minQ)
      const max = t.maxQ === null || t.maxQ === undefined ? null : Number(t.maxQ)
      const range =
        max === null
          ? `Q ≥ ${min.toFixed(2)}`
          : min <= 0
            ? `Q < ${max.toFixed(2)}`
            : `${min.toFixed(2)} ≤ Q < ${max.toFixed(2)}`
      return `${range} ${t.name} ${Number(t.baseScore).toFixed(0)} 分`
    })
    .join('；')
)

const sections = computed(() => [
  {
    title: '总行定目标',
    body: `${metricNames.value.length ? metricNames.value.length + ' 个项目（' + metricNames.value.join('、') + '）' : '各竞标项目'}由总行按机构下达「分配目标」，属保底线；支行在分配目标之上自主申报竞标量，申报目标＝分配目标＋累计竞标量。`,
  },
  {
    title: `共 ${rounds.value.length} 轮竞标与步长`,
    body: `赛季内共 ${rounds.value.length} 轮，步长依次为 ${stepText.value} 万元，逐轮递减；各轮竞标量为「新增」加投，须为当轮步长的整数倍（至少 1 个步长）。`,
  },
  {
    title: '晋级门槛（按项判定）',
    body: gateText.value,
  },
  {
    title: '门槛不是下限',
    body: '未达门槛仍可提交，但该项目止步本轮，不再获得后续加投机会；其余项目照常加投。各项目独立判定。',
  },
  {
    title: '累计上限',
    body: `各指标累计竞标量 ≤ 该指标分配目标 × 系数，本季系数 ${capText.value}；单家机构单独配置的系数优先。`,
  },
  {
    title: '一轮一报',
    body: '同一轮次仅可申报一次，一经提交即生效，竞赛周期内不得下调、不得变更。被审核退回后可修改并重新提交。',
  },
  {
    title: '计分口径',
    body: `档位 Q＝累计竞标量 ÷ 本类首轮门槛：${tierText.value}。得分＝档位基本分 ×（实绩 ÷ 分配目标）× 兑现系数；兑现系数：达申报目标 1.00、仅达分配目标 0.85、低于分配目标 0.60。总分＝三项得分加权（默认等权 1/3）。`,
  },
  {
    title: '流程',
    body: '支行申报 → 总行审核 → 全行公示 → 赛季计分。公示前仅本行可见，公示后开放全行榜单；计分结果发布后可在「我的成绩」查看。',
  },
])

function close() {
  emit('update:show', false)
}
</script>

<style lang="scss" scoped>
.mask {
  @include sheet-mask;
}
.panel {
  @include sheet-panel(84%);
  display: flex;
  flex-direction: column;
  padding-bottom: 0;
}
.hd {
  @include flex-between;
  padding-bottom: $sp-md;
}
.tt {
  @include sheet-title;
}
.x {
  font-size: $fs-lg;
  color: $c-text-3;
  padding: 0 8rpx;
}
.bd {
  flex: 1 1 auto;
  min-height: 0;
  overflow-y: auto;
  -webkit-overflow-scrolling: touch;
  overscroll-behavior: contain;
  scrollbar-width: none;
  -ms-overflow-style: none;

  &::-webkit-scrollbar {
    width: 0;
    height: 0;
    display: none;
  }
}
.sec {
  padding: $sp-md 0;
  border-top: 1rpx solid $c-divider;
}
.sec-hd {
  display: flex;
  align-items: center;
  margin-bottom: 10rpx;
}
.no {
  width: 32rpx;
  height: 32rpx;
  border-radius: 50%;
  background: rgba(3, 109, 184, 0.1);
  color: $c-primary;
  font-size: $fs-xxs;
  font-weight: 700;
  text-align: center;
  line-height: 32rpx;
  margin-right: 12rpx;
}
.sec-tt {
  font-size: $fs-base;
  font-weight: 700;
  color: $c-text-1;
}
.sec-tx {
  display: block;
  font-size: $fs-xs;
  color: $c-text-2;
  line-height: 1.85;
}
.hint {
  margin: $sp-md 0 $sp-lg;
  padding: 18rpx 22rpx;
  background: $c-card-bg;
  border-radius: $r-sm;
  font-size: $fs-xxs;
  color: $c-text-3;
  line-height: 1.7;
}
.ft {
  flex: 0 0 auto;
  padding: $sp-md 0 $sp-xl;
}
.btn {
  @include btn-primary;
}
</style>