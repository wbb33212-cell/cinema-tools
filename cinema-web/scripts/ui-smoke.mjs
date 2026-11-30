import { chromium } from 'playwright-core'
import { mkdirSync, writeFileSync } from 'node:fs'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const here = dirname(fileURLToPath(import.meta.url))
const shotDir = resolve(here, '../../docs/screenshots')
mkdirSync(shotDir, { recursive: true })

const BASE = process.env.BASE_URL || 'http://127.0.0.1:5173'
const USER = { username: 'webtest_724', password: 'Webtest12345' }
const ADMIN = { username: 'admin_demo', password: 'Admin12345' }

const checks = []
const consoleErrors = []
const failedRequests = []
const httpErrors = []
let step = 0

function check(ok, label, detail = '') {
  checks.push({ ok, label, detail })
  console.log(`${ok ? 'PASS' : 'FAIL'}  ${label}${detail ? `  (${detail})` : ''}`)
  if (!ok) throw new Error(`断言失败: ${label} ${detail}`)
}

async function shot(page, name, fullPage = true) {
  await page.waitForTimeout(700)
  step += 1
  const file = `${String(step).padStart(2, '0')}-${name}.png`
  await page.screenshot({ path: resolve(shotDir, file), fullPage })
  console.log(`SHOT  ${file}`)
}

async function login(page, account) {
  await page.goto(`${BASE}/login`, { waitUntil: 'domcontentloaded' })
  await page.locator('.auth-card').waitFor({ state: 'visible', timeout: 15000 })
  await page.getByPlaceholder('请输入用户名').fill(account.username)
  await page.getByPlaceholder('请输入密码').fill(account.password)
  await page.locator('.submit-btn').click()
  await page.waitForURL('**/movies', { timeout: 20000 })
  await page.locator('.movie-card').first().waitFor({ state: 'visible', timeout: 20000 })
  await page.locator('.el-message').waitFor({ state: 'detached', timeout: 6000 }).catch(() => {})
}

async function logout(page) {
  await page.locator('.user-chip').click()
  await page.getByText('退出登录', { exact: true }).click()
  await page.locator('.header-login').waitFor({ state: 'visible', timeout: 10000 })
}

async function openTab(page, label) {
  await page.locator('.admin-tabs .el-tabs__item').filter({ hasText: label }).click()
  await page.waitForTimeout(800)
}

async function ensureUser(account) {
  const response = await fetch(`${BASE}/api/auth/register`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      username: account.username,
      password: account.password,
      nickname: 'UI Test'
    })
  })
  if (!response.ok) {
    console.log(`register ${account.username}: HTTP ${response.status} (assume it already exists)`)
  }
}

await ensureUser(USER)

const browser = await chromium.launch({ channel: 'msedge', headless: true })
const context = await browser.newContext({
  viewport: { width: 1440, height: 900 },
  locale: 'zh-CN'
})
const page = await context.newPage()

page.on('console', (msg) => {
  if (msg.type() === 'error') consoleErrors.push(msg.text())
})
page.on('pageerror', (err) => consoleErrors.push(`pageerror: ${err.message}`))
page.on('requestfailed', (req) => {
  failedRequests.push(`${req.method()} ${req.url()} :: ${req.failure()?.errorText || 'unknown'}`)
})
page.on('response', (res) => {
  if (res.status() >= 400) httpErrors.push(`${res.status()} ${res.request().method()} ${res.url()}`)
})

