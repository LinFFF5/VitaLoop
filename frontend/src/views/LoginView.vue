<template>
  <div class="login-split">
    <!-- 左侧深森林绿渐变品牌面板 -->
    <section class="brand-pane">
      <div class="decor-arc arc-1"></div>
      <div class="decor-arc arc-2"></div>
      <div class="brand-inner">
        <div class="brand-header">
          <div class="brand-logo">动</div>
          <div>
            <h1>动食健康画像</h1>
            <p class="brand-sub">个性化运动饮食与动态反馈管理</p>
          </div>
        </div>

        <div class="hero-copy">
          <h2>科学测算每一餐，<br />稳步追踪每一次突破</h2>
          <p>将代谢基线、过敏与关节禁忌、执行反馈和专业营养干预融入同一闭环，让方案随你的身体变化持续进化。</p>
        </div>

        <div class="feature-cards">
          <div class="glass-card">
            <div class="glass-icon">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
                <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
                <path d="m9 12 2 2 4-4" />
              </svg>
            </div>
            <div>
              <div class="glass-title">前置硬过滤 · 安全零越界</div>
              <div class="glass-desc">过敏原与关节运动禁忌精确剔除，守住健康底线</div>
            </div>
          </div>

          <div class="glass-card">
            <div class="glass-icon">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
                <path d="M3 3v18h18" />
                <path d="m7 14 4-4 3 3 5-6" />
              </svg>
            </div>
            <div>
              <div class="glass-title">热量二次校验 · 真实可核验</div>
              <div class="glass-desc">模型编排后按标准营养库与 MET 公式确定性重算</div>
            </div>
          </div>

          <div class="glass-card">
            <div class="glass-icon accent-icon">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
                <rect x="3" y="11" width="18" height="10" rx="2" />
                <path d="M7 11V7a5 5 0 0 1 10 0v4" />
              </svg>
            </div>
            <div>
              <div class="glass-title">动态反馈与 7 天人工锁定期</div>
              <div class="glass-desc">5 天冷启动护航，营养师干预后冻结自动覆盖</div>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- 右侧纯白登录/注册区 -->
    <section class="form-pane">
      <div class="form-card">
        <div class="form-head">
          <h3>欢迎回来</h3>
          <p>登录以查看今日运动饮食方案与健康趋势</p>
        </div>

        <el-tabs v-model="activeTab" stretch>
          <el-tab-pane label="账号登录" name="login">
            <el-form :model="loginForm" label-position="top" @submit.prevent="handleLogin">
              <el-form-item label="用户名">
                <el-input v-model="loginForm.username" placeholder="请输入用户名" prefix-icon="User" size="large" />
              </el-form-item>
              <el-form-item label="密码">
                <el-input v-model="loginForm.password" type="password" show-password placeholder="请输入密码" prefix-icon="Lock" size="large" />
              </el-form-item>
              <el-button type="primary" :loading="loading" size="large" class="submit-btn" @click="handleLogin">
                立即登录
              </el-button>
            </el-form>

            <div class="demo-box">
              <div class="demo-title">快捷体验账号（默认密码 123456）</div>
              <div class="demo-grid">
                <button type="button" class="demo-pill" @click="quickLogin('user1')">
                  <span class="role-dot dot-green">张</span>
                  <span class="pill-text">
                    <strong>减脂学员</strong>
                    <small>user1</small>
                  </span>
                </button>
                <button type="button" class="demo-pill" @click="quickLogin('user2')">
                  <span class="role-dot dot-blue">李</span>
                  <span class="pill-text">
                    <strong>控糖学员</strong>
                    <small>user2</small>
                  </span>
                </button>
                <button type="button" class="demo-pill" @click="quickLogin('dietitian1')">
                  <span class="role-dot dot-orange">林</span>
                  <span class="pill-text">
                    <strong>认证营养师</strong>
                    <small>dietitian1</small>
                  </span>
                </button>
                <button type="button" class="demo-pill" @click="quickLogin('admin')">
                  <span class="role-dot dot-slate">管</span>
                  <span class="pill-text">
                    <strong>系统管理员</strong>
                    <small>admin</small>
                  </span>
                </button>
              </div>
            </div>
          </el-tab-pane>

          <el-tab-pane label="新用户注册" name="register">
            <el-form :model="regForm" label-position="top">
              <el-form-item label="用户名（3~30位）">
                <el-input v-model="regForm.username" placeholder="例如 student01" />
              </el-form-item>
              <el-form-item label="昵称/姓名">
                <el-input v-model="regForm.nickname" placeholder="请输入显示名称" />
              </el-form-item>
              <el-form-item label="密码（至少6位）">
                <el-input v-model="regForm.password" type="password" show-password placeholder="至少6位" />
              </el-form-item>
              <el-form-item label="注册身份">
                <el-radio-group v-model="regForm.role">
                  <el-radio value="USER">普通用户</el-radio>
                  <el-radio value="DIETITIAN">营养师（需审核）</el-radio>
                </el-radio-group>
              </el-form-item>
              <template v-if="regForm.role === 'DIETITIAN'">
                <el-form-item label="执业资质编号">
                  <el-input v-model="regForm.certNo" placeholder="例如 RD-2026-0001" />
                </el-form-item>
                <el-form-item label="擅长方向">
                  <el-input v-model="regForm.specialty" placeholder="例如 科学减脂、控糖饮食、运动营养" />
                </el-form-item>
              </template>
              <el-button type="primary" :loading="loading" size="large" class="submit-btn" @click="handleRegister">
                注册并登录
              </el-button>
            </el-form>
          </el-tab-pane>
        </el-tabs>
      </div>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import { api } from '../api'
