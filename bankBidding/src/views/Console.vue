<template>
  <div class="console" :class="{ full: statFull }">
    <aside v-show="!statFull" class="side">
      <div class="brand">
        <span class="logo">竞</span>
        <div class="bt">
          <span class="bt1">劳动竞赛竞标</span>
          <span class="bt2">管理端</span>
        </div>
      </div>
      <nav class="nav">
        <div v-for="n in navs" :key="n.key" class="navi" :class="{ cur: section === n.key }" @click="goSection(n.key)">
          <span class="ni">{{ n.icon }}</span>
          <span>{{ n.label }}</span>
        </div>
      </nav>
      <div class="me">
        <span class="mn">{{ user.name }}</span>
        <span class="mr">{{ user.roleName }}</span>
      </div>
    </aside>

    <main class="main">
      <!-- ============ 赛事创建 ============ -->
      <section v-if="section === 'create'" class="pane">
        <template v-if="!detailSeason">
          <div class="pt">
            <span class="ptt">赛事</span>
            <span class="pts">共 {{ seasons.length }} 个 · 点击某个赛事进入轮次 / 晋级门槛 / 费用激励配置</span>
          </div>
          <div class="seasons">
            <div v-for="s in seasons" :key="s.id" class="scard" @click="enterSeason(s.id)">
              <div class="sleft">
                <span class="sbadge" :class="s.status === 'RUNNING' ? 'run' : s.status === 'FINISHED' ? 'fin' : 'draft'">
                  {{ s.status === 'RUNNING' ? '进行中' : s.status === 'FINISHED' ? '已结束' : '草稿' }}
                </span>
                <div class="stext">
                  <span class="sname">{{ s.name }}</span>
                  <span class="smeta">
                    <i>#{{ s.code }}</i>
                    <i>{{ s.startDate || '—' }} ~ {{ s.endDate || '—' }}</i>
                    <i>{{ s.roundTotal }} 轮</i>
                  </span>
                </div>
              </div>
              <div class="sops" @click.stop>
                <button class="obtn primary" @click="enterSeason(s.id)">进入配置</button>
                <button class="obtn" @click="openEdit(s)">编辑</button>
                <button v-if="s.status !== 'RUNNING'" class="obtn danger" @click="askDelete(s)">删除</button>
              </div>
            </div>
          </div>          <div v-if="!seasons.length" class="empty">还没有赛事</div>
          <div class="newseason">
            <div class="feesave" @click="openCreate">+ 新建赛事</div>
          </div>

          <!-- 新建 / 编辑赛事 -->
          <div v-if="formOpen" class="mask" @click="formOpen = false">
            <div class="dialog" @click.stop>
              <div class="dh">{{ formMode === 'create' ? '新建赛事' : '编辑赛事' }}</div>
              <div class="dfield">
                <span>赛事名称</span>
                <input v-model="form.name" placeholder="如 2027 年度劳动竞赛" />
              </div>
              <div class="dfield">
                <span>赛事编码</span>
                <input v-model="form.code" :disabled="formMode === 'edit'" placeholder="如 2027" />
              </div>
              <div class="dfield">
                <span>开始日期</span>
                <ElDatePicker v-model="form.startDate" placeholder="必选，开始日期" />
              </div>
              <div class="dfield">
                <span>结束日期</span>
                <ElDatePicker v-model="form.endDate" placeholder="必选，结束日期" />
              </div>
              <div class="dacts">
                <div class="feesave ghost" @click="formOpen = false">取消</div>
                <div class="feesave" @click="submitForm">保存</div>
              </div>
            </div>
          </div>
        </template>

        <template v-else>
          <div class="crumb">
            <span class="backlink" @click="backToList">‹ 返回赛事列表</span>
            <span class="ptt">{{ detailInfo?.name }}</span>
            <span class="flag" :class="detailInfo?.status === 'RUNNING' ? 'ok' : detailInfo?.status === 'FINISHED' ? '' : 'blue'">
              {{ detailInfo?.status === 'RUNNING' ? '进行中' : detailInfo?.status === 'FINISHED' ? '已结束' : '草稿' }}
            </span>
            <span class="pts">{{ detailInfo?.startDate }} ~ {{ detailInfo?.endDate }} · {{ detailInfo?.roundTotal }} 轮</span>
          </div>
          <div class="tabs">
            <div v-for="t in detailTabs" :key="t.key" class="tab" :class="{ cur: detailTab === t.key }" @click="detailTab = t.key">
              {{ t.label }}
            </div>
          </div>
          <SeasonPanel
            v-if="detailTab === 'rounds'"
            :season-id="detailSeason"
            hide-list
            @pick="enterSeason"
            @changed="onSeasonChanged"
          />
          <MetricNamePanel v-else-if="detailTab === 'metric'" :season-id="detailSeason" />
          <GateAmountPanel v-else-if="detailTab === 'gate'" :season-id="detailSeason" />
          <IncentivePanel v-else :season-id="detailSeason" />
        </template>
      </section>

      <!-- ============ 机构维护 ============ -->
      <section v-else-if="section === 'org'" class="pane">
        <div class="pt">
          <span class="ptt">机构维护</span>
          <span class="pts">行社档案（名称 / 编码 / 类别 / 登录账号）</span>
        </div>
        <OrgPanel />
      </section>

      <!-- ============ 数据统计 ============ -->
      <section v-else-if="section === 'stats'" class="pane sci">
        <div class="pt">
          <span class="ptt">数据统计</span>
          <div class="pt-acts">
            <button class="obtn export" @click="exportExcel">导出 Excel</button>
            <button class="obtn exit" @click="exitFull">退出全屏</button>
          </div>
        </div>
        <div class="tabs">
          <div v-for="t in statTabs" :key="t.key" class="tab" :class="{ cur: statTab === t.key }" @click="switchStat(t.key)">
            {{ t.label }}
          </div>
        </div>
        <div v-if="statTab !== 'feeSummary'" class="filters">
          <label class="fl">赛季</label>
          <select v-model="seasonId" class="fs" @change="onSeasonChange">
            <option v-for="s in seasons" :key="s.id" :value="s.id">{{ s.name }}</option>
          </select>
          <label class="fl">轮次</label>
          <select v-model.number="roundNo" class="fs" @change="loadStat">
            <option v-for="r in rounds" :key="r.roundNo" :value="r.roundNo">第{{ cnNo(r.roundNo) }}轮（{{ r.statusText }}）</option>
          </select>
          <span class="hint">{{ statHint }}</span>
          <button class="obtn refresh" @click="loadStat">刷新</button>
          <span class="live">每秒自动刷新{{ lastSync ? ' · 最后同步 ' + lastSync : '' }}</span>
        </div>

        <div v-if="statTab !== 'feeSummary'" class="kpis">
          <div class="kpi">
            <span class="kl">参赛支行</span>
            <span class="kv2">{{ statOrgTotal }}<i>家</i></span>
          </div>
          <div class="kpi">
            <span class="kl">{{ statTab === 'incentive' ? '本轮奖励费合计' : '本轮汇总' }}</span>
            <span class="kv2">{{ fmtNum(statTotal) }}<i>{{ statTab === 'incentive' ? '元' : '万' }}</i></span>
          </div>
          <div v-if="statTab !== 'incentive'" class="kpi">
            <span class="kl">晋级支行</span>
            <span class="kv2">{{ statAdvanced }}<i>家</i></span>
          </div>
        </div>
        <div v-if="!stat && statTab !== 'feeSummary'" class="stat-sk">
          <div v-for="i in 3" :key="i" class="sk-col">
            <div class="sk-line w40"></div>
            <div v-for="j in 6" :key="j" class="sk-line"></div>
          </div>
        </div>
        <div v-if="stat && statTab !== 'feeSummary'" class="cls-cols" :class="{ dense }">
          <div v-for="g in statGroups" :key="g.key" class="cls-col">
            <div class="cls-h">
              <span class="cls-name">{{ g.label }}</span>
              <span class="cls-cnt">{{ g.rows.length }} 家</span>
            </div>
            <div class="cls-thead" :style="colStyle">
              <span></span>
              <span class="th-name">支行</span>
              <span
                v-for="m in stat?.metrics || []"
                :key="m.code"
                class="th-num"
                :title="metricHeader(m)"
              >{{ metricHeader(m) }}</span>
              <span v-if="statTab === 'incentive'" class="th-total">本轮费用</span>
              <span v-if="statTab === 'incentive'" class="th-total">累计费用</span>
            </div>
            <div class="cls-body">
              <div
                v-for="(row, i) in g.rows"
                :key="row.orgId"
                class="cls-row"
                :style="colStyle"
                :class="i === 0 ? 'top1' : i === 1 ? 'top2' : i === 2 ? 'top3' : ''"
              >
                <span class="cr-rank">
                  <span v-if="i < 3" class="crown" :class="'c' + (i + 1)">♛</span>
                  <span v-else class="rk">{{ i + 1 }}</span>
                </span>
                <span class="cr-name">{{ row.orgName }}</span>
                <span v-for="(v, k) in row.values" :key="k" class="cr-v">
                  <span v-if="statTab === 'increment' && row.notAdvanced && row.notAdvanced[k]" class="na">未晋级</span>
                  <template v-else>{{ fmtNum(v) }}</template>
                </span>
                <b v-if="statTab === 'incentive'" class="cr-total">{{ fmtNum(row.total) }}</b>
                <b v-if="statTab === 'incentive'" class="cr-total cum">{{ fmtNum(row.feeCum || 0) }}</b>
              </div>
              <div v-if="!g.rows.length" class="cls-empty">暂无数据</div>
            </div>
          </div>
        </div>

        <!-- 赛季汇总：独立页签（多赛季激励费用按 A/B/C 三类行归集） -->
        <div v-else-if="statTab === 'feeSummary'" class="fs-page">
          <div class="fs-pick">
            <label v-for="s in seasons" :key="s.id" class="fs-chip" :class="{ on: feeSeasonIds.includes(s.id) }">
              <input type="checkbox" :value="s.id" v-model="feeSeasonIds" />
              <span>{{ s.name }}</span>
            </label>
            <span class="fs-total">费用合计 {{ fmtNum(feeSummary?.total?.total || 0) }} 元</span>
          </div>
          <div class="cls-cols">
            <div v-for="g in feeGroups" :key="g.key" class="cls-col">
              <div class="cls-h">
                <span class="cls-name">{{ g.label }}</span>
                <span class="cls-cnt">{{ g.rows.length }} 家</span>
              </div>
              <div class="cls-thead" :style="feeColStyle">
                <span></span>
                <span class="th-name">支行</span>
                <span
                  v-for="c in feeSummary?.seasons || []"
                  :key="c.seasonId"
                  class="th-num"
                  :title="c.seasonName"
                >{{ c.seasonName }}</span>
                <span class="th-total">激励费用</span>
              </div>              <div class="cls-body">
                <div
                  v-for="(row, i) in g.rows"
                  :key="row.orgId"
                  class="cls-row"
                  :style="feeColStyle"
                  :class="i === 0 ? 'top1' : i === 1 ? 'top2' : i === 2 ? 'top3' : ''"
                >
                  <span class="cr-rank">
                    <span v-if="i < 3" class="crown" :class="'c' + (i + 1)">♛</span>
                    <span v-else class="rk">{{ i + 1 }}</span>
                  </span>
                  <span class="cr-name">{{ row.orgName }}</span>
                  <span v-for="c in feeSummary?.seasons || []" :key="c.seasonId" class="cr-v">
                    {{ fmtNum(bidOf(row, c.seasonId)) }}
                  </span>
                  <b class="cr-total">{{ fmtNum(row.feeTotal) }}</b>
                </div>
                <div v-if="!g.rows.length" class="cls-empty">暂无数据</div>
              </div>
            </div>
          </div>
        </div>        <div v-else class="empty">暂无数据</div>
      </section>

      <!-- ============ 我的 ============ -->
      <section v-else class="pane">
        <div class="pt"><span class="ptt">我的</span></div>
        <div class="card">
          <div class="kv"><span>账号</span><b>{{ user.wecomUserid || user.name }}</b></div>
          <div class="kv"><span>姓名</span><b>{{ user.name }}</b></div>
          <div class="kv"><span>角色</span><b>{{ user.roleName }}</b></div>
        </div>
        <div class="pwactions">
          <div class="feesave" @click="pwOpen = true">修改密码</div>
          <div class="logout" @click="logout">退出登录</div>
        </div>

        <div v-if="pwOpen" class="mask" @click="pwOpen = false">
          <div class="dialog pw" @click.stop>
            <div class="dh">修改密码</div>
            <div class="dfield">
              <span>原密码</span>
              <input v-model="pw.old" type="password" placeholder="请输入原密码" />
            </div>
            <div class="dfield">
              <span>新密码</span>
              <input v-model="pw.next" type="password" placeholder="6–32 位" />
            </div>
            <div class="dfield">
              <span>确认</span>
              <input v-model="pw.confirm" type="password" placeholder="再输一次新密码" />
            </div>
            <div class="dacts">
              <div class="feesave ghost" @click="pwOpen = false">取消</div>
              <div class="feesave" @click="submitPw">保存</div>
            </div>
          </div>
        </div>
      </section>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import SeasonPanel from '@/components/admin/SeasonPanel.vue'
