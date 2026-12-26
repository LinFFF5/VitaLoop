<template>
  <div class="page-wrap">
    <div class="top-bar">
      <div class="bar-left">
        <el-button plain size="small" @click="$router.push('/dietitian/patients')">← 返回列表</el-button>
        <strong v-if="detail" class="patient-name">{{ detail.nickname }}</strong>
        <el-tag v-if="detail?.profile" size="small" type="info" effect="plain">v{{ detail.profile.version }}</el-tag>
        <el-tag v-if="detail?.lockedByDietitian" size="small" type="warning" effect="plain">
          锁定期剩余 {{ detail.lockRemainingDays }} 天
        </el-tag>
      </div>
      <el-button v-if="detail?.profile" type="primary" size="small" @click="openIntervene">
        人工干预微调
      </el-button>
    </div>

    <el-alert
      v-if="detail?.profile?.extremeRiskFlag && detail?.profile?.medicalWarnings?.length"
      type="error"
      show-icon
      :closable="false"
      title="极端体征医疗边界提醒"
      style="margin-bottom: 14px;"
    >
      <template #default>
        <div v-for="(w, idx) in detail.profile.medicalWarnings" :key="idx" style="font-size: 13px;">{{ w }}</div>
      </template>
    </el-alert>

    <template v-if="detail">
      <!-- 基础画像与禁忌 -->
      <el-card shadow="never" style="margin-bottom: 16px;">
        <template #header><span class="head-title">健康画像与安全约束</span></template>
        <el-descriptions :column="descColumns" border size="small">
          <el-descriptions-item label="目标">{{ goalLabel(detail.profile?.goalType) }}</el-descriptions-item>
          <el-descriptions-item label="BMI">
            <span class="tabular">{{ detail.profile?.bmi }}</span>（{{ detail.profile?.bmiLevel }}）
          </el-descriptions-item>
          <el-descriptions-item label="BMR / TDEE">
            <span class="tabular">{{ detail.profile?.bmr }} / {{ detail.profile?.tdee }} kcal</span>
          </el-descriptions-item>
          <el-descriptions-item label="饮食目标">
            <span class="tabular">{{ detail.profile?.dailyCalorieTarget }} kcal</span>
          </el-descriptions-item>
          <el-descriptions-item label="运动目标">
            <span class="tabular">{{ detail.profile?.dailyExerciseBurnTarget }} kcal</span>
          </el-descriptions-item>
          <el-descriptions-item label="宏量配比">
            <span class="tabular">碳 {{ detail.profile?.carbRatio }}% / 蛋 {{ detail.profile?.proteinRatio }}% / 脂 {{ detail.profile?.fatRatio }}%</span>
          </el-descriptions-item>
          <el-descriptions-item label="过敏忌口">
            {{ detail.profile?.allergens?.join('、') || '无' }}
          </el-descriptions-item>
          <el-descriptions-item label="关节禁忌">
            {{ detail.profile?.jointRestrictions?.join('、') || '无' }}
          </el-descriptions-item>
        </el-descriptions>
      </el-card>

      <!-- 双趋势图 -->
      <el-row :gutter="16" style="margin-bottom: 16px;">
        <el-col :xs="24" :lg="14" class="col-gap">
          <el-card shadow="never">
            <template #header><span class="head-title">近 7 天能量净平衡趋势</span></template>
            <div ref="energyChartRef" style="height: 280px;"></div>
          </el-card>
        </el-col>
        <el-col :xs="24" :lg="10">
          <el-card shadow="never">
            <template #header><span class="head-title">体重变化趋势</span></template>
            <div ref="weightChartRef" style="height: 280px;"></div>
          </el-card>
        </el-col>
      </el-row>

      <!-- 体征与演进快照 -->
      <el-row :gutter="16">
        <el-col :xs="24" :lg="11" class="col-gap">
          <el-card shadow="never">
            <template #header><span class="head-title">体征记录</span></template>
            <div class="table-scroll">
              <el-table :data="detail.bodyMetrics || []" size="small" stripe max-height="360">
                <el-table-column prop="recordDate" label="日期" width="108" />
                <el-table-column prop="weightKg" label="体重(kg)" width="88" />
                <el-table-column prop="waistCm" label="腰围(cm)" width="88" />
                <el-table-column label="空腹血糖(mmol/L)">
                  <template #default="{ row }">{{ row.fastingGlucose ?? '-' }}</template>
                </el-table-column>
              </el-table>
            </div>
          </el-card>
        </el-col>
        <el-col :xs="24" :lg="13">
          <el-card shadow="never">
            <template #header><span class="head-title">画像演进快照</span></template>
            <el-empty v-if="!(detail.history?.length)" description="暂无演进记录" />
            <el-timeline v-else>
              <el-timeline-item
                v-for="h in detail.history"
                :key="h.id"
                :timestamp="formatTime(h.createdAt)"
                :type="triggerColor(h.triggerType)"
              >
                <div class="hist-head">
                  <strong>v{{ h.version }}</strong>
                  <el-tag size="small" :type="triggerColor(h.triggerType)" effect="plain" style="margin-left: 6px;">
                    {{ triggerLabel(h.triggerType) }}
                  </el-tag>
                  <span class="hist-diff tabular">
                    饮食 {{ h.newCalorieTarget }} / 运动 {{ h.newExerciseBurnTarget }} kcal
                  </span>
                </div>
                <div class="hist-reason">{{ h.triggerReason }}</div>
              </el-timeline-item>
            </el-timeline>
          </el-card>
        </el-col>
      </el-row>
    </template>

    <el-dialog v-model="interveneDialog" title="营养师人工干预微调" width="92%" style="max-width: 480px;">
      <el-form :model="interveneForm" label-width="125px">
        <el-form-item label="目标学员">{{ detail?.nickname }}</el-form-item>
        <el-form-item label="饮食目标(kcal)">
          <div>
            <el-input-number v-model="interveneForm.dailyCalorieTarget" :min="interveneForm.bmr || 900" :max="4000" :step="50" />
            <div class="bmr-hint tabular">不得低于当前 BMR：{{ interveneForm.bmr }} kcal</div>
          </div>
        </el-form-item>
        <el-form-item label="运动消耗(kcal)">
          <el-input-number v-model="interveneForm.dailyExerciseBurnTarget" :min="100" :max="800" :step="20" />
        </el-form-item>
        <el-form-item label="碳/蛋/脂(%)">
          <div style="display:flex;gap:6px;flex-wrap:wrap;">
            <el-input-number v-model="interveneForm.carbRatio" :min="10" :max="70" controls-position="right" style="width:82px" />
            <el-input-number v-model="interveneForm.proteinRatio" :min="10" :max="60" controls-position="right" style="width:82px" />
            <el-input-number v-model="interveneForm.fatRatio" :min="10" :max="50" controls-position="right" style="width:82px" />
          </div>
        </el-form-item>
        <el-form-item label="干预说明">
          <el-input v-model="interveneForm.reason" type="textarea" :rows="3" placeholder="下发后将开启 7 天保护锁定期" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="interveneDialog = false">取消</el-button>
        <el-button type="primary" @click="submitIntervene">确认下发干预</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { api } from '../../api'

