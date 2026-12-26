<template>
  <div class="page-wrap">
    <!-- 顶部状态仪式区：5 格冷启动步进条 + 7 天锁定期琥珀状态卡 -->
    <div v-if="profile" class="status-grid">
      <el-card shadow="never" class="cold-card">
        <div class="sc-head">
          <div class="title-cluster">
            <span class="icon-badge is-green" style="width:30px;height:30px;font-size:14px;">
              <el-icon><Calendar /></el-icon>
            </span>
            <strong>5 天冷启动观察期</strong>
          </div>
          <span class="sc-count tabular">
            {{ Math.min(profile.validCheckinDays, profile.coldStartThresholdDays) }} / {{ profile.coldStartThresholdDays }} 天
          </span>
        </div>

        <div class="stepper">
          <template v-for="n in profile.coldStartThresholdDays" :key="n">
            <div class="step-node" :class="{ 'is-done': n <= profile.validCheckinDays }">
              <span class="step-circle tabular">{{ n <= profile.validCheckinDays ? '✓' : n }}</span>
              <span class="step-lbl">D{{ n }}</span>
            </div>
            <div v-if="n < profile.coldStartThresholdDays" class="step-line" :class="{ 'is-done': n < profile.validCheckinDays }"></div>
          </template>
        </div>

        <div class="sc-foot">
          {{ profile.inColdStart ? '再完成 ' + (profile.coldStartThresholdDays - profile.validCheckinDays) + ' 天有效打卡即可激活周期自动校准' : '已完成观察期，近 14 天多规则校准已就绪' }}
        </div>
      </el-card>

      <div class="lock-card" :class="profile.lockedByDietitian ? 'is-locked' : 'is-open'">
        <div class="lock-icon-wrap">
          <el-icon :size="22">
            <Lock v-if="profile.lockedByDietitian" />
            <CircleCheck v-else />
          </el-icon>
        </div>
        <div class="lock-body">
          <div class="lock-title">
            {{ profile.lockedByDietitian ? '营养师人工干预锁定期生效中' : '自动校准权限已开放' }}
          </div>
          <div class="lock-sub">
            {{ profile.lockedByDietitian
              ? `168 小时保护内冻结自动校准覆盖（关节不适保护不受阻断）`
              : `当前无人工干预锁定，可结合近 14 天执行记录动态迭代` }}
          </div>
        </div>
        <div class="lock-metric tabular">
          <template v-if="profile.lockedByDietitian">
            <span class="lm-num">{{ profile.lockRemainingDays }}</span>
            <span class="lm-unit">天剩余</span>
          </template>
          <span v-else class="lm-open">未锁定</span>
        </div>
      </div>
    </div>

    <!-- 时间线主体 -->
    <el-card shadow="never" style="margin-top: 16px;">
      <template #header>
        <div class="head-row">
          <div class="title-cluster">
            <strong>画像演进时间线</strong>
            <el-popover trigger="click" placement="bottom" :width="280">
              <template #reference>
                <button type="button" class="info-icon-btn" aria-label="仲裁规则说明">
                  <el-icon><InfoFilled /></el-icon>
                </button>
              </template>
              <div class="popover-copy">
                <div>校准优先级：<strong>7 天人工干预锁定期</strong> &gt; <strong>5 天冷启动观察期</strong> &gt; <strong>近 14 天多规则校准</strong>。</div>
                <div style="margin-top: 6px;">运动上报关节不适会立即写入安全保护快照，不受锁定期阻断。</div>
              </div>
            </el-popover>
          </div>
          <el-button type="primary" size="small" :loading="calibrating" @click="handleCalibrate">
            触发动态校准
          </el-button>
        </div>
      </template>

      <el-empty v-if="!history.length" description="暂无画像迭代记录，请先在「健康画像与建档」中保存档案" />

      <el-timeline v-else>
        <el-timeline-item
          v-for="item in history"
          :key="item.id"
          :timestamp="formatTime(item.createdAt)"
          :type="triggerColor(item.triggerType)"
          placement="top"
        >
          <el-card shadow="hover">
            <div class="ver-row">
              <div class="ver-title">
                <strong>画像版本 v{{ item.version }}</strong>
                <el-tag size="small" :type="triggerColor(item.triggerType)" effect="plain">
                  {{ triggerLabel(item.triggerType) }}
                </el-tag>
              </div>
              <div class="diff-pills tabular">
                <span class="diff-chip is-diet">
                  饮食
                  <template v-if="item.prevCalorieTarget != null">
                    {{ item.prevCalorieTarget }} → <strong>{{ item.newCalorieTarget }}</strong>
                    <em :class="deltaClass(item.newCalorieTarget - item.prevCalorieTarget)">
                      {{ formatDelta(item.newCalorieTarget - item.prevCalorieTarget) }}
                    </em>
                  </template>
                  <template v-else>
                    <strong>{{ item.newCalorieTarget }} kcal</strong>
                  </template>
                </span>
                <span class="diff-chip is-burn">
                  运动
                  <template v-if="item.prevExerciseBurnTarget != null">
                    {{ item.prevExerciseBurnTarget }} → <strong>{{ item.newExerciseBurnTarget }}</strong>
                    <em :class="deltaClass(item.newExerciseBurnTarget - item.prevExerciseBurnTarget)">
                      {{ formatDelta(item.newExerciseBurnTarget - item.prevExerciseBurnTarget) }}
                    </em>
                  </template>
                  <template v-else>
                    <strong>{{ item.newExerciseBurnTarget }} kcal</strong>
                  </template>
                </span>
              </div>
            </div>
            <p class="reason-text">{{ item.triggerReason }}</p>
          </el-card>
        </el-timeline-item>
      </el-timeline>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'

