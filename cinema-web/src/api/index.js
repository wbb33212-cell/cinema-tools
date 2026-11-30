import http from './http'

export const authApi = {
  login: (data) => http.post('/auth/login', data),
  register: (data) => http.post('/auth/register', data),
  me: () => http.get('/auth/me')
}

export const movieApi = {
  list: () => http.get('/movies'),
  detail: (id) => http.get(`/movies/${id}`),
  screenings: (id, date) => http.get(`/movies/${id}/screenings`, { params: { date } })
}

export const orderApi = {
  seatMap: (screeningId) => http.get(`/seat-maps/${screeningId}`),
  create: (data) => http.post('/orders', data),
  my: (params) => http.get('/orders/my', { params }),
  detail: (orderNo) => http.get(`/orders/${orderNo}`),
  cancel: (orderNo) => http.post(`/orders/${orderNo}/cancel`),
  prepay: (orderNo) => http.post(`/payments/${orderNo}/prepay`),
  pay: (data) => http.post('/payments/mock/callback', data),
  refund: (orderNo) => http.post(`/payments/${orderNo}/refund`)
}

export const notificationApi = {
  my: (params) => http.get('/notifications/my', { params }),
  unreadCount: () => http.get('/notifications/unread-count'),
  read: (id) => http.post(`/notifications/${id}/read`),
  readAll: () => http.post('/notifications/read-all')
}

export const adminApi = {
  movies: () => http.get('/admin/movies'),
  createMovie: (data) => http.post('/admin/movies', data),
  updateMovie: (id, data) => http.put(`/admin/movies/${id}`, data),
  halls: () => http.get('/admin/halls'),
  createHall: (data) => http.post('/admin/halls', data),
  screenings: (date) => http.get('/admin/screenings', { params: { date } }),
  createScreening: (data) => http.post('/admin/screenings', data),
  orders: (params) => http.get('/admin/orders', { params }),
  use: (orderNo) => http.post(`/admin/orders/${orderNo}/use`),
  refunds: (status) => http.get('/admin/refunds', { params: { status } }),
  retryRefund: (id) => http.post(`/admin/refunds/${id}/retry`)
}