import { setAuth } from '../stores/auth'

const router = useRouter()
const activeTab = ref('login')
const loading = ref(false)

const loginForm = reactive({ username: 'user1', password: '' })
const regForm = reactive({
  username: '',
  nickname: '',
  password: '',
  role: 'USER',
  certNo: '',
  specialty: ''
})

function redirectByRole(role) {
  if (role === 'ADMIN') router.push('/admin/audit')
  else if (role === 'DIETITIAN') router.push('/dietitian/patients')
  else router.push('/profile')
}

async function handleLogin() {
  loading.value = true
  try {
    const res = await api.login(loginForm)
    setAuth(res.token, res.user)
    ElMessage.success(`欢迎回来，${res.user.nickname}`)
    redirectByRole(res.user.role)
  } finally {
    loading.value = false
  }
}

function quickLogin(username) {
  loginForm.username = username
  loginForm.password = '123456'
  handleLogin()
}

async function handleRegister() {
  loading.value = true
  try {
    const res = await api.register(regForm)
    setAuth(res.token, res.user)
    ElMessage.success('注册成功')
    redirectByRole(res.user.role)
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-split {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 1.05fr 0.95fr;
  background: #FFFFFF;
}

/* 左侧品牌面板 */
.brand-pane {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 48px 52px;
  color: #FFFFFF;
  background:
    radial-gradient(circle at 84% 16%, rgba(232, 122, 62, 0.22), transparent 36%),
    radial-gradient(circle at 12% 86%, rgba(46, 155, 123, 0.30), transparent 44%),
    linear-gradient(155deg, #134236 0%, #1B6450 58%, #1F7A61 100%);
}
.decor-arc {
  position: absolute;
  border-radius: 50%;
  border: 1px solid rgba(255, 255, 255, 0.10);
  pointer-events: none;
}
.arc-1 {
  width: 460px;
  height: 460px;
  top: -140px;
  right: -130px;
}
.arc-2 {
  width: 340px;
  height: 340px;
  bottom: -110px;
  left: -100px;
}
.brand-inner {
  position: relative;
  z-index: 1;
  width: 100%;
  max-width: 460px;
}
.brand-header {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 34px;
}
.brand-logo {
  width: 46px;
  height: 46px;
  border-radius: 13px;
  background: rgba(255, 255, 255, 0.16);
  border: 1px solid rgba(255, 255, 255, 0.28);
  backdrop-filter: blur(8px);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  font-weight: 700;
  color: #FFFFFF;
}
.brand-header h1 {
  margin: 0;
  font-size: 24px;
  font-weight: 700;
  letter-spacing: 0.5px;
}
.brand-sub {
  margin: 4px 0 0;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.78);
}
.hero-copy h2 {
  font-size: 30px;
  line-height: 1.32;
  font-weight: 700;
  margin: 0 0 12px;
}
.hero-copy p {
  font-size: 14px;
  line-height: 1.65;
  color: rgba(255, 255, 255, 0.80);
  margin: 0 0 28px;
}
.feature-cards {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.glass-card {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 13px 16px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.10);
  border: 1px solid rgba(255, 255, 255, 0.18);
  backdrop-filter: blur(8px);
  transition: transform 0.2s ease, background 0.2s ease;
}
.glass-card:hover {
  transform: translateX(4px);
  background: rgba(255, 255, 255, 0.14);
}
.glass-icon {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: rgba(46, 155, 123, 0.35);
  color: #DDF7EE;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.glass-icon.accent-icon {
  background: rgba(232, 122, 62, 0.30);
  color: #FFE4D4;
}
.glass-title {
  font-size: 14px;
  font-weight: 600;
  color: #FFFFFF;
}
.glass-desc {
  font-size: 12.5px;
  color: rgba(255, 255, 255, 0.76);
  margin-top: 3px;
  line-height: 1.45;
}

/* 右侧表单面板 */
.form-pane {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 32px;
  background:
    radial-gradient(circle at 86% 12%, rgba(232, 122, 62, 0.06), transparent 38%),
    #FFFFFF;
}
.form-card {
  width: 100%;
  max-width: 400px;
}
.form-head {
  margin-bottom: 22px;
}
.form-head h3 {
  margin: 0 0 6px;
  font-size: 24px;
  color: #1B2A24;
}
.form-head p {
  margin: 0;
  font-size: 13.5px;
  color: #62726B;
}
.submit-btn {
  width: 100%;
  margin-top: 4px;
  background: linear-gradient(135deg, #1F7A61 0%, #2E9B7B 100%);
  border: none;
  font-weight: 600;
}
.submit-btn:hover {
  opacity: 0.94;
}
.demo-box {
  margin-top: 24px;
  padding-top: 18px;
  border-top: 1px dashed #DDE4DF;
}
.demo-title {
  font-size: 12px;
  color: #6E7E77;
  margin-bottom: 12px;
  text-align: center;
}
.demo-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 9px;
}
.demo-pill {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 9px 11px;
  border-radius: 10px;
  border: 1px solid #E4EAE6;
  background: #F9FBFA;
  cursor: pointer;
  text-align: left;
  transition: transform 0.16s ease, border-color 0.16s ease, background 0.16s ease, box-shadow 0.16s ease;
}
.demo-pill:hover {
  transform: translateY(-1px);
  border-color: #9CC6B8;
  background: #EAF5F1;
  box-shadow: 0 4px 12px rgba(31, 122, 97, 0.08);
}
.role-dot {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 700;
  flex-shrink: 0;
}
.dot-green { background: #E3F3ED; color: #1F7A61; }
.dot-blue { background: #E7F1F7; color: #3A7CA5; }
.dot-orange { background: #FFF0E6; color: #D96B2F; }
.dot-slate { background: #ECEFEF; color: #51615B; }
.pill-text {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}
.pill-text strong {
  font-size: 12.5px;
  color: #1B2A24;
}
.pill-text small {
  font-size: 11px;
  color: #7F8F88;
}

@media (max-width: 900px) {
  .login-split {
    grid-template-columns: 1fr;
  }
  .brand-pane {
    padding: 28px 20px 24px;
  }
  .brand-header {
    margin-bottom: 16px;
  }
  .hero-copy h2 {
    font-size: 22px;
  }
  .hero-copy p {
    margin-bottom: 14px;
  }
  .feature-cards {
    display: none;
  }
  .form-pane {
    padding: 26px 20px 36px;
  }
}
</style>
