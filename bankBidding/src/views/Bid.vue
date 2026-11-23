<template>
  <div class="page">
    <div class="hero">
      <div class="hero-t">竞标申报</div>
      <div class="hero-s">
        <template v-if="panel">
          第{{ cnNo(panel.roundNo) }}轮 · {{ panel.roundStatusText }} · 步长 {{ fmtInt(panel.stepValue) }} 万元
        </template>
        <template v-else>按轮次申报，提交即生效</template>
      </div>
    </div>

    <div class="bid-head">
      <div class="round-tabs">
        <div
          v-for="r in roundTabs"
          :key="r.roundNo"
          class="rtab"
          :class="{ cur: r.roundNo === activeRound, done: r.done }"
          @click="switchRound(r.roundNo)"
        >
          <span class="rt-n">第{{ cnNo(r.roundNo) }}轮</span>
          <span class="rt-s">{{ r.text }} · {{ fmtInt(r.step) }}</span>
        </div>
      </div>
    </div>

    <!-- 首次进入且没有缓存时给骨架屏，避免白屏等待 -->
    <div v-if="!panel" class="sk">
      <div class="sk-card">
        <div class="sk-line w30"></div>
        <div class="sk-block"></div>
        <div class="sk-line w80"></div>
        <div class="sk-line w60"></div>
      </div>
      <div class="sk-card">
        <div class="sk-line w30"></div>
        <div class="sk-block"></div>
        <div class="sk-line w80"></div>
      </div>
    </div>

    <div v-if="panel" class="gatebar">
      <span class="gb-l">
        <span class="b blue">第{{ cnNo(panel?.roundNo || 1) }}轮</span> · 步长 {{ fmtInt(panel?.stepValue) }} 万元 ·
        <template v-if="panel && panel.finalRound"><span class="b">终轮</span>，不设晋级门槛</template>
        <template v-else-if="metricGates.length">
          晋级门槛（进{{ nextRoundLabel }}）<span class="b">{{ metricGates.map((g) => `${g.name} ${fmtInt(g.gate)}`).join(' ／ ') }}</span> 万元（含）
        </template>
        <template v-else-if="!curGate || (curGate.gateA == null && curGate.gateB == null && curGate.gateC == null)">
          <span class="b">本轮未设置晋级门槛</span>，任意竞标量都可进{{ nextRoundLabel }}
        </template>
        <template v-else>晋级门槛（进{{ nextRoundLabel }}）<span class="b">A {{ fmtInt(curGate?.gateA) }} ／ B {{ fmtInt(curGate?.gateB) }} ／ C {{ fmtInt(curGate?.gateC) }}</span> 万元（含）</template>
      </span>
      <span class="gb-s">
        本行属 {{ panel?.className }}，<span v-if="panel && panel.finalRound">本轮加投直接计入申报目标</span><span v-else-if="metricGates.length">各项门槛见下方指标卡（本行属 {{ panel?.className }}），未达门槛的指标本轮止步</span><span v-else-if="!curGate || panel?.myGate == null">本轮未设置晋级门槛，加投直接计入申报目标</span><span v-else>本轮竞标量达 {{ fmtInt(panel.myGate) }} 万元（含）可进{{ nextRoundLabel }}，不足则止步本轮</span>；本轮可投 0 ~ 不设上限（按步长递增，目标为 0 也可申报）
      </span>
    </div>

    <div v-if="panel?.notIssued" class="banner warn">总行分配目标尚未下达，请联系劳动竞赛办公室</div>
    <div v-else-if="panel?.ineligible" class="banner bad">
      {{ panel.ineligibleReason || '上一轮未参与竞标，不能参与本轮' }}
    </div>
    <div v-else-if="panel?.rejected" class="banner bad">
      本轮申报已退回{{ panel.rejectRemark ? '：' + panel.rejectRemark : '' }}，可修改后重新提交
    </div>
    <div v-else-if="panel?.skipped" class="banner warn">本轮已标记不参与</div>
    <div v-if="panel && !panel.editable && !panel.submitted && !panel.skipped && !panel.ineligible" class="banner warn">
      {{ lockHint }}
    </div>

    <div v-if="panel?.finalRound && panel?.roundStatus === 'RUNNING'" class="banner info">终轮申报中，不设晋级门槛，加投直接计入申报目标。</div>

    <div v-if="panel" class="cards" :key="panel.roundNo">
      <MetricCard
        v-for="it in displayItems"
        :key="it.code"
        :item="it"
        :value="it.add"
        :editable="!!panel?.editable"
        :submitted="!!panel?.submitted"
        :final-round="!!panel?.finalRound"
        @change="onChange"
      />
    </div>

    <div v-if="panel?.submitted" class="lockbar">
      <div v-if="panel?.canWithdraw" class="lockact">
        <div class="btn ghost" @click="askWithdraw">撤回修改</div>
      </div>
    </div>
    <template v-else>
      <div v-if="!panel?.finalRound" class="advbanner" :class="advBanner.cls">
        <span>{{ advBanner.text }}</span>
      </div>
      <div class="actions">
        <div class="btn" :class="{ off: !panel?.editable }" @click="openSubmit">提交本轮竞标申报</div>
        <div class="sub-actions">
          <span class="link" @click="saveDraft">暂存草稿</span>
          </div>
      </div>
      <div class="foot-hint">提交即生效，竞赛周期内不得下调、不得变更</div>
    </template>

    <div style="height: 30rpx"></div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { onShow } from '@/uni/lifecycle'
