<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AppHeader from './components/AppHeader.vue'

const route = useRoute()
const bare = computed(() => route.meta.bare === true)
</script>

<template>
  <div class="app-shell">
    <AppHeader v-if="!bare" />
    <main :class="['app-main', { 'app-main--bare': bare }]">
      <router-view v-slot="{ Component }">
        <transition name="page" mode="out-in">
          <component :is="Component" />
        </transition>
      </router-view>
    </main>
  </div>
</template>

<style scoped>
.app-main {
  min-height: calc(100vh - 68px);
  padding-top: 68px;
}

.app-main--bare {
  min-height: 100vh;
  padding-top: 0;
}

.page-enter-active,
.page-leave-active {
  transition: opacity 0.18s ease, transform 0.18s ease;
}

.page-enter-from {
  opacity: 0;
  transform: translateY(8px);
}

.page-leave-to {
  opacity: 0;
}
</style>