import GateAmountPanel from '@/components/admin/GateAmountPanel.vue'
import MetricNamePanel from '@/components/admin/MetricNamePanel.vue'
import IncentivePanel from '@/components/admin/IncentivePanel.vue'
import ElDatePicker from '@/components/ui/ElDatePicker.vue'
import OrgPanel from '@/components/admin/OrgPanel.vue'
import { getSeason } from '@/api/season'
import { createSeason, deleteSeason, getFeeSummary, getStats, listRounds, listSeasons, updateSeason, type FeeSummary, type StatsTable } from '@/api/admin'
import { changePassword } from '@/api/auth'
import { clearToken, getToken } from '@/utils/request'
import { peek, put } from '@/utils/cache'
import { cnNo } from '@/utils/text'
import type { AdminRound, AdminSeason } from '@/api/types'

const route = useRoute()
const section = ref<'create' | 'org' | 'stats' | 'mine'>('create')
/** 大屏模式：点「数据统计」进入，隐藏左侧导航 */
const statFull = ref(false)

function goSection(k: 'create' | 'org' | 'stats' | 'mine') {
  section.value = k
  statFull.value = k === 'stats'
  if (k === 'stats') loadStat()
}

/** 导出当前页签的 Excel：明细表每轮一个 sheet，竞标汇总表单 sheet */
async function exportExcel() {
  try {
    const url = statTab.value === 'feeSummary'
      ? `/api/admin/fee-summary/export?seasonIds=${feeSeasonIds.value.join(',')}`
      : `/api/admin/seasons/${seasonId.value}/stats/export?type=${statTab.value}`
    const res = await fetch(url, {
      headers: { Authorization: `Bearer ${getToken()}` },
    })
    if (!res.ok) {
      throw new Error('HTTP ' + res.status)
    }
    const blob = await res.blob()
    const cd = res.headers.get('Content-Disposition') || ''
    let name = '导出.xlsx'
    const m = /filename\*=UTF-8''([^;]+)/i.exec(cd)
    if (m) name = decodeURIComponent(m[1])
    const a = document.createElement('a')
    const href = URL.createObjectURL(blob)
    a.href = href
    a.download = name
    document.body.appendChild(a)
    a.click()
    a.remove()
    URL.revokeObjectURL(href)
    uni.showToast({ title: '已开始下载', icon: 'success' })
  } catch (e: any) {
    uni.showToast({ title: '导出失败：' + (e?.message || ''), icon: 'none', duration: 2600 })
  }
}
function exitFull() {
  if (document.fullscreenElement) document.exitFullscreen?.()
  statFull.value = false
}
watch(
  () => route.params.section,
  (v) => {
    const k = String(v || '')
    if (k === 'mine' || k === 'stats' || k === 'create' || k === 'org') {
      section.value = k as any
      statFull.value = k === 'stats'
    }
  },
  { immediate: true }
)
const navs = [
  { key: 'create' as const, label: '赛事创建', icon: '▤' },
  { key: 'org' as const, label: '机构维护', icon: '◫' },
  { key: 'stats' as const, label: '数据统计', icon: '▦' },
  { key: 'mine' as const, label: '我的', icon: '◍' },
]
const detailTabs = [
  { key: 'rounds' as const, label: '轮次配置' },
  { key: 'metric' as const, label: '项目配置' },
  { key: 'gate' as const, label: '晋级门槛' },
  { key: 'fee' as const, label: '费用激励' },
]
const statTabs = [
  { key: 'increment' as const, label: '增量统计表' },
  { key: 'full' as const, label: '全量统计表' },
  { key: 'incentive' as const, label: '激励费用表' },
  { key: 'feeSummary' as const, label: '竞标汇总表' },
]
const detailSeason = ref<string | number>(0)
const detailTab = ref<'rounds' | 'metric' | 'gate' | 'fee'>('rounds')
const formOpen = ref(false)
const formMode = ref<'create' | 'edit'>('create')
const editingId = ref<string | number>(0)
const form = reactive({ code: '', name: '', startDate: '', endDate: '' })
const statTab = ref<'increment' | 'full' | 'incentive' | 'feeSummary'>('increment')