import MetricCard from '@/components/MetricCard.vue'
import { getBidPanel, getBidPanels, getHistory, saveDraft as apiDraft, submitBid, withdrawBid } from '@/api/bid'
import { getGates, getTiers } from '@/api/season'
import type { BidItem, BidPanelVO, GateVO, HistoryVO, TierVO } from '@/api/types'
import { fmtDateTime, fmtInt } from '@/utils/format'
import { calcItem, type TierDef } from '@/utils/bidEngine'
import { cnNo } from '@/utils/text'
import { cached, clear, peek, put } from '@/utils/cache'

const panel = ref<BidPanelVO | null>(null)
const history = ref<HistoryVO | null>(null)
const gates = ref<GateVO[]>([])
const tiers = ref<TierVO[]>([])
const activeRound = ref(1)
const edits = ref<Record<string, number>>({})

const tierDefs = computed<TierDef[]>(() =>
  tiers.value.map((t) => ({
    code: t.code,
    name: t.name,
    minQ: t.minQ,
    maxQ: t.maxQ,
    baseScore: t.baseScore,
    coefHit: 1,
    coefBase: 0.85,
    coefBelow: 0.6,
    tagClass: t.tagClass,
  }))
)

const firstGate = computed(() => {
  const r1 = gates.value.find((g) => g.roundNo === 1)
  if (!r1) return 0
  switch (panel.value?.classCode) {
    case 'B':
      return r1.gateB || 0
    case 'C':
      return r1.gateC || 0
    default:
      return r1.gateA || 0
  }
})

/** 下一轮的中文写法（第2轮 → 进第三轮） */
const nextRoundLabel = computed(() => `第${cnNo((panel.value?.roundNo || 1) + 1)}轮`)

/** 当前轮的门槛配置（按 roundNo 对齐，避免一直显示第 1 轮的门槛） */
const curGate = computed<GateVO | null>(() => {
  const no = panel.value?.roundNo || 1
  return gates.value.find((g) => g.roundNo === no) || null
})

/** 按指标单独配置的晋级门槛（万元）：有配置时头部门槛条按指标展示 */
const metricGates = computed(() =>
  (panel.value?.items || [])
    .filter((it) => it.gate !== null && it.gate !== undefined)
    .map((it) => ({ code: it.code, name: it.name, gate: Number(it.gate) }))
)

/** 轮次页签状态：以服务端轮次状态为准（history 里没有记录时也能显示已截止/竞标中） */
function roundStateText(s: string) {
  if (s === 'PUBLISHED') return '已公示'
  if (s === 'CLOSED') return '已截止'
  if (s === 'RUNNING') return '竞标中'
  return '未开始'
}

const roundTabs = computed(() => {
  const nodes = history.value?.rounds || []
  return gates.value.map((g) => {
    const node = nodes.find((n) => n.roundNo === g.roundNo)
    const isCur = g.roundNo === (panel.value?.roundNo || 1)
    // 当前轮的实时状态以面板为准（面板每次都重新取，最及时）
    const status = (isCur && panel.value?.roundStatus) || g.status
    const done =
      !!node && ['SUBMITTED', 'AUDIT_PASS', 'PUBLISHED', 'AUDIT_REJECT', 'DRAFT', 'SKIPPED'].indexOf(node.status) >= 0
    let text = roundStateText(status)
    if (node) {
      text =
        node.status === 'PUBLISHED'
          ? '已公示'
          : node.status === 'AUDIT_PASS'
            ? '已通过'
            : node.status === 'SUBMITTED'
              ? '已申报'
              : node.status === 'AUDIT_REJECT'
                ? '已退回'
                : node.status === 'DRAFT'
                  ? '草稿'
                  : node.status === 'SKIPPED'
                    ? '未参与'
                    : node.status === 'OPEN'
                      ? '竞标中'
                      : text
    }
    return { roundNo: g.roundNo, step: g.stepValue, text, done: done || isCur }
  })
})