const history = ref([])
const profile = ref(null)
const calibrating = ref(false)

async function loadData() {
  const [h, p] = await Promise.all([api.getProfileHistory(), api.getProfile()])
  history.value = h || []
  profile.value = p
}

async function handleCalibrate() {
  calibrating.value = true
  try {
    const p = await api.calibrateProfile()
    ElMessage.success(`动态迭代完成，已生成画像 v${p.version}`)
    await loadData()
  } finally {
    calibrating.value = false
  }
}

function formatDelta(diff) {
  if (!diff) return '±0'
  return diff > 0 ? `↑+${diff}` : `↓${diff}`
}

function deltaClass(diff) {
  if (diff > 0) return 'd-up'
  if (diff < 0) return 'd-down'
  return 'd-zero'
}

function triggerLabel(t) {
  return {
    INIT: '初始建档',
    AUTO_CALIBRATION: '执行反馈自动迭代',
    FEEDBACK_UPDATE: '安全/反馈保护更新',
    DIETITIAN_INTERVENTION: '营养师人工干预',
    USER_UPDATE: '用户主动更新'
  }[t] || t
}

function triggerColor(t) {
  return {
    INIT: 'primary',
    AUTO_CALIBRATION: 'success',
    FEEDBACK_UPDATE: 'danger',
    DIETITIAN_INTERVENTION: 'warning'
  }[t] || 'info'
}

function formatTime(dt) {
  return dt ? String(dt).replace('T', ' ').slice(0, 19) : ''
}

onMounted(loadData)
</script>

<style scoped>
.status-grid {
  display: grid;
  grid-template-columns: 1.15fr 1fr;
  gap: 16px;
}
.sc-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}
.sc-count {
  font-size: 14px;
  font-weight: 700;
  color: #1F7A61;
}
.stepper {
  display: flex;
  align-items: center;
  margin: 18px 0 12px;
}
.step-node {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  flex-shrink: 0;
}
.step-circle {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: #EDF1EE;
  color: #7F8F88;
  font-size: 12px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.25s ease;
}
.step-node.is-done .step-circle {
  background: linear-gradient(135deg, #1F7A61, #2E9B7B);
  color: #FFFFFF;
  box-shadow: 0 3px 8px rgba(31, 122, 97, 0.24);
}
.step-lbl {
  font-size: 11px;
  color: #7F8F88;
}
.step-node.is-done .step-lbl {
  color: #1F7A61;
  font-weight: 600;
}
.step-line {
  flex: 1;
  height: 3px;
  margin: 0 6px 18px;
  border-radius: 999px;
  background: #E4EAE6;
}
.step-line.is-done {
  background: #1F7A61;
}
.sc-foot {
  font-size: 12.5px;
  color: var(--app-text-secondary);
}

/* 7 天锁定期卡片 */
.lock-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 20px;
  border-radius: 12px;
  border: 1px solid #E4EAE6;
  transition: transform 0.22s ease, box-shadow 0.22s ease;
}
.lock-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 22px rgba(19, 66, 54, 0.07);
}
.lock-card.is-locked {
  background: linear-gradient(135deg, #FFF7EB 0%, #FFEED6 100%);
  border-color: #F0CFA3;
}
.lock-card.is-open {
  background: linear-gradient(135deg, #F3F9F6 0%, #EAF5F1 100%);
  border-color: #CEE5DD;
}
.lock-icon-wrap {
  width: 46px;
  height: 46px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.lock-card.is-locked .lock-icon-wrap {
  background: rgba(201, 130, 43, 0.16);
  color: #B46F1D;
}
.lock-card.is-open .lock-icon-wrap {
  background: rgba(31, 122, 97, 0.14);
  color: #1F7A61;
}
.lock-body {
  flex: 1;
  min-width: 0;
}
.lock-title {
  font-size: 14.5px;
  font-weight: 700;
  color: #1B2A24;
}
.lock-sub {
  font-size: 12.5px;
  color: #55665F;
  margin-top: 4px;
  line-height: 1.45;
}
.lock-metric {
  text-align: right;
  flex-shrink: 0;
}
.lm-num {
  display: block;
  font-size: 28px;
  font-weight: 700;
  line-height: 1;
  color: #B46F1D;
}
.lm-unit {
  font-size: 11px;
  color: #9A6422;
}
.lm-open {
  font-size: 13px;
  font-weight: 600;
  color: #1F7A61;
}

.head-row {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}
.title-cluster {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}
.ver-row {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}
.ver-title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}
.diff-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.diff-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  padding: 4px 10px;
  border-radius: 999px;
}
.diff-chip.is-diet {
  background: #EAF5F1;
  color: #2E5B4C;
}
.diff-chip.is-burn {
  background: #FFF3EB;
  color: #9C5328;
}
.diff-chip em {
  font-style: normal;
  font-weight: 700;
  margin-left: 2px;
}
.d-up { color: #E87A3E; }
.d-down { color: #1F7A61; }
.d-zero { color: #7F8F88; }
.reason-text {
  margin: 10px 0 0;
  font-size: 13.5px;
  color: #384841;
  line-height: 1.6;
}

@media (max-width: 960px) {
  .status-grid {
    grid-template-columns: 1fr;
  }
}
</style>
