<template>
  <div class="page">
    <div class="phead">
      <div class="avatar">{{ (org.name || '行').slice(0, 1) }}</div>
      <div class="pinfo">
        <div class="pname">{{ org.name || '—' }}</div>
        <div class="pmeta">
          <span class="cls">{{ org.className || '—' }}</span>
          <span v-if="org.orgLevel" class="dot">·</span>
          <span v-if="org.orgLevel">{{ org.orgLevel }}</span>
        </div>
        <div class="prole">{{ user.roleName }} · {{ user.name }}</div>
      </div>
    </div>

    <!-- 支行专属：竞标记录（轮数以赛季配置为准） -->
    <template v-if="!isHq">
      <div class="sec-t">
        <div class="stl"><span class="sth">{{ historyTitle }}</span><div class="redline"></div></div>
        <span class="more" @click="goBid">去竞标 ›</span>
      </div>
      <div class="pad">
        <div v-for="r in rounds" :key="r.roundNo" class="card rcard">
          <div class="rh">
            <span class="rn">第{{ cnNo(r.roundNo) }}轮</span>
            <span class="rst" :class="statusCls(r.status)">{{ r.statusText }}</span>
            <span class="rstep">步长 {{ fmtInt(r.step) }}</span>
          </div>
          <div class="rbody">
            <div v-for="it in r.items" :key="it.code" class="ritem">
              <div class="sdot" :style="{ background: it.color }"></div>
              <span class="rin">{{ it.name }}</span>
              <span class="riv">
                +{{ fmtInt(it.add) }}
                <span class="ric">累计 {{ fmtInt(it.cum) }}</span>
              </span>
              <span v-if="it.gateOk === false" class="rgate bad">止步</span>
              <span v-else-if="it.gateOk === true" class="rgate ok">晋级</span>
            </div>
            <div class="rfoot">
              <span>{{ r.finalRound ? '终轮不设门槛' : r.gateText }}</span>
              <span class="rsum">分配 {{ fmtInt(r.allocTotal) }} 万 · 累计加投 {{ fmtInt(r.cumTotal) }} 万</span>
            </div>
            <span v-if="r.submitTime" class="rtime">提交于 {{ fmtDateTime(r.submitTime) }}</span>
          </div>
        </div>
        <div v-if="!rounds.length" class="card blank"><span class="bt">暂无竞标记录</span></div>
      </div>
    </template>

    <div class="sec-t">
      <div class="stl"><span class="sth">更多</span><div class="redline"></div></div>
    </div>
    <div class="pad">
      <div class="card menu">
        <div class="mi" @click="rules = true"><span>竞标规则</span><span class="ar">›</span></div>
        <div v-if="isHq" class="mi" @click="goHq()"><span>总行竞标管理台</span><span class="ar">›</span></div>
        <div v-if="canConfig" class="mi" @click="goAdmin()"><span>赛季与配置</span><span class="ar">›</span></div>
        <div v-if="canConfig" class="mi" @click="goAdmin('perf')"><span>实绩录入与计分</span><span class="ar">›</span></div>
        <div class="mi" @click="openPw"><span>修改密码</span><span class="ar">›</span></div>
        <div class="mi" @click="logout"><span class="danger">退出登录</span><span class="ar">›</span></div>
      </div>
      <div class="ver">劳动竞赛竞标 Web · V0.6</div>
    </div>

    <RuleSheet v-model:show="rules" :class-code="org.classCode || 'A'" />

    <div v-if="pwShow" class="pw-mask" @click="pwShow = false">
      <div class="pw-panel" @click.stop>
        <div class="pw-h">修改密码</div>
        <div class="pw-f">
          <span class="pw-l">原密码</span>
          <input v-model="pw.old" class="pw-i" type="password" placeholder="当前登录密码" />
        </div>
        <div class="pw-f">
          <span class="pw-l">新密码</span>
          <input v-model="pw.next" class="pw-i" type="password" placeholder="6–32 位" />
        </div>
        <div class="pw-f">
          <span class="pw-l">确认新密码</span>
          <input v-model="pw.confirm" class="pw-i" type="password" placeholder="再输入一次" />
        </div>
        <div class="pw-tip">修改成功后请用新密码重新登录。</div>
        <div class="pw-a">
          <div class="pw-b" @click="pwShow = false">取消</div>
          <div class="pw-b primary" @click="submitPw">保存</div>
        </div>
      </div>
    </div>

    <div style="height: 30rpx"></div>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onShow } from '@/uni/lifecycle'