const user = computed(() => {
  try {
    return JSON.parse(String(uni.getStorageSync('lb_user') || '{}'))
  } catch (e) {
    return { name: '', roleName: '', wecomUserid: '' }
  }
})

const seasons = ref<AdminSeason[]>([])
const seasonId = ref<string | number>(0)
const rounds = ref<AdminRound[]>([])
const roundNo = ref(1)
const stat = ref<StatsTable | null>(null)
let statSig = ''
const lastSync = ref('')
/** 右侧「赛季汇总」：勾选的赛季与其 A/B/C 费用归集 */
const feeSeasonIds = ref<Array<string | number>>([])
const feeSummary = ref<FeeSummary | null>(null)

const season = computed(() => seasons.value.find((s) => String(s.id) === String(seasonId.value)) || null)
const detailInfo = computed(() => seasons.value.find((s) => String(s.id) === String(detailSeason.value)) || null)
const statGroups = computed(() => {
  const rows = stat.value?.rows || []
  // 激励费用表的顺序由后端给出（累计费用 ↓ → 本轮费用 ↓ → 投标时间 ↑），前端不再重排
  const keepOrder = statTab.value === 'incentive'
  return ['A', 'B', 'C'].map((k) => {
    const list = rows.filter((r) => (r.orgClass || '').toUpperCase() === k)
    return {
      key: k,
      label: k + ' 类行',
      rows: keepOrder ? list : list.sort((a, b) => Number(b.total) - Number(a.total)),
    }
  })
})

const statOrgTotal = computed(() => (stat.value?.rows || []).length)

/** 「赛季汇总」页签：按 A/B/C 三类行分列，行顺序由后端给出（激励费用降序 → 存款/贷款/财富降序） */
const feeGroups = computed(() => {
  const rows = feeSummary.value?.orgs || []
  return ['A', 'B', 'C'].map((k) => ({
    key: k,
    label: k + ' 类行',
    rows: rows.filter((r) => (r.orgClass || '').toUpperCase() === k),
  }))
})
/** 汇总页列宽：序号 + 支行 + 每个所选赛季一列（投标金额，万元）+ 激励费用（元） */
const feeColStyle = computed(() => {
  const n = Math.max((feeSummary.value?.seasons || []).length, 1)
  return { gridTemplateColumns: `22px minmax(84px, 1.1fr) repeat(${n}, minmax(52px, 0.85fr)) 96px` }
})

/** 取某支行在指定赛季的投标金额（万元） */
function bidOf(row: { cells?: Array<{ seasonId: string; bid: number }> }, seasonId: string | number) {
  const c = (row.cells || []).find((x) => String(x.seasonId) === String(seasonId))
  return c ? Number(c.bid) : 0
}
/** 大屏列数随赛季配置的项目数量变化：序号 + 支行 + N 个项目 + 汇总 */
const statMetricCount = computed(() => Math.max((stat.value?.metrics || []).length, 1))
const colStyle = computed(() => {
  // 增量 / 全量表不再有「汇总」列；激励费用表保留「本轮费用 + 累计费用」两列
  const tail = statTab.value === 'incentive' ? ' 72px 82px' : ''
  return {
    gridTemplateColumns: `22px minmax(64px, 1.1fr) repeat(${statMetricCount.value}, minmax(0, 1fr))${tail}`,
  }
})
/** 项目较多时收紧字号，保证整行不溢出 */
const dense = computed(() => statMetricCount.value >= 5)
const statTotal = computed(() => (stat.value?.rows || []).reduce((s, r) => s + Number(r.total || 0), 0))
const statAdvanced = computed(() => (stat.value?.rows || []).filter((r) => r.advanced).length)
const statTabLabel = computed(() => (statTabs.find((x) => x.key === statTab.value)?.label || '').replace('统计表', '').replace('表', ''))

const statHint = computed(() => {
  if (statTab.value === 'increment') return '支行本轮各指标竞标量（不累计）'
  if (statTab.value === 'full') return '截至本轮累计竞标量 ＋ 管理端设定的基础数据（分配目标）'
  return '按「本行本轮该项竞标量 ÷ 全行本轮该项总量」分摊；单家支行单轮单项最多 30%，未分完的额度不补发'
})

/** 全量统计表展示的是累计量、增量统计表展示的是本轮的加投量：表头分别统一加「累计」「本轮」前缀
 *  （贷款日均 → 累计贷款日均 / 本轮贷款日均），已含该前缀的不重复加；激励费用表不加 */
function metricHeader(m?: { code?: string; name?: string }) {
  const label = metricLabel(m)
  if (statTab.value === 'full') return label.startsWith('累计') ? label : '累计' + label
  if (statTab.value === 'increment') return label.startsWith('本轮') ? label : '本轮' + label
  return label
}

/** 指标表头标签：完全取自赛季里配置的项目名称，不再按编码写死 */
function metricLabel(m?: { code?: string; name?: string }) {
  if (!m) return ''
  const raw = (m.name || '').trim()
  return raw || (m.code || '').toUpperCase()
}

function fmtNum(v: number) {
  const n = Number(v) || 0
  return n.toLocaleString('zh-CN', { maximumFractionDigits: 2 })
}