const displayItems = computed<BidItem[]>(() => {
  const p = panel.value
  if (!p) return []
  return p.items.map((it) => {
    const add = edits.value[it.code]
    if (add === undefined || add === it.add) return it
    // Q 的分母与后端同口径：item.qBase（首轮门槛缺失时后端已兜底为本轮门槛/分配目标/步长）
    const c = calcItem(
      it.alloc,
      it.capCoef,
      it.cumBefore,
      add,
      it.step,
      it.gate,
      Number(it.qBase) > 0 ? Number(it.qBase) : firstGate.value,
      tierDefs.value
    )
    return {
      ...it,
      add: c.add,
      cum: c.cum,
      target: c.target,
      q: c.q,
      tierCode: c.tier.code,
      tierName: c.tier.name,
      tagClass: c.tier.tagClass,
      baseScore: c.tier.baseScore,
      scoreFull: c.scoreFull,
      scoreOnly: c.scoreOnly,
      gainPerStep: c.gainPerStep,
      gateOk: c.gateOk,
      steps: c.steps,
      atMax: c.atMax,
      minAdd: c.minAdd,
      maxAdd: c.maxAdd,
    }
  })
})

const totalTarget = computed(() => displayItems.value.reduce((s, x) => s + x.target, 0))
const passes = computed(() => displayItems.value.filter((x) => x.gateOk || x.gate === null).length)
const fails = computed(() => displayItems.value.filter((x) => !x.gateOk && x.gate !== null).map((x) => x.name))

const advBanner = computed(() => {
  const p = panel.value
  if (!p) return { cls: 'ok', text: '' }
  if (p.finalRound) return { cls: 'ok', text: '' }
  const to = p.nextRoundName || '下一轮'
  // 门槛已改为按指标配置：优先用各指标自己的门槛，拼出「存款 1,500 万 / 贷款 1,500 万 …」
  const detail = displayItems.value
    .map((x) => `${x.name} ${x.gate === null || x.gate === undefined ? '未设门槛' : fmtInt(x.gate) + ' 万'}`)
    .join(' / ')
  const passNames = displayItems.value.filter((x) => x.gateOk).map((x) => x.name)
  const failItems = displayItems.value.filter((x) => !x.gateOk && x.gate !== null && x.gate !== undefined)
  const failNames = failItems.map((x) => x.name)

  if (!failItems.length) {
    return { cls: 'ok', text: `各项门槛已达标（${detail}），提交后可进入${to}` }
  }
  if (!passNames.length) {
    const total = displayItems.value.length
    return {
      cls: 'no',
      text: `全部 ${total} 个项目均未达门槛（${detail}），提交后各项目均止步本轮，无法进入${to}`,
    }
  }
  const failDetail = failItems.map((x) => `${x.name} ${fmtInt(x.gate)} 万`).join(' / ')
  return {
    cls: 'mix',
    text: `${passNames.join('、')} 达门槛可进${to}；${failNames.join('、')} 未达（${failDetail}），该项止步本轮`,
  }
})
function onChange(code: string, add: number) {
  edits.value = { ...edits.value, [code]: add }
}

/** 不可申报时的原因说明：轮次没开放 / 已截止 / 目标未下达 */
const lockHint = computed(() => {
  const p = panel.value
  if (!p) return ''
  if (p.notIssued) return '总行分配目标尚未下达，请联系劳动竞赛办公室。'
  if (p.roundStatus === 'NOT_STARTED') return '本轮尚未开放，到开放时间后即可申报。'
  if (p.roundStatus === 'CLOSED') return '本轮已截止，暂不可申报；如需继续申报，请竞赛办公室延长本轮截止时间。'
  return '当前不可申报。'
})

const panelKey = (n: number) => `bid:panel:${n}`
const historyKey = 'bid:history'