import { getHistory } from '@/api/bid'
import { changePassword } from '@/api/auth'
import type { HistoryVO, MyScoreVO } from '@/api/types'
import { fmtDateTime, fmtInt } from '@/utils/format'
import { clearToken } from '@/utils/request'
import { clearAll } from '@/utils/cache'
import RuleSheet from '@/components/RuleSheet.vue'
import { cnNo } from '@/utils/text'

const history = ref<HistoryVO | null>(null)
const rules = ref(false)

const user = computed(() => {
  try {
    return JSON.parse(String(uni.getStorageSync('lb_user') || '{}'))
  } catch (e) {
    return { role: '', roleName: '', name: '' }
  }
})
const isHq = computed(() => user.value.role === 'HQ_ADMIN')
const canConfig = computed(() => user.value.role === 'HQ_ADMIN')

const org = computed(() => ({
  name: history.value?.orgName || user.value.orgName || '',
  className: history.value?.className || '',
  orgLevel: history.value?.orgLevel || '',
  classCode: history.value?.orgClass || 'A',
}))
const rounds = computed(() => history.value?.rounds || [])
/** 标题跟随赛季实际轮数（轮次可配置，不写死 3 轮） */
const historyTitle = computed(() => (rounds.value.length ? `${rounds.value.length} 轮竞标记录` : '竞标记录'))

function statusCls(s: string) {
  if (s === 'PUBLISHED' || s === 'AUDIT_PASS') return 'ok'
  if (s === 'AUDIT_REJECT') return 'bad'
  if (s === 'SUBMITTED' || s === 'OPEN') return 'mid'
  return ''
}

async function load() {
  try {
    if (!isHq.value) history.value = await getHistory()
  } catch (e) {
    // 已提示
  }
}

function goBid() {
  uni.switchTab({ url: '/pages/bid/index' })
}

function goHq() {
  uni.navigateTo({ url: '/pages/hq/index' })
}

function goAdmin(tab?: string) {
  uni.navigateTo({ url: `/pages/admin/index${tab ? '?tab=' + tab : ''}` })
}


/* ---------- 修改密码 ---------- */
const pwShow = ref(false)
const pw = reactive({ old: '', next: '', confirm: '' })

function openPw() {
  pw.old = ''
  pw.next = ''
  pw.confirm = ''
  pwShow.value = true
}

async function submitPw() {
  if (!pw.old || !pw.next) {
    uni.showToast({ title: '请填写原密码与新密码', icon: 'none' })
    return
  }
  if (pw.next.length < 6 || pw.next.length > 32) {
    uni.showToast({ title: '新密码长度需为 6–32 位', icon: 'none', duration: 2600 })
    return
  }
  if (pw.next !== pw.confirm) {
    uni.showToast({ title: '两次输入的新密码不一致', icon: 'none', duration: 2600 })
    return
  }
  try {
    await changePassword(pw.old, pw.next)
    pwShow.value = false
    uni.showToast({ title: '密码已修改', icon: 'success' })
  } catch (e: any) {
    uni.showToast({ title: e?.message || '修改失败', icon: 'none', duration: 2600 })
  }
}

function logout() {
  uni.showModal({
    title: '退出登录',
    content: '退出后需要重新输入账号和密码。',
    success: (res) => {
      if (!res.confirm) return
      clearToken()
  clearAll()
      uni.removeStorageSync('lb_user')
      uni.reLaunch({ url: '/pages/login/index' })
    },
  })
}

onShow(load)
</script>

