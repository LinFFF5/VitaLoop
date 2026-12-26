<template>
  <div class="page-wrap">
    <el-alert
      v-if="metricWarnings.length"
      type="error"
      show-icon
      :closable="false"
      title="极端体征医疗边界拦截提示"
      style="margin-bottom: 14px;"
    >
      <template #default>
        <div v-for="(w, idx) in metricWarnings" :key="idx" style="font-size: 13px;">{{ w }}</div>
      </template>
    </el-alert>

    <div v-if="summary" class="kpi-grid-4">
      <el-card shadow="never" class="kpi-card">
        <div class="kpi-top">
          <span class="kpi-label">近 7 天日均摄入</span>
          <span class="icon-badge is-blue" style="width:30px;height:30px;font-size:14px;"><el-icon><Bowl /></el-icon></span>
        </div>
        <div class="kpi-val">{{ summary.avgDailyIntake }} <small>kcal</small></div>
      </el-card>
      <el-card shadow="never" class="kpi-card">
        <div class="kpi-top">
          <span class="kpi-label">近 7 天日均运动消耗</span>
          <span class="icon-badge is-orange" style="width:30px;height:30px;font-size:14px;"><el-icon><Bicycle /></el-icon></span>
        </div>
        <div class="kpi-val is-warm">{{ summary.avgDailyBurn }} <small>kcal</small></div>
      </el-card>
      <el-card shadow="never" class="kpi-card">
        <div class="kpi-top">
          <span class="kpi-label">饮食打卡依从率</span>
          <span class="icon-badge is-green" style="width:30px;height:30px;font-size:14px;"><el-icon><CircleCheck /></el-icon></span>
        </div>
        <div class="kpi-val is-green">{{ summary.dietAdherencePercent }}%</div>
      </el-card>
      <el-card shadow="never" class="kpi-card">
        <div class="kpi-top">
          <span class="kpi-label">运动打卡依从率</span>
          <span class="icon-badge is-orange" style="width:30px;height:30px;font-size:14px;"><el-icon><Trophy /></el-icon></span>
        </div>
        <div class="kpi-val is-warm">{{ summary.exerciseAdherencePercent }}%</div>
      </el-card>
    </div>

    <!-- 近 7 天连续打卡圆点条 -->
    <el-card v-if="summary?.dailyPoints?.length" shadow="never" class="streak-card" style="margin-top: 14px;">
      <div class="streak-head">
        <strong>近 7 天打卡连续性</strong>
        <div class="streak-legend">
          <span><i class="dot is-diet"></i>饮食</span>
          <span><i class="dot is-ex"></i>运动</span>
          <span><i class="dot is-none"></i>未打卡</span>
        </div>
      </div>
      <div class="streak-grid">
        <div v-for="pt in summary.dailyPoints" :key="pt.date" class="streak-day">
          <div class="day-label tabular">{{ pt.date.slice(5) }}</div>
          <div class="dot-pair">
            <span class="dot" :class="pt.intakeCalories > 0 ? 'is-diet' : 'is-none'" :title="`饮食: ${pt.intakeCalories} kcal`"></span>
            <span class="dot" :class="pt.burnCalories > 0 ? 'is-ex' : 'is-none'" :title="`运动: ${pt.burnCalories} kcal`"></span>
          </div>
        </div>
      </div>
    </el-card>

    <el-row :gutter="18" style="margin-top: 16px;">
      <el-col :xs="24" :lg="14" class="col-gap">
        <el-card shadow="never">
          <template #header>
            <div class="head-row">
              <span>近 7 天能量净平衡趋势（摄入 / 消耗 / 目标）</span>
              <a class="subtle-link" @click="$router.push('/timeline')">前往校准 →</a>
            </div>
          </template>
          <div ref="energyChartRef" style="height: 300px;"></div>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="10">
        <el-card shadow="never">
          <template #header><span style="font-weight: 600;">体重变化趋势与身体指标记录</span></template>
          <div ref="weightChartRef" style="height: 205px;"></div>
          <el-form :model="metricForm" size="small" class="metric-form">
            <div class="metric-grid">
              <el-form-item label="体重(kg)">
                <el-input-number v-model="metricForm.weightKg" :min="35" :max="200" :step="0.2" controls-position="right" style="width: 100%;" />
              </el-form-item>
              <el-form-item label="腰围(cm)">
                <el-input-number v-model="metricForm.waistCm" :min="45" :max="160" :step="0.5" controls-position="right" style="width: 100%;" />
              </el-form-item>
              <el-form-item label="空腹血糖">
                <el-input-number v-model="metricForm.fastingGlucose" :min="1.0" :max="30.0" :step="0.1" :precision="1" controls-position="right" placeholder="mmol/L" style="width: 100%;" />
              </el-form-item>
              <el-form-item class="metric-btn-item">
                <el-button type="primary" style="width: 100%;" @click="saveMetric">记录指标</el-button>
              </el-form-item>
            </div>
          </el-form>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="18" style="margin-top: 16px;">
      <!-- 饮食自由打卡 -->
      <el-col :xs="24" :lg="12" class="col-gap">
        <el-card shadow="never">
          <template #header>
            <div class="head-row">
              <span>今日饮食执行记录</span>
              <el-button type="primary" size="small" @click="dietDialog = true">+ 新增饮食打卡</el-button>
            </div>
          </template>
          <div class="table-scroll">
          <el-table :data="daily.dietLogs" size="small" stripe>
            <el-table-column label="餐次" width="70">
              <template #default="{ row }">{{ mealLabel(row.mealType) }}</template>
            </el-table-column>
            <el-table-column prop="foodName" label="食物" />
            <el-table-column label="克重" width="70">
              <template #default="{ row }">{{ row.portionG }}g</template>
            </el-table-column>
            <el-table-column label="热量" width="85">
              <template #default="{ row }">{{ row.calories }} kcal</template>
            </el-table-column>
            <el-table-column label="饱腹感" width="75">
              <template #default="{ row }">{{ row.satietyScore || '-' }}/5</template>
            </el-table-column>
          </el-table>
          </div>
        </el-card>
      </el-col>

      <!-- 运动自由打卡 -->
      <el-col :xs="24" :lg="12">
        <el-card shadow="never">
          <template #header>
            <div class="head-row">
              <span>今日运动执行与体感反馈</span>
              <el-button type="success" size="small" @click="exDialog = true">+ 新增运动打卡</el-button>
            </div>
          </template>
          <el-table :data="daily.exerciseLogs" size="small" stripe>
            <el-table-column prop="exerciseName" label="运动项目" />
            <el-table-column label="时长" width="75">
              <template #default="{ row }">{{ row.durationMin }}分</template>
            </el-table-column>
            <el-table-column label="MET消耗" width="90">
              <template #default="{ row }">{{ row.caloriesBurned }} kcal</template>
            </el-table-column>
            <el-table-column label="疲劳/不适" width="125">
              <template #default="{ row }">
                <el-tag size="small" :type="row.fatigueLevel === 'HARD' ? 'danger' : 'info'">
                  {{ fatigueLabel(row.fatigueLevel) }}
                </el-tag>
                <span v-if="row.discomfortPart && row.discomfortPart !== '无'" style="color:#dc2626;margin-left:4px;font-size:12px;">
                  {{ row.discomfortPart }}
                </span>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <el-dialog v-model="dietDialog" title="新增饮食打卡" width="440px">
      <el-form :model="dietForm" label-width="95px">
        <el-form-item label="餐次">
          <el-select v-model="dietForm.mealType" style="width: 100%">
            <el-option label="早餐" value="BREAKFAST" />
            <el-option label="午餐" value="LUNCH" />
            <el-option label="晚餐" value="DINNER" />
            <el-option label="加餐" value="SNACK" />
          </el-select>
        </el-form-item>
        <el-form-item label="选择食物">
          <el-select v-model="dietForm.foodId" filterable placeholder="搜索食物库" style="width: 100%">
            <el-option v-for="f in foods" :key="f.id" :label="`${f.name} (${f.caloriesPer100g}kcal/100g)`" :value="f.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="食用克重(g)">
          <el-input-number v-model="dietForm.portionG" :min="10" :max="1000" :step="10" />
        </el-form-item>
        <el-form-item label="饱腹感(1-5)">
          <el-rate v-model="dietForm.satietyScore" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dietDialog = false">取消</el-button>
        <el-button type="primary" @click="submitDiet">提交打卡</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="exDialog" title="新增运动打卡与体感反馈" width="440px">
      <el-form :model="exForm" label-width="100px">
        <el-form-item label="选择运动">
          <el-select v-model="exForm.exerciseId" filterable placeholder="搜索运动库" style="width: 100%">
            <el-option v-for="e in exercises" :key="e.id" :label="`${e.name} (MET ${e.metValue})`" :value="e.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="实际时长(分)">
          <el-input-number v-model="exForm.durationMin" :min="5" :max="240" :step="5" />
        </el-form-item>
        <el-form-item label="主观疲劳度">
          <el-radio-group v-model="exForm.fatigueLevel">
            <el-radio value="EASY">轻松</el-radio>
            <el-radio value="MODERATE">适中</el-radio>
            <el-radio value="HARD">吃力</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="不适部位">
          <el-select v-model="exForm.discomfortPart" style="width: 100%">
            <el-option label="无" value="无" />
            <el-option label="膝关节" value="膝关节" />
            <el-option label="腰部" value="腰部" />
            <el-option label="踝关节" value="踝关节" />
            <el-option label="肩部" value="肩部" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="exDialog = false">取消</el-button>
        <el-button type="primary" @click="submitEx">提交打卡</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { api } from '../api'

