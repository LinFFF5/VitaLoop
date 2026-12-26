<template>
  <el-container class="layout-root">
    <!-- PC 浅色侧边栏 -->
    <el-aside width="220px" class="sidebar">
      <div class="logo-box">
        <div class="logo-mark">动</div>
        <div>
          <div class="logo-title">动食健康画像</div>
          <div class="logo-sub">个性化运动饮食管理</div>
        </div>
      </div>

      <el-menu
        :default-active="activeMenu"
        router
        class="side-menu"
      >
        <template v-if="role === 'USER'">
          <el-menu-item index="/profile">
            <el-icon><DataAnalysis /></el-icon>
            <span>健康画像与建档</span>
          </el-menu-item>
          <el-menu-item index="/plans">
            <el-icon><MagicStick /></el-icon>
            <span>运动饮食方案</span>
          </el-menu-item>
          <el-menu-item index="/checkins">
            <el-icon><Calendar /></el-icon>
            <span>双打卡与趋势</span>
          </el-menu-item>
          <el-menu-item index="/timeline">
            <el-icon><Histogram /></el-icon>
            <span>画像迭代时间线</span>
          </el-menu-item>
          <el-menu-item index="/consultations">
            <el-icon><ChatDotRound /></el-icon>
            <span>营养师咨询</span>
          </el-menu-item>
        </template>

        <template v-if="role === 'DIETITIAN'">
          <el-menu-item index="/dietitian/patients">
            <el-icon><Warning /></el-icon>
            <span>学员监测与预警</span>
          </el-menu-item>
          <el-menu-item index="/dietitian/consultations">
            <el-icon><ChatDotRound /></el-icon>
            <span>学员咨询处理</span>
          </el-menu-item>
          <el-menu-item index="/dietitian/interventions">
            <el-icon><Lock /></el-icon>
            <span>干预与锁定记录</span>
          </el-menu-item>
        </template>

        <template v-if="role === 'ADMIN'">
          <el-menu-item index="/admin/audit">
            <el-icon><Monitor /></el-icon>
            <span>AI 监控与审计日志</span>
          </el-menu-item>
          <el-menu-item index="/admin/accounts">
            <el-icon><UserFilled /></el-icon>
            <span>营养师审核与账号</span>
          </el-menu-item>
          <el-menu-item index="/admin/foods">
            <el-icon><Bowl /></el-icon>
            <span>食物营养库管理</span>
          </el-menu-item>
          <el-menu-item index="/admin/exercises">
            <el-icon><Bicycle /></el-icon>
            <span>运动 MET 库管理</span>
          </el-menu-item>
        </template>
      </el-menu>
    </el-aside>

    <!-- 移动端浅色抽屉导航 -->
    <el-drawer
      v-model="drawerVisible"
      direction="ltr"
      :with-header="false"
      size="220px"
      class="mobile-drawer"
    >
      <div class="drawer-inner">
        <div class="logo-box">
          <div class="logo-mark">动</div>
          <div>
            <div class="logo-title">动食健康画像</div>
            <div class="logo-sub">个性化运动饮食管理</div>
          </div>
        </div>
        <el-menu
          :default-active="activeMenu"
          router
          class="side-menu"
          @select="drawerVisible = false"
        >
          <template v-if="role === 'USER'">
            <el-menu-item index="/profile">
              <el-icon><DataAnalysis /></el-icon>
              <span>健康画像与建档</span>
            </el-menu-item>
            <el-menu-item index="/plans">
              <el-icon><MagicStick /></el-icon>
              <span>运动饮食方案</span>
            </el-menu-item>
            <el-menu-item index="/checkins">
              <el-icon><Calendar /></el-icon>
              <span>双打卡与趋势</span>
            </el-menu-item>
            <el-menu-item index="/timeline">
              <el-icon><Histogram /></el-icon>
              <span>画像迭代时间线</span>
            </el-menu-item>
            <el-menu-item index="/consultations">
              <el-icon><ChatDotRound /></el-icon>
              <span>营养师咨询</span>
            </el-menu-item>
          </template>
          <template v-if="role === 'DIETITIAN'">
            <el-menu-item index="/dietitian/patients">
              <el-icon><Warning /></el-icon>
              <span>学员监测与预警</span>
            </el-menu-item>
            <el-menu-item index="/dietitian/consultations">
              <el-icon><ChatDotRound /></el-icon>
              <span>学员咨询处理</span>
            </el-menu-item>
            <el-menu-item index="/dietitian/interventions">
              <el-icon><Lock /></el-icon>
              <span>干预与锁定记录</span>
            </el-menu-item>
          </template>
          <template v-if="role === 'ADMIN'">
            <el-menu-item index="/admin/audit">
              <el-icon><Monitor /></el-icon>
              <span>AI 监控与审计日志</span>
            </el-menu-item>
            <el-menu-item index="/admin/accounts">
              <el-icon><UserFilled /></el-icon>
              <span>营养师审核与账号</span>
            </el-menu-item>
            <el-menu-item index="/admin/foods">
              <el-icon><Bowl /></el-icon>
              <span>食物营养库管理</span>
            </el-menu-item>
            <el-menu-item index="/admin/exercises">
              <el-icon><Bicycle /></el-icon>
              <span>运动 MET 库管理</span>
            </el-menu-item>
          </template>
        </el-menu>
      </div>
    </el-drawer>

    <el-container class="content-shell">
      <el-header class="top-header">
        <div class="header-left">
          <el-button
            class="mobile-menu-btn"
            text
            aria-label="打开菜单"
            @click="drawerVisible = true"
          >
            <el-icon :size="20"><Menu /></el-icon>
          </el-button>
          <div class="header-title">
            <span class="title-full">{{ pageTitle }}</span>
            <span class="title-short">动食健康画像</span>
          </div>
        </div>
        <div class="header-user">
          <el-tag :type="roleTagType" effect="light" size="small">{{ roleLabel }}</el-tag>
          <span class="nickname">{{ authState.user?.nickname }}</span>
          <el-button size="small" plain @click="handleLogout">退出</el-button>
        </div>
      </el-header>

      <el-main class="main-content">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { authState, clearAuth } from '../stores/auth'

