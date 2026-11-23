/** 后端统一响应与全部接口返回结构（与 com.bankBidding 下的 *VO 一一对应，V0.5） */

export interface ApiResult<T> {
  code: number
  message: string
  data: T
  traceId?: string
}

export interface PageResult<T> {
  list: T[]
  total: number
  page: number
  size: number
}

// ---------------- 登录 ----------------
export type Role = 'BRANCH_BIDDER' | 'HQ_ADMIN'

export interface UserInfo {
  userId: number
  name: string
  wecomUserid: string
  orgId: number | null
  orgName: string | null
  role: Role
  roleName: string
  jobTitle: string | null
  avatar: string | null
}

export interface LoginVO {
  token: string
  expiresIn: number
  userInfo: UserInfo
  permissions: string[]
}

// ---------------- 工作台 ----------------
export interface MetricBrief {
  code: string
  name: string
  color: string
  alloc: number
  add: number
  cum: number
  target: number
  q: number
  tierName: string
  tagClass: string
  gateOk: boolean
}

export interface NoticeItem {
  id: number
  title: string
  content: string
  publisher: string
  publishTime: string
}

export interface HomeVO {
  seasonId: number
  seasonName: string
  roundNo: number
  roundTotal: number
  roundStatus: string
  roundStatusText: string
  stepValue: number
  startAt: string
  deadlineAt: string
  remainingSeconds: number
  classCode: string
  className: string
  myGate: number | null
  nextRoundName: string | null
  finalRound: boolean
  submitted: boolean
  skipped: boolean
  editable: boolean
  tip: string
  metrics: MetricBrief[]
  totalAlloc: number
  totalCum: number
  totalTarget: number
  advPass: number
  advFails: string[]
  myRank: number
  orgTotal: number
  avgQ: number
  tierName: string
  tagClass: string
  challengeCount: number
  noticeCount: number
  notices: NoticeItem[]
}

// ---------------- 竞标申报 ----------------
export interface BidItem {
  code: string
  name: string
  color: string
  alloc: number
  capCoef: number
  capCum: number
  cumBefore: number
  minAdd: number
  maxAdd: number
  add: number
  cum: number
  target: number
  q: number
  tierCode: string
  tierName: string
  tagClass: string
  baseScore: number
  scoreFull: number
  scoreOnly: number
  gainPerStep: number
  gateOk: boolean
  gate: number | null
  gatePct: number | null
  step: number
  steps: number
  atMax: boolean
  editable: boolean
  /** 计算 Q 的分母（首轮门槛缺失时后端兜底为本轮门槛/分配目标/步长） */
  qBase?: number
  lockReason?: string | null
}

export interface BidPanelVO {
  seasonId: number
  seasonName: string
  roundNo: number
  roundTotal: number
  roundStatus: string
  roundStatusText: string
  stepValue: number
  classCode: string
  className: string
  myGate: number | null
  gateText: string
  nextRoundName: string | null
  finalRound: boolean
  editable: boolean
  submitted: boolean
  rejected: boolean
  skipped: boolean
  notIssued: boolean
  rejectRemark: string | null
  rejectTime: string | null
  submitTime: string | null
  startAt: string
  deadlineAt: string
  /** 上一轮未竞标 → 本轮不能参与 */
  ineligible?: boolean
  ineligibleReason?: string | null
  canWithdraw?: boolean
  totalAlloc: number
  totalCum: number
  totalTarget: number
  advPass: number
  advFails: string[]
  avgQ: number
  tierName: string
  tagClass: string
  items: BidItem[]
}

export interface SubmitItemReq {
  metricCode: string
  addValue: number
}

export interface SubmitReq {
  roundNo: number
  items: SubmitItemReq[]
  requestId?: string
  acknowledged?: boolean
}

export interface SubmitVO {
  roundNo: number
  status: string
  submitTime: string | null
  totalAdd: number
  totalCum: number
  totalTarget: number
  advPass: number
  advFails: string[]
  avgQ: number
}

export interface HistoryItem {
  code: string
  name: string
  color: string
  add: number
  cum: number
  target: number
  gateOk: boolean | null
}

export interface HistoryNode {
  roundNo: number
  status: string
  statusText: string
  submitTime: string | null
  step: number
  gate: number | null
  gateText: string
  finalRound: boolean
  tip: string
  advPass: number
  advFails: string[]
  cumTotal: number
  targetTotal: number
  allocTotal: number
  items: HistoryItem[]
}

