<script setup>
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { CircleCheckFilled, Lock } from '@element-plus/icons-vue'
import { orderApi } from '../api'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  order: { type: Object, default: null }
})
const emit = defineEmits(['update:modelValue', 'paid'])

const loading = ref(false)
const paying = ref(false)
const paid = ref(false)
const payData = ref(null)
const error = ref('')

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

watch(
  () => props.modelValue,
  (open) => {
    if (!open) return
    paid.value = false
    payData.value = null
    error.value = ''
    loadPrepay()
  }
)

async function loadPrepay() {
  if (!props.order?.orderNo) return
  loading.value = true
  try {
    payData.value = await orderApi.prepay(props.order.orderNo)
  } catch {
    error.value = '订单可能已关闭或已支付，请刷新订单列表。'
  } finally {
    loading.value = false
  }
}

async function confirmPay() {
  if (!payData.value || paying.value) return
  paying.value = true
  try {
    await orderApi.pay({
      outTradeNo: payData.value.outTradeNo,
      amount: payData.value.amount,
      timestamp: payData.value.timestamp,
      sign: payData.value.sign
    })
    paid.value = true
    ElMessage.success('支付成功')
    emit('paid', props.order?.orderNo)
  } finally {
    paying.value = false
  }
}

function close() {
  visible.value = false
}
</script>

<template>
  <el-dialog
    v-model="visible"
    class="cinema-payment-dialog"
    width="min(430px, calc(100% - 24px))"
    align-center
    append-to-body
    :show-close="!paid"
    :close-on-click-modal="false"
    title="订单支付"
  >
    <div v-loading="loading" class="pay-body">
      <template v-if="paid">
        <div class="pay-success">
          <el-icon :size="58" color="#55c88b"><CircleCheckFilled /></el-icon>
          <h3>支付成功</h3>
          <p>座位已确认，通知稍后送达。</p>
          <el-button type="primary" @click="close">完成</el-button>
        </div>
      </template>

      <template v-else-if="payData">
        <div class="pay-head">
          <span class="mock-tag">MOCK PAY</span>
          <p>演示支付 · 不产生真实扣款</p>
        </div>

        <div class="pay-amount">
          <span>应付金额</span>
          <strong>¥ {{ Number(payData.amount).toFixed(2) }}</strong>
        </div>

        <div class="pay-meta">
          <div><span>订单号</span><b class="mono">{{ order?.orderNo }}</b></div>
          <div v-if="order?.movieTitle"><span>影片</span><b>{{ order.movieTitle }}</b></div>
          <div><span>支付单号</span><b class="mono small">{{ payData.outTradeNo }}</b></div>
        </div>

        <div class="fake-qr">
          <div class="qr-grid"></div>
          <p><el-icon><Lock /></el-icon> HMAC-SHA256 签名回调</p>
        </div>

        <el-button class="pay-btn" type="primary" size="large" :loading="paying" @click="confirmPay">
          模拟支付 ¥ {{ Number(payData.amount).toFixed(2) }}
        </el-button>
        <p class="pay-tip">订单将在 10 分钟后自动关闭，请及时支付。</p>
      </template>

      <template v-else>
        <el-empty :description="error || '支付信息准备中'">
          <el-button @click="close">关闭</el-button>
        </el-empty>
      </template>
    </div>
  </el-dialog>
</template>

<style scoped>
:global(.cinema-payment-dialog.el-dialog) {
  max-height: calc(100vh - 24px);
  max-height: calc(100dvh - 24px);
  overflow-y: auto;
}

.pay-body {
  min-height: 240px;
}

.pay-head {
  text-align: center;
  padding: 4px 0 18px;
}

.mock-tag {
  display: inline-block;
  padding: 4px 10px;
  border-radius: 6px;
  background: rgba(232, 180, 92, 0.12);
  border: 1px solid rgba(232, 180, 92, 0.3);
  color: var(--gold);
  font-size: 10px;
  letter-spacing: 3px;
  font-weight: 700;
}

.pay-head p {
  margin: 8px 0 0;
  color: var(--text-faint);
  font-size: 12px;
}

.pay-amount {
  text-align: center;
  padding: 14px 0 20px;
  border-top: 1px dashed var(--line);
  border-bottom: 1px dashed var(--line);
}

.pay-amount span {
  display: block;
  color: var(--text-dim);
  font-size: 12px;
  letter-spacing: 2px;
}

.pay-amount strong {
  display: block;
  margin-top: 6px;
  font-size: 38px;
  color: var(--gold-soft);
  letter-spacing: 1px;
}

.pay-meta {
  padding: 16px 0 4px;
}

.pay-meta > div {
  display: flex;
  justify-content: space-between;
  gap: 18px;
  padding: 6px 0;
  font-size: 13px;
}

.pay-meta span {
  color: var(--text-faint);
  flex-shrink: 0;
}

.pay-meta b {
  font-weight: 600;
  text-align: right;
  word-break: break-all;
}

.pay-meta b.small {
  font-size: 11px;
  color: var(--text-dim);
}

.fake-qr {
  margin: 18px auto 4px;
  width: 190px;
  text-align: center;
}

.qr-grid {
  width: 132px;
  height: 132px;
  margin: 0 auto;
  border-radius: 10px;
  background:
    repeating-linear-gradient(0deg, #e8b45c 0 6px, transparent 6px 12px),
    repeating-linear-gradient(90deg, #e8b45c 0 6px, transparent 6px 12px),
    #12161f;
  background-blend-mode: screen;
  opacity: 0.75;
  border: 8px solid #f2f3f7;
  box-shadow: 0 0 0 1px var(--line);
}

.fake-qr p {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  color: var(--text-faint);
  font-size: 11px;
}

.pay-btn {
  width: 100%;
  height: 46px;
  margin-top: 12px;
}

.pay-tip {
  margin: 12px 0 0;
  text-align: center;
  color: var(--text-faint);
  font-size: 12px;
}

.pay-success {
  padding: 26px 0 10px;
  text-align: center;
}

.pay-success h3 {
  margin: 14px 0 6px;
  font-size: 22px;
}

.pay-success p {
  margin: 0 0 22px;
  color: var(--text-dim);
  font-size: 13px;
}

@media (max-width: 720px) {
  .fake-qr {
    display: none;
  }
}
</style>