/** 把面板写进内存 + 本地缓存，下次进入同一轮可以「秒开」 */
function applyPanel(p: BidPanelVO, resetEdits: boolean) {
  panel.value = p
  activeRound.value = p.roundNo
  put(panelKey(p.roundNo), p, true)
  if (resetEdits) edits.value = {}
}

/**
 * 加载某一轮：先用缓存立即渲染（切轮几乎无感），再后台刷新一次。
 * 同轮的后台刷新不会清掉用户正在拖的数值。
 */
let loadSeq = 0
async function load(roundNo?: number) {
  // 连点时后一次点击作废旧请求：避免先发出的请求晚回来把界面“闪回”上一轮
  const seq = ++loadSeq
  const target = roundNo ?? panel.value?.roundNo ?? activeRound.value

  // ① 缓存直出：切轮不再等网络
  const hit = peek<BidPanelVO>(panelKey(target))
  const switching = !panel.value || panel.value.roundNo !== target
  if (hit) {
    applyPanel(hit.v, switching)
  } else if (switching) {
    // 没有缓存就清空并显示骨架屏——绝不把上一轮的卡片留在屏幕上“闪一下”
    panel.value = null
    edits.value = {}
  }

  // ② 配置（门槛/档位）走缓存，未过期时不发请求
  getGates().then((g) => (gates.value = g)).catch(() => {})
  getTiers().then((t) => (tiers.value = t)).catch(() => {})

  // ③ 面板：缓存命中→后台刷新；首次进入→一次拿齐三轮（只占 1 个 RTT，之后切轮全命中缓存）
  try {
    if (!hit) {
      const list = await getBidPanels()
      if (seq !== loadSeq) return
      list.forEach((p) => put(panelKey(p.roundNo), p, true))
      const cur = list.find((p) => p.roundNo === target) || list[0]
      if (cur && seq === loadSeq) applyPanel(cur, true)
    } else {
      const p = await getBidPanel(target)
      // 期间用户又切了别的轮次，就丢弃这次结果
      if (seq !== loadSeq || p.roundNo !== target) return
      applyPanel(p, false)
    }
  } catch (e) {
    // 错误已由拦截层提示
  }

  // ④ 历史记录 15 秒缓存，后台更新（用于页签状态）
  cached<HistoryVO>(historyKey, 15000, () => getHistory(), true)
    .then((h) => (history.value = h))
    .catch(() => {})

  schedulePrefetch(target)
}

/** 立刻预取其它轮次的面板（每个约 1KB），切轮直接命中缓存、几乎无感 */
let prefetchTimer: number | null = null
function schedulePrefetch(current: number) {
  if (prefetchTimer !== null) window.clearTimeout(prefetchTimer)
  // 等首屏稳定后再预取，避免和当前轮的面板抢带宽
  const idle = (cb: () => void) => {
    const ric = (window as any).requestIdleCallback
    if (typeof ric === 'function') ric(cb, { timeout: 900 })
    else prefetchTimer = window.setTimeout(cb, 500)
  }
  idle(() => {
    const others = gates.value.map((g) => g.roundNo).filter((n) => n !== current)
    others.forEach((n, i) => {
      if (peek(panelKey(n))) return
      window.setTimeout(() => {
        getBidPanel(n)
          .then((p) => put(panelKey(p.roundNo), p, true))
          .catch(() => {})
      }, 200 * (i + 1))
    })
  })
}

/** 定时/回到页面时刷新轮次状态；若当前轮状态变了（刚开放/刚截止）就重载面板 */
async function refreshMeta() {
  try {
    const [g, h] = await Promise.all([getGates(), getHistory()])
    gates.value = g
    history.value = h
    const cur = panel.value
    if (!cur) return
    const fresh = g.find((x) => x.roundNo === cur.roundNo)
    if (fresh && fresh.status !== cur.roundStatus) {
      await load(cur.roundNo)
    }
  } catch (e) {
    // 静默
  }
}

function switchRound(no: number) {
  if (no === activeRound.value) {
    // 重复点当前轮：手动刷新一次，避免状态陈旧
    load(no)
    return
  }
  load(no)
}

async function saveDraft() {
  const p = panel.value
  if (!p) return
  if (!p.editable) {
    uni.showToast({ title: '本轮不可编辑', icon: 'none' })
    return
  }
  try {
    await apiDraft({
      roundNo: p.roundNo,
      items: displayItems.value.map((x) => ({ metricCode: x.code, addValue: x.add })),
    })
    uni.showToast({ title: '草稿已暂存', icon: 'none' })
    clear(panelKey(p.roundNo))
    clear(historyKey)
    await load(p.roundNo)
  } catch (e: any) {
    uni.showToast({ title: e?.message || '暂存失败', icon: 'none' })
  }
}