const summary = ref(null)
const daily = reactive({ dietLogs: [], exerciseLogs: [] })
const foods = ref([])
const exercises = ref([])
const metricWarnings = ref([])

const energyChartRef = ref(null)
const weightChartRef = ref(null)
let energyChart = null
let weightChart = null

const dietDialog = ref(false)
const exDialog = ref(false)

const metricForm = reactive({ weightKg: 75, waistCm: 85, fastingGlucose: null })
const dietForm = reactive({ mealType: 'LUNCH', foodId: null, portionG: 150, satietyScore: 4 })
const exForm = reactive({ exerciseId: null, durationMin: 30, fatigueLevel: 'MODERATE', discomfortPart: '无' })

async function loadAll() {
  const [s, d, fList, eList, metrics] = await Promise.all([
    api.getWeeklySummary(),
    api.getDailyCheckins(),
    api.listFoods(),
    api.listExercises(),
    api.getBodyMetrics()
  ])
  summary.value = s
  daily.dietLogs = d.dietLogs || []
  daily.exerciseLogs = d.exerciseLogs || []
  foods.value = fList || []
  exercises.value = eList || []
  if (metrics?.length) {
    metricForm.weightKg = Number(metrics[metrics.length - 1].weightKg)
    if (metrics[metrics.length - 1].waistCm) metricForm.waistCm = Number(metrics[metrics.length - 1].waistCm)
  }
  await nextTick()
  renderCharts(s, metrics || [])
}