async function loadSeasons() {
  // 先渲染上次的赛季列表（秒开），再拉最新覆盖
  const cachedSeasons = peek<AdminSeason[]>('admin:seasons')
  if (cachedSeasons && !seasons.value.length) {
    seasons.value = cachedSeasons.v
    if (!feeSeasonIds.value.length) feeSeasonIds.value = cachedSeasons.v.slice(0, 3).map((s) => s.id)
    if (!seasonId.value && cachedSeasons.v.length) seasonId.value = cachedSeasons.v[0].id
  }
  seasons.value = await listSeasons()
  put('admin:seasons', seasons.value, true)
  // 右侧「赛季汇总」默认勾选最近的 3 个赛季
  if (!feeSeasonIds.value.length) feeSeasonIds.value = seasons.value.slice(0, 3).map((s) => s.id)
  if (!seasonId.value && seasons.value.length) seasonId.value = seasons.value[0].id
  if (!seasonId.value) {
    try {
      const cur = await getSeason()
      seasonId.value = cur.id
    } catch (e) {
      seasonId.value = 0
    }
  }
  await loadRounds()
}

async function loadRounds() {
  if (!seasonId.value) return
  const cachedRounds = peek<AdminRound[]>('admin:rounds:' + seasonId.value)
  if (cachedRounds && !rounds.value.length) rounds.value = cachedRounds.v
  try {
    const list = await listRounds(seasonId.value)
    // 轮询失败时保留上一次的列表，避免下拉框闪烁/选中轮次被重置
    if (list.length) rounds.value = list
    put('admin:rounds:' + seasonId.value, rounds.value, true)
    if (!rounds.value.some((r) => r.roundNo === roundNo.value)) {
      const running = rounds.value.find((r) => r.status === 'RUNNING')
      roundNo.value = running ? running.roundNo : rounds.value[0]?.roundNo || 1
    }
  } catch (e) {
    // 保留旧数据
  }
}

async function onSeasonChange() {
  await loadRounds()
  if (section.value === 'stats') await loadStat()
}

function switchStat(k: 'increment' | 'full' | 'incentive' | 'feeSummary') {
  statTab.value = k
  if (k === 'feeSummary') loadFeeSummary()
  else loadStat()
}

/** 「赛季汇总」页签：按勾选的赛季拉 A/B/C 三类行的激励费用 */
async function loadFeeSummary() {
  if (!feeSeasonIds.value.length) {
    feeSummary.value = null
    return
  }
  try {
    feeSummary.value = await getFeeSummary(feeSeasonIds.value)
  } catch (e) {
    feeSummary.value = null
  }
}

async function loadStat() {
  if (statTab.value === 'feeSummary') {
    await loadFeeSummary()
    return
  }
  if (!seasonId.value) return
  try {
    const next = await getStats(seasonId.value, roundNo.value, statTab.value)
    // 内容没变化就不替换引用，避免每秒整表重渲染（大屏最常见的卡顿来源）
    const sig = JSON.stringify(next)
    if (sig !== statSig) {
      statSig = sig
      stat.value = next
    }
    lastSync.value = new Date().toLocaleTimeString('zh-CN', { hour12: false })
  } catch (e) {
    stat.value = null
    statSig = ''
  }
}

/** 赛季发布/结束/删除后：刷新列表，保证返回主界面时状态已同步 */
async function onSeasonChanged() {
  await loadSeasons()
}

/** 返回赛事列表：顺手拉一次最新状态，避免看到旧徽标 */
async function backToList() {
  detailSeason.value = 0
  await loadSeasons()
}
function enterSeason(id: string | number) {
  detailSeason.value = id
  detailTab.value = 'rounds'
  seasonId.value = id
  loadRounds()
}

function openCreate() {
  formMode.value = 'create'
  editingId.value = 0
  const y = new Date().getFullYear() + 1
  form.code = ''
  form.name = ''
  form.startDate = ''
  form.endDate = ''
  formOpen.value = true
}

function openEdit(s: AdminSeason) {
  formMode.value = 'edit'
  editingId.value = s.id
  form.code = s.code
  form.name = s.name
  form.startDate = s.startDate || ''
  form.endDate = s.endDate || ''
  formOpen.value = true
}

async function askDelete(s: AdminSeason) {
  const ok = confirm('确定删除赛事「' + s.name + '」？该赛事的轮次、目标、申报、成绩、公示将一并删除，且不可恢复。')
  if (!ok) return
  try {
    await deleteSeason(s.id)
    uni.showToast({ title: '已删除', icon: 'success' })
    if (String(detailSeason.value) === String(s.id)) detailSeason.value = 0
    seasons.value = await listSeasons()
    if (!seasons.value.some((x) => String(x.id) === String(seasonId.value))) {
      seasonId.value = seasons.value[0]?.id || 0
    }
  } catch (e: any) {
    uni.showToast({ title: e?.message || '删除失败', icon: 'none', duration: 3000 })
  }
}

async function submitForm() {
  if (!form.name.trim()) {
    uni.showToast({ title: '请填写赛事名称', icon: 'none' })
    return
  }
  if (form.startDate && form.endDate && form.endDate <= form.startDate) {
    uni.showToast({ title: '结束日期必须晚于开始日期', icon: 'none', duration: 2600 })
    return
  }
  try {
    if (formMode.value === 'create') {
      await createSeason({
        code: form.code.trim(),
        name: form.name.trim(),
        startDate: form.startDate || undefined,
        endDate: form.endDate || undefined,
      })
      uni.showToast({ title: '已创建赛事', icon: 'success' })
    } else {
      await updateSeason(editingId.value, {
        name: form.name.trim(),
        startDate: form.startDate || undefined,
        endDate: form.endDate || undefined,
      })
      uni.showToast({ title: '已保存', icon: 'success' })
    }
    formOpen.value = false
    seasons.value = await listSeasons()
  } catch (e: any) {
    uni.showToast({ title: e?.message || '保存失败', icon: 'none', duration: 3000 })
  }
}

function pickSeason(id: string | number) {
  seasonId.value = id
  loadRounds()
}

const pw = reactive({ old: '', next: '', confirm: '' })
const pwOpen = ref(false)
async function submitPw() {
  if (!pw.old || !pw.next) {
    uni.showToast({ title: '请填写原密码与新密码', icon: 'none' })
    return
  }
  if (pw.next !== pw.confirm) {
    uni.showToast({ title: '两次输入的新密码不一致', icon: 'none' })
    return
  }
  try {
    await changePassword(pw.old, pw.next)
    pw.old = ''
    pw.next = ''
    pw.confirm = ''
    pwOpen.value = false
    uni.showToast({ title: '密码已修改', icon: 'success' })
  } catch (e: any) {
    uni.showToast({ title: e?.message || '修改失败', icon: 'none', duration: 2600 })
  }
}

function logout() {
  clearToken()
  uni.reLaunch({ url: '/pages/login/index' })
}

// 大屏：在该页面时每 1 秒自动刷新数据；每 5 秒顺带刷新一次轮次状态（到点自动变「竞标中/已截止」）
let statTimer: number | null = null
let statTick = 0
function startStatTimer() {
  stopStatTimer()
  statTick = 0
  statTimer = window.setInterval(() => {
    if (section.value !== 'stats' || document.hidden) return
    if (statTick % 5 === 0) loadRounds()
    statTick++
    // 赛季汇总是多赛季聚合，5 秒刷一次即可；三张明细表保持每秒
    if (statTab.value === 'feeSummary') {
      if (statTick % 5 === 1) loadFeeSummary()
    } else {
      loadStat()
    }
  }, 1000)
}
function stopStatTimer() {
  if (statTimer !== null) {
    window.clearInterval(statTimer)
    statTimer = null
  }
}
watch(
  () => [section.value, statTab.value],
  () => {
    if (section.value === 'stats') {
      if (stat.value === null) loadStat()
      if (statTab.value === 'feeSummary') loadFeeSummary()
      startStatTimer()
    } else stopStatTimer()
  },
  { immediate: true }
)
onBeforeUnmount(stopStatTimer)