function openSubmit() {
  const p = panel.value
  if (!p) return
  if (!p.editable) {
    uni.showToast({ title: p.submitted ? '本轮已提交' : '本轮不可申报', icon: 'none' })
    return
  }
  const lines = displayItems.value.map((x) => `${x.name} +${fmtInt(x.add)} 万`).join('\n')
  uni.showModal({
    title: '确认提交本轮申报',
    content: `${lines}\n\n累计申报目标 ${fmtInt(totalTarget.value)} 万元。提交即生效，本轮不可修改。`,
    confirmText: '确认提交',
    success: (res) => {
      if (res.confirm) doSubmit()
    },
  })
}

async function doSubmit() {
  const p = panel.value
  if (!p) return
  uni.showLoading({ title: '提交中' })
  try {
    await submitBid({
      roundNo: p.roundNo,
      items: displayItems.value.map((x) => ({ metricCode: x.code, addValue: x.add })),
      requestId: `${p.seasonId}-${p.roundNo}-${Date.now()}`,
    })
    uni.hideLoading()
    uni.showToast({ title: '申报已提交', icon: 'success' })
    clear(panelKey(p.roundNo))
    clear(historyKey)
    await load(p.roundNo)
  } catch (e: any) {
    uni.hideLoading()
    uni.showToast({ title: e?.message || '提交失败', icon: 'none', duration: 2600 })
  }
}



/** 撤回本轮申报：撤回后可以重新修改并提交（仅限本轮仍可申报） */
function askWithdraw() {
  const p = panel.value
  if (!p) return
  uni.showModal({
    title: '撤回本轮申报',
    content: '撤回后本轮申报作废，可重新修改并提交。确认撤回？',
    confirmText: '撤回',
    success: async (res) => {
      if (!res.confirm) return
      try {
        await withdrawBid(p.roundNo)
        uni.showToast({ title: '已撤回，可重新申报', icon: 'none' })
        clear(panelKey(p.roundNo))
        clear(historyKey)
        await load(p.roundNo)
      } catch (e: any) {
        uni.showToast({ title: e?.message || '撤回失败', icon: 'none', duration: 2600 })
      }
    },
  })
}

onShow(() => {
  // 总行角色误入竞标页时直接转管理台
  try {
    const role = JSON.parse(String(uni.getStorageSync('lb_user') || '{}')).role
    if (role === 'HQ_ADMIN') {
      uni.reLaunch({ url: '/pages/hq/index' })
      return
    }
  } catch (e) {
    // 忽略
  }
  // 每次进入都落到「正在竞标中」的轮次（没有则落到下一个未开始的轮次）
  load()
})

// 页面常驻时每 30 秒对一次轮次状态：到点自动从「未开始」变成「竞标中」，过点自动变「已截止」
let metaTimer: number | null = null
function onVisible() {
  if (!document.hidden) refreshMeta()
}
onMounted(() => {
  metaTimer = window.setInterval(() => {
    if (!document.hidden) refreshMeta()
  }, 30000)
  document.addEventListener('visibilitychange', onVisible)
})
onUnmounted(() => {
  if (metaTimer !== null) window.clearInterval(metaTimer)
  document.removeEventListener('visibilitychange', onVisible)
})
</script>

