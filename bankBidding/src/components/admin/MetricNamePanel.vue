<template>
  <div class="mp">
    <div class="bar">
      <span class="bt">项目配置</span>
      <span class="bs">
        赛季的竞标项目可自定义（{{ items.length }} 个，最多 12 个）：名称会同步到支行端、晋级门槛、费用激励与数据大屏；
        编码由系统生成，新增的项目自动排在最后
      </span>
    </div>

    <div class="mcards">
      <div v-for="(m, i) in items" :key="m.code" class="mcard" :class="{ removed: removedCodes.includes(m.code) }">
        <div class="mh">
          <span class="dot" :style="{ background: m.color }"></span>
          <span class="code">{{ m.code }}</span>
          <span class="seq">项目 {{ i + 1 }}</span>
          <span v-if="removedCodes.includes(m.code)" class="tag-del">待删除</span>
        </div>
        <label class="fl">
          <span>名称</span>
          <input v-model="m.name" type="text" maxlength="20" placeholder="如：存款日均新增" :disabled="removedCodes.includes(m.code)" />
        </label>
        <div class="macts">
          <button class="del" :disabled="items.length <= 1 || removedCodes.includes(m.code)" @click="askRemove(m)">
            {{ removedCodes.includes(m.code) ? '已标记删除' : '删除该项目' }}
          </button>
        </div>
      </div>

      <div class="mcard add">
        <div class="mh">
          <span class="dot plus">＋</span>
          <span class="code">新增项目</span>
        </div>
        <label class="fl">
          <span>名称</span>
          <input v-model="newName" type="text" maxlength="20" placeholder="如：中间业务收入" @keyup.enter="doAdd" />
        </label>
        <div class="macts">
          <button class="primary" :disabled="adding || !newName.trim()" @click="doAdd">
            {{ adding ? '新增中…' : '＋ 新增项目' }}
          </button>
        </div>
      </div>
    </div>

    <div class="acts">
      <div class="mini primary" @click="submit">保存名称</div>
      <div class="mini" @click="reset">恢复</div>
    </div>
    <div class="hint">
      名称最多 20 字，同一赛季内不可重名；修改后已生成的历史数据展示也会随之更新。
      删除只对「还没配过分配目标、也没人竞标」的项目生效。
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { createMetric, deleteMetric, listMetrics, saveMetrics, type AdminMetric } from '@/api/admin'

const props = defineProps<{ seasonId: string | number }>()
const items = ref<AdminMetric[]>([])
const removedCodes = ref<string[]>([])
const newName = ref('')
const adding = ref(false)

async function load() {
  if (!props.seasonId) return
  removedCodes.value = []
  try {
    items.value = await listMetrics(props.seasonId)
  } catch (e) {
    items.value = []
  }
}

function reset() {
  newName.value = ''
  load()
}

async function doAdd() {
  const name = newName.value.trim()
  if (!name) return
  if (name.length > 20) {
    uni.showToast({ title: '项目名称最多 20 字', icon: 'none' })
    return
  }
  if (items.value.some((m) => m.name === name)) {
    uni.showToast({ title: '项目名称已存在', icon: 'none' })
    return
  }
  adding.value = true
  try {
    items.value = await createMetric(props.seasonId, { name })
    newName.value = ''
    uni.showToast({ title: '已新增项目', icon: 'success' })
  } catch (e: any) {
    uni.showToast({ title: e?.message || '新增失败', icon: 'none', duration: 3000 })
  } finally {
    adding.value = false
  }
}

function askRemove(m: AdminMetric) {
  uni.showModal({
    title: `删除项目「${m.name}」`,
    content: '删除后该项目的门槛与激励费用配置一并清除。已有分配目标或竞标数据的项目无法删除。确定删除？',
    confirmText: '删除',
    success: async (res: any) => {
      if (!res?.confirm) return
      try {
        items.value = await deleteMetric(props.seasonId, m.code)
        uni.showToast({ title: '已删除', icon: 'success' })
      } catch (e: any) {
        uni.showToast({ title: e?.message || '删除失败', icon: 'none', duration: 3200 })
      }
    },
  })
}

