<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Clock, Location, Tickets } from '@element-plus/icons-vue'
import { orderApi } from '../api'
import PaymentDialog from '../components/PaymentDialog.vue'

const route = useRoute()
const router = useRouter()
const screeningId = Number(route.params.id)

const loading = ref(true)
const submitting = ref(false)
const seatMap = ref(null)
const selectedIds = ref([])
const paymentOpen = ref(false)
const createdOrder = ref(null)

const MAX_SEATS = 6

const rows = computed(() => {
  if (!seatMap.value) return []
  const grouped = new Map()
  for (const seat of seatMap.value.seats) {
    if (!grouped.has(seat.rowNo)) grouped.set(seat.rowNo, [])
    grouped.get(seat.rowNo).push(seat)
  }
  return [...grouped.entries()]
    .sort(([a], [b]) => a - b)
    .map(([rowNo, seats]) => ({ rowNo, seats: seats.sort((a, b) => a.colNo - b.colNo) }))
})

const selectedSeats = computed(() => {
  if (!seatMap.value) return []
  return seatMap.value.seats.filter((seat) => selectedIds.value.includes(seat.seatId))
})

const totalAmount = computed(() =>
  selectedSeats.value.reduce((sum, seat) => sum + Number(seat.price), 0)
)

const seatLabels = computed(() =>
  selectedSeats.value.map((seat) => `${seat.rowNo}排${seat.colNo}座`).join('、')
)

const startText = computed(() => {
  const value = seatMap.value?.startTime
  if (!value) return ''
  return value.replace('T', ' ').slice(0, 16)
})

function toggleSeat(seat) {
  if (seat.status !== 'AVAILABLE') return
  const index = selectedIds.value.indexOf(seat.seatId)
  if (index >= 0) {
    selectedIds.value.splice(index, 1)
    return
  }
  if (selectedIds.value.length >= MAX_SEATS) {
    ElMessage.warning(`单笔订单最多选择 ${MAX_SEATS} 个座位`)
    return
  }
  selectedIds.value.push(seat.seatId)
}

async function loadSeatMap() {
  loading.value = true
  try {
    seatMap.value = await orderApi.seatMap(screeningId)
  } catch {
    seatMap.value = null
  } finally {
    loading.value = false
  }
}

async function createOrder() {
  if (!selectedIds.value.length || submitting.value) return
  submitting.value = true
  try {
    const order = await orderApi.create({
      screeningId,
      seatIds: [...selectedIds.value]
    })
    createdOrder.value = order
    paymentOpen.value = true
    await loadSeatMap()
    selectedIds.value = []
  } finally {
    submitting.value = false
  }
}

function continuePay() {
  paymentOpen.value = true
}

function onPaid(orderNo) {
  paymentOpen.value = false
  ElMessage.success('座位已确认，订单已支付')
  router.push({ name: 'orders', query: { paid: orderNo } })
}

async function leavePage() {
  if (createdOrder.value) {
    router.push({ name: 'orders' })
    return
  }
  if (selectedIds.value.length) {
    try {
      await ElMessageBox.confirm('已选座位尚未下单，确定离开吗？', '提示', {
        confirmButtonText: '离开',
        cancelButtonText: '继续选座',
        type: 'warning'
      })
    } catch {
      return
    }
  }
  router.push('/movies')
}

onMounted(loadSeatMap)
</script>

