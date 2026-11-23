<template>
  <div class="op">
    <div class="bar">
      <span class="bt">机构维护</span>
      <span class="bs">共 {{ orgs.length }} 家 · 名称/编码/类别可维护，按类别、编码排序，删除前会校验竞标记录</span>
    </div>

    <div class="acts">
      <div class="mini primary" @click="startCreate">+ 新增行社</div>
      <div class="mini" @click="load">刷新</div>
    </div>

    <div v-if="editing" class="editor">
      <div class="eh">{{ editingId ? '编辑行社' : '新增行社' }}</div>
      <div class="efield">
        <span class="el">名称 <i>*</i></span>
        <input v-model="form.name" class="ei" placeholder="如：柯桥支行" />
      </div>
      <div class="efield">
        <span class="el">机构编码</span>
        <input v-model="form.orgCode" class="ei" placeholder="留空自动生成，如 3306001" />
      </div>
      <div class="efield">
        <span class="el">层级</span>
        <input v-model="form.orgLevel" class="ei" placeholder="支行" />
      </div>
      <div class="efield">
        <span class="el">类别</span>
        <div class="picks">
          <div
            v-for="c in ['A', 'B', 'C']"
            :key="c"
            class="pick"
            :class="{ cur: form.orgClass === c }"
            @click="form.orgClass = c"
          >
            {{ c }} 类
          </div>
        </div>
      </div>
      <div class="efield">
        <span class="el">账号</span>
        <input v-model="form.account" class="ei" placeholder="支行登录账号，如 keqiao" />
      </div>
      <div class="efield">
        <span class="el">姓名</span>
        <input v-model="form.accountName" class="ei" placeholder="账号对应姓名，如 张行长" />
      </div>
      <div class="fhint">机构与账号一对一；账号为空则新建账号（初始口令 Borf@2026），填已存在的未绑定账号则直接绑定。</div>
      <div class="eacts">
        <div class="mini primary" @click="submit">{{ editingId ? '保存修改' : '创建' }}</div>
        <div class="mini" @click="cancel">取消</div>
      </div>
    </div>

    <div v-for="o in orgs" :key="o.id" class="orow">
      <div class="oleft">
        <div class="oline">
          <span class="on">{{ o.name }}</span>
          <span class="ob" :class="'c' + o.orgClass">{{ o.orgClass }} 类</span>
        </div>
        <span class="ometa">编码 {{ o.orgCode }} · {{ o.orgLevel || '支行' }} · 账号 {{ o.account || '未绑定' }} · 参与 {{ o.participants }} 个赛季</span>
      </div>
      <div class="oacts">
        <span class="oact" @click="startEdit(o)">编辑</span>
        <span class="oact danger" @click="remove(o)">删除</span>
      </div>
    </div>

    <div v-if="!orgs.length" class="empty">暂无行社，点「+ 新增行社」添加</div>

    <div class="fh">删除会同时清理该行社的赛季参与与分配目标；已有竞标记录的行社不允许删除。</div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { onLoad } from '@/uni/lifecycle'
import { createOrg, deleteOrg, listOrgs, updateOrg } from '@/api/admin'
import type { OrgItem } from '@/api/types'

const orgs = ref<OrgItem[]>([])
const editingId = ref<number | null>(null)
const editing = ref(false)

const form = reactive({
  name: '',
  orgCode: '',
  orgLevel: '支行',
  orgClass: 'C',
  account: '',
  accountName: '',
})


async function load() {
  try {
    orgs.value = await listOrgs()
  } catch (e: any) {
    uni.showToast({ title: e?.message || '加载失败', icon: 'none', duration: 2600 })
  }
}

function resetForm() {
  form.name = ''
  form.orgCode = ''
  form.orgLevel = '支行'
  form.orgClass = 'C'
  form.account = ''
  form.accountName = ''
}

function startCreate() {
  editingId.value = null
  editing.value = true
  resetForm()
}


function startEdit(o: OrgItem) {
  editingId.value = Number(o.id)
  editing.value = true
  form.name = o.name
  form.orgCode = o.orgCode || ''
  form.orgLevel = o.orgLevel || '支行'
  form.orgClass = o.orgClass || 'C'
  form.account = o.account || ''
  form.accountName = o.accountName || ''
}

function cancel() {
  editing.value = false
}

async function submit() {
  const name = form.name.trim()
  if (!name) {
    uni.showToast({ title: '行社名称不能为空', icon: 'none' })
    return
  }
  const body = {
    name,
    orgCode: form.orgCode.trim(),
    orgLevel: form.orgLevel.trim() || '支行',
    orgClass: form.orgClass,
    account: form.account.trim(),
    accountName: form.accountName.trim(),
  }
  try {
    if (editingId.value) {
      await updateOrg(editingId.value, body)
      uni.showToast({ title: '已保存', icon: 'success' })
    } else {
      await createOrg(body)
      uni.showToast({ title: '已新增', icon: 'success' })
    }
    editing.value = false
    await load()
  } catch (e: any) {
    uni.showToast({ title: e?.message || '保存失败', icon: 'none', duration: 2800 })
  }
}

function remove(o: OrgItem) {
  uni.showModal({
    title: '删除行社',
    content: `确认删除「${o.name}」？该操作不可恢复。`,
    confirmText: '删除',
    success: async (res: any) => {
      if (!res.confirm) return
      try {
        await deleteOrg(Number(o.id))
        uni.showToast({ title: '已删除', icon: 'success' })
        await load()
      } catch (e: any) {
        uni.showToast({ title: e?.message || '删除失败', icon: 'none', duration: 2800 })
      }
    },
  })
}

onLoad(load)
</script>

