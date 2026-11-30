<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search, Setting, Tickets } from '@element-plus/icons-vue'
import { adminApi } from '../api'

const activeTab = ref('movies')
const loading = ref(false)

const movies = ref([])
const halls = ref([])
const screenings = ref([])
const orders = ref([])
const orderTotal = ref(0)
const refunds = ref([])

const movieDialog = ref(false)
const hallDialog = ref(false)
const screeningDialog = ref(false)
const orderDialog = ref(false)
const editingMovie = ref(null)
const currentOrder = ref(null)

const movieFormRef = ref()
const hallFormRef = ref()
const screeningFormRef = ref()

const movieForm = reactive({
  title: '',
  posterUrl: '',
  durationMin: 120,
  description: '',
  releaseDate: '',
  status: 'ON_SHELF'
})

const hallForm = reactive({ name: '', rowCount: 6, colCount: 8 })

const screeningForm = reactive({
  movieId: null,
  hallId: null,
  startTime: '',
  basePrice: 45
})

const orderQuery = reactive({ status: '', page: 1, size: 10 })
const screeningDate = ref('')
const refundStatus = ref('')

const movieRules = {
  title: [{ required: true, message: '请输入片名', trigger: 'blur' }],
  durationMin: [{ required: true, message: '请输入时长', trigger: 'blur' }]
}

const hallRules = {
  name: [{ required: true, message: '请输入影厅名称', trigger: 'blur' }]
}

const screeningRules = {
  movieId: [{ required: true, message: '请选择影片', trigger: 'change' }],
  hallId: [{ required: true, message: '请选择影厅', trigger: 'change' }],
  startTime: [{ required: true, message: '请选择开场时间', trigger: 'change' }],
  basePrice: [{ required: true, message: '请输入基准价', trigger: 'blur' }]
}

const statusMeta = {
  PENDING_PAYMENT: { label: '待支付', type: 'warning' },
  PAID: { label: '已支付', type: 'success' },
  USED: { label: '已使用', type: 'primary' },
  CLOSED: { label: '已关闭', type: 'info' },
  REFUNDING: { label: '退款中', type: 'warning' },
  REFUNDED: { label: '已退款', type: 'info' }
}

const movieStatusMeta = {
  ON_SHELF: { label: '热映中', type: 'success' },
  OFF_SHELF: { label: '已下架', type: 'info' }
}

const refundStatusMeta = {
  PENDING: { label: '待处理', type: 'warning' },
  SUCCESS: { label: '已退款', type: 'success' },
  FAILED: { label: '失败', type: 'danger' }
}

function formatDateTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : '-'
}

function formatDate(value) {
  return value ? String(value).slice(0, 10) : '-'
}

function seatsOf(order) {
  return order.items?.length
    ? order.items.map((item) => `${item.rowNo}排${item.colNo}座`).join('、')
    : '-'
}

async function loadMovies() {
  movies.value = await adminApi.movies()
}

async function loadHalls() {
  halls.value = await adminApi.halls()
}

async function loadScreenings() {
  screenings.value = await adminApi.screenings(screeningDate.value || undefined)
}

async function loadOrders() {
  const data = await adminApi.orders({
    status: orderQuery.status || undefined,
    page: orderQuery.page,
    size: orderQuery.size
  })
  orders.value = data.records
  orderTotal.value = data.total
}

async function loadRefunds() {
  refunds.value = await adminApi.refunds(refundStatus.value || undefined)
}

async function loadTab(tab) {
  loading.value = true
  try {
    if (tab === 'movies') await loadMovies()
    if (tab === 'halls') await loadHalls()
    if (tab === 'screenings') {
      await Promise.all([loadMovies(), loadHalls(), loadScreenings()])
    }
    if (tab === 'orders') await loadOrders()
    if (tab === 'refunds') await loadRefunds()
  } finally {
    loading.value = false
  }
}

function openMovieDialog(movie = null) {
  editingMovie.value = movie
  Object.assign(movieForm, {
    title: movie?.title || '',
    posterUrl: movie?.posterUrl || '',
    durationMin: movie?.durationMin || 120,
    description: movie?.description || '',
    releaseDate: movie?.releaseDate || '',
    status: movie?.status || 'ON_SHELF'
  })
  movieDialog.value = true
}

async function submitMovie() {
  if (!(await movieFormRef.value.validate().catch(() => false))) return
  const payload = { ...movieForm }
  if (!payload.releaseDate) payload.releaseDate = null
  if (editingMovie.value) {
    await adminApi.updateMovie(editingMovie.value.id, payload)
    ElMessage.success('影片已更新')
  } else {
    await adminApi.createMovie(payload)
    ElMessage.success('影片已创建')
  }
  movieDialog.value = false
  await loadMovies()
}