<template>
  <div class="page seats-page">
    <button class="back-link" type="button" @click="leavePage">
      <el-icon><ArrowLeft /></el-icon>
      返回影片
    </button>

    <div v-if="seatMap" class="screening-head panel">
      <div>
        <p class="eyebrow">SELECT YOUR SEAT</p>
        <h1>{{ seatMap.movieTitle }}</h1>
        <p class="screening-meta">
          <span><el-icon><Clock /></el-icon> {{ startText }}</span>
          <span><el-icon><Location /></el-icon> {{ seatMap.hallName }}</span>
          <span>银幕基准价 ¥ {{ Number(seatMap.basePrice).toFixed(2) }}</span>
        </p>
      </div>
      <div class="head-note">
        <strong>10 分钟</strong>
        <span>锁座保留时长</span>
      </div>
    </div>

    <div v-loading="loading" class="seat-layout">
      <section class="seat-stage panel">
        <div class="screen">
          <div class="screen-glow"></div>
          <span>银 幕</span>
        </div>

        <p v-if="seatMap" class="seat-swipe-hint">座位较多时，可左右滑动</p>
        <div v-if="seatMap" class="seat-scroll" role="region" aria-label="座位图" tabindex="0">
          <div class="seat-grid-wrap">
            <div v-for="row in rows" :key="row.rowNo" class="seat-row">
              <span class="row-label">{{ row.rowNo }}</span>
              <button
                v-for="seat in row.seats"
                :key="seat.seatId"
                type="button"
                :class="[
                  'seat',
                  seat.status.toLowerCase(),
                  { selected: selectedIds.includes(seat.seatId) }
                ]"
                :disabled="seat.status !== 'AVAILABLE'"
                :aria-pressed="selectedIds.includes(seat.seatId)"
                :aria-label="`${seat.rowNo}排${seat.colNo}座`"
                :title="`${seat.rowNo}排${seat.colNo}座 ¥${Number(seat.price).toFixed(2)}`"
                @click="toggleSeat(seat)"
              >
                {{ seat.colNo }}
              </button>
              <span class="row-label">{{ row.rowNo }}</span>
            </div>
          </div>
        </div>

        <div class="legend">
          <span><i class="dot available"></i>可选</span>
          <span><i class="dot selected"></i>已选</span>
          <span><i class="dot locked"></i>锁定中</span>
          <span><i class="dot sold"></i>已售</span>
        </div>
      </section>

      <aside v-if="seatMap || createdOrder" class="checkout panel" :class="{ 'checkout--pending': createdOrder }">
        <h3>订单确认</h3>
        <div class="checkout-movie">{{ seatMap?.movieTitle || '-' }}</div>
        <div class="checkout-line">
          <span>场次</span>
          <b>{{ startText || '-' }}</b>
        </div>
        <div class="checkout-line">
          <span>影厅</span>
          <b>{{ seatMap?.hallName || '-' }}</b>
        </div>
        <div class="checkout-seats">
          <span>已选座位</span>
          <p v-if="selectedSeats.length">{{ seatLabels }}</p>
          <p v-else class="placeholder">请在上方选择座位（最多 {{ MAX_SEATS }} 个）</p>
        </div>

        <div class="checkout-total">
          <span>合计</span>
          <strong>¥ {{ totalAmount.toFixed(2) }}</strong>
        </div>

        <template v-if="createdOrder">
          <div class="pending-box">
            <p>订单 {{ createdOrder.orderNo }} 已创建，座位已为你锁定。</p>
            <el-button type="primary" size="large" @click="continuePay">继续支付</el-button>
            <el-button size="large" @click="router.push({ name: 'orders' })">查看订单</el-button>
          </div>
        </template>
        <template v-else>
          <el-button
            class="checkout-btn"
            type="primary"
            size="large"
            :disabled="!selectedSeats.length"
            :loading="submitting"
            @click="createOrder"
          >
            <el-icon class="el-icon--left"><Tickets /></el-icon>
            确认选座
          </el-button>
          <p class="checkout-tip">提交后生成待支付订单，超时未支付将自动释放座位。</p>
        </template>
      </aside>
    </div>

    <el-empty v-if="!loading && !seatMap" description="场次不可用或已停止售票">
      <el-button type="primary" @click="router.push('/movies')">返回影片列表</el-button>
    </el-empty>

    <PaymentDialog
      v-model="paymentOpen"
      :order="createdOrder"
      @paid="onPaid"
    />
  </div>
</template>

<style scoped>
.back-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 20px;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--text-dim);
  font-size: 13px;
  cursor: pointer;
}

.back-link:hover {
  color: var(--gold);
}

.screening-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 26px 30px;
}

.screening-head h1 {
  margin: 0;
  font-size: clamp(24px, 3vw, 32px);
  letter-spacing: 1px;
}

.screening-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 20px;
  margin: 12px 0 0;
  color: var(--text-dim);
  font-size: 13px;
}

