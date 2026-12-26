import axios from 'axios'
import { ElMessage } from 'element-plus'
import { authState, clearAuth } from '../stores/auth'
import router from '../router'

const http = axios.create({
  baseURL: '/api',
  timeout: 25000
})

http.interceptors.request.use((config) => {
  if (authState.token) {
    config.headers.Authorization = `Bearer ${authState.token}`
  }
  return config
})

http.interceptors.response.use(
  (res) => {
    const payload = res.data
    if (payload && payload.code && payload.code !== 200) {
      ElMessage.error(payload.message || '操作失败')
      return Promise.reject(new Error(payload.message))
    }
    return res.config?.returnFullPayload ? payload : payload.data
  },
  (err) => {
    const status = err?.response?.status
    const msg = err?.response?.data?.message || err.message || '网络请求失败'
    if (status === 401) {
      clearAuth()
      router.push('/login')
    }
    if (status === 409) {
      ElMessage.warning(msg)
    } else {
      ElMessage.error(msg)
    }
    return Promise.reject(err)
  }
)

export const api = {
  // Auth
  login: (data) => http.post('/auth/login', data),
  register: (data) => http.post('/auth/register', data),
  me: () => http.get('/auth/me'),

  // Profile & Dynamic Iteration
  getProfile: () => http.get('/profile'),
  upsertProfile: (data) => http.put('/profile', data),
  getProfileHistory: () => http.get('/profile/history'),
  calibrateProfile: () => http.post('/profile/calibrate'),
  getBodyMetrics: () => http.get('/profile/metrics'),
  recordBodyMetric: (data) => http.post('/profile/metrics', data),

  // Joint Plans
  getPlan: (date) => http.get('/plans', { params: date ? { date } : {} }),
  generatePlan: (data) => http.post('/plans/generate', data || {}),
  feedbackDietItem: (itemId, action) => http.post(`/plans/diet-items/${itemId}/feedback`, { action }),
  replaceExerciseItem: (itemId) => http.post(`/plans/exercise-items/${itemId}/replace`),

  // Checkins
  getDailyCheckins: (date) => http.get('/checkins', { params: date ? { date } : {} }),
  recordDietCheckin: (data) => http.post('/checkins/diet', data),
  recordExerciseCheckin: (data) => http.post('/checkins/exercise', data),
  getWeeklySummary: () => http.get('/checkins/weekly-summary'),

  // Resources
  listFoods: (keyword) => http.get('/resources/foods', { params: keyword ? { keyword } : {} }),
  listExercises: (keyword) => http.get('/resources/exercises', { params: keyword ? { keyword } : {} }),

  // Consultations & Dietitian
  listApprovedDietitians: () => http.get('/consultations/dietitians'),
  myConsultations: () => http.get('/consultations/mine'),
  createConsultation: (data) => http.post('/consultations', data),
  dietitianPatients: () => http.get('/dietitian/patients'),
  dietitianPatientDetail: (userId) => http.get(`/dietitian/patients/${userId}/detail`),
  dietitianConsultations: () => http.get('/dietitian/consultations'),
  replyConsultation: (id, data) => http.post(`/dietitian/consultations/${id}/reply`, data),
  interveneUser: (data) => http.post('/dietitian/intervene', data),

  // Admin
  adminStats: () => http.get('/admin/stats'),
  adminAiLogs: (params) => http.get('/admin/ai-logs', { params }),
  adminUsers: () => http.get('/admin/users'),
  toggleUserStatus: (id, status) => http.patch(`/admin/users/${id}/status`, { status }),
  adminDietitians: () => http.get('/admin/dietitians'),
  auditDietitian: (id, data) => http.patch(`/admin/dietitians/${id}/audit`, data),
  adminFoods: (params) => http.get('/admin/foods', { params }),
  saveFood: (data) => http.post('/admin/foods', data),
  deleteFood: (id) => http.delete(`/admin/foods/${id}`, { returnFullPayload: true }),
  adminExercises: (params) => http.get('/admin/exercises', { params }),
  saveExercise: (data) => http.post('/admin/exercises', data),
  deleteExercise: (id) => http.delete(`/admin/exercises/${id}`, { returnFullPayload: true })
}