function renderCharts(s, metrics) {
  if (energyChartRef.value && s?.dailyPoints) {
    if (!energyChart) energyChart = echarts.init(energyChartRef.value)
    const dates = s.dailyPoints.map((p) => p.date.slice(5))
    const targetDiet = s.dailyPoints.find((p) => p.targetDietCalories)?.targetDietCalories
    const maxDataVal = Math.max(
      ...s.dailyPoints.map((p) => Math.max(p.intakeCalories || 0, p.burnCalories || 0, p.netCalories || 0)),
      targetDiet || 0
    )
    const yMax = Math.ceil((maxDataVal * 1.12) / 100) * 100
    energyChart.setOption({
      tooltip: { trigger: 'axis' },
      legend: { data: ['饮食摄入', '运动消耗', '净热量'], textStyle: { color: '#5B6B64' } },
      grid: { left: 52, right: 20, top: 38, bottom: 28 },
      xAxis: { type: 'category', data: dates },
      yAxis: { type: 'value', name: 'kcal', max: yMax > 0 ? yMax : undefined },
      series: [
        {
          name: '饮食摄入',
          type: 'bar',
          barMaxWidth: 22,
          data: s.dailyPoints.map((p) => p.intakeCalories),
          itemStyle: {
            borderRadius: [6, 6, 0, 0],
            color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
              { offset: 0, color: '#3A7CA5' },
              { offset: 1, color: '#7BB0CF' }
            ])
          }
        },
        {
          name: '运动消耗',
          type: 'bar',
          barMaxWidth: 22,
          data: s.dailyPoints.map((p) => p.burnCalories),
          itemStyle: {
            borderRadius: [6, 6, 0, 0],
            color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
              { offset: 0, color: '#E87A3E' },
              { offset: 1, color: '#F5B58E' }
            ])
          }
        },
        {
          name: '净热量',
          type: 'line',
          smooth: true,
          symbolSize: 7,
          data: s.dailyPoints.map((p) => p.netCalories),
          lineStyle: { width: 2.5, color: '#1F7A61' },
          itemStyle: { color: '#1F7A61', borderColor: '#FFFFFF', borderWidth: 1.5 },
          markLine: targetDiet
            ? {
                symbol: 'none',
                lineStyle: { type: 'dashed', color: '#1F7A61', width: 1.5 },
                label: { formatter: `每日目标 ${targetDiet} kcal`, color: '#1F7A61', position: 'insideEndTop' },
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
      grid: { left: 44, right: 16, top: 28, bottom: 26 },
      xAxis: { type: 'category', data: metrics.map((m) => String(m.recordDate).slice(5)) },
      yAxis: { type: 'value', scale: true, name: 'kg' },
      series: [
        { name: '体重', type: 'line', smooth: true, data: metrics.map((m) => Number(m.weightKg)), itemStyle: { color: '#2F7D63' }, areaStyle: { color: 'rgba(47, 125, 99, 0.08)' } }
      ]
    })
  }
}

