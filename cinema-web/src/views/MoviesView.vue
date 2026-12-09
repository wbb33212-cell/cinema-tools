<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Calendar, Clock, Refresh, Tickets, VideoCamera } from '@element-plus/icons-vue'
import { movieApi } from '../api'
import { isLoggedIn } from '../stores/auth'

const router = useRouter()
const loading = ref(false)
const movies = ref([])
const drawerOpen = ref(false)
const currentMovie = ref(null)
const screenings = ref([])
const screeningLoading = ref(false)

const fallbackPosters = {
  1: '/posters/star-voyage.png',
  2: '/posters/misty-detective.png',
  3: '/posters/summer-echo.png'
}

const featured = computed(() => movies.value[0] || null)

const weekNames = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']

function posterOf(movie) {
  return movie?.posterUrl || fallbackPosters[movie?.id] || ''
}

function hideBrokenPoster(event) {
  event.target.style.display = 'none'
}

function formatDate(value) {
  if (!value) return '-'
  const d = new Date(value)
  return `${d.getMonth() + 1}月${d.getDate()}日 ${weekNames[d.getDay()]}`
}

function formatTime(value) {
  if (!value) return '--:--'
  return value.slice(11, 16)
}

async function loadMovies() {
  loading.value = true
  try {
    movies.value = await movieApi.list()
  } finally {
    loading.value = false
  }
}

async function openMovie(movie) {
  currentMovie.value = movie
  drawerOpen.value = true
  screenings.value = []
  screeningLoading.value = true
  try {
    screenings.value = await movieApi.screenings(movie.id)
  } finally {
    screeningLoading.value = false
  }
}

const groupedScreenings = computed(() => {
  const groups = new Map()
  for (const item of screenings.value) {
    if (item.status !== 'SCHEDULED') continue
    const day = item.startTime?.slice(0, 10)
    if (!groups.has(day)) groups.set(day, [])
    groups.get(day).push(item)
  }
  return [...groups.entries()]
    .sort(([a], [b]) => a.localeCompare(b))
    .map(([day, items]) => ({
      day,
      label: formatDate(`${day}T00:00:00`),
      items: items.sort((a, b) => a.startTime.localeCompare(b.startTime))
    }))
})

function chooseScreening(screening) {
  if (!isLoggedIn.value) {
    router.push({ name: 'login', query: { redirect: `/screenings/${screening.id}/seats` } })
    return
  }
  drawerOpen.value = false
  router.push(`/screenings/${screening.id}/seats`)
}

onMounted(loadMovies)
</script>

<template>
  <div class="page movies-page">
    <section v-if="featured" class="hero">
      <div class="hero-art" :style="{ backgroundImage: `url(${posterOf(featured)})` }"></div>
      <div class="hero-shade"></div>
      <div class="hero-body">
        <span class="hero-tag">本周推荐</span>
        <h1>{{ featured.title }}</h1>
        <p class="hero-meta">
          <span><el-icon><Clock /></el-icon> {{ featured.durationMin }} 分钟</span>
          <span v-if="featured.releaseDate"><el-icon><Calendar /></el-icon> {{ featured.releaseDate }} 上映</span>
        </p>
        <p class="hero-desc">{{ featured.description }}</p>
        <div class="hero-actions">
          <el-button type="primary" size="large" @click="openMovie(featured)">
            <el-icon class="el-icon--left"><Tickets /></el-icon>
            查看场次
          </el-button>
          <el-button size="large" @click="movies.length > 1 && openMovie(movies[1])">更多影片</el-button>
        </div>
      </div>
    </section>

    <div class="page-head list-head">
      <div>
        <p class="eyebrow">NOW SHOWING</p>
        <h2 class="page-title">正在热映</h2>
        <p class="page-sub">选择影片查看今日及未来场次，支持在线选座与模拟支付。</p>
      </div>
      <el-button :icon="Refresh" :loading="loading" @click="loadMovies">刷新</el-button>
    </div>

    <div v-loading="loading" class="movie-grid">
      <article v-for="movie in movies" :key="movie.id" class="movie-card" @click="openMovie(movie)">
        <div class="poster">
          <img v-if="posterOf(movie)" :src="posterOf(movie)" :alt="movie.title" @error="hideBrokenPoster" />
          <div class="poster-fallback">{{ movie.title }}</div>
          <span class="poster-badge">热映</span>
          <div class="poster-overlay">
            <el-button type="primary" round>
              <el-icon class="el-icon--left"><Tickets /></el-icon>
              选座购票
            </el-button>
          </div>
        </div>
        <div class="movie-info">
          <h3>{{ movie.title }}</h3>
          <p class="movie-meta">
            <span>{{ movie.durationMin }} 分钟</span>
            <span>{{ movie.releaseDate || '热映中' }}</span>
          </p>
          <p class="movie-desc">{{ movie.description }}</p>
        </div>
      </article>

      <el-empty v-if="!loading && movies.length === 0" description="暂无正在热映的影片" />
    </div>

    <el-drawer
      v-model="drawerOpen"
      size="min(560px, 100%)"
      :title="currentMovie?.title || '场次'"
      class="screenings-drawer"
    >
      <div v-if="currentMovie" class="drawer-head">
        <div class="drawer-poster">
          <img v-if="posterOf(currentMovie)" :src="posterOf(currentMovie)" :alt="currentMovie.title" />
        </div>
        <div>
          <h3>{{ currentMovie.title }}</h3>
          <p class="muted">{{ currentMovie.durationMin }} 分钟 · {{ currentMovie.releaseDate || '热映中' }}</p>
          <p class="drawer-desc">{{ currentMovie.description }}</p>
        </div>
      </div>

      <div v-loading="screeningLoading" class="screening-list">
        <template v-if="groupedScreenings.length">
          <section v-for="group in groupedScreenings" :key="group.day" class="screening-day">
            <h4>
              <el-icon><Calendar /></el-icon>
              {{ group.label }}
            </h4>
            <button
              v-for="screening in group.items"
              :key="screening.id"
              type="button"
              class="screening-item"
              @click="chooseScreening(screening)"
            >
              <span class="time">{{ formatTime(screening.startTime) }}</span>
              <span class="hall">
                <el-icon><VideoCamera /></el-icon>
                {{ screening.hallName }}
              </span>
              <span class="price">¥ {{ Number(screening.basePrice).toFixed(2) }}</span>
              <span class="go">选座</span>
            </button>
          </section>
        </template>
        <el-empty v-else-if="!screeningLoading" description="暂无可售场次" />
      </div>
    </el-drawer>
  </div>