const route = useRoute()
const detail = ref(null)
const interveneDialog = ref(false)
const energyChartRef = ref(null)
const weightChartRef = ref(null)
let energyChart = null
let weightChart = null

const winWidth = ref(window.innerWidth)
const descColumns = computed(() => (winWidth.value <= 640 ? 1 : winWidth.value <= 1024 ? 2 : 4))

const interveneForm = reactive({
  userId: null,
  bmr: 900,
  dailyCalorieTarget: 1800,
  dailyExerciseBurnTarget: 300,
  carbRatio: 40,
  proteinRatio: 35,
  fatRatio: 25,
  reason: ''
})

async function loadDetail() {
  detail.value = await api.dietitianPatientDetail(route.params.userId)
  await nextTick()
  renderCharts()
}

function renderCharts() {
  const s = detail.value?.weeklySummary
  const metrics = detail.value?.bodyMetrics || []
  if (energyChartRef.value && s?.dailyPoints) {
    if (!energyChart) energyChart = echarts.init(energyChartRef.value)
    const targetDiet = s.dailyPoints.find((p) => p.targetDietCalories)?.targetDietCalories
    const maxDataVal = Math.max(
      ...s.dailyPoints.map((p) => Math.max(p.intakeCalories || 0, p.burnCalories || 0, p.netCalories || 0)),
      targetDiet || 0
    )
    const yMax = Math.ceil((maxDataVal * 1.12) / 100) * 100
    energyChart.setOption({
      tooltip: { trigger: 'axis' },
      legend: { data: ['饮食摄入', '运动消耗', '净热量'], textStyle: { color: '#5B6B64' } },
      grid: { left: 52, right: 20, top: 36, bottom: 28 },
      xAxis: { type: 'category', data: s.dailyPoints.map((p) => String(p.date).slice(5)) },
      yAxis: { type: 'value', name: 'kcal', max: yMax > 0 ? yMax : undefined },
      series: [
        { name: '饮食摄入', type: 'bar', data: s.dailyPoints.map((p) => p.intakeCalories), itemStyle: { color: '#5B8BA6', borderRadius: [4, 4, 0, 0] } },
        { name: '运动消耗', type: 'bar', data: s.dailyPoints.map((p) => p.burnCalories), itemStyle: { color: '#3B8768', borderRadius: [4, 4, 0, 0] } },
        {
          name: '净热量',
          type: 'line',
          smooth: true,
          data: s.dailyPoints.map((p) => p.netCalories),
          itemStyle: { color: '#C49246' },
          markLine: targetDiet
            ? {
                symbol: 'none',
                lineStyle: { type: 'dashed', color: '#2F7D63', width: 1.5 },
                label: { formatter: `每日目标 ${targetDiet}`, color: '#2F7D63', position: 'insideEndTop' },
                data: [{ yAxis: targetDiet }]
              }
            : undefined
        }
      ]
    })
  }
  if (weightChartRef.value) {
    if (!weightChart) weightChart = echarts.init(weightChartRef.value)
    weightChart.setOption({
      tooltip: { trigger: 'axis' },
      grid: { left: 44, right: 20, top: 30, bottom: 28 },
      xAxis: { type: 'category', data: metrics.map((m) => String(m.recordDate).slice(5)) },
      yAxis: { type: 'value', scale: true, name: 'kg' },
      series: [
        { name: '体重', type: 'line', smooth: true, data: metrics.map((m) => Number(m.weightKg)), itemStyle: { color: '#2F7D63' }, areaStyle: { color: 'rgba(47,125,99,0.08)' } }
      ]
    })
  }
}

