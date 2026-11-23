<template>
  <div class="login">
    <div class="hero">
      <div class="brand">劳动竞赛 · 竞标作战台</div>
      <div class="slogan">总行分配目标 · 支行自主加价 · 多报多得</div>
    </div>

    <div class="card">
      <div class="title">账号登录</div>
      <div class="sub">登录账号为工号</div>

      <label class="field">
        <span class="lb">账号</span>
        <input
          v-model.trim="username"
          class="ipt"
          type="text"
          autocomplete="username"
          placeholder="请输入账号"
          @keyup.enter="submit"
        />
      </label>

      <label class="field">
        <span class="lb">密码</span>
        <input
          v-model="password"
          class="ipt"
          type="password"
          autocomplete="current-password"
          placeholder="请输入密码"
          @keyup.enter="submit"
        />
      </label>

      <button class="btn" type="button" :disabled="loading || !canSubmit" @click="submit">
        {{ loading ? '登录中…' : '登 录' }}
      </button>


    </div>

    <div class="foot">劳动竞赛竞标系统 · Web 版 V0.6</div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { clearAll } from '@/utils/cache'



const router = useRouter()
const route = useRoute()
const user = useUserStore()

const username = ref('')
const password = ref('')
const loading = ref(false)
const canSubmit = computed(() => username.value.length > 0 && password.value.length > 0)



async function submit() {
  if (loading.value || !canSubmit.value) return
  loading.value = true
  try {
    await user.login(username.value, password.value)
    const redirect = String(route.query.redirect || '')
    const home = user.isHq ? '/hq' : '/'
    clearAll()
  router.replace(redirect.startsWith('/') ? redirect : home)
  } catch (e: any) {
    uni.showToast({ title: e?.message || '登录失败', icon: 'none' })
  } finally {
    loading.value = false
  }
}
</script>

<style lang="scss" scoped>
.login {
  min-height: 100%;
  padding-bottom: 60rpx;
  background: $c-page-bg;
}

.hero {
  @include hero-decor;
  padding: 90rpx 44rpx 110rpx;
}

.brand {
  font-size: 44rpx;
  font-weight: 700;
  color: #fff;
  letter-spacing: 1rpx;
}

.slogan {
  margin-top: 14rpx;
  font-size: 24rpx;
  color: rgba(255, 255, 255, 0.78);
}

.card {
  position: relative;
  margin: -70rpx 32rpx 0;
  padding: 44rpx 40rpx 36rpx;
  background: #fff;
  border-radius: 20rpx;
  box-shadow: 0 12rpx 36rpx rgba(15, 40, 70, 0.1);
}

.title {
  font-size: 36rpx;
  font-weight: 700;
  color: $c-text-1;
}

.sub {
  margin-top: 10rpx;
  font-size: 24rpx;
  color: $c-text-3;
}

.field {
  display: block;
  margin-top: 32rpx;
}

.lb {
  display: block;
  font-size: 24rpx;
  color: $c-text-2;
  margin-bottom: 12rpx;
}

.ipt {
  width: 100%;
  height: 88rpx;
  padding: 0 24rpx;
  font-size: 30rpx;
  border: 1rpx solid $c-border;
  border-radius: 12rpx;
  background: $c-card-bg;
  outline: none;

  &:focus {
    border-color: $c-primary;
    background: #fff;
  }
}

.btn {
  width: 100%;
  height: 92rpx;
  margin-top: 40rpx;
  border-radius: 14rpx;
  background: $c-primary;
  color: #fff;
  font-size: 32rpx;
  font-weight: 600;
  letter-spacing: 4rpx;

  &:disabled {
    opacity: 0.55;
  }
}









.foot {
  margin-top: 60rpx;
  text-align: center;
  font-size: 22rpx;
  color: $c-text-3;
}
</style>