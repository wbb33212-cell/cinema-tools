<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Film, Lock, Right, User } from '@element-plus/icons-vue'
import { authApi } from '../api'
import { setAuth } from '../stores/auth'
import { refreshUnread } from '../stores/notifications'

const route = useRoute()
const router = useRouter()
const mode = ref('login')
const loading = ref(false)
const loginFormRef = ref()
const registerFormRef = ref()

const loginForm = reactive({ username: '', password: '' })
const registerForm = reactive({ username: '', password: '', nickname: '' })

const loginRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const registerRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { pattern: /^[a-zA-Z0-9_]{3,20}$/, message: '3-20 位字母、数字或下划线', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度为 6-32 位', trigger: 'blur' }
  ]
}

async function submitLogin() {
  if (!(await loginFormRef.value.validate().catch(() => false))) return
  loading.value = true
  try {
    const data = await authApi.login(loginForm)
    setAuth(data.token, data.user)
    refreshUnread()
    ElMessage.success(`欢迎回来，${data.user.nickname || data.user.username}`)
    router.replace(route.query.redirect || '/movies')
  } finally {
    loading.value = false
  }
}

async function submitRegister() {
  if (!(await registerFormRef.value.validate().catch(() => false))) return
  loading.value = true
  try {
    const payload = { ...registerForm }
    if (!payload.nickname) delete payload.nickname
    const data = await authApi.register(payload)
    setAuth(data.token, data.user)
    refreshUnread()
    ElMessage.success('注册成功，已为你自动登录')
    router.replace(route.query.redirect || '/movies')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-page">
    <section class="auth-hero">
      <div class="hero-bg"></div>
      <div class="hero-shade"></div>

      <div class="hero-content">
        <router-link to="/movies" class="hero-brand">
          <span class="brand-mark"><el-icon><Film /></el-icon></span>
          <span>光影影院</span>
        </router-link>

        <div class="hero-copy">
          <p class="hero-kicker">CINEMA · SEAT RESERVATION</p>
          <h1>让每一场电影<br />都从<span class="gold-text">最好的座位</span>开始</h1>
          <p class="hero-desc">
            实时座位状态、并发安全锁座、支付与退款全链路。
            选好位置，剩下的交给光影。
          </p>

          <div class="hero-chips">
            <span>实时选座</span>
            <span>10 分钟锁座</span>
            <span>消息通知</span>
            <span>退款补偿</span>
          </div>
        </div>

        <p class="hero-foot">正在热映 · 《星海归途》《雾都侦探》《夏日回声》</p>
      </div>
    </section>

    <section class="auth-panel">
      <div class="auth-card">
        <div class="auth-switch">
          <button :class="{ active: mode === 'login' }" type="button" @click="mode = 'login'">登录</button>
          <button :class="{ active: mode === 'register' }" type="button" @click="mode = 'register'">注册</button>
        </div>

        <div v-if="mode === 'login'" class="form-wrap">
          <h2>欢迎回来</h2>
          <p class="form-sub">登录后即可选座、支付并查看订单通知。</p>

          <el-form ref="loginFormRef" :model="loginForm" :rules="loginRules" label-position="top" @submit.prevent>
            <el-form-item label="用户名" prop="username">
              <el-input v-model="loginForm.username" size="large" placeholder="请输入用户名" :prefix-icon="User" />
            </el-form-item>
            <el-form-item label="密码" prop="password">
              <el-input
                v-model="loginForm.password"
                size="large"
                type="password"
                show-password
                placeholder="请输入密码"
                :prefix-icon="Lock"
                @keyup.enter="submitLogin"
              />
            </el-form-item>
            <el-button class="submit-btn" type="primary" size="large" :loading="loading" @click="submitLogin">
              登录
              <el-icon class="el-icon--right"><Right /></el-icon>
            </el-button>
          </el-form>
        </div>

        <div v-else class="form-wrap">
          <h2>创建账号</h2>
          <p class="form-sub">注册成功后自动登录，开始你的第一场电影。</p>

          <el-form ref="registerFormRef" :model="registerForm" :rules="registerRules" label-position="top" @submit.prevent>
            <el-form-item label="用户名" prop="username">
              <el-input v-model="registerForm.username" size="large" placeholder="3-20 位字母、数字或下划线" :prefix-icon="User" />
            </el-form-item>
            <el-form-item label="密码" prop="password">
              <el-input
                v-model="registerForm.password"
                size="large"
                type="password"
                show-password
                placeholder="6-32 位密码"
                :prefix-icon="Lock"
              />
            </el-form-item>
            <el-form-item label="昵称（可选）">
              <el-input v-model="registerForm.nickname" size="large" maxlength="32" placeholder="展示在页面右上角" />
            </el-form-item>
            <el-button class="submit-btn" type="primary" size="large" :loading="loading" @click="submitRegister">
              注册并登录
              <el-icon class="el-icon--right"><Right /></el-icon>
            </el-button>
          </el-form>
        </div>

        <p class="auth-note">
          演示项目：支付为模拟回调，不产生真实扣款。管理员账号由部署者创建。
        </p>
      </div>
    </section>
  </div>
</template>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(420px, 0.85fr);
  background: #07080c;
}

.auth-hero {
  position: relative;
  overflow: hidden;
  min-height: 100vh;
  display: flex;
}

.hero-bg {
  position: absolute;
  inset: 0;
  background: url('/posters/star-voyage.png') center 22% / cover no-repeat;
  transform: scale(1.04);
  filter: saturate(0.9);
}

.hero-shade {
  position: absolute;
  inset: 0;
  background:
    linear-gradient(90deg, rgba(6, 8, 12, 0.42), rgba(6, 8, 12, 0.86) 72%, #07080c 100%),
    linear-gradient(0deg, rgba(6, 8, 12, 0.95), transparent 55%);
}

.hero-content {
  position: relative;
  z-index: 1;
  flex: 1;
  display: flex;
  flex-direction: column;
  padding: 42px 56px 44px;
}

.hero-brand {
  display: inline-flex;
  align-items: center;
  gap: 11px;
  color: #fff;
  text-decoration: none;
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 3px;
}

.brand-mark {
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  border-radius: 11px;
  color: #151006;
  background: linear-gradient(135deg, #f2cf8d, #d9a648);
}

.hero-copy {
  margin: auto 0;
  max-width: 560px;
}

.hero-kicker {
  margin: 0 0 18px;
  font-size: 11px;
  letter-spacing: 5px;
  color: var(--gold);
}

.hero-copy h1 {
  margin: 0;
  font-size: clamp(36px, 4.4vw, 58px);
  line-height: 1.22;
  font-weight: 800;
  letter-spacing: 1px;
  text-shadow: 0 8px 40px rgba(0, 0, 0, 0.45);
}

.hero-desc {
  margin: 22px 0 0;
  color: #c4cad6;
  font-size: 15px;
  line-height: 1.9;
  max-width: 460px;
}

.hero-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 30px;
}

.hero-chips span {
  padding: 8px 15px;
  border-radius: 999px;
  border: 1px solid rgba(232, 180, 92, 0.28);
  background: rgba(232, 180, 92, 0.08);
  color: #ecd7ae;
  font-size: 12px;
  letter-spacing: 1px;
}

.hero-foot {
  margin: 0;
  color: #8d94a4;
  font-size: 12px;
  letter-spacing: 1px;
}

.auth-panel {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px;
  background:
    radial-gradient(600px 400px at 80% 10%, rgba(232, 180, 92, 0.08), transparent 60%),
    #07080c;
}

.auth-card {
  width: 100%;
  max-width: 400px;
  padding: 12px 4px;
}

.auth-switch {
  display: inline-flex;
  padding: 4px;
  margin-bottom: 34px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.05);
  border: 1px solid var(--line);
}

.auth-switch button {
  min-width: 92px;
  padding: 9px 18px;
  border: none;
  border-radius: 9px;
  background: transparent;
  color: var(--text-dim);
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s ease;
}

.auth-switch button.active {
  background: linear-gradient(135deg, #f0c878, #d9a648);
  color: #171208;
}

.form-wrap h2 {
  margin: 0;
  font-size: 26px;
  letter-spacing: 1px;
}

.form-sub {
  margin: 10px 0 28px;
  color: var(--text-dim);
  font-size: 13px;
  line-height: 1.7;
}

.submit-btn {
  width: 100%;
  height: 46px;
  margin-top: 8px;
  font-size: 15px;
  letter-spacing: 1px;
}

.auth-note {
  margin: 30px 0 0;
  padding-top: 18px;
  border-top: 1px solid var(--line);
  color: var(--text-faint);
  font-size: 12px;
  line-height: 1.7;
}

:deep(.el-form-item__label) {
  color: var(--text-dim);
  font-size: 12px;
  letter-spacing: 1px;
}

:deep(.el-input__wrapper) {
  background: rgba(255, 255, 255, 0.04);
  box-shadow: 0 0 0 1px var(--line) inset;
}

:deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px rgba(232, 180, 92, 0.6) inset;
}

@media (max-width: 900px) {
  .auth-page {
    grid-template-columns: 1fr;
  }
  .auth-hero {
    display: none;
  }
  .auth-panel {
    padding: 28px 20px;
  }
}
</style>