<style lang="scss" scoped>
.page {
  min-height: 100%;
  background: $c-page-bg;
}
.phead {
  @include hero-decor;
  display: flex;
  background: $g-hero;
  padding: 34rpx $page-padding;
  color: #ffffff;
}
.avatar {
  width: 104rpx;
  height: 104rpx;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.22);
  border: 1rpx solid rgba(255, 255, 255, 0.32);
  @include flex(center, center);
  font-size: 42rpx;
  font-weight: $fw-black;
  flex-shrink: 0;
}
.pinfo {
  margin-left: 22rpx;
  flex: 1;
  min-width: 0;
}
.pname {
  font-size: $fs-lg;
  font-weight: $fw-black;
  @include ellipsis;
}
.pmeta {
  margin-top: 8rpx;
  font-size: $fs-xxs;
  color: $c-text-on-primary-dim;
  .dot {
    margin: 0 8rpx;
  }
}
.prole {
  margin-top: 6rpx;
  font-size: $fs-xxs;
  color: rgba(255, 255, 255, 0.62);
}
.sec-t {
  @include flex-between;
  padding: 28rpx $page-padding 12rpx;
}
.stl {
  @include flex(flex-start, center);
}
.sth {
  font-size: $fs-base;
  font-weight: $fw-black;
  color: $c-text-1;
}
.redline {
  width: 6rpx;
  height: 26rpx;
  margin-left: 10rpx;
  border-radius: 3rpx;
  background: $c-danger;
}
.more {
  font-size: $fs-xs;
  color: $c-text-3;
}
.pad {
  padding: 0 $page-padding;
}
.card {
  @include card(#ffffff, $c-border);
  padding: 20rpx $card-pad-h;
  margin-bottom: 14rpx;
}

.total {
  @include flex-between;
  padding-bottom: 14rpx;
  border-bottom: 1rpx dashed rgba(3, 109, 184, 0.16);
}
.tl {
  @include flex(flex-start, flex-end);
}
.tv {
  font-size: 56rpx;
  font-weight: $fw-black;
  color: $c-danger;
  line-height: 1;
  @include tnum;
}
.tu {
  margin-left: 6rpx;
  font-size: $fs-xs;
  color: $c-text-3;
}
.tr {
  @include flex(center, flex-end, column);
}
.rank {
  font-size: $fs-sm;
  font-weight: $fw-bold;
  color: $c-text-1;
}
.rtotal {
  margin-top: 2rpx;
  font-size: 19rpx;
  color: $c-text-3;
}
.srow {
  @include flex(flex-start, center);
  padding: 10rpx 0;
}
.sdot {
  width: 12rpx;
  height: 12rpx;
  border-radius: 50%;
  margin-right: 12rpx;
}
.sn {
  width: 110rpx;
  font-size: $fs-xs;
  color: $c-text-2;
}
.sq {
  flex: 1;
  font-size: 19rpx;
  color: $c-text-3;
  @include tnum;
}
.ss {
  font-size: $fs-sm;
  font-weight: $fw-black;
  color: $c-text-1;
  @include tnum;
}
.sformula {
  margin-top: 8rpx;
  padding-top: 8rpx;
  border-top: 1rpx dashed rgba(3, 109, 184, 0.12);
  font-size: 19rpx;
  color: $c-text-3;
  line-height: 1.7;
}
.blank {
  padding: 18rpx 0;
  .bt {
    display: block;
    font-size: $fs-sm;
    font-weight: $fw-bold;
    color: $c-text-2;
  }
  .bs {
    display: block;
    margin-top: 6rpx;
    font-size: 19rpx;
    color: $c-text-3;
    line-height: 1.7;
  }
}
.rh {
  @include flex(flex-start, center);
  padding-bottom: 12rpx;
  border-bottom: 1rpx solid $c-divider;
  .rn {
    font-size: $fs-sm;
    font-weight: $fw-black;
    color: $c-text-1;
  }
  .rst {
    margin-left: 12rpx;
    padding: 2rpx 10rpx;
    border-radius: $r-xs;
    font-size: 19rpx;
    font-weight: $fw-bold;
    background: $c-tag-gray-bg;
    color: $c-tag-gray-text;
    &.ok {
      background: $c-tag-green-bg;
      color: $c-success-text;
    }
    &.bad {
      background: $c-tag-red-bg;
      color: $c-danger;
    }
    &.mid {
      background: $c-tag-blue-bg;
      color: $c-primary;
    }
  }
  .rstep {
    margin-left: auto;
    font-size: 19rpx;
    color: $c-text-3;
  }
}
.rbody {
  padding-top: 12rpx;
}
.ritem {
  @include flex(flex-start, center);
  padding: 6rpx 0;
}
.rin {
  width: 110rpx;
  font-size: $fs-xs;
  color: $c-text-2;
}
.riv {
  flex: 1;
  font-size: $fs-sm;
  font-weight: $fw-bold;
  color: $c-text-1;
  @include tnum;
  .ric {
    margin-left: 10rpx;
    font-size: 19rpx;
    font-weight: $fw-regular;
    color: $c-text-3;
  }
}
.rgate {
  padding: 2rpx 10rpx;
  border-radius: $r-xs;
  font-size: 19rpx;
  font-weight: $fw-bold;
  &.ok {
    background: $c-tag-green-bg;
    color: $c-success-text;
  }
  &.bad {
    background: $c-tag-red-bg;
    color: $c-danger;
  }
}
.rfoot {
  @include flex-between;
  margin-top: 10rpx;
  padding-top: 10rpx;
  border-top: 1rpx dashed rgba(3, 109, 184, 0.12);
  font-size: 19rpx;
  color: $c-text-3;
  .rsum {
    color: $c-text-2;
    font-weight: $fw-bold;
    @include tnum;
  }
}
.rtime {
  display: block;
  margin-top: 4rpx;
  font-size: 19rpx;
  color: $c-text-3;
}
.menu {
  padding: 0 $card-pad-h;
}
.mi {
  @include flex-between;
  padding: 26rpx 0;
  border-bottom: 1rpx solid $c-divider;
  font-size: $fs-base;
  color: $c-text-1;
  &:last-child {
    border-bottom: 0;
  }
  .ar {
    font-size: $fs-sm;
    color: $c-text-3;
  }
  .danger {
    color: $c-danger;
  }
}
.ver {
  padding: 24rpx 0 10rpx;
  text-align: center;
  font-size: 19rpx;
  color: $c-text-3;
}
/* 修改密码浮层 */
.pw-mask {
  position: fixed;
  inset: 0;
  z-index: 60;
  background: rgba(15, 23, 42, 0.42);
  @include flex(center, center);
  padding: 0 40rpx;
}
.pw-panel {
  width: 100%;
  max-width: 620rpx;
  background: #ffffff;
  border-radius: $r-lg;
  padding: 28rpx 28rpx 22rpx;
  box-shadow: $sh-float;
}
.pw-h {
  font-size: $fs-base;
  font-weight: $fw-black;
  color: $c-text-1;
  text-align: center;
  padding-bottom: 18rpx;
}
.pw-f {
  @include flex(flex-start, center);
  gap: 14rpx;
  padding: 10rpx 0;
}
.pw-l {
  width: 150rpx;
  flex-shrink: 0;
  font-size: $fs-xs;
  color: $c-text-3;
}
.pw-i {
  flex: 1 1 0;
  width: 0;
  min-width: 0;
  height: 64rpx;
  padding: 0 16rpx;
  border: 1rpx solid $c-border;
  border-radius: $r-sm;
  background: $c-locked-bg;
  font-size: $fs-sm;
  color: $c-text-1;
  outline: none;
  &:focus {
    border-color: $c-primary;
    background: #ffffff;
  }
}
.pw-tip {
  padding: 6rpx 0 16rpx;
  font-size: 19rpx;
  color: $c-text-3;
  text-align: center;
}
.pw-a {
  display: flex;
  gap: 14rpx;
}
.pw-b {
  flex: 1 1 0;
  height: 76rpx;
  border-radius: $r-pill;
  border: 1rpx solid $c-border-strong;
  background: #ffffff;
  @include flex(center, center);
  font-size: $fs-sm;
  font-weight: $fw-bold;
  color: $c-primary;
  &:active {
    transform: scale(0.98);
  }
  &.primary {
    background: $g-button;
    border-color: transparent;
    color: #ffffff;
    font-weight: $fw-black;
  }
}
</style>