try {
  // 1. 登录页
  await page.goto(`${BASE}/login`, { waitUntil: 'domcontentloaded' })
  await page.locator('.auth-card').waitFor({ state: 'visible', timeout: 15000 })
  await page.waitForTimeout(700)
  check(await page.getByText('欢迎回来', { exact: true }).isVisible(), '登录页渲染')
  await shot(page, 'login')

  // 2. 用户登录 + 影片列表
  await login(page, USER)
  const cardCount = await page.locator('.movie-card').count()
  check(cardCount >= 3, '影片列表加载（>=3 部）', `cards=${cardCount}`)
  const posterOk = await page.locator('.movie-card .poster img').first().evaluate(
    (img) => img.complete && img.naturalWidth > 0
  )
  check(posterOk, '海报图片加载')
  await shot(page, 'movies')

  // 3. 场次抽屉
  await page.locator('.movie-card').first().click()
  await page.locator('.el-drawer').waitFor({ state: 'visible', timeout: 10000 })
  await page.locator('.screening-item').first().waitFor({ state: 'visible', timeout: 15000 })
  const screeningCount = await page.locator('.screening-item').count()
  check(screeningCount > 0, '场次列表加载', `screenings=${screeningCount}`)
  await shot(page, 'screenings-drawer', false)

  // 4. 选座页
  await page.locator('.screening-item').first().click()
  await page.waitForURL('**/screenings/*/seats', { timeout: 15000 })
  await page.locator('.seat-grid-wrap').waitFor({ state: 'visible', timeout: 20000 })
  const seatTotal = await page.locator('.seat').count()
  const available = page.locator('.seat.available')
  const availableCount = await available.count()
  check(seatTotal >= 20 && availableCount >= 2, '座位图加载（>=2 个可选座）', `total=${seatTotal} free=${availableCount}`)
  await shot(page, 'seats')

  await page.locator('.seat.available:not(.selected)').first().click()
  await page.waitForFunction(() => document.querySelectorAll('.seat.selected').length === 1)
  await page.locator('.seat.available:not(.selected)').first().click()
  await page.waitForFunction(() => document.querySelectorAll('.seat.selected').length === 2, null, { timeout: 5000 })
  const selectedCount = await page.locator('.seat.selected').count()
  check(selectedCount === 2, '选择 2 个座位', `selected=${selectedCount}`)
  await page.waitForTimeout(400)
  await shot(page, 'seats-selected')

  // 5. 下单 + 模拟支付
  await page.locator('.checkout-btn').click()
  const payDialog = page.locator('.el-dialog').filter({ hasText: 'MOCK PAY' })
  await payDialog.waitFor({ state: 'visible', timeout: 20000 })
  await payDialog.getByText('演示支付', { exact: false }).waitFor({ state: 'visible' })
  check(await payDialog.locator('.fake-qr').isVisible(), '支付弹窗展示签名支付信息')
  await shot(page, 'payment', false)

  await payDialog.locator('.pay-btn').click()
  await page.waitForURL(/\/orders(\?|$)/, { timeout: 20000 })
  await page.locator('.order-card').first().waitFor({ state: 'visible', timeout: 20000 })
  const paidTag = await page.locator('.order-card .el-tag').first().innerText()
  check(paidTag.includes('已支付'), '支付后订单为已支付', paidTag)
  await shot(page, 'orders-paid')

  // 6. 通知 Tab（等待 MQ 消费）
  await page.waitForTimeout(4000)
  await page.locator('.el-tabs__item').filter({ hasText: '消息通知' }).click()
  await page.locator('.notice-card').first().waitFor({ state: 'visible', timeout: 20000 }).catch(async () => {
    await page.getByRole('button', { name: '刷新' }).click()
    await page.locator('.notice-card').first().waitFor({ state: 'visible', timeout: 10000 })
  })
  const noticeCount = await page.locator('.notice-card').count()
  const noticeText = await page.locator('.notice-card').first().innerText()
  check(noticeCount > 0 && noticeText.includes('购票成功'), '支付通知送达', `notices=${noticeCount}`)
  await shot(page, 'notifications')

  // 7. 退出并登录管理员
  await logout(page)
  await page.locator('.header-login').click()
  await page.waitForURL('**/login', { timeout: 10000 })
  await login(page, ADMIN)
  check(await page.locator('.nav-link--admin').isVisible(), '管理员入口可见')
  await page.locator('.nav-link--admin').click()
  await page.waitForURL('**/admin', { timeout: 15000 })
  const visibleRows = page.locator('.el-tab-pane:visible .admin-table .el-table__row')
  await visibleRows.first().waitFor({ state: 'visible', timeout: 20000 })
  check((await page.locator('.admin-tabs .el-tabs__item').count()) === 5, '管理后台 5 个 Tab')
  await shot(page, 'admin-movies')

  // 8. 管理端各 Tab
  await openTab(page, '影厅管理')
  const hallRows = await visibleRows.count()
  check(hallRows >= 1, '影厅列表加载', `halls=${hallRows}`)
  await shot(page, 'admin-halls')

  await openTab(page, '场次管理')
  await visibleRows.first().waitFor({ state: 'visible', timeout: 20000 })
  const screeningRows = await visibleRows.count()
  check(screeningRows >= 1, '场次列表加载', `screenings=${screeningRows}`)
  await shot(page, 'admin-screenings')

  await openTab(page, '订单管理')
  await visibleRows.first().waitFor({ state: 'visible', timeout: 20000 })
  const useBtn = page.getByRole('button', { name: '核销', exact: true }).first()
  const hasUse = await useBtn.isVisible().catch(() => false)
  check(hasUse, '订单管理存在可核销订单')
  await shot(page, 'admin-orders')

  await useBtn.click()
  await page.getByRole('button', { name: '确认核销', exact: true }).click()
  await page.getByText('核销成功', { exact: true }).waitFor({ state: 'visible', timeout: 15000 })
  await page.waitForTimeout(1000)
  await shot(page, 'admin-order-used')

  await openTab(page, '退款管理')
  await page.waitForTimeout(1200)
  const refundRows = await visibleRows.count()
  const refundEmpty = await page
    .locator('.el-tab-pane:visible .el-table__empty-text')
    .isVisible()
    .catch(() => false)
  check(refundRows >= 1 || refundEmpty, '退款列表加载（有数据或空态）', `refunds=${refundRows}`)
  await shot(page, 'admin-refunds')

  // 9. 新增影片（下架状态，不影响用户端）
  await openTab(page, '影片管理')
  await visibleRows.first().waitFor({ state: 'visible', timeout: 20000 })
  const existingTestMovie = page
    .locator('.el-tab-pane:visible .admin-table .el-table__row')
    .filter({ hasText: 'UI验证影片' })
  if ((await existingTestMovie.count()) > 0) {
    check(true, '测试影片已存在，跳过重复创建')
  } else {
    await page.getByRole('button', { name: '新增影片', exact: true }).click()
    const movieDialog = page.locator('.el-dialog').filter({ hasText: '新增影片' })
    await movieDialog.waitFor({ state: 'visible', timeout: 10000 })
    await movieDialog.locator('.el-form-item').filter({ hasText: '片名' }).locator('input').fill('UI验证影片')
    await movieDialog.locator('.el-form-item').filter({ hasText: '状态' }).locator('.el-select').click()
    await page.locator('.el-select-dropdown__item').filter({ hasText: '已下架' }).last().click()
    await shot(page, 'admin-movie-form', false)
    await movieDialog.getByRole('button', { name: '保存', exact: true }).click()
    await page.getByText('影片已创建', { exact: true }).waitFor({ state: 'visible', timeout: 15000 })
    await existingTestMovie.waitFor({ state: 'visible', timeout: 10000 })
    check((await existingTestMovie.count()) === 1, '新增影片成功并出现在列表')
  }
  await shot(page, 'admin-movie-created')

  // 10. 前端权限拦截：普通用户直接访问 /admin 被重定向
  await logout(page)
  await login(page, USER)
  await page.goto(`${BASE}/admin`, { waitUntil: 'domcontentloaded' })
  await page.waitForTimeout(1200)
  check(page.url().endsWith('/movies'), '普通用户访问 /admin 被重定向', page.url())
} catch (err) {
  console.error(`\nERROR: ${err.message}`)
  try {
    await page.screenshot({ path: resolve(shotDir, 'error-state.png'), fullPage: true })
  } catch {
    // ignore
  }
  process.exitCode = 1
} finally {
  const report = {
    base: BASE,
    checkedAt: new Date().toISOString(),
    checks,
    consoleErrors,
    failedRequests,
    httpErrors
  }
  writeFileSync(resolve(shotDir, 'ui-smoke-report.json'), JSON.stringify(report, null, 2), 'utf8')
  console.log(`\n共 ${checks.length} 项断言，失败 ${checks.filter((c) => !c.ok).length} 项`)
  console.log(`console errors: ${consoleErrors.length}`)
  consoleErrors.forEach((line) => console.log(`  - ${line}`))
  console.log(`failed requests: ${failedRequests.length}`)
  failedRequests.forEach((line) => console.log(`  - ${line}`))
  console.log(`http errors: ${httpErrors.length}`)
  httpErrors.forEach((line) => console.log(`  - ${line}`))
  await browser.close()
}
