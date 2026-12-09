<script setup>
import { onBeforeUnmount, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Bell, Film, Setting, SwitchButton, Tickets, User } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { authState, clearAuth, isAdmin, isLoggedIn } from '../stores/auth'
import { refreshUnread, unreadCount } from '../stores/notifications'

const route = useRoute()
const router = useRouter()
let timer = null

function startPolling() {
  stopPolling()
  refreshUnread()
  timer = window.setInterval(refreshUnread, 30000)
}

function stopPolling() {
  if (timer) {
    window.clearInterval(timer)
    timer = null
  }
}

function logout() {
  clearAuth()
  unreadCount.value = 0
  stopPolling()
  ElMessage.success('已退出登录')
  router.push('/movies')
}

function goNotifications() {
  router.push({ name: 'orders', query: { tab: 'notifications' } })
}

watch(
  () => authState.token,
  (token) => {
    if (token) startPolling()
    else stopPolling()
  },
  { immediate: true }
)

watch(
  () => route.fullPath,
  () => {
    if (authState.token) refreshUnread()
  }
)

onMounted(() => {
  if (authState.token) startPolling()
})

onBeforeUnmount(stopPolling)
</script>

<template>
  <header class="site-header">
    <div class="header-inner">
      <router-link to="/movies" class="brand" aria-label="光影影院">
        <span class="brand-mark"><el-icon><Film /></el-icon></span>
        <span class="brand-name">光影影院</span>
        <span class="brand-sub">CINEMA</span>
      </router-link>

      <nav class="nav">
        <router-link to="/movies" class="nav-link">正在热映</router-link>
        <router-link v-if="isLoggedIn" to="/orders" class="nav-link">我的订单</router-link>
        <router-link v-if="isAdmin" to="/admin" class="nav-link nav-link--admin">
          <el-icon><Setting /></el-icon>
          管理后台
        </router-link>
      </nav>

      <div class="header-actions">
        <template v-if="isLoggedIn">
          <el-tooltip content="消息通知" placement="bottom">
            <button class="icon-button" type="button" @click="goNotifications">
              <el-badge :value="unreadCount" :hidden="unreadCount === 0" :max="99">
                <el-icon :size="19"><Bell /></el-icon>
              </el-badge>
            </button>
          </el-tooltip>

          <el-dropdown trigger="click">
            <button class="user-chip" type="button">
              <span class="avatar">{{ (authState.user?.nickname || authState.user?.username || 'U').slice(0, 1) }}</span>
              <span class="user-name">{{ authState.user?.nickname || authState.user?.username }}</span>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>
                  <el-icon><User /></el-icon>
                  {{ authState.user?.username }}
                </el-dropdown-item>
                <el-dropdown-item @click="router.push('/orders')">
                  <el-icon><Tickets /></el-icon>
                  我的订单
                </el-dropdown-item>
                <el-dropdown-item v-if="isAdmin" @click="router.push('/admin')">
                  <el-icon><Setting /></el-icon>
                  管理后台
                </el-dropdown-item>
                <el-dropdown-item divided @click="logout">
                  <el-icon><SwitchButton /></el-icon>
                  退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>

        <template v-else>
          <router-link to="/login" class="header-login">登录 / 注册</router-link>
        </template>
      </div>
    </div>
  </header>
</template>

<style scoped>
.site-header {
  position: fixed;
  inset: 0 0 auto 0;
  z-index: 60;
  height: 68px;
  background: rgba(9, 11, 16, 0.78);
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
  backdrop-filter: blur(18px);
}

.header-inner {
  max-width: 1240px;
  height: 100%;
  margin: 0 auto;
  padding: 0 28px;
  display: flex;
  align-items: center;
  gap: 36px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  color: #f6f7fb;
  text-decoration: none;
}

.brand-mark {
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  color: #0d0f14;
  background: linear-gradient(135deg, #f2cf8d, #d9a648);
  box-shadow: 0 6px 20px rgba(226, 176, 92, 0.35);
}

.brand-name {
  font-size: 17px;
  font-weight: 700;
  letter-spacing: 2px;
}

.brand-sub {
  font-size: 10px;
  letter-spacing: 4px;
  color: var(--gold);
  transform: translateY(1px);
}

.nav {
  display: flex;
  align-items: center;
  gap: 6px;
}

.nav-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 14px;
  border-radius: 999px;
  color: #aeb4c2;
  font-size: 14px;
  text-decoration: none;
  transition: all 0.2s ease;
}

.nav-link:hover {
  color: #fff;
  background: rgba(255, 255, 255, 0.06);
}

.nav-link.router-link-active {
  color: var(--gold);
  background: rgba(226, 176, 92, 0.1);
}

.nav-link--admin {
  color: #d8c08b;
}

.header-actions {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 12px;
}

.icon-button {
  width: 38px;
  height: 38px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  border: 1px solid rgba(255, 255, 255, 0.08);
  background: rgba(255, 255, 255, 0.03);
  color: #d6d9e2;
  cursor: pointer;
  transition: all 0.2s ease;
}

.icon-button:hover {
  border-color: rgba(226, 176, 92, 0.5);
  color: var(--gold);
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 5px 12px 5px 5px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.08);
  background: rgba(255, 255, 255, 0.04);
  color: #e8eaf0;
  cursor: pointer;
}

.avatar {
  width: 28px;
  height: 28px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: linear-gradient(135deg, #e8b45c, #a9722e);
  color: #16120a;
  font-size: 13px;
  font-weight: 700;
}

.user-name {
  max-width: 110px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
}

.header-login {
  padding: 9px 20px;
  border-radius: 999px;
  background: linear-gradient(135deg, #f0c878, #d9a648);
  color: #171208;
  font-size: 13px;
  font-weight: 700;
  text-decoration: none;
  box-shadow: 0 8px 22px rgba(226, 176, 92, 0.28);
}

@media (max-width: 720px) {
  .header-inner {
    padding: 0 16px;
    gap: 14px;
  }
  .brand-sub,
  .user-name {
    display: none;
  }
  .nav-link {
    padding: 8px 10px;
    font-size: 13px;
  }
}

@media (max-width: 480px) {
  .header-inner {
    padding: 0 12px;
    gap: 8px;
  }
  .brand-name,
  .nav-link--admin {
    display: none;
  }
  .nav-link {
    padding: 8px 6px;
    white-space: nowrap;
  }
  .header-actions {
    gap: 6px;
  }
}
</style>