// 勾选赛季变化 → 重新拉汇总（仅激励费用表需要）
watch(feeSeasonIds, () => {
  if (section.value === 'stats' && statTab.value === 'feeSummary') loadFeeSummary()
}, { deep: true })

onMounted(async () => {
  await loadSeasons()
  await loadStat()
})
</script>

<style lang="scss" scoped>
.console {
  display: flex;
  min-height: 100vh;
  background: #f4f6f9;
}
.side {
  width: 232px;
  flex-shrink: 0;
  background: linear-gradient(180deg, #0b2b46 0%, #10395c 100%);
  color: #fff;
  display: flex;
  flex-direction: column;
  padding: 22px 14px;
}
.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 6px 20px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.12);
}
.logo {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: rgba(255, 255, 255, 0.16);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
}
.bt1 {
  display: block;
  font-size: 14px;
  font-weight: 700;
}
.bt2 {
  display: block;
  font-size: 11px;
  color: rgba(255, 255, 255, 0.6);
}
.nav {
  margin-top: 16px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.navi {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 12px;
  border-radius: 8px;
  font-size: 14px;
  color: rgba(255, 255, 255, 0.78);
  cursor: pointer;
  &:hover {
    background: rgba(255, 255, 255, 0.08);
  }
  &.cur {
    background: #ffffff;
    color: #0b2b46;
    font-weight: 700;
  }
}
.ni {
  width: 18px;
  text-align: center;
}
.me {
  margin-top: auto;
  padding: 12px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.08);
}
.mn {
  display: block;
  font-size: 13px;
  font-weight: 600;
}
.mr {
  display: block;
  margin-top: 2px;
  font-size: 11px;
  color: rgba(255, 255, 255, 0.6);
}
.main {
  flex: 1;
  min-width: 0;
  padding: 26px 30px;
  overflow-x: auto;
}
.pane {
  background: #fff;
  border-radius: 12px;
  padding: 22px 24px;
  box-shadow: 0 2px 12px rgba(16, 42, 67, 0.06);
}
.pt-acts {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 10px;
}
.pt {
  display: flex;
  align-items: baseline;
  gap: 12px;
  padding-bottom: 14px;
}
.ptt {
  font-size: 19px;
  font-weight: 700;
  color: #102a43;
}
.pts {
  font-size: 12px;
  color: #7b8794;
}
.pt2 {
  font-size: 14px;
  font-weight: 600;
  color: #102a43;
  margin-bottom: 10px;
}
.tabs {
  display: flex;
  gap: 8px;
  padding-bottom: 16px;
  border-bottom: 1px solid #e6ebf1;
  margin-bottom: 16px;
}
.tab {
  padding: 7px 14px;
  border-radius: 7px;
  font-size: 13px;
  color: #52606d;
  background: #f4f6f9;
  cursor: pointer;
  &.cur {
    background: #036db8;
    color: #fff;
    font-weight: 600;
  }
}
.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-bottom: 14px;
}
.fl {
  font-size: 12px;
  color: #7b8794;
}
.fs {
  height: 32px;
  padding: 0 8px;
  border: 1px solid #d5dde5;
  border-radius: 6px;
  font-size: 13px;
  color: #102a43;
  background: #fff;
}
.hint {
  font-size: 12px;
  color: #9aa5b1;
}
.grid {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
  th,
  td {
    border: 1px solid #dfe5ec;
    padding: 9px 10px;
    text-align: left;
  }
  th {
    background: #f7f9fc;
    font-weight: 600;
    color: #334e68;
  }
  .num {
    text-align: right;
    font-variant-numeric: tabular-nums;
  }
  .strong {
    font-weight: 700;
  }
  .c1 {
    width: 90px;
  }
  .c2 {
    width: 180px;
  }
  .c3 {
    width: 120px;
  }
  .c4 {
    width: 90px;
  }
}
.flag {
  padding: 1px 8px;
  border-radius: 4px;
  font-size: 12px;
  &.ok {
    background: #e7f6ee;
    color: #127a48;
  }
  &.no {
    background: #fdeaea;
    color: #c0392b;
  }
}
.fees {
  margin-top: 22px;
  padding-top: 18px;
  border-top: 1px dashed #dfe5ec;
}
.feesrow {
  display: flex;
  align-items: flex-end;
  gap: 14px;
  flex-wrap: wrap;
}
.feefield {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 12px;
  color: #52606d;
  input {
    width: 160px;
    height: 32px;
    padding: 0 8px;
    border: 1px solid #d5dde5;
    border-radius: 6px;
    font-size: 13px;
  }
}
.feesave {
  height: 34px;
  padding: 0 18px;
  border-radius: 7px;
  background: #036db8;
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
  cursor: pointer;
  &:active {
    opacity: 0.9;
  }
}
.card {
  border: 1px solid #e6ebf1;
  border-radius: 10px;
  padding: 16px 18px;
  max-width: 520px;
}
.kv {
  display: flex;
  justify-content: space-between;
  padding: 7px 0;
  font-size: 13px;
  color: #52606d;
  b {
    color: #102a43;
  }
}
.pwactions {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 18px;
}
.dialog.pw {
  width: 420px;
}
.pwbox {
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px dashed #dfe5ec;
}
.pwrow {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  input {
    width: 180px;
    height: 34px;
    padding: 0 10px;
    border: 1px solid #d5dde5;
    border-radius: 6px;
    font-size: 13px;
  }
}
.logout {
  margin-top: 20px;
  display: inline-block;
  padding: 8px 16px;
  border: 1px solid #e6a5a1;
  border-radius: 7px;
  color: #c0392b;
  font-size: 13px;
  cursor: pointer;
}
.empty {
  padding: 50px 0;
  text-align: center;
  color: #9aa5b1;
  font-size: 13px;
}
/* ===== 四个配置页的统一视觉（轮次 / 门槛 / 激励 / 机构） ===== */
.pane :deep(.op .bar) {
  display: none;
}
.pane :deep(.bar) {
  display: flex;
  align-items: baseline;
  gap: 12px;
  padding: 0 0 14px;
  border-bottom: 1px solid #eef2f7;
  margin-bottom: 16px;
}
.pane :deep(.bt) {
  font-size: 18px;
  font-weight: 700;
  color: #102a43;
}
.pane :deep(.bs) {
  font-size: 12px;
  color: #7b8794;
}
.pane :deep(.mini) {
  height: 34px;
  padding: 0 16px;
  display: inline-flex;
  align-items: center;
  border-radius: 8px;
  border: 1px solid #d5dde5;
  background: #fff;
  color: #52606d;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.15s;
  &:hover {
    border-color: #409eff;
    color: #036db8;
    background: #f4f9ff;
  }
  &.primary {
    border-color: transparent;
    background: linear-gradient(135deg, #409eff, #0b6fd0);
    color: #fff;
    box-shadow: 0 4px 12px rgba(64, 158, 255, 0.3);
    &:hover {
      color: #fff;
      filter: brightness(1.06);
    }
  }
  &.danger {
    border-color: #f0c4c0;
    color: #c0392b;
    &:hover {
      background: #fdeaea;
      color: #a93226;
    }
  }
}
/* 轮次卡片 */
.pane :deep(.rcard) {
  position: relative;
  padding: 18px 20px 16px;
  border-radius: 12px;
  background: linear-gradient(135deg, #ffffff 0%, #f8fbff 100%);
  border: 1px solid #e6eef7;
  box-shadow: 0 2px 10px rgba(16, 42, 67, 0.05);
  margin-bottom: 12px;
  transition: box-shadow 0.15s, transform 0.15s;
  &::before {
    content: '';
    position: absolute;
    left: 0;
    top: 14px;
    bottom: 14px;
    width: 4px;
    border-radius: 0 4px 4px 0;
    background: linear-gradient(180deg, #409eff, #036db8);
  }
  &:hover {
    transform: translateY(-1px);
    box-shadow: 0 10px 26px rgba(3, 109, 184, 0.12);
  }
}
.pane :deep(.rline .rn) {
  font-size: 16px;
  font-weight: 700;
  color: #102a43;
}
.pane :deep(.rline .rst) {
  padding: 3px 10px;
  border-radius: 20px;
  font-size: 12px;
  font-weight: 600;
  background: #f1f3f6;
  color: #7b8794;
  &.mid {
    background: #e8f1fa;
    color: #036db8;
  }
  &.ok {
    background: #e7f6ee;
    color: #127a48;
  }
}
.pane :deep(.rline .rstep) {
  margin-left: auto;
  font-size: 12px;
  color: #7b8794;
  font-variant-numeric: tabular-nums;
}
.pane :deep(.rd),
.pane :deep(.rg) {
  display: block;
  margin-top: 6px;
  font-size: 12px;
  color: #7b8794;
  font-variant-numeric: tabular-nums;
}
.pane :deep(.racts) {
  display: flex;
  gap: 14px;
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px dashed #e6eef7;
}
.pane :deep(.racts .link) {
  padding: 4px 12px;
  border-radius: 20px;
  background: #f2f7fd;
  color: #036db8;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  &:hover {
    background: #e3f0fc;
  }
  &.danger {
    background: #fdeaea;
    color: #c0392b;
    &:hover {
      background: #fbdddd;
    }
  }
}
/* 晋级门槛：A/B/C 三列卡片 */
.pane :deep(.gscard) {
  border-radius: 12px;
  border: 1px solid #e6eef7;
  background: #fff;
  box-shadow: 0 2px 10px rgba(16, 42, 67, 0.05);
  padding: 16px 18px;
  margin-bottom: 0;
}
.pane :deep(.gap) > div:nth-of-type(n) {
  box-sizing: border-box;
}
.pane :deep(.gsrow) {
  padding: 8px 0;
}
.pane :deep(.gsi) {
  height: 36px;
  border-radius: 8px;
}
/* 机构维护表格 */
.pane :deep(.orow) {
  background: #fff;
  border: 1px solid #e9eff6;
  border-radius: 10px;
  margin-bottom: 10px;
  padding: 14px 16px;
  transition: box-shadow 0.15s, border-color 0.15s;
  &:hover {
    border-color: #b9dcff;
    box-shadow: 0 8px 22px rgba(3, 109, 184, 0.1);
  }
}
/* 费用激励表格 */
.pane :deep(.grid) {
  border-radius: 12px;
  overflow: hidden;
}
/* ===== 赛事列表：卡片 ===== */
.seasons {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 6px 0 4px;
}
.scard {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 18px 20px;
  border-radius: 12px;
  background: linear-gradient(135deg, #ffffff 0%, #f7fbff 100%);
  border: 1px solid #e6eef7;
  box-shadow: 0 2px 10px rgba(16, 42, 67, 0.05);
  cursor: pointer;
  transition: transform 0.15s, box-shadow 0.15s, border-color 0.15s;
  position: relative;
  overflow: hidden;
  &::before {
    content: '';
    position: absolute;
    left: 0;
    top: 0;
    bottom: 0;
    width: 4px;
    background: linear-gradient(180deg, #409eff, #036db8);
    opacity: 0;
    transition: opacity 0.15s;
  }
  &:hover {
    transform: translateY(-1px);
    box-shadow: 0 10px 26px rgba(3, 109, 184, 0.14);
    border-color: #b9dcff;
    &::before {
      opacity: 1;
    }
  }
}
.sleft {
  display: flex;
  align-items: center;
  gap: 16px;
  flex: 1;
  min-width: 0;
}
.sbadge {
  flex-shrink: 0;
  padding: 5px 12px;
  border-radius: 20px;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.5px;
  &.run {
    background: #e7f6ee;
    color: #127a48;
    box-shadow: inset 0 0 0 1px rgba(18, 122, 72, 0.2);
  }
  &.fin {
    background: #f1f3f6;
    color: #7b8794;
    box-shadow: inset 0 0 0 1px rgba(123, 135, 148, 0.18);
  }
  &.draft {
    background: #e8f1fa;
    color: #036db8;
    box-shadow: inset 0 0 0 1px rgba(3, 109, 184, 0.2);
  }
}
.stext {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.sname {
  font-size: 17px;
  font-weight: 700;
  color: #102a43;
  letter-spacing: 0.2px;
}
.smeta {
  display: flex;
  gap: 16px;
  flex-wrap: wrap;
  i {
    font-style: normal;
    font-size: 12px;
    color: #7b8794;
    font-variant-numeric: tabular-nums;
  }
}
.sops {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}
.obtn {
  height: 34px;
  padding: 0 16px;
  border-radius: 8px;
  border: 1px solid #d5dde5;
  background: #fff;
  color: #52606d;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.15s;
  &:hover {
    border-color: #409eff;
    color: #036db8;
    background: #f4f9ff;
  }
  &.primary {
    border-color: transparent;
    background: linear-gradient(135deg, #409eff, #0b6fd0);
    color: #fff;
    box-shadow: 0 4px 12px rgba(64, 158, 255, 0.32);
    &:hover {
      filter: brightness(1.06);
      color: #fff;
    }
  }
  &.danger {
    border-color: #f0c4c0;
    color: #c0392b;
    &:hover {
      background: #fdeaea;
      border-color: #e08b84;
      color: #a93226;
    }
  }
}
.season-grid {
  .clickable {
    cursor: pointer;
    &:hover {
      background: #f6faff;
    }
  }
  .c-code {
    width: 110px;
  }
  .c-state {
    width: 100px;
  }
  .c-rounds {
    width: 80px;
    text-align: center;
  }
  .c-op {
    width: 120px;
  }
}
.lnk {
  color: #036db8;
  font-size: 13px;
}
.flag.blue {
  background: #e8f1fa;
  color: #036db8;
}
.newseason {
  padding-top: 16px;
}
.crumb {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-bottom: 14px;
}
.backlink {
  color: #036db8;
  font-size: 13px;
  cursor: pointer;
}
.mask {
  position: fixed;
  inset: 0;
  background: rgba(15, 30, 45, 0.42);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 40;
}
.dialog {
  width: 460px;
  background: #fff;
  border-radius: 12px;
  padding: 22px 24px;
  box-shadow: 0 18px 48px rgba(15, 30, 45, 0.28);
}
.dh {
  font-size: 16px;
  font-weight: 700;
  color: #102a43;
  padding-bottom: 14px;
}
.dfield {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 7px 0;
  span {
    width: 76px;
    flex-shrink: 0;
    font-size: 13px;
    color: #52606d;
  }
  input {
    flex: 1;
    height: 34px;
    padding: 0 10px;
    border: 1px solid #d5dde5;
    border-radius: 6px;
    font-size: 13px;
    &:disabled {
      background: #f2f5f8;
      color: #7b8794;
    }
  }
}
.dacts {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding-top: 16px;
}
.feesave.ghost {
  background: #fff;
  border: 1px solid #d5dde5;
  color: #52606d;
}
.lnk.del {
  margin-left: 12px;
  color: #c0392b;
}
.lnk.edit {
  margin-left: 12px;
  color: #52606d;
}
/* ===== 数据统计：大屏科技风 ===== */
.pane.sci {
  position: relative;
  background: radial-gradient(circle at 18% 0%, #10395c 0%, #0a1f33 42%, #061423 100%);
  color: #d8ecff;
  box-shadow: 0 18px 60px rgba(0, 0, 0, 0.45), inset 0 0 0 1px rgba(64, 158, 255, 0.18);
  border-radius: 14px;
  overflow: hidden;
  padding: 26px 28px 30px;
  min-height: calc(100vh - 120px);
}
.pane.sci::before {
  content: '';
  position: absolute;
  inset: 0;
  background-image: linear-gradient(rgba(64, 158, 255, 0.07) 1px, transparent 1px),
    linear-gradient(90deg, rgba(64, 158, 255, 0.07) 1px, transparent 1px);
  background-size: 44px 44px;
  pointer-events: none;
}
.pane.sci .ptt {
  color: #eaf6ff;
  font-size: 22px;
  letter-spacing: 2px;
  text-shadow: 0 0 18px rgba(64, 158, 255, 0.55);
}
.pane.sci .pts {
  color: #6f9fc8;
}
.pane.sci .tabs {
  border-bottom-color: rgba(64, 158, 255, 0.22);
}
.pane.sci .tab {
  background: rgba(64, 158, 255, 0.1);
  color: #9dc6ea;
  border: 1px solid rgba(64, 158, 255, 0.22);
}
.pane.sci .tab.cur {
  background: linear-gradient(135deg, #2aa7ff, #0b6fd0);
  color: #fff;
  box-shadow: 0 0 18px rgba(42, 167, 255, 0.55);
  border-color: transparent;
}
.pane.sci .fl {
  color: #6f9fc8;
}
.pane.sci .fs {
  background: rgba(8, 28, 46, 0.9);
  border: 1px solid rgba(64, 158, 255, 0.3);
  color: #d8ecff;
  border-radius: 6px;
}
.pane.sci .hint {
  color: #5d86a8;
}
.kpis {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  padding: 4px 0 20px;
}
.kpi {
  position: relative;
  padding: 16px 18px;
  border-radius: 12px;
  background: linear-gradient(150deg, rgba(42, 167, 255, 0.17), rgba(10, 31, 51, 0.7));
  border: 1px solid rgba(64, 158, 255, 0.28);
  box-shadow: inset 0 0 24px rgba(42, 167, 255, 0.12);
  overflow: hidden;
}
.kpi::after {
  content: '';
  position: absolute;
  right: -30px;
  top: -30px;
  width: 90px;
  height: 90px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(42, 167, 255, 0.4), transparent 70%);
}
.kl {
  display: block;
  font-size: 12px;
  letter-spacing: 1px;
  color: #7fb2da;
}
.kv2 {
  display: block;
  margin-top: 6px;
  font-size: 30px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: #7fe3ff;
  text-shadow: 0 0 20px rgba(42, 167, 255, 0.6);
  i {
    margin-left: 6px;
    font-size: 13px;
    font-style: normal;
    color: #6f9fc8;
    text-shadow: none;
  }
}
.pane.sci .grid {
  background: rgba(6, 20, 35, 0.55);
  border-radius: 10px;
  overflow: hidden;
  border: 1px solid rgba(64, 158, 255, 0.18);
}
.pane.sci .grid th,
.pane.sci .grid td {
  border-color: rgba(64, 158, 255, 0.14);
}
.pane.sci .grid th {
  background: linear-gradient(180deg, rgba(42, 167, 255, 0.22), rgba(42, 167, 255, 0.06));
  color: #bfe4ff;
  letter-spacing: 0.5px;
  font-weight: 600;
}
.pane.sci .grid tbody tr:hover {
  background: rgba(42, 167, 255, 0.12);
  box-shadow: inset 0 0 24px rgba(42, 167, 255, 0.12);
}
.pane.sci .grid td {
  color: #cfe6f8;
}
.pane.sci .grid td.num {
  color: #7fe3ff;
  font-weight: 600;
}
.pane.sci .grid td.strong {
  color: #ffffff;
  text-shadow: 0 0 14px rgba(42, 167, 255, 0.5);
}
.pane.sci .flag.ok {
  background: rgba(41, 214, 138, 0.16);
  color: #4ee6a3;
  border: 1px solid rgba(41, 214, 138, 0.4);
}
.pane.sci .flag.no {
  background: rgba(255, 86, 106, 0.14);
  color: #ff8a9b;
  border: 1px solid rgba(255, 86, 106, 0.38);
}
.cls-row .cr-v .na {
  color: #52e39b;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.5px;
  text-shadow: 0 0 10px rgba(82, 227, 155, 0.45);
}

/* ===== 大屏：三列结构（唯一来源，勿重复定义） ===== */
.kpis {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  padding: 4px 0 18px;
}
.kpi {
  position: relative;
  padding: 14px 18px;
  border-radius: 12px;
  overflow: hidden;
}
.kpi::after {
  content: '';
  position: absolute;
  right: -30px;
  top: -30px;
  width: 90px;
  height: 90px;
  border-radius: 50%;
}
.kl {
  display: block;
  font-size: 12px;
  letter-spacing: 1px;
}
.kv2 {
  display: block;
  margin-top: 6px;
  font-size: 28px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  i {
    margin-left: 6px;
    font-size: 13px;
    font-style: normal;
  }
}

/* 统计表首屏骨架 */
.stat-sk {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}
.stat-sk .sk-col {
  border-radius: 12px;
  padding: 14px;
  background: rgba(255, 255, 255, 0.06);
  box-shadow: inset 0 0 0 1px rgba(255, 214, 79, 0.18);
}
.sk-line {
  height: 12px;
  margin: 10px 0;
  border-radius: 6px;
  background: linear-gradient(90deg, rgba(255, 255, 255, 0.08) 25%, rgba(255, 255, 255, 0.18) 37%, rgba(255, 255, 255, 0.08) 63%);
  background-size: 400% 100%;
  animation: skline 1.3s ease infinite;
}
.sk-line.w40 { width: 40%; }
@keyframes skline {
  0% { background-position: 100% 50%; }
  100% { background-position: 0 50%; }
}
.cls-cols {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  align-items: start;
}
/* 「赛季汇总」页签：多赛季激励费用按 A/B/C 三类行归集 */
.fs-page {
  padding: 2px 0 12px;
}
.fs-pick {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding: 4px 0 14px;
}
.fs-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 12px;
  border-radius: 999px;
  font-size: 12px;
  cursor: pointer;
  background: rgba(255, 255, 255, 0.08);
  box-shadow: inset 0 0 0 1px rgba(255, 214, 79, 0.25);
  input {
    display: none;
  }
  &.on {
    background: rgba(255, 214, 79, 0.22);
    box-shadow: inset 0 0 0 1px rgba(255, 214, 79, 0.7);
    font-weight: 700;
  }
}
.fs-total {
  margin-left: auto;
  font-size: 15px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  letter-spacing: 1px;
}
.cls-col {
  border-radius: 12px;
  overflow: hidden;
}
.cls-h {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 14px;
}
.cls-name {
  font-size: 15px;
  font-weight: 700;
  letter-spacing: 1px;
}
.cls-cnt {
  font-size: 12px;
}

/* 表头与数据行共用同一份网格（列数由 :style 按项目数量注入，这里只是兜底） */
.cls-thead,
.cls-row {
  display: grid;
  grid-template-columns: 22px minmax(64px, 1.1fr) minmax(0, 1fr) 72px;
  align-items: center;
  column-gap: 4px;
  min-width: 0;
}
.cls-thead {
  padding: 6px 10px;
  font-size: 11px;
}
.cls-thead .th-name {
  text-align: left;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.cls-thead .th-num {
  text-align: right;
  line-height: 1.2;
  word-break: break-all;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-width: 0;
}
.cls-thead .th-total {
  text-align: right;
  font-weight: 700;
}
.cls-body {
  padding: 6px 8px 10px;
  display: flex;
  flex-direction: column;
  gap: 3px;
  overflow: visible;
}
.cls-row {
  padding: 5px 8px;
  border-radius: 7px;
  border: 1px solid transparent;
  font-variant-numeric: tabular-nums;
}
.cls-row .cr-rank {
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
  line-height: 1;
}
.cls-row .rk {
  font-size: 11px;
}
.cls-row .cr-name {
  font-size: 13px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.cls-row .cr-v {
  text-align: right;
  font-size: 12px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  min-width: 0;
}
.cls-row .cr-v .na {
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.3px;
}
.cls-row .cr-total {
  text-align: right;
  font-size: 14px;
  white-space: nowrap;
  overflow: hidden;
  min-width: 0;
}
/* 项目多时整体收紧一点，保证汇总列不被挤出 */
.cls-cols.dense .cls-row .cr-v,
.cls-cols.dense .cls-thead {
  font-size: 11px;
}
.cls-cols.dense .cls-row .cr-total {
  font-size: 12px;
}
.cls-empty {
  padding: 22px 0;
  text-align: center;
  font-size: 12px;
}
.obtn.refresh,
.obtn.export,
.obtn.exit {
  height: 30px;
  padding: 0 14px;
  border-radius: 8px;
  font-size: 13px;
}
.live {
  font-size: 12px;
  margin-left: 10px;
}
.console.full .main {
  padding: 0;
}
.console.full .pane.sci {
  border-radius: 0;
  min-height: 100vh;
  padding: 20px 24px 24px;
}
/* ===== 大屏：红底黄字 + 全屏（覆盖上面的科技蓝主题） ===== */
.console.full .main {
  padding: 0;
}
.console.full .pane.sci {
  border-radius: 0;
  min-height: 100vh;
  padding: 22px 26px 26px;
}
.pane.sci {
  background: linear-gradient(180deg, #8d1212 0%, #7a0d0d 45%, #4a0606 100%);
  color: #ffe066;
  box-shadow: 0 18px 60px rgba(0, 0, 0, 0.5), inset 0 0 0 1px rgba(255, 214, 79, 0.35);
}
.pane.sci::before {
  background-image: linear-gradient(rgba(255, 214, 79, 0.12) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 214, 79, 0.12) 1px, transparent 1px);
}
.pane.sci .ptt {
  color: #fff3bf;
  text-shadow: 0 0 20px rgba(255, 214, 79, 0.7);
}
.pane.sci .pts,
.pane.sci .hint {
  color: #f0b429;
}
.pane.sci .tabs {
  border-bottom-color: rgba(255, 214, 79, 0.3);
}
.pane.sci .tab {
  background: rgba(255, 214, 79, 0.12);
  color: #ffd75e;
  border: 1px solid rgba(255, 214, 79, 0.35);
}
.pane.sci .tab.cur {
  background: linear-gradient(135deg, #ffdf6b, #f0a90c);
  color: #4a0808;
  border-color: transparent;
  box-shadow: 0 0 20px rgba(255, 214, 79, 0.7);
}
.pane.sci .fl {
  color: #f0b429;
}
.pane.sci .fs {
  background: rgba(64, 6, 6, 0.9);
  border: 1px solid rgba(255, 214, 79, 0.45);
  color: #ffe066;
}
.kpis .kpi {
  background: linear-gradient(150deg, rgba(255, 214, 79, 0.18), rgba(90, 8, 8, 0.75));
  border: 1px solid rgba(255, 214, 79, 0.4);
  box-shadow: inset 0 0 26px rgba(255, 214, 79, 0.14);
}
.kpi::after {
  background: radial-gradient(circle, rgba(255, 214, 79, 0.45), transparent 70%);
}
.kl {
  color: #f5c451;
}
.kv2 {
  color: #ffe680;
  text-shadow: 0 0 22px rgba(255, 214, 79, 0.75);
  i {
    color: #e0a72c;
  }
}
.cls-col {
  border: 1px solid rgba(255, 214, 79, 0.35);
  background: linear-gradient(180deg, rgba(255, 214, 79, 0.12), rgba(70, 6, 6, 0.65));
}
.cls-h {
  background: linear-gradient(90deg, rgba(255, 214, 79, 0.32), rgba(255, 214, 79, 0.06));
  border-bottom-color: rgba(255, 214, 79, 0.3);
}
.cls-name {
  color: #fff3bf;
}
.cls-cnt {
  color: #f0b429;
}
.cls-row {
  background: rgba(70, 6, 6, 0.6);
  border: 1px solid rgba(255, 214, 79, 0.22);
  &:hover {
    border-color: rgba(255, 214, 79, 0.7);
    box-shadow: 0 0 18px rgba(255, 214, 79, 0.28);
  }
}
.cr-name {
  color: #fff3bf;
}
.cr-v {
  color: #ffe066;
  i {
    color: #e0a72c;
  }
}
.cr-sum {
  border-top-color: rgba(255, 214, 79, 0.28);
  color: #f0b429;
  b {
    color: #fff8d6;
    text-shadow: 0 0 16px rgba(255, 214, 79, 0.7);
  }
}
.cls-empty,
.pane.sci .empty {
  color: #d99a2b;
}
.pane.sci .flag.ok {
  background: #ffd84d;
  color: #4a0808;
  border: 1px solid #ffe98a;
}
.pane.sci .flag.no {
  background: rgba(255, 214, 79, 0.1);
  color: #ffb4b4;
  border: 1px solid rgba(255, 180, 180, 0.45);
}
.obtn.exit {
  margin-left: auto;
  border-color: rgba(255, 214, 79, 0.5);
  background: rgba(255, 214, 79, 0.14);
  color: #ffe066;
  &:hover {
    background: rgba(255, 214, 79, 0.3);
    color: #fff8d6;
  }
}

/* 全局 .tabs 带 sticky + backdrop-filter，会在大屏顶部形成一条红带，这里覆盖掉 */
.pane.sci .tabs {
  position: static;
  top: auto;
  z-index: auto;
  -webkit-backdrop-filter: none;
  backdrop-filter: none;
  background: transparent;
  margin-bottom: 14px;
}
/* ===== 名次与皇冠（红金主题） ===== */
.cls-row.top1 {
  background: linear-gradient(90deg, rgba(255, 214, 79, 0.26), rgba(90, 10, 10, 0.62));
  border-color: rgba(255, 214, 79, 0.75);
}
.cls-row.top2 {
  background: linear-gradient(90deg, rgba(214, 220, 228, 0.2), rgba(90, 10, 10, 0.58));
  border-color: rgba(214, 220, 228, 0.55);
}
.cls-row.top3 {
  background: linear-gradient(90deg, rgba(205, 127, 50, 0.22), rgba(90, 10, 10, 0.58));
  border-color: rgba(205, 127, 50, 0.6);
}
.cls-row .crown {
  display: inline-block;
  font-size: 15px;
  line-height: 1;
}
.cls-row .crown.c1 {
  color: #ffd700;
  text-shadow: 0 0 10px rgba(255, 215, 0, 0.9);
}
.cls-row .crown.c2 {
  color: #dfe4ea;
  text-shadow: 0 0 10px rgba(223, 228, 234, 0.85);
}
.cls-row .crown.c3 {
  color: #cd7f32;
  text-shadow: 0 0 10px rgba(205, 127, 50, 0.85);
}
.cls-row .rk {
  color: #e0a72c;
}
.cls-row .cr-v .na {
  color: #52e39b;
  text-shadow: 0 0 10px rgba(82, 227, 155, 0.45);
}
</style>