function openIntervene() {
  const p = detail.value.profile
  Object.assign(interveneForm, {
    userId: detail.value.userId,
    bmr: p.bmr || 900,
    dailyCalorieTarget: p.dailyCalorieTarget,
    dailyExerciseBurnTarget: p.dailyExerciseBurnTarget,
    carbRatio: p.carbRatio,
    proteinRatio: p.proteinRatio,
    fatRatio: p.fatRatio,
    reason: ''
  })
  interveneDialog.value = true
}

async function submitIntervene() {
  await api.interveneUser(interveneForm)
  interveneDialog.value = false
  ElMessage.success('已下发营养师干预并开启 7 天保护锁定期')
  await loadDetail()
}

function handleResize() {
  winWidth.value = window.innerWidth
  energyChart?.resize()
  weightChart?.resize()
}

function goalLabel(g) {
  return { FAT_LOSS: '减脂', MUSCLE_GAIN: '增肌', BLOOD_SUGAR_CONTROL: '控糖', BALANCED: '均衡' }[g] || g
}
function triggerLabel(t) {
  return {
    INIT: '初始建档',
    AUTO_CALIBRATION: '自动校准',
    FEEDBACK_UPDATE: '安全/反馈保护',
    DIETITIAN_INTERVENTION: '人工干预',
    USER_UPDATE: '主动更新'
  }[t] || t
}
function triggerColor(t) {
  return {
    INIT: 'info',
    AUTO_CALIBRATION: 'success',
    FEEDBACK_UPDATE: 'danger',
    DIETITIAN_INTERVENTION: 'warning'
  }[t] || 'info'
}
function formatTime(dt) {
  return dt ? String(dt).replace('T', ' ').slice(0, 16) : ''
}

onMounted(() => {
  loadDetail()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  energyChart?.dispose()
  weightChart?.dispose()
})
</script>

<style scoped>
.top-bar {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  margin-bottom: 14px;
}
.bar-left {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}
.patient-name {
  font-size: 16px;
  color: var(--app-text);
}
.head-title {
  font-weight: 600;
  font-size: 14.5px;
}
.col-gap {
  margin-bottom: 0;
}
.hist-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  font-size: 13px;
}
.hist-diff {
  color: #2F7D63;
  font-size: 12px;
  margin-left: 8px;
}
.hist-reason {
  font-size: 12.5px;
  color: var(--app-text-secondary);
  margin-top: 4px;
  line-height: 1.5;
}
.bmr-hint {
  font-size: 12px;
  color: var(--app-text-muted);
  margin-top: 4px;
}
@media (max-width: 1200px) {
  .col-gap {
    margin-bottom: 14px;
  }
}
</style>