</template>

<style scoped>
.movies-page {
  padding-top: 30px;
}

.hero {
  position: relative;
  min-height: 430px;
  border-radius: 24px;
  overflow: hidden;
  border: 1px solid var(--line);
  display: flex;
  align-items: flex-end;
}

.hero-art {
  position: absolute;
  inset: 0;
  background-size: cover;
  background-position: center 30%;
  filter: saturate(0.92);
  transform: scale(1.02);
}

.hero-shade {
  position: absolute;
  inset: 0;
  background:
    linear-gradient(90deg, rgba(7, 9, 13, 0.94) 0%, rgba(7, 9, 13, 0.72) 46%, rgba(7, 9, 13, 0.18) 100%),
    linear-gradient(0deg, rgba(7, 9, 13, 0.94), transparent 55%);
}

.hero-body {
  position: relative;
  z-index: 1;
  max-width: 600px;
  padding: 48px 52px;
}

.hero-tag {
  display: inline-block;
  padding: 5px 12px;
  border-radius: 999px;
  background: rgba(232, 180, 92, 0.14);
  border: 1px solid rgba(232, 180, 92, 0.32);
  color: var(--gold-soft);
  font-size: 11px;
  letter-spacing: 2px;
}

.hero-body h1 {
  margin: 16px 0 10px;
  font-size: clamp(34px, 4vw, 52px);
  letter-spacing: 2px;
}

.hero-meta {
  display: flex;
  gap: 20px;
  margin: 0;
  color: var(--text-dim);
  font-size: 13px;
}

.hero-meta span {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.hero-desc {
  margin: 16px 0 26px;
  max-width: 470px;
  color: #b9c0cd;
  font-size: 14px;
  line-height: 1.9;
}

.hero-actions {
  display: flex;
  gap: 12px;
}

.list-head {
  margin-top: 54px;
}

.movie-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(230px, 1fr));
  gap: 26px;
}

.movie-card {
  border-radius: 18px;
  overflow: hidden;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.045), rgba(255, 255, 255, 0.012));
  border: 1px solid var(--line);
  cursor: pointer;
  transition: transform 0.28s ease, border-color 0.28s ease, box-shadow 0.28s ease;
}

.movie-card:hover {
  transform: translateY(-6px);
  border-color: rgba(232, 180, 92, 0.35);
  box-shadow: 0 24px 50px rgba(0, 0, 0, 0.45);
}

.poster {
  position: relative;
  aspect-ratio: 3 / 4;
  overflow: hidden;
  background: linear-gradient(160deg, #1c2330, #0c0f15);
}

.poster img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform 0.4s ease;
}

.movie-card:hover .poster img {
  transform: scale(1.045);
}

