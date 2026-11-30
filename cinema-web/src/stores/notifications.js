import { ref } from 'vue'
import { notificationApi } from '../api'
import { authState } from './auth'

export const unreadCount = ref(0)

export async function refreshUnread() {
  if (!authState.token) {
    unreadCount.value = 0
    return
  }
  try {
    unreadCount.value = await notificationApi.unreadCount()
  } catch {
    unreadCount.value = 0
  }
}