.screening-meta span {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.head-note {
  flex-shrink: 0;
  text-align: center;
  padding: 14px 22px;
  border-radius: 14px;
  border: 1px solid rgba(232, 180, 92, 0.24);
  background: rgba(232, 180, 92, 0.07);
}

.head-note strong {
  display: block;
  color: var(--gold-soft);
  font-size: 24px;
}

.head-note span {
  color: var(--text-faint);
  font-size: 11px;
  letter-spacing: 1px;
}

.seat-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 340px;
  gap: 22px;
  margin-top: 22px;
}

.seat-stage {
  padding: 34px 26px 26px;
  min-height: 460px;
  min-width: 0;
}

.screen {
  position: relative;
  width: min(560px, 88%);
  margin: 0 auto 44px;
  padding-top: 12px;
  text-align: center;
  color: var(--text-faint);
  font-size: 11px;
  letter-spacing: 8px;
}

.screen::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 8px;
  border-radius: 50% 50% 0 0 / 100% 100% 0 0;
  background: linear-gradient(90deg, transparent, rgba(232, 180, 92, 0.85), transparent);
  box-shadow: 0 8px 34px rgba(232, 180, 92, 0.35);
}

.screen-glow {
  position: absolute;
  top: 10px;
  left: 10%;
  right: 10%;
  height: 60px;
  background: radial-gradient(ellipse at top, rgba(232, 180, 92, 0.1), transparent 70%);
  pointer-events: none;
}

.seat-swipe-hint {
  display: none;
}

.seat-scroll {
  overflow-x: auto;
}

.seat-grid-wrap {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: max-content;
  min-width: 100%;
  align-items: center;
}

.seat-row {
  display: flex;
  align-items: center;
  gap: 7px;
}

.row-label {
  width: 18px;
  text-align: center;
  color: var(--text-faint);
  font-size: 11px;
}

.seat {
  width: 30px;
  height: 28px;
  border-radius: 8px 8px 5px 5px;
  border: 1px solid #333b4d;
  background: #1b2130;
  color: #8e96a8;
  font-size: 10px;
  cursor: pointer;
  transition: all 0.15s ease;
  padding: 0;
}

.seat.available:hover {
  border-color: rgba(232, 180, 92, 0.7);
  color: var(--gold-soft);
  transform: translateY(-2px);
}