<style lang="scss" scoped>
.op {
  padding: 0 $page-padding 24rpx;
}
.bar {
  padding: 6rpx 0 10rpx;
}
.bt {
  display: block;
  font-size: $fs-base;
  font-weight: $fw-black;
  color: $c-text-1;
}
.bs {
  display: block;
  margin-top: 4rpx;
  font-size: 19rpx;
  color: $c-text-3;
  line-height: 1.7;
}
.acts {
  display: flex;
  gap: 10rpx;
  padding: 6rpx 0 14rpx;
}
.mini {
  padding: 10rpx 20rpx;
  border-radius: $r-pill;
  border: 1rpx solid $c-border-strong;
  font-size: 19rpx;
  color: $c-primary;
  background: #ffffff;
  &.primary {
    background: $g-button;
    border-color: transparent;
    color: #ffffff;
    font-weight: $fw-bold;
  }
}
.editor {
  @include card(#ffffff, $c-border-strong);
  padding: 16rpx 18rpx;
  margin-bottom: 14rpx;
}
.eh {
  font-size: $fs-sm;
  font-weight: $fw-black;
  color: $c-text-1;
  padding-bottom: 10rpx;
  border-bottom: 1rpx solid $c-divider;
}
.efield {
  @include flex(flex-start, center);
  gap: 10rpx;
  padding: 10rpx 0;
}
.el {
  width: 96rpx;
  flex-shrink: 0;
  font-size: 19rpx;
  color: $c-text-3;
  i {
    font-style: normal;
    color: $c-danger;
  }
}
.ei {
  flex: 1 1 0;
  width: 0;
  min-width: 0;
  height: 56rpx;
  padding: 0 14rpx;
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
.picks {
  @include flex(flex-start, center);
  gap: 10rpx;
  flex: 1;
}
.fhint {
  padding: 4rpx 0 8rpx 106rpx;
  font-size: 19rpx;
  line-height: 1.7;
  color: $c-text-3;
}
/* 区域下拉框 */
.dd {
  position: relative;
  flex: 1 1 0;
  min-width: 0;
}
.ddv {
  height: 56rpx;
  padding: 0 14rpx;
  border: 1rpx solid $c-border;
  border-radius: $r-sm;
  background: $c-locked-bg;
  @include flex-between;
  cursor: pointer;
}
.ddt {
  font-size: $fs-sm;
  color: $c-text-1;
  @include ellipsis;
  &.ph {
    color: $c-text-3;
  }
}
.dda {
  flex-shrink: 0;
  margin-left: 8rpx;
  font-size: 19rpx;
  color: $c-text-3;
  transition: transform $dur-fast $ease-out;
  &.up {
    transform: rotate(180deg);
  }
}
.ddl {
  position: absolute;
  left: 0;
  right: 0;
  top: 100%;
  margin-top: 6rpx;
  padding: 6rpx 0;
  background: #ffffff;
  border: 1rpx solid $c-border;
  border-radius: $r-sm;
  box-shadow: $sh-float;
  z-index: 30;
}
.ddo {
  padding: 12rpx 16rpx;
  font-size: $fs-xs;
  color: $c-text-2;
  @include flex-between;
  &.cur {
    color: $c-primary;
    font-weight: $fw-bold;
    background: $c-card-bg;
  }
}
.ddok {
  font-size: 19rpx;
  color: $c-primary;
}
.pick {
  padding: 6rpx 18rpx;
  border-radius: $r-pill;
  border: 1rpx solid $c-border;
  background: $c-locked-bg;
  font-size: 19rpx;
  color: $c-text-3;
  &.cur {
    background: $c-primary;
    border-color: $c-primary;
    color: #ffffff;
    font-weight: $fw-bold;
  }
}
.eacts {
  display: flex;
  gap: 10rpx;
  padding-top: 12rpx;
}
.orow {
  @include flex-between;
  align-items: flex-start;
  padding: 16rpx 20rpx;
  margin-bottom: 10rpx;
  background: #ffffff;
  border: 1rpx solid $c-border;
  border-radius: $r-md;
}
.oleft {
  flex: 1;
  min-width: 0;
}
.oline {
  @include flex(flex-start, center);
  gap: 8rpx;
}
.on {
  font-size: $fs-sm;
  font-weight: $fw-bold;
  color: $c-text-1;
  @include ellipsis;
}
.ob {
  flex-shrink: 0;
  padding: 1rpx 8rpx;
  border-radius: $r-xs;
  font-size: 17rpx;
  font-weight: $fw-bold;
  background: $c-tag-gray-bg;
  color: $c-tag-gray-text;
  &.cA {
    background: $c-tag-blue-bg;
    color: $c-primary;
  }
  &.cB {
    background: $c-tag-green-bg;
    color: $c-success-text;
  }
  &.cC {
    background: $c-tag-deep-bg;
    color: $c-indigo;
  }
}
.osub {
  display: block;
  margin-top: 3rpx;
  font-size: 18rpx;
  color: $c-text-3;
  @include ellipsis;
}
.ometa {
  display: block;
  margin-top: 2rpx;
  font-size: 17rpx;
  color: $c-text-4;
}
.oacts {
  @include flex(flex-end, center);
  gap: 14rpx;
  flex-shrink: 0;
  padding-left: 10rpx;
}
.oact {
  font-size: 19rpx;
  color: $c-primary;
  &.danger {
    color: $c-danger;
  }
}
.empty {
  padding: 30rpx 0;
  text-align: center;
  font-size: 19rpx;
  color: $c-text-4;
}
.fh {
  display: block;
  margin-top: 14rpx;
  font-size: 18rpx;
  color: $c-text-3;
  line-height: 1.7;
}
</style>
