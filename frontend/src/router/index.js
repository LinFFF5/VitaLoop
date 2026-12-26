import { createRouter, createWebHistory } from 'vue-router'
import { authState } from '../stores/auth'

function homeByRole(role) {
  if (role === 'ADMIN') return '/admin/audit'
  if (role === 'DIETITIAN') return '/dietitian/patients'
  return '/profile'
}

const routes = [
  {
    path: '/login',
    component: () => import('../views/LoginView.vue')
  },
  {
    path: '/',
    component: () => import('../views/MainLayout.vue'),
    meta: { requiresAuth: true },
    children: [
      { path: '', redirect: () => homeByRole(authState.user?.role) },

      // 普通用户端
      { path: 'profile', component: () => import('../views/ProfileDashboardView.vue'), meta: { roles: ['USER'] } },
      { path: 'plans', component: () => import('../views/JointPlanView.vue'), meta: { roles: ['USER'] } },
      { path: 'checkins', component: () => import('../views/CheckinTrendView.vue'), meta: { roles: ['USER'] } },
      { path: 'timeline', component: () => import('../views/IterationTimelineView.vue'), meta: { roles: ['USER'] } },
      { path: 'consultations', component: () => import('../views/ConsultationView.vue'), meta: { roles: ['USER'] } },

      // 营养师端（独立子路由）
      { path: 'dietitian', redirect: '/dietitian/patients' },
      {
        path: 'dietitian/patients',
        component: () => import('../views/dietitian/DietitianPatientsView.vue'),
        meta: { roles: ['DIETITIAN', 'ADMIN'] }
      },
      {
        path: 'dietitian/patients/:userId',
        component: () => import('../views/dietitian/DietitianPatientDetailView.vue'),
        meta: { roles: ['DIETITIAN', 'ADMIN'] }
      },
      {
        path: 'dietitian/consultations',
        component: () => import('../views/dietitian/DietitianConsultationsView.vue'),
        meta: { roles: ['DIETITIAN', 'ADMIN'] }
      },
      {
        path: 'dietitian/interventions',
        component: () => import('../views/dietitian/DietitianInterventionsView.vue'),
        meta: { roles: ['DIETITIAN', 'ADMIN'] }
      },

      // 管理员端（独立子路由）
      { path: 'admin', redirect: '/admin/audit' },
      {
        path: 'admin/audit',
        component: () => import('../views/admin/AdminAuditView.vue'),
        meta: { roles: ['ADMIN'] }
      },
      {
        path: 'admin/accounts',
        component: () => import('../views/admin/AdminAccountsView.vue'),
        meta: { roles: ['ADMIN'] }
      },
      {
        path: 'admin/foods',
        component: () => import('../views/admin/AdminFoodsView.vue'),
        meta: { roles: ['ADMIN'] }
      },
      {
        path: 'admin/exercises',
        component: () => import('../views/admin/AdminExercisesView.vue'),
        meta: { roles: ['ADMIN'] }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  if (to.meta.requiresAuth && !authState.token) {
    return '/login'
  }
  const role = authState.user?.role
  if (to.path === '/login' && authState.token) {
    return homeByRole(role)
  }
  if (to.meta.roles && authState.token && !to.meta.roles.includes(role)) {
    return homeByRole(role)
  }
  return true
})

export default router