<style lang="scss" scoped>
/* 首屏骨架屏 */
.sk {
  padding: 0 $page-padding;
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}
.sk-card {
  background: #fff;
  border-radius: $r-md;
  padding: 28rpx 24rpx;
  box-shadow: $sh-card;
}
.sk-line,
.sk-block {
  height: 26rpx;
  border-radius: 10rpx;
  background: linear-gradient(90deg, #eef2f7 25%, #f7fafc 37%, #eef2f7 63%);
  background-size: 400% 100%;
  animation: sk 1.2s ease infinite;
  margin-bottom: 18rpx;
}
.sk-block {
  height: 96rpx;
}
.w30 { width: 30%; }
.w60 { width: 60%; }
.w80 { width: 80%; }
@keyframes sk {
  0% { background-position: 100% 50%; }
  100% { background-position: 0 50%; }
}
.page {
  min-height: 100%;
  padding-bottom: 140rpx; /* 给底部导航留出空间 */
  background: $c-page-bg;
}
/* 顶部蓝色区域：与工作台（Home）的头图完全一致 */
.hero {
  @include hero-decor;
  background: $g-hero;
  padding: 36rpx $page-padding 30rpx;
  color: $c-text-on-primary;
  border-radius: 0 0 $r-lg $r-lg;
  box-shadow: $sh-inset-top;
}
.hero-t {
  font-size: $fs-title;
  font-weight: $fw-black;
  letter-spacing: 0.5rpx;
}
.hero-s {
  margin-top: 8rpx;
  font-size: $fs-xs;
  color: $c-text-on-primary-dim;
}
.bid-head {
  background: #ffffff;
  padding: 18rpx $page-padding 14rpx;
}
.round-tabs {
  display: flex;
  gap: 14rpx;
}
.rtab {
  flex: 1 1 0;
  min-width: 0;
  padding: 16rpx 8rpx;
  border-radius: $r-md;
  background: #ffffff;
  border: 1rpx solid $c-border;
  @include flex(center, center, column);
  &.done:not(.cur) {
    background: $c-card-bg;
  }
  &.cur {
    border: 2rpx solid $c-primary;
    padding: 15rpx 7rpx;
    .rt-n {
      color: $c-primary;
    }
    .rt-s {
      color: $c-danger;
    }
  }
}
.rt-n {
  font-size: $fs-sm;
  font-weight: $fw-black;
  color: $c-text-2;
}
.rt-s {
  margin-top: 6rpx;
  font-size: 19rpx;
  color: $c-text-3;
  @include tnum;
}
.gatebar {
  margin: 6rpx $page-padding 0;
  padding: 18rpx 20rpx;
  background: #eef5fc;
  border-radius: $r-md;
  .b {
    font-weight: $fw-black;
    color: $c-text-1;
  }
  .b.blue {
    color: $c-primary;
  }
}
.gb-l {
  display: block;
  font-size: $fs-xs;
  color: $c-text-2;
  line-height: 1.85;
}
.gb-s {
  display: block;
  margin-top: 4rpx;
  font-size: $fs-xxs;
  color: $c-text-3;
  line-height: 1.7;
}
.banner {
  margin: 16rpx $page-padding 0;
  padding: 14rpx 18rpx;
  border-radius: $r-sm;
  font-size: $fs-xs;
  line-height: 1.7;
  &.warn {
    background: #fff8e8;
    border: 1rpx solid #f0dcae;
    color: #8a6a1f;
  }
  &.bad {
    background: $c-danger-soft-bg;
    border: 1rpx solid rgba(230, 0, 57, 0.24);
    color: $c-danger-deep;
  }
  &.info {
    background: $c-locked-bg;
    border: 1rpx solid $c-border-neutral;
    color: $c-text-4;
  }
}
.cards {
  padding: 18rpx $page-padding 0;
}
.advbanner {
  margin: 4rpx $page-padding 0;
  padding: 16rpx 18rpx;
  border-radius: $r-sm;
  font-size: $fs-xs;
  line-height: 1.7;
  &.ok {
    background: $c-success-bg;
    border: 1rpx solid $c-success-border;
    color: $c-success-text;
  }
  &.mix {
    background: #fff8e8;
    border: 1rpx solid #f0dcae;
    color: #8a6a1f;
  }
  &.no {
    background: $c-danger-bg;
    border: 1rpx solid rgba(230, 0, 57, 0.28);
    color: $c-danger-deep;
  }
}
.actions {
  padding: 22rpx $page-padding 0;
}
.btn {
  @include btn-primary;
  &.off {
    background: $c-disabled-bg;
    color: $c-disabled-text;
    box-shadow: none;
  }
}
.sub-actions {
  @include flex(center, center);
  margin-top: 18rpx;
  gap: 40rpx;
}
.link {
  font-size: $fs-xs;
  color: $c-primary;
  &.danger {
    color: $c-danger;
  }
}
.foot-hint {
  padding: 16rpx $page-padding 0;
  text-align: center;
  font-size: 19rpx;
  color: $c-text-3;
}
.lockbar {
  display: flex;
  justify-content: center;
  padding: 16rpx 0 30rpx;
  display: flex;
}
.lockact {
  margin-top: 0;
}
.btn.ghost {
  width: auto;
  min-width: 200rpx;
  padding: 0 32rpx;
  background: #ffffff;
  border: 1rpx solid $c-danger;
  color: $c-danger;
  box-shadow: none;
}
</style>