const route = useRoute()
const router = useRouter()
const drawerVisible = ref(false)

const role = computed(() => authState.user?.role || 'USER')

const activeMenu = computed(() => {
  if (route.path.startsWith('/dietitian/patients/')) {
    return '/dietitian/patients'
  }
  return route.path
})

const pageTitle = computed(() => {
  const map = {
    '/profile': '健康画像与建档',
    '/plans': '运动饮食联合方案',
    '/checkins': '双打卡与反馈趋势',
    '/timeline': '画像迭代时间线',
    '/consultations': '营养师在线咨询',
    '/dietitian/patients': '学员监测与预警',
    '/dietitian/consultations': '学员咨询处理',
    '/dietitian/interventions': '干预与锁定记录',
    '/admin/audit': 'AI 监控与审计日志',
    '/admin/accounts': '营养师审核与账号',
    '/admin/foods': '食物营养库管理',
    '/admin/exercises': '运动 MET 库管理'
  }
  if (route.path.startsWith('/dietitian/patients/')) return '学员详情与趋势'
  return map[route.path] || '动食健康画像'
})

const roleLabel = computed(() => {
  if (role.value === 'ADMIN') return '管理员'
  if (role.value === 'DIETITIAN') return '营养师'
  return '普通用户'
})
const roleTagType = computed(() => {
  if (role.value === 'ADMIN') return 'warning'
  if (role.value === 'DIETITIAN') return 'success'
  return 'info'
})

function handleLogout() {
  clearAuth()
  router.push('/login')
}
</script>

<style scoped>
.layout-root {
  height: 100vh;
  overflow: hidden;
  background: var(--app-bg);
}
.sidebar {
  background: var(--app-sidebar-bg);
  border-right: 1px solid var(--app-border);
  display: flex;
  flex-direction: column;
}
.drawer-inner {
  background: var(--app-sidebar-bg);
  min-height: 100%;
  display: flex;
  flex-direction: column;
}
.logo-box {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 18px 16px 16px;
  border-bottom: 1px solid var(--app-border);
}
.logo-mark {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: linear-gradient(135deg, #134236, #2E9B7B);
  color: #FFFFFF;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
  font-weight: 700;
  flex-shrink: 0;
  box-shadow: 0 3px 8px rgba(31, 122, 97, 0.22);
}
.logo-title {
  font-size: 16px;
  font-weight: 700;
  color: #1F2D27;
  line-height: 1.25;
}
.logo-sub {
  font-size: 11px;
  color: #84938C;
  margin-top: 2px;
}
.side-menu {
  border-right: none;
  background: transparent;
  padding: 10px 8px;
  flex: 1;
}
.side-menu :deep(.el-menu-item) {
  height: 42px;
  line-height: 42px;
  margin-bottom: 4px;
  border-radius: 8px;
  color: #465750;
  font-size: 14px;
}
.side-menu :deep(.el-menu-item:hover) {
  background: #F1F6F3;
  color: #1F2D27;
}
.side-menu :deep(.el-menu-item.is-active) {
  background: #EAF5F1;
  color: #1F7A61;
  font-weight: 600;
}
.side-menu :deep(.el-icon) {
  font-size: 16px;
}
.content-shell {
  min-width: 0;
  background:
    radial-gradient(ellipse 64% 38% at 14% 0%, rgba(46, 155, 123, 0.10), transparent 62%),
    radial-gradient(ellipse 46% 32% at 92% 4%, rgba(232, 122, 62, 0.08), transparent 58%),
    var(--app-bg);
}
.top-header {
  height: 58px;
  background: #FFFFFF;
  border-bottom: 1px solid var(--app-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 22px;
  gap: 8px;
}
.header-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}
.mobile-menu-btn {
  display: none;
  min-width: 40px;
  min-height: 40px;
  padding: 0;
  color: #3B4A43;
}
.header-title {
  font-size: 15px;
  font-weight: 600;
  color: #1F2D27;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.title-short {
  display: none;
}
.header-user {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}
.nickname {
  font-size: 13.5px;
  color: #3B4A43;
  font-weight: 500;
}
.main-content {
  padding: 20px 24px;
  overflow-y: auto;
  overflow-x: hidden;
}

:deep(.mobile-drawer .el-drawer__body) {
  padding: 0;
  background: var(--app-sidebar-bg);
}

@media (max-width: 768px) {
  .sidebar {
    display: none;
  }
  .mobile-menu-btn {
    display: inline-flex;
  }
  .top-header {
    padding: 0 12px;
    height: 54px;
  }
  .title-full {
    display: none;
  }
  .title-short {
    display: inline;
  }
  .nickname {
    display: none;
  }
  .main-content {
    padding: 12px;
  }
}
</style>