async function submit() {
  for (const m of items.value) {
    if (!m.name || !m.name.trim()) {
      uni.showToast({ title: '名称不能为空', icon: 'none' })
      return
    }
    if (m.name.trim().length > 20) {
      uni.showToast({ title: '名称最多 20 字', icon: 'none' })
      return
    }
  }
  const names = items.value.map((m) => m.name.trim())
  if (new Set(names).size !== names.length) {
    uni.showToast({ title: '项目名称不能重复', icon: 'none' })
    return
  }
  try {
    items.value = await saveMetrics(
      props.seasonId,
      items.value.map((m) => ({ code: m.code, name: m.name.trim() }))
    )
    uni.showToast({ title: '名称已保存', icon: 'success' })
  } catch (e: any) {
    uni.showToast({ title: e?.message || '保存失败', icon: 'none', duration: 3000 })
  }
}

watch(() => props.seasonId, load, { immediate: true })
</script>

<style lang="scss" scoped>
.bar {
  display: flex;
  align-items: baseline;
  gap: 12px;
  padding-bottom: 14px;
  border-bottom: 1px solid #eef2f7;
  margin-bottom: 18px;
}
.bt {
  font-size: 18px;
  font-weight: 700;
  color: #102a43;
  white-space: nowrap;
}
.bs {
  font-size: 12px;
  color: #7b8794;
  line-height: 1.6;
}
.mcards {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
  gap: 16px;
}
.mcard {
  padding: 16px 18px;
  border-radius: 12px;
  background: linear-gradient(135deg, #ffffff 0%, #f8fbff 100%);
  border: 1px solid #e6eef7;
  box-shadow: 0 2px 10px rgba(16, 42, 67, 0.05);
  transition: box-shadow 0.15s, transform 0.15s;
  &:hover {
    transform: translateY(-1px);
    box-shadow: 0 10px 26px rgba(3, 109, 184, 0.12);
  }
  &.removed {
    opacity: 0.55;
    filter: grayscale(0.6);
  }
  &.add {
    border-style: dashed;
    background: #fbfdff;
  }
}
.mh {
  display: flex;
  align-items: center;
  gap: 8px;
  padding-bottom: 12px;
}
.dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  &.plus {
    width: 16px;
    height: 16px;
    border-radius: 50%;
    background: #409eff;
    color: #fff;
    font-size: 13px;
    line-height: 16px;
    text-align: center;
  }
}
.code {
  font-size: 12px;
  font-weight: 700;
  color: #52606d;
  letter-spacing: 0.5px;
}
.seq {
  margin-left: auto;
  font-size: 11px;
  color: #a8abb2;
}
.tag-del {
  padding: 1px 8px;
  border-radius: 999px;
  background: #fdeaea;
  color: #c0392b;
  font-size: 11px;
  font-weight: 700;
}
.fl {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px 0;
  span {
    width: 44px;
    flex-shrink: 0;
    font-size: 12px;
    color: #7b8794;
  }
  input {
    flex: 1;
    height: 36px;
    padding: 0 10px;
    border: 1px solid #dcdfe6;
    border-radius: 8px;
    font-size: 14px;
    color: #102a43;
    &:focus {
      outline: none;
      border-color: #409eff;
      box-shadow: 0 0 0 3px rgba(64, 158, 255, 0.14);
    }
    &:disabled {
      background: #f4f6f9;
      color: #9aa5b1;
    }
  }
}
.macts {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-top: 10px;

  button {
    height: 32px;
    padding: 0 14px;
    border-radius: 8px;
    border: 1px solid #e3c1bd;
    background: #fff;
    color: #c0392b;
    font-size: 12px;
    font-weight: 600;
    white-space: nowrap;
    cursor: pointer;
    &:hover:not(:disabled) {
      background: #fdeaea;
    }
    &:disabled {
      border-color: #e3e8ee;
      color: #b9c2cc;
      cursor: not-allowed;
    }
    &.primary {
      border-color: transparent;
      background: linear-gradient(135deg, #409eff, #0b6fd0);
      color: #fff;
      box-shadow: 0 4px 12px rgba(64, 158, 255, 0.28);
    }
  }
}
.acts {
  display: flex;
  gap: 10px;
  padding-top: 20px;
}
.mini {
  height: 36px;
  padding: 0 18px;
  display: inline-flex;
  align-items: center;
  border-radius: 8px;
  border: 1px solid #d5dde5;
  background: #fff;
  color: #52606d;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  &:hover {
    border-color: #409eff;
    color: #036db8;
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
}
.hint {
  padding-top: 12px;
  font-size: 12px;
  color: #9aa5b1;
  line-height: 1.7;
}
</style>