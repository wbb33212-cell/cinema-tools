<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Bell, Check, Refresh, Tickets } from '@element-plus/icons-vue'
import { notificationApi, orderApi } from '../api'
import { refreshUnread } from '../stores/notifications'
import PaymentDialog from '../components/PaymentDialog.vue'

const route = useRoute()
const activeTab = ref(route.query.tab === 'notifications' ? 'notifications' : 'orders')

const orders = ref([])
const orderTotal = ref(0)
const orderPage = ref(1)
const orderSize = 5
const orderStatus = ref('')
const ordersLoading = ref(false)

const notifications = ref([])
const notificationTotal = ref(0)
const notificationPage = ref(1)
const notificationSize = 8
const notificationsLoading = ref(false)

const paymentOpen = ref(false)
const payingOrder = ref(null)
const now = ref(Date.now())
let ticker = null

const orderStatuses = [
  { value: '', label: '全部状态' },
  { value: 'PENDING_PAYMENT', label: '待支付' },
  { value: 'PAID', label: '已支付' },
  { value: 'USED', label: '已使用' },
  { value: 'CLOSED', label: '已关闭' },
  { value: 'REFUNDING', label: '退款中' },
  { value: 'REFUNDED', label: '已退款' }
]

const statusMeta = {
  PENDING_PAYMENT: { label: '待支付', type: 'warning' },
  PAID: { label: '已支付', type: 'success' },
  USED: { label: '已使用', type: 'primary' },
  CLOSED: { label: '已关闭', type: 'info' },
  REFUNDING: { label: '退款中', type: 'warning' },
  REFUNDED: { label: '已退款', type: 'info' }
}

const notificationMeta = {
  ORDER_PAID: { label: '购票成功', tone: 'gold' },
  ORDER_CLOSED: { label: '订单关闭', tone: 'gray' },
  ORDER_REFUND_REQUESTED: { label: '退款受理', tone: 'blue' },
  ORDER_REFUNDED: { label: '退款成功', tone: 'green' }
}

const pendingCount = computed(() => orders.value.filter((order) => order.status === 'PENDING_PAYMENT').length)

function statusOf(order) {
  return statusMeta[order.status] || { label: order.status, type: 'info' }
}

function formatDateTime(value) {
  if (!value) return '-'
  return value.replace('T', ' ').slice(0, 16)
}

function formatTime(value) {
  return value ? value.replace('T', ' ').slice(5, 16) : '-'
}

function seatsOf(order) {
  if (!order.items?.length) return '-'
  return order.items.map((item) => `${item.rowNo}排${item.colNo}座`).join('、')
}

function expireText(order) {
  if (order.status !== 'PENDING_PAYMENT' || !order.expireAt) return ''
  const diff = new Date(order.expireAt).getTime() - now.value
  if (diff <= 0) return '支付时间已到，等待系统关单'
  const minutes = Math.floor(diff / 60000)
  const seconds = Math.floor((diff % 60000) / 1000)
  return `剩余 ${minutes} 分 ${String(seconds).padStart(2, '0')} 秒自动关闭`
}

async function loadOrders() {
  ordersLoading.value = true
  try {
    const data = await orderApi.my({
      status: orderStatus.value || undefined,
      page: orderPage.value,
      size: orderSize
    })
    orders.value = data.records
    orderTotal.value = data.total
  } finally {
    ordersLoading.value = false
  }
}

async function loadNotifications() {
  notificationsLoading.value = true
  try {
    const data = await notificationApi.my({ page: notificationPage.value, size: notificationSize })
    notifications.value = data.records
    notificationTotal.value = data.total
  } finally {
    notificationsLoading.value = false
  }
}

function changeOrderStatus() {
  orderPage.value = 1
  loadOrders()
}

function openPay(order) {
  payingOrder.value = order
  paymentOpen.value = true
}

async function onPaid() {
  paymentOpen.value = false
  await Promise.all([loadOrders(), loadNotifications()])
  refreshUnread()
}

async function cancelOrder(order) {
  try {
    await ElMessageBox.confirm(`确定取消订单 ${order.orderNo} 吗？座位将立即释放。`, '取消订单', {
      confirmButtonText: '取消订单',
      cancelButtonText: '再想想',
      type: 'warning'
    })
  } catch {
    return
  }
  await orderApi.cancel(order.orderNo)
  ElMessage.success('订单已取消，座位已释放')
  await loadOrders()
}

async function refundOrder(order) {
  try {
    await ElMessageBox.confirm(`确定对订单 ${order.orderNo} 申请退款吗？退款将原路退回。`, '申请退款', {
      confirmButtonText: '申请退款',
      cancelButtonText: '暂不退款',
      type: 'warning'
    })
  } catch {
    return
  }
  await orderApi.refund(order.orderNo)
  ElMessage.success('退款申请已受理')
  await loadOrders()
}

async function markRead(item) {
  if (item.read) return
  await notificationApi.read(item.id)
  item.read = true
  refreshUnread()
}

async function markAllRead() {
  const count = await notificationApi.readAll()
  ElMessage.success(count > 0 ? `已将 ${count} 条通知标为已读` : '没有未读通知')
  await loadNotifications()
  refreshUnread()
}

function notificationIcon(type) {
  return type === 'ORDER_PAID' ? Tickets : Bell
}

watch(activeTab, (tab) => {
  if (tab === 'notifications') loadNotifications()
  else loadOrders()
})

onMounted(() => {
  loadOrders()
  loadNotifications()
  refreshUnread()
  ticker = window.setInterval(() => {
    now.value = Date.now()
  }, 1000)
})

onBeforeUnmount(() => {
  if (ticker) window.clearInterval(ticker)
})
</script>