.seat.selected {
  border-color: #f0c878;
  background: linear-gradient(180deg, #f0c878, #d9a648);
  color: #181208;
  font-weight: 700;
  box-shadow: 0 6px 16px rgba(232, 180, 92, 0.32);
}

.seat.locked {
  border-color: #4d432c;
  background: #2b261b;
  color: #8a7a54;
  cursor: not-allowed;
}

.seat.sold {
  border-color: #3a2a2e;
  background: #2a1c20;
  color: #7c5d63;
  cursor: not-allowed;
}

.legend {
  display: flex;
  justify-content: center;
  gap: 24px;
  margin-top: 38px;
  padding-top: 20px;
  border-top: 1px solid var(--line);
  color: var(--text-faint);
  font-size: 12px;
}

.legend span {
  display: inline-flex;
  align-items: center;
  gap: 7px;
}

.dot {
  width: 12px;
  height: 12px;
  border-radius: 4px;
  display: inline-block;
}

.dot.available {
  background: #1b2130;
  border: 1px solid #333b4d;
}

.dot.selected {
  background: linear-gradient(180deg, #f0c878, #d9a648);
}

.dot.locked {
  background: #2b261b;
  border: 1px solid #4d432c;
}

.dot.sold {
  background: #2a1c20;
  border: 1px solid #3a2a2e;
}

.checkout {
  padding: 26px 24px;
  height: fit-content;
  position: sticky;
  top: 90px;
}

.checkout h3 {
  margin: 0 0 6px;
  font-size: 18px;
  letter-spacing: 1px;
}

.checkout-movie {
  margin-bottom: 18px;
  color: var(--gold-soft);
  font-size: 14px;
  font-weight: 700;
}

.checkout-line {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  padding: 8px 0;
  font-size: 13px;
}

.checkout-line span {
  color: var(--text-faint);
}

.checkout-line b {
  font-weight: 600;
  text-align: right;
}

.checkout-seats {
  margin-top: 10px;
  padding-top: 14px;
  border-top: 1px dashed var(--line);
}

.checkout-seats > span {
  color: var(--text-faint);
  font-size: 12px;
}

.checkout-seats p {
  margin: 8px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: var(--gold-soft);
}

.checkout-seats p.placeholder {
  color: var(--text-faint);
}

.checkout-total {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin: 20px 0 16px;
  padding-top: 18px;
  border-top: 1px solid var(--line);
}

.checkout-total span {
  color: var(--text-dim);
  font-size: 13px;
}

.checkout-total strong {
  color: var(--gold-soft);
  font-size: 28px;
}

.checkout-btn {
  width: 100%;
  height: 46px;
}

.checkout-tip {
  margin: 12px 0 0;
  color: var(--text-faint);
  font-size: 11px;
  line-height: 1.7;
}

.pending-box {
  padding: 14px 16px;
  border-radius: 12px;
  border: 1px solid rgba(232, 180, 92, 0.28);
  background: rgba(232, 180, 92, 0.07);
}

.pending-box p {
  margin: 0 0 12px;
  color: var(--gold-soft);
  font-size: 12px;
  line-height: 1.7;
}

.pending-box .el-button {
  width: 100%;
  margin: 6px 0 0;
}

@media (max-width: 960px) {
  .seat-layout {
    grid-template-columns: minmax(0, 1fr);
  }
  .checkout {
    position: static;
  }
}

@media (max-width: 720px) {
  .seats-page {
    padding-bottom: calc(156px + env(safe-area-inset-bottom));
  }
  .screening-head {
    align-items: flex-start;
    gap: 12px;
    padding: 16px;
  }
  .screening-meta {
    gap: 6px 12px;
  }
  .head-note {
    padding: 8px;
  }
  .head-note strong {
    font-size: 15px;
  }
  .seat-stage {
    padding: 22px 12px 14px;
    min-height: auto;
  }
  .screen {
    margin-bottom: 16px;
  }
  .seat-swipe-hint {
    display: block;
    margin: 0 0 8px;
    text-align: center;
    color: var(--text-dim);
    font-size: 12px;
  }
  .seat-scroll {
    padding: 4px 0 12px;
    overscroll-behavior-x: contain;
  }
  .seat-row {
    gap: 4px;
  }
  .seat {
    width: 44px;
    height: 44px;
    font-size: 12px;
  }
  .legend {
    flex-wrap: wrap;
    gap: 8px 14px;
    margin-top: 12px;
    padding-top: 12px;
  }
  .checkout {
    position: fixed;
    inset: auto 0 0;
    z-index: 50;
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto;
    align-items: center;
    gap: 8px 12px;
    padding: 10px max(16px, env(safe-area-inset-right)) calc(10px + env(safe-area-inset-bottom)) max(16px, env(safe-area-inset-left));
    border-radius: 16px 16px 0 0;
    background: var(--panel);
  }
  .checkout h3,
  .checkout-movie,
  .checkout-line,
  .checkout-tip,
  .checkout--pending .checkout-seats,
  .checkout--pending .checkout-total {
    display: none;
  }
  .checkout-seats {
    grid-column: 1 / -1;
    margin: 0;
    padding: 0;
    border: 0;
  }
  .checkout-seats p {
    margin: 2px 0 0;
    overflow-wrap: anywhere;
  }
  .checkout-total {
    justify-content: flex-start;
    gap: 8px;
    margin: 0;
    padding: 0;
    border: 0;
  }
  .checkout-total strong {
    font-size: 20px;
  }
  .pending-box {
    grid-column: 1 / -1;
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 6px 8px;
    padding: 0;
    border: 0;
    background: none;
  }
  .pending-box p {
    grid-column: 1 / -1;
    margin: 0;
    overflow-wrap: anywhere;
  }
  .pending-box .el-button {
    margin: 0;
    min-height: 44px;
  }
}
</style>