export interface HistoryVO {
  orgName: string
  orgClass: string
  className: string
  orgLevel: string
  contact: string
  rounds: HistoryNode[]
}

// ---------------- 战况 ----------------
export interface RankRow {
  rank: number
  orgId: string
  orgName: string
  shortName: string
  orgClass: string
  className: string
  me: boolean
  q: number
  tierName: string
  tagClass: string
  advPass: number
  advText: string
  cum: Record<string, number>
  target: Record<string, number>
  /** 各指标自己的加投倍数（指标编码 → Q） */
  qByMetric?: Record<string, number>
}

export interface RankVO {
  roundNo: number
  roundName: string
  roundStatus: string
  updatedAt: string
  metric: string
  avgQ: number
  myRank: number
  total: number
  challengeCount: number
  firstGateA: number | null
  firstGateB: number | null
  firstGateC: number | null
  rows: RankRow[]
}

// ---------------- 赛季公共数据 ----------------
export interface SeasonVO {
  id: number
  code: string
  name: string
  status: string
  startDate: string
  endDate: string
  roundNo: number
  roundTotal: number
  roundStatus: string
  roundStatusText: string
  stepValue: number
  gate: number | null
  startAt: string
  deadlineAt: string
  remainingSeconds: number
  finalRound: boolean
  scoreStatus: string | null
  statusText?: string
}

export interface MetricVO {
  code: string
  name: string
  unit: string
  color: string
}

export interface TierVO {
  code: string
  name: string
  minQ: number
  maxQ: number | null
  baseScore: number
  tagClass: string
}

export interface GateVO {
  roundNo: number
  name: string
  status: string
  statusText?: string
  stepValue: number
  gateA: number | null
  gateB: number | null
  gateC: number | null
  capCoef: number
  startAt: string
  deadlineAt: string
  finalRound: boolean
}

export interface AllocItemVO {
  code: string
  name: string
  alloc: number
  status: string
  issueTime: string | null
}

export interface AllocVO {
  orgName: string
  orgClass: string
  className: string
  items: AllocItemVO[]
}

export interface ClassVO {
  orgId: number
  orgName: string
  shortName: string
  orgClass: string
  className: string
}

// ---------------- 总行：审核 / 公示 / 看板 ----------------
export interface AuditItem {
  orgId: string
  orgName: string
  shortName: string
  orgClass: string
  className: string
  roundNo: number
  add: Record<string, number>
  cum: Record<string, number>
  target: Record<string, number>
  q: number
  tierName: string
  tagClass: string
  advPass: number
  advNeed: number
  advFails: string[]
  totalAdd: number
  totalTarget: number
  status: string
  statusText: string
  submitTime: string | null
  auditorName: string | null
  auditTime: string | null
  remark: string | null
}

export interface AuditReq {
  roundNo: number
  orgIds: number[]
  remark?: string
}

export interface PublicRow {
  orgId: string
  orgName: string
  shortName: string
  orgClass: string
  className: string
  status: string
  statusText: string
  add: Record<string, number>
  cum: Record<string, number>
  target: Record<string, number>
  q: number
  tierName: string
  tagClass: string
  advPass: number
  advNeed: number
  advFails: string[]
}

export interface PublicRound {
  roundNo: number
  roundName: string
  roundStatus: string
  status: string
  statusText: string
  orgTotal: number
  submitCount: number
  passCount: number
  absentCount: number
  publicTime: string | null
  publicBy: string | null
  cancelReason: string | null
  rows: PublicRow[]
}

export interface FunnelItem {
  label: string
  value: number
  hint: string
}

export interface TierBucket {
  name: string
  tagClass: string
  count: number
  pct: number
}

export interface MetricStat {
  code: string
  name: string
  color: string
  alloc: number
  cum: number
  target: number
  avgQ: number
  advanced: number
}

export interface RoundFlowItem {
  roundNo: number
  name: string
  status: string
  bidOrgs: number
  advancedOrgs: number
  finalRound: boolean
}

export interface OverviewVO {
  seasonId: number
  seasonName: string
  roundNo: number
  roundName: string
  roundStatus: string
  orgTotal: number
  submittedOrgs: number
  passedOrgs: number
  absentOrgs: number
  pendingAudits: number
  advItems: number
  advOrgCount: number
  avgQ: number
  lastAvgQ: number | null
  qDelta: number | null
  cumTotal: number
  targetTotal: number
  allocTotal: number
  funnel: FunnelItem[]
  roundFlow: RoundFlowItem[]
  tiers: TierBucket[]
  metrics: MetricStat[]
  absentNames: string[]
}