<template>
  <div class="page orders-page">
    <div class="page-head">
      <div>
        <p class="eyebrow">MY ACCOUNT</p>
        <h1 class="page-title">我的订单</h1>
        <p class="page-sub">查询订单状态、继续支付、申请退款，并查看购票消息通知。</p>
      </div>
      <div v-if="pendingCount" class="pending-hint">
        <span class="pulse"></span>
        {{ pendingCount }} 笔订单待支付
      </div>
    </div>

    <el-tabs v-model="activeTab" class="order-tabs">
      <el-tab-pane name="orders">
        <template #label>
          <span class="tab-label"><el-icon><Tickets /></el-icon> 订单列表</span>
        </template>

        <div class="toolbar">
          <el-select v-model="orderStatus" placeholder="全部状态" style="width: 160px" @change="changeOrderStatus">
            <el-option v-for="item in orderStatuses" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
          <el-button :icon="Refresh" :loading="ordersLoading" @click="loadOrders">刷新</el-button>
        </div>

        <div v-loading="ordersLoading" class="order-list">
          <article v-for="order in orders" :key="order.id" class="order-card">
            <div class="order-card-head">
              <div>
                <span class="order-no mono">{{ order.orderNo }}</span>
                <span class="order-created">{{ formatDateTime(order.createdAt) }}</span>
              </div>
              <el-tag :type="statusOf(order).type" effect="dark" round>{{ statusOf(order).label }}</el-tag>
            </div>

            <div class="order-body">
              <div class="order-poster">
                <el-icon :size="26"><Tickets /></el-icon>
              </div>
              <div class="order-main">
                <h3>{{ order.movieTitle }}</h3>
                <p class="order-meta">
                  <span>{{ formatDateTime(order.startTime) }}</span>
                  <span>{{ order.hallName }}</span>
                </p>
                <p class="order-seats">{{ seatsOf(order) }}</p>
                <p v-if="expireText(order)" class="expire-line">{{ expireText(order) }}</p>
              </div>
              <div class="order-amount">
                <span>{{ order.seatCount }} 张</span>
                <strong>¥ {{ Number(order.totalAmount).toFixed(2) }}</strong>
              </div>
            </div>

            <div class="order-foot">
              <span v-if="order.paidAt" class="paid-at">支付时间 {{ formatDateTime(order.paidAt) }}</span>
              <span v-else-if="order.closeReason" class="paid-at">关闭原因 {{ order.closeReason }}</span>
              <span v-else class="paid-at"></span>

              <div class="order-actions">
                <el-button v-if="order.status === 'PENDING_PAYMENT'" size="small" @click="cancelOrder(order)">
                  取消订单
                </el-button>
                <el-button
                  v-if="order.status === 'PENDING_PAYMENT'"
                  type="primary"
                  size="small"
                  @click="openPay(order)"
                >
                  去支付
                </el-button>
                <el-button v-if="order.status === 'PAID'" size="small" @click="refundOrder(order)">
                  申请退款
                </el-button>
              </div>
            </div>
          </article>

          <el-empty v-if="!ordersLoading && orders.length === 0" description="暂无订单，去挑一场电影吧">
            <el-button type="primary" @click="$router.push('/movies')">去选片</el-button>
          </el-empty>
        </div>

        <el-pagination
          v-if="orderTotal > orderSize"
          v-model:current-page="orderPage"
          :page-size="orderSize"
          :total="orderTotal"
          layout="prev, pager, next"
          @current-change="loadOrders"
        />
      </el-tab-pane>

      <el-tab-pane name="notifications">
        <template #label>
          <span class="tab-label"><el-icon><Bell /></el-icon> 消息通知</span>
        </template>

        <div class="toolbar">
          <el-button :icon="Check" @click="markAllRead">全部已读</el-button>
          <el-button :icon="Refresh" :loading="notificationsLoading" @click="loadNotifications">刷新</el-button>
        </div>

        <div v-loading="notificationsLoading" class="notice-list">
          <article
            v-for="item in notifications"
            :key="item.id"
            :class="['notice-card', { unread: !item.read }]"
            @click="markRead(item)"
          >
            <div :class="['notice-icon', notificationMeta[item.type]?.tone || 'gray']">
              <el-icon :size="18"><component :is="notificationIcon(item.type)" /></el-icon>
            </div>
            <div class="notice-body">
              <div class="notice-head">
                <h4>{{ item.title }}</h4>
                <span>{{ formatTime(item.createdAt) }}</span>
              </div>
              <p>{{ item.content }}</p>
              <span class="notice-type">{{ notificationMeta[item.type]?.label || item.type }}</span>
            </div>
            <span v-if="!item.read" class="unread-dot"></span>
          </article>

          <el-empty v-if="!notificationsLoading && notifications.length === 0" description="暂无通知" />
        </div>

        <el-pagination
          v-if="notificationTotal > notificationSize"
          v-model:current-page="notificationPage"
          :page-size="notificationSize"
          :total="notificationTotal"
          layout="prev, pager, next"
          @current-change="loadNotifications"
        />
      </el-tab-pane>
    </el-tabs>

    <PaymentDialog v-model="paymentOpen" :order="payingOrder" @paid="onPaid" />
  </div>
</template>

<style scoped>
.pending-hint {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  padding: 10px 16px;
  border-radius: 999px;
  border: 1px solid rgba(232, 180, 92, 0.3);
  background: rgba(232, 180, 92, 0.08);
  color: var(--gold-soft);
  font-size: 12px;
}

.pulse {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--gold);
  box-shadow: 0 0 0 0 rgba(232, 180, 92, 0.6);
  animation: pulse 1.8s infinite;
}

@keyframes pulse {
  70% {
    box-shadow: 0 0 0 8px rgba(232, 180, 92, 0);
  }
  100% {
    box-shadow: 0 0 0 0 rgba(232, 180, 92, 0);
  }
}

.order-tabs :deep(.el-tabs__header) {
  margin-bottom: 22px;
}

.tab-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.toolbar {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-bottom: 16px;
}