async function submitDiet() {
  if (!dietForm.foodId) return ElMessage.warning('请选择食物')
  await api.recordDietCheckin(dietForm)
  dietDialog.value = false
  ElMessage.success('饮食打卡已记录')
  await loadAll()
}

async function submitEx() {
  if (!exForm.exerciseId) return ElMessage.warning('请选择运动项目')
  const hasDiscomfort = exForm.discomfortPart && exForm.discomfortPart !== '无'
  await api.recordExerciseCheckin(exForm)
  exDialog.value = false
  if (hasDiscomfort) {
    ElMessage.warning(`已记录运动打卡，并即时写入「${exForm.discomfortPart}」安全保护快照`)
  } else {
    ElMessage.success('运动打卡已记录')
  }
  await loadAll()
}

async function saveMetric() {
  const res = await api.recordBodyMetric(metricForm)
  if (res?.extremeRiskFlag && res?.medicalWarnings?.length) {
    metricWarnings.value = res.medicalWarnings
    ElMessage.warning('检测到极端体征，已阻断热量缺口并切换保护性基线')
  } else {
    metricWarnings.value = []
    ElMessage.success('今日身体指标已更新')
  }
  await loadAll()
}

function handleResize() {
  energyChart?.resize()
  weightChart?.resize()
}

function mealLabel(m) {
  return { BREAKFAST: '早餐', LUNCH: '午餐', DINNER: '晚餐', SNACK: '加餐' }[m] || m
}
function fatigueLabel(f) {
  return { EASY: '轻松', MODERATE: '适中', HARD: '吃力' }[f] || f
}

onMounted(() => {
  loadAll()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  energyChart?.dispose()
  weightChart?.dispose()
})
</script>

<style scoped>
.kpi-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 6px;
}
.kpi-label {
  font-size: 13px;
  color: var(--app-text-secondary);
}
.kpi-val {
  font-size: 25px;
  font-weight: 700;
  color: var(--app-text);
  margin-top: 8px;
}
.kpi-val small {
  font-size: 12px;
  font-weight: 500;
  color: var(--app-text-muted);
}
.kpi-val.is-warm {
  color: #E87A3E;
}
.kpi-val.is-green {
  color: #1F7A61;
}

.streak-head {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  font-size: 13.5px;
  margin-bottom: 12px;
}
.streak-legend {
  display: flex;
  gap: 12px;
  font-size: 12px;
  color: var(--app-text-secondary);
}
.streak-legend span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}
.streak-grid {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 8px;
}
.streak-day {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 7px;
  padding: 9px 4px;
  border-radius: 10px;
  background: #F7FAF8;
  border: 1px solid #EDF1EE;
}
.day-label {
  font-size: 12px;
  color: var(--app-text-secondary);
}
.dot-pair {
  display: flex;
  gap: 6px;
}
.dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  display: inline-block;
}
.dot.is-diet {
  background: #1F7A61;
  box-shadow: 0 0 0 3px rgba(31, 122, 97, 0.14);
}
.dot.is-ex {
  background: #E87A3E;
  box-shadow: 0 0 0 3px rgba(232, 122, 62, 0.16);
}
.dot.is-none {
  background: #D8E0DC;
}
.head-row {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  font-weight: 600;
}
.metric-form {
  margin-top: 10px;
}
.metric-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 4px 12px;
}
.metric-grid :deep(.el-form-item) {
  margin-bottom: 8px;
}
.metric-btn-item :deep(.el-form-item__content) {
  display: flex;
  align-items: flex-end;
  height: 100%;
}
.col-gap {
  margin-bottom: 0;
}
@media (max-width: 1200px) {
  .col-gap {
    margin-bottom: 14px;
  }
}
@media (max-width: 480px) {
  .metric-grid {
    grid-template-columns: 1fr;
  }
}
</style>