.poster-fallback {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  padding: 20px;
  text-align: center;
  font-size: 26px;
  font-weight: 800;
  letter-spacing: 4px;
  color: rgba(255, 255, 255, 0.35);
}

.poster-badge {
  position: absolute;
  top: 12px;
  left: 12px;
  padding: 4px 9px;
  border-radius: 6px;
  background: rgba(232, 180, 92, 0.92);
  color: #171208;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 1px;
}

.poster-overlay {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  background: rgba(5, 7, 10, 0.45);
  opacity: 0;
  transition: opacity 0.25s ease;
}

.movie-card:hover .poster-overlay {
  opacity: 1;
}

.movie-info {
  padding: 16px 16px 18px;
}

.movie-info h3 {
  margin: 0;
  font-size: 17px;
  letter-spacing: 1px;
}

.movie-meta {
  display: flex;
  justify-content: space-between;
  margin: 8px 0 0;
  color: var(--text-faint);
  font-size: 11px;
}

.movie-desc {
  margin: 10px 0 0;
  color: var(--text-dim);
  font-size: 12px;
  line-height: 1.7;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.drawer-head {
  display: flex;
  gap: 18px;
  padding-bottom: 22px;
  border-bottom: 1px solid var(--line);
}

.drawer-poster {
  width: 96px;
  flex-shrink: 0;
  aspect-ratio: 3 / 4;
  border-radius: 12px;
  overflow: hidden;
  background: #171c27;
}

.drawer-poster img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.drawer-head h3 {
  margin: 2px 0 6px;
  font-size: 21px;
}

.drawer-head p {
  margin: 0;
  font-size: 12px;
}

.drawer-desc {
  margin-top: 10px !important;
  color: var(--text-dim);
  line-height: 1.7;
}

.screening-list {
  padding-top: 22px;
  min-height: 180px;
}

.screening-day h4 {
  display: flex;
  align-items: center;
  gap: 7px;
  margin: 0 0 12px;
  color: var(--gold-soft);
  font-size: 14px;
  letter-spacing: 1px;
}

.screening-day + .screening-day {
  margin-top: 28px;
}

.screening-item {
  width: 100%;
  display: grid;
  grid-template-columns: 80px 1fr auto 56px;
  align-items: center;
  gap: 12px;
  padding: 15px 16px;
  margin-bottom: 10px;
  border-radius: 12px;
  border: 1px solid var(--line);
  background: rgba(255, 255, 255, 0.025);
  color: var(--text);
  cursor: pointer;
  transition: all 0.2s ease;
}

.screening-item:hover {
  border-color: rgba(232, 180, 92, 0.42);
  background: rgba(232, 180, 92, 0.06);
}

.screening-item .time {
  font-size: 19px;
  font-weight: 700;
  letter-spacing: 1px;
}

.screening-item .hall {
  display: flex;
  align-items: center;
  gap: 5px;
  color: var(--text-dim);
  font-size: 12px;
}

.screening-item .price {
  color: var(--gold-soft);
  font-weight: 700;
  font-size: 14px;
}

.screening-item .go {
  text-align: center;
  padding: 6px 0;
  border-radius: 8px;
  background: rgba(232, 180, 92, 0.14);
  color: var(--gold);
  font-size: 12px;
  font-weight: 700;
}

@media (max-width: 720px) {
  .hero-body {
    padding: 30px 24px;
  }
  .movie-grid {
    grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
    gap: 16px;
  }
  :global(.screenings-drawer.el-drawer) {
    --el-drawer-padding-primary: 16px;
  }
  :global(.screenings-drawer .el-drawer__header) {
    margin-bottom: 8px;
  }
  :global(.screenings-drawer .el-drawer__close-btn) {
    min-width: 44px;
    min-height: 44px;
    align-items: center;
    justify-content: center;
  }
  .drawer-head {
    gap: 12px;
    padding-bottom: 16px;
    overflow-wrap: anywhere;
  }
  .drawer-poster {
    width: 64px;
  }
  .screening-list {
    padding-top: 16px;
  }
  .screening-item {
    grid-template-columns: minmax(0, 1fr) auto 56px;
    grid-template-areas:
      'time price go'
      'hall hall go';
    gap: 4px 8px;
    padding: 10px 12px;
    text-align: left;
  }
  .screening-item .time {
    grid-area: time;
  }
  .screening-item .hall {
    grid-area: hall;
    overflow-wrap: anywhere;
  }
  .screening-item .hall .el-icon {
    flex-shrink: 0;
  }
  .screening-item .price {
    grid-area: price;
    white-space: nowrap;
  }
  .screening-item .go {
    grid-area: go;
  }
}
</style>