.order-list {
  min-height: 200px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.order-card {
  border-radius: 16px;
  border: 1px solid var(--line);
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.035), rgba(255, 255, 255, 0.012));
  overflow: hidden;
}

.order-card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  padding: 13px 20px;
  border-bottom: 1px solid var(--line);
  background: rgba(255, 255, 255, 0.018);
}

.order-no {
  font-size: 12px;
  color: var(--text-dim);
}

.order-created {
  margin-left: 14px;
  color: var(--text-faint);
  font-size: 11px;
}

.order-body {
  display: flex;
  gap: 18px;
  padding: 20px;
}

.order-poster {
  width: 64px;
  height: 86px;
  flex-shrink: 0;
  display: grid;
  place-items: center;
  border-radius: 10px;
  background: linear-gradient(160deg, #242c3d, #10141d);
  color: var(--gold);
}

.order-main {
  flex: 1;
  min-width: 0;
}

.order-main h3 {
  margin: 2px 0 8px;
  font-size: 17px;
  letter-spacing: 0.5px;
}

.order-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  margin: 0;
  color: var(--text-dim);
  font-size: 12px;
}

.order-seats {
  margin: 8px 0 0;
  color: var(--text-faint);
  font-size: 12px;
}

.expire-line {
  margin: 10px 0 0;
  color: var(--gold);
  font-size: 12px;
}

.order-amount {
  flex-shrink: 0;
  text-align: right;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.order-amount span {
  color: var(--text-faint);
  font-size: 11px;
}

.order-amount strong {
  margin-top: 4px;
  color: var(--gold-soft);
  font-size: 22px;
}

.order-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 12px 20px;
  border-top: 1px solid var(--line);
}

.paid-at {
  color: var(--text-faint);
  font-size: 11px;
}

.order-actions {
  display: flex;
  gap: 8px;
}

.notice-list {
  min-height: 200px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.notice-card {
  position: relative;
  display: flex;
  gap: 14px;
  padding: 18px 20px;
  border-radius: 14px;
  border: 1px solid var(--line);
  background: rgba(255, 255, 255, 0.02);
  cursor: pointer;
  transition: border-color 0.2s ease, background 0.2s ease;
}

.notice-card:hover {
  border-color: rgba(232, 180, 92, 0.28);
}

.notice-card.unread {
  border-color: rgba(232, 180, 92, 0.24);
  background: rgba(232, 180, 92, 0.045);
}

.notice-icon {
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  display: grid;
  place-items: center;
  border-radius: 10px;
}

.notice-icon.gold {
  background: rgba(232, 180, 92, 0.14);
  color: var(--gold);
}

.notice-icon.green {
  background: rgba(85, 200, 139, 0.12);
  color: var(--success);
}

.notice-icon.blue {
  background: rgba(96, 145, 224, 0.14);
  color: #7ea7ea;
}

.notice-icon.gray {
  background: rgba(255, 255, 255, 0.06);
  color: var(--text-dim);
}

.notice-body {
  flex: 1;
  min-width: 0;
}

.notice-head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: baseline;
}

.notice-head h4 {
  margin: 0;
  font-size: 14px;
}

.notice-head span {
  flex-shrink: 0;
  color: var(--text-faint);
  font-size: 11px;
}

.notice-body p {
  margin: 7px 0 8px;
  color: var(--text-dim);
  font-size: 13px;
  line-height: 1.7;
}

.notice-type {
  display: inline-block;
  padding: 2px 8px;
  border-radius: 5px;
  background: rgba(255, 255, 255, 0.045);
  color: var(--text-faint);
  font-size: 10px;
  letter-spacing: 1px;
}

.unread-dot {
  position: absolute;
  top: 16px;
  right: 16px;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--gold);
}

@media (max-width: 640px) {
  .order-body {
    padding: 16px;
    gap: 12px;
  }
  .order-created {
    display: none;
  }
  .order-foot {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