function openHallDialog() {
  Object.assign(hallForm, { name: '', rowCount: 6, colCount: 8 })
  hallDialog.value = true
}

async function submitHall() {
  if (!(await hallFormRef.value.validate().catch(() => false))) return
  await adminApi.createHall({ ...hallForm })
  ElMessage.success('影厅已创建，座位已自动生成')
  hallDialog.value = false
  await loadHalls()
}

function openScreeningDialog() {
  Object.assign(screeningForm, {
    movieId: movies.value[0]?.id || null,
    hallId: halls.value[0]?.id || null,
    startTime: '',
    basePrice: 45
  })
  screeningDialog.value = true
}

async function submitScreening() {
  if (!(await screeningFormRef.value.validate().catch(() => false))) return
  const created = await adminApi.createScreening({ ...screeningForm })
  ElMessage.success('场次已创建')
  screeningDialog.value = false
  screeningDate.value = created.startTime?.slice(0, 10) || screeningDate.value
  await loadScreenings()
}

async function searchScreenings() {
  loading.value = true
  try {
    await loadScreenings()
  } finally {
    loading.value = false
  }
}

function openOrderDetail(order) {
  currentOrder.value = order
  orderDialog.value = true
}

async function useOrder(order) {
  try {
    await ElMessageBox.confirm(`确认核销订单 ${order.orderNo}？核销后不可撤销。`, '订单核销', {
      confirmButtonText: '确认核销',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch {
    return
  }
  await adminApi.use(order.orderNo)
  ElMessage.success('核销成功')
  await loadOrders()
}

async function retryRefund(refund) {
  await adminApi.retryRefund(refund.id)
  ElMessage.success('已重新加入退款队列')
  await loadRefunds()
}

function changeOrderStatus() {
  orderQuery.page = 1
  loadOrders()
}

watch(activeTab, (tab) => loadTab(tab))

watch(refundStatus, () => loadRefunds())

onMounted(() => loadTab('movies'))
</script>

<template>
  <div class="page admin-page">
    <div class="page-head">
      <div>
        <p class="eyebrow">OPERATIONS CONSOLE</p>
        <h1 class="page-title">管理后台</h1>
        <p class="page-sub">维护影片、影厅与场次，处理订单核销和退款补偿。</p>
      </div>
      <div class="admin-badge">
        <el-icon><Setting /></el-icon>
        ADMIN
      </div>
    </div>

    <el-tabs v-model="activeTab" class="admin-tabs">
      <el-tab-pane label="影片管理" name="movies">
        <div class="toolbar">
          <el-button :icon="Refresh" @click="loadMovies">刷新</el-button>
          <el-button type="primary" :icon="Plus" @click="openMovieDialog()">新增影片</el-button>
        </div>

        <el-table v-loading="loading" :data="movies" class="admin-table">
          <el-table-column label="影片" min-width="220">
            <template #default="{ row }">
              <div class="table-movie">
                <div class="mini-poster">
                  <img v-if="row.posterUrl" :src="row.posterUrl" :alt="row.title" />
                  <span v-else>{{ row.title.slice(0, 1) }}</span>
                </div>
                <div>
                  <b>{{ row.title }}</b>
                  <p>{{ row.description || '暂无简介' }}</p>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="durationMin" label="时长" width="90">
            <template #default="{ row }">{{ row.durationMin }} 分钟</template>
          </el-table-column>
          <el-table-column label="上映日期" width="120">
            <template #default="{ row }">{{ formatDate(row.releaseDate) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="movieStatusMeta[row.status]?.type || 'info'" effect="dark" round>
                {{ movieStatusMeta[row.status]?.label || row.status }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openMovieDialog(row)">编辑</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="影厅管理" name="halls">
        <div class="toolbar">
          <el-button :icon="Refresh" @click="loadHalls">刷新</el-button>
          <el-button type="primary" :icon="Plus" @click="openHallDialog">新增影厅</el-button>
        </div>

        <el-table v-loading="loading" :data="halls" class="admin-table">
          <el-table-column prop="id" label="ID" width="80" />
          <el-table-column prop="name" label="影厅名称" min-width="160" />
          <el-table-column prop="rowCount" label="排数" width="100" />
          <el-table-column prop="colCount" label="列数" width="100" />
          <el-table-column prop="seatCount" label="座位数" width="100" />
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="场次管理" name="screenings">
        <div class="toolbar">
          <el-date-picker
            v-model="screeningDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="全部日期"
            style="width: 160px"
          />
          <el-button :icon="Search" @click="searchScreenings">查询</el-button>
          <el-button type="primary" :icon="Plus" @click="openScreeningDialog">新增场次</el-button>
        </div>

        <el-table v-loading="loading" :data="screenings" class="admin-table">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="movieTitle" label="影片" min-width="150" />
          <el-table-column prop="hallName" label="影厅" width="130" />
          <el-table-column label="开场时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.startTime) }}</template>
          </el-table-column>
          <el-table-column label="结束时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.endTime) }}</template>
          </el-table-column>
          <el-table-column label="基准价" width="100">
            <template #default="{ row }">¥ {{ Number(row.basePrice).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column prop="seatCount" label="座位数" width="90" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 'SCHEDULED' ? 'success' : 'info'" effect="dark" round>
                {{ row.status === 'SCHEDULED' ? '在售' : '停售' }}
              </el-tag>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="订单管理" name="orders">
        <div class="toolbar">
          <el-select v-model="orderQuery.status" placeholder="全部状态" style="width: 150px" @change="changeOrderStatus">
            <el-option label="全部状态" value="" />
            <el-option label="待支付" value="PENDING_PAYMENT" />
            <el-option label="已支付" value="PAID" />
            <el-option label="已使用" value="USED" />
            <el-option label="已关闭" value="CLOSED" />
            <el-option label="退款中" value="REFUNDING" />
            <el-option label="已退款" value="REFUNDED" />
          </el-select>
          <el-button :icon="Refresh" @click="loadOrders">刷新</el-button>
        </div>

        <el-table v-loading="loading" :data="orders" class="admin-table">
          <el-table-column prop="orderNo" label="订单号" width="210" />
          <el-table-column prop="userId" label="用户" width="70" />
          <el-table-column prop="movieTitle" label="影片" min-width="130" />
          <el-table-column label="座位" min-width="150">
            <template #default="{ row }">{{ seatsOf(row) }}</template>
          </el-table-column>
          <el-table-column label="金额" width="100">
            <template #default="{ row }">¥ {{ Number(row.totalAmount).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="statusMeta[row.status]?.type || 'info'" effect="dark" round>
                {{ statusMeta[row.status]?.label || row.status }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="下单时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="140" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openOrderDetail(row)">详情</el-button>
              <el-button v-if="row.status === 'PAID'" link type="warning" @click="useOrder(row)">核销</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination
          v-if="orderTotal > orderQuery.size"
          v-model:current-page="orderQuery.page"
          :page-size="orderQuery.size"
          :total="orderTotal"
          layout="prev, pager, next"
          @current-change="loadOrders"
        />
      </el-tab-pane>

      <el-tab-pane label="退款管理" name="refunds">
        <div class="toolbar">
          <el-select v-model="refundStatus" placeholder="全部状态" style="width: 150px">
            <el-option label="全部状态" value="" />
            <el-option label="待处理" value="PENDING" />
            <el-option label="已退款" value="SUCCESS" />
            <el-option label="失败" value="FAILED" />
          </el-select>
          <el-button :icon="Refresh" @click="loadRefunds">刷新</el-button>
        </div>

        <el-table v-loading="loading" :data="refunds" class="admin-table">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="orderNo" label="订单号" width="210" />
          <el-table-column prop="refundNo" label="退款单号" width="200" />
          <el-table-column label="金额" width="100">
            <template #default="{ row }">¥ {{ Number(row.amount).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="原因" width="140" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="refundStatusMeta[row.status]?.type || 'info'" effect="dark" round>
                {{ refundStatusMeta[row.status]?.label || row.status }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="retryCount" label="重试" width="80" />
          <el-table-column prop="lastError" label="最近错误" min-width="160" show-overflow-tooltip />
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button v-if="row.status !== 'SUCCESS'" link type="primary" @click="retryRefund(row)">
                重试
              </el-button>
              <span v-else class="muted small">已完成</span>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="movieDialog" :title="editingMovie ? '编辑影片' : '新增影片'" width="520px">
      <el-form ref="movieFormRef" :model="movieForm" :rules="movieRules" label-width="90px">
        <el-form-item label="片名" prop="title">
          <el-input v-model="movieForm.title" maxlength="64" />
        </el-form-item>
        <el-form-item label="时长" prop="durationMin">
          <el-input-number v-model="movieForm.durationMin" :min="1" :max="600" />
          <span class="form-suffix">分钟</span>
        </el-form-item>
        <el-form-item label="上映日期">
          <el-date-picker v-model="movieForm.releaseDate" type="date" value-format="YYYY-MM-DD" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="movieForm.status">
            <el-option label="热映中" value="ON_SHELF" />
            <el-option label="已下架" value="OFF_SHELF" />
          </el-select>
        </el-form-item>
        <el-form-item label="海报地址">
          <el-input v-model="movieForm.posterUrl" placeholder="可留空，前端使用默认海报" />
        </el-form-item>
        <el-form-item label="简介">
          <el-input v-model="movieForm.description" type="textarea" :rows="3" maxlength="255" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="movieDialog = false">取消</el-button>
        <el-button type="primary" @click="submitMovie">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="hallDialog" title="新增影厅" width="440px">
      <el-form ref="hallFormRef" :model="hallForm" :rules="hallRules" label-width="80px">
        <el-form-item label="名称" prop="name">
          <el-input v-model="hallForm.name" maxlength="32" placeholder="如 4号厅·IMAX" />
        </el-form-item>
        <el-form-item label="排数">
          <el-input-number v-model="hallForm.rowCount" :min="1" :max="26" />
        </el-form-item>
        <el-form-item label="列数">
          <el-input-number v-model="hallForm.colCount" :min="1" :max="30" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="hallDialog = false">取消</el-button>
        <el-button type="primary" @click="submitHall">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="screeningDialog" title="新增场次" width="480px">
      <el-form ref="screeningFormRef" :model="screeningForm" :rules="screeningRules" label-width="90px">
        <el-form-item label="影片" prop="movieId">
          <el-select v-model="screeningForm.movieId" style="width: 100%">
            <el-option v-for="movie in movies" :key="movie.id" :label="movie.title" :value="movie.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="影厅" prop="hallId">
          <el-select v-model="screeningForm.hallId" style="width: 100%">
            <el-option v-for="hall in halls" :key="hall.id" :label="hall.name" :value="hall.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="开场时间" prop="startTime">
          <el-date-picker
            v-model="screeningForm.startTime"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="基准价" prop="basePrice">
          <el-input-number v-model="screeningForm.basePrice" :min="0.01" :precision="2" :step="5" />
          <span class="form-suffix">元</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="screeningDialog = false">取消</el-button>
        <el-button type="primary" @click="submitScreening">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="orderDialog" title="订单详情" width="520px">
      <template v-if="currentOrder">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="订单号" :span="2">
            <span class="mono">{{ currentOrder.orderNo }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="影片">{{ currentOrder.movieTitle }}</el-descriptions-item>
          <el-descriptions-item label="影厅">{{ currentOrder.hallName }}</el-descriptions-item>
          <el-descriptions-item label="开场">{{ formatDateTime(currentOrder.startTime) }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="statusMeta[currentOrder.status]?.type || 'info'" effect="dark" round>
              {{ statusMeta[currentOrder.status]?.label || currentOrder.status }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="座位" :span="2">{{ seatsOf(currentOrder) }}</el-descriptions-item>
          <el-descriptions-item label="金额">
            ¥ {{ Number(currentOrder.totalAmount).toFixed(2) }}
          </el-descriptions-item>
          <el-descriptions-item label="用户 ID">{{ currentOrder.userId }}</el-descriptions-item>
          <el-descriptions-item label="下单时间">{{ formatDateTime(currentOrder.createdAt) }}</el-descriptions-item>
          <el-descriptions-item label="支付时间">{{ formatDateTime(currentOrder.paidAt) }}</el-descriptions-item>
        </el-descriptions>
        <div v-if="currentOrder.status === 'PAID'" class="dialog-actions">
          <el-button type="warning" @click="orderDialog = false; useOrder(currentOrder)">
            <el-icon class="el-icon--left"><Tickets /></el-icon>
            核销此订单
          </el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.admin-badge {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 9px 16px;
  border-radius: 999px;
  border: 1px solid rgba(232, 180, 92, 0.3);
  background: rgba(232, 180, 92, 0.08);
  color: var(--gold-soft);
  font-size: 11px;
  letter-spacing: 3px;
  font-weight: 700;
}

.admin-tabs :deep(.el-tabs__header) {
  margin-bottom: 20px;
}

.toolbar {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-bottom: 16px;
}

.admin-table {
  width: 100%;
}

.table-movie {
  display: flex;
  gap: 12px;
  align-items: center;
}

.mini-poster {
  width: 38px;
  height: 52px;
  flex-shrink: 0;
  border-radius: 7px;
  overflow: hidden;
  display: grid;
  place-items: center;
  background: linear-gradient(160deg, #242c3d, #10141d);
  color: var(--gold);
  font-weight: 700;
}

.mini-poster img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.table-movie b {
  font-size: 13px;
}

.table-movie p {
  margin: 4px 0 0;
  max-width: 300px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--text-faint);
  font-size: 11px;
}

.form-suffix {
  margin-left: 10px;
  color: var(--text-faint);
  font-size: 12px;
}

.dialog-actions {
  margin-top: 18px;
  text-align: right;
}

.small {
  font-size: 12px;
}
</style>