// ---------------- 计分 ----------------
export interface ScoreItem {
  code: string
  name: string
  color: string
  alloc: number
  cum: number
  target: number
  actual: number
  q: number
  tierName: string
  baseScore: number
  coef: number
  score: number
}

export interface MyScoreVO {
  visible: boolean
  scoreStatus: string
  scoreStatusText?: string
  seasonName: string
  orgName: string
  orgClass: string
  className: string
  totalScore: number | null
  rankNo: number | null
  orgTotal: number
  tip: string
  items: ScoreItem[]
}

export interface ScoreOrgRow {
  orgId: string
  orgName: string
  shortName: string
  orgClass: string
  className: string
  totalScore: number
  rankNo: number
  cumTotal: number
  targetTotal: number
  allocTotal: number
  actualTotal: number
  items: ScoreItem[]
}

export interface SeasonScoreVO {
  scoreStatus: string
  scoreStatusText: string
  calcTime: string | null
  publishTime: string | null
  orgTotal: number
  rows: ScoreOrgRow[]
}

export interface PerfRow {
  orgId: string
  orgName: string
  shortName: string
  orgClass: string
  actual: Record<string, number>
  fetchTime: string | null
}

export interface PerfMeta {
  seasonId: number
  seasonName: string
  scoreStatus: string | null
  scoreStatusText: string
  startDate: string
  endDate: string
  calcTime: string | null
  publishTime: string | null
  metrics: MetricVO[]
}

// ---------------- 总行配置 ----------------
export interface AdminSeason {
  id: number
  code: string
  name: string
  status: string
  startDate: string
  endDate: string
  roundTotal: number
  scoreStatus: string | null
  scoreStatusText: string
}

export interface AdminRound {
  id: number
  roundNo: number
  name: string
  status: string
  statusText: string
  stepValue: number
  gateA: number | null
  gateB: number | null
  gateC: number | null
  capCoef: number
  startTime: string
  deadlineAt: string
  auditTime: string | null
  publicTime: string | null
  finalRound: boolean
  /** 该轮已配置分配目标的机构家数 */
  allocOrgs?: number
  /** 该轮分配目标合计（三项合计，万元） */
  allocTotal?: number
}

export interface OrgOption {
  orgId: string
  name: string
  shortName: string
  orgClass: string
  className: string
  selected: boolean
}

export interface OrgItem {
  id: string
  orgCode: string
  name: string
  shortName: string
  orgLevel: string
  orgClass: string
  className: string
  sort: number
  participants: number
  /** 绑定的支行登录账号（一对一，未绑定为 null） */
  account?: string | null
  /** 账号对应姓名 */
  accountName?: string | null
}

export interface MetricRef {
  code: string
  name: string
  color: string
}

/** 晋级门槛（万元）：本轮（roundNo）某类别支行在某指标上需达到的加投金额 */
export interface AdminGateAmount {
  roundNo: number
  orgClass: string
  metricCode: string
  amount: number
}

/** 档位与分数配置（每个档位一段 Q 区间 + 基本分） */
export interface AdminTier {
  code: string
  name: string
  minQ: number
  maxQ: number | null
  baseScore: number
  tagClass: string
  sort?: number
}

export interface AllocCell {
  code: string
  alloc: number
  status: string
  statusText: string
  issueTime: string | null
  issuer: string | null
  withdrawReason: string | null
  capCoef: number | null
}

export interface AllocRow {
  orgId: string
  orgName: string
  shortName: string
  orgClass: string
  className: string
  capCoef: number | null
  issued: boolean
  items: Record<string, AllocCell>
}

export interface AllocMatrix {
  seasonId: number
  roundNo: number
  seasonName: string
  allIssued: boolean
  orgTotal: number
  issuedOrgs: number
  metrics: MetricRef[]
  rows: AllocRow[]
}

export interface ClassRow {
  orgId: string
  orgName: string
  shortName: string
  orgClass: string
  className: string
  allocTotal: string
  note: string
}

export interface ClassMatrix {
  seasonId: number
  seasonName: string
  rows: ClassRow[]
}
