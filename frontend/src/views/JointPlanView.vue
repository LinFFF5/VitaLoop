<template>
  <div class="page-wrap">
    <!-- 顶栏工具条 -->
    <el-card shadow="never" style="margin-bottom: 14px;">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-date-picker v-model="selectedDate" type="date" value-format="YYYY-MM-DD" style="width: 148px;" @change="loadPlan" />
          <el-input
            v-model="customNote"
            placeholder="可选偏好（如：晚餐想吃热汤）"
            class="note-input"
            clearable
          />
          <el-switch
            v-model="useDeepSeek"
            active-text="DeepSeek 优先"
            inactive-text="本地规则"
          />
        </div>
        <div class="toolbar-right">
          <el-button type="primary" :loading="generating" @click="handleGenerate">
            生成 / 重排方案
          </el-button>
        </div>
      </div>
    </el-card>

    <el-empty v-if="!planData?.dietPlan && !planData?.exercisePlan" description="该日期尚未生成运动饮食方案">
      <el-button type="primary" :loading="generating" @click="handleGenerate">立即生成今日联合方案</el-button>
    </el-empty>

    <template v-else>
      <!-- Hero 仪表摘要区 -->
      <div class="hero-grid">
        <el-card shadow="never" class="hero-energy-card">
          <div class="hero-energy-inner">
            <!-- 左侧：饮食能量环形图 -->
            <div class="donut-block">
              <div ref="dietDonutRef" class="diet-donut"></div>
              <div class="donut-center">
                <div class="donut-val tabular">{{ planData?.dietPlan?.plannedCalories ?? 0 }}</div>
                <div class="donut-unit">kcal · {{ dietPct }}%</div>
              </div>
              <div class="donut-caption tabular">目标 {{ planData?.dietPlan?.targetCalories ?? 0 }} kcal</div>
            </div>

            <!-- 中间：三大营养素胶囊进度条 -->
            <div class="macro-panel">
              <div class="panel-title">当日餐单营养汇总</div>
              <div class="macro-item">
                <div class="macro-meta">
                  <span>碳水化合物</span>
                  <strong class="tabular">{{ macroSums.carbs }} g</strong>
                </div>
                <el-progress :percentage="macroPct(macroSums.carbs * 4)" :stroke-width="10" :show-text="false" color="#3A7CA5" />
              </div>
              <div class="macro-item">
                <div class="macro-meta">
                  <span>蛋白质</span>
                  <strong class="tabular">{{ macroSums.protein }} g</strong>
                </div>
                <el-progress :percentage="macroPct(macroSums.protein * 4)" :stroke-width="10" :show-text="false" color="#1F7A61" />
              </div>
              <div class="macro-item">
                <div class="macro-meta">
                  <span>脂肪</span>
                  <strong class="tabular">{{ macroSums.fat }} g</strong>
                </div>
                <el-progress :percentage="macroPct(macroSums.fat * 9)" :stroke-width="10" :show-text="false" color="#E87A3E" />
              </div>
            </div>

            <!-- 右侧：运动消耗暖橘小环 -->
            <div v-if="planData?.exercisePlan" class="burn-block">
              <div ref="burnDonutRef" class="burn-donut"></div>
              <div class="burn-center">
                <div class="burn-val tabular">{{ planData.exercisePlan.plannedBurnCalories }}</div>
                <div class="burn-unit">kcal</div>
              </div>
              <div class="donut-caption burn-cap tabular">
                目标 {{ planData.exercisePlan.targetBurnCalories }} · {{ planData.exercisePlan.plannedDurationMin }} 分
              </div>
            </div>
          </div>
        </el-card>

        <!-- 右侧：防幻觉双条迷你对比卡 -->
        <el-card shadow="never" class="verify-card">
          <div class="verify-head">
            <span class="panel-title">约束与热量核验</span>
            <el-popover trigger="click" placement="bottom" :width="270">
              <template #reference>
                <button type="button" class="info-icon-btn" aria-label="校验机制说明">
                  <el-icon><InfoFilled /></el-icon>
                </button>
              </template>
              <div class="popover-copy">
                生成前硬过滤过敏原与关节禁忌；生成后执行白名单 ID 检查，并用标准库营养参数与 MET 公式二次重算总热量。
              </div>
            </el-popover>
          </div>

          <div class="compare-bars">
            <div v-if="planData?.llmEstimatedCalories != null" class="cmp-row">
              <div class="cmp-meta">
                <span>大模型自估</span>
                <strong class="tabular">{{ planData.llmEstimatedCalories }} kcal</strong>
              </div>
              <div class="cmp-track">
                <div class="cmp-fill is-est" :style="{ width: compareWidth(planData.llmEstimatedCalories) }"></div>
              </div>
            </div>
            <div class="cmp-row">
              <div class="cmp-meta">
                <span>生成时标准库重算</span>
                <strong class="tabular" style="color: #1F7A61;">{{ planData?.verifiedCalories ?? planData?.dietPlan?.plannedCalories ?? 0 }} kcal</strong>
              </div>
              <div class="cmp-track">
                <div class="cmp-fill is-real" :style="{ width: compareWidth(planData?.verifiedCalories ?? planData?.dietPlan?.plannedCalories ?? 0) }"></div>
              </div>
            </div>
            <div v-if="isCaloriesModifiedAfterGen" class="verify-delta-note tabular">
              含换菜微调，当前方案合计 {{ planData.dietPlan.plannedCalories }} kcal
            </div>
          </div>

          <div class="verify-foot">
            <span class="vf-item" :class="{ 'is-warn': (planData?.blockedInvalidCount || 0) > 0 }">
              拦截越界 <strong>{{ planData?.blockedInvalidCount || 0 }}</strong> 项
            </span>
            <span v-if="planData?.appliedAllergens?.length" class="vf-item">
              忌口 {{ planData.appliedAllergens.join('、') }}
            </span>
            <span v-if="planData?.appliedJointRestrictions?.length" class="vf-item">
              护关节 {{ planData.appliedJointRestrictions.join('、') }}
            </span>
          </div>
        </el-card>
      </div>

      <!-- AI / 本地引擎协同说明卡 -->
      <div v-if="planData?.dietPlan?.note || planData?.fallbackReason" class="ai-note-card">
        <div class="ai-star">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="currentColor">
            <path d="M12 2l2.1 6.4L20.5 10l-6.4 2.1L12 18.5l-2.1-6.4L3.5 10l6.4-1.6L12 2z" />
          </svg>
        </div>
        <div class="ai-note-body">
          <div class="ai-note-head">
            <strong>{{ sourceLabel(planData?.dietPlan?.sourceType || planData?.generationProvider) }}协同说明</strong>
            <span class="source-pill">{{ providerLabel(planData?.generationProvider || planData?.dietPlan?.sourceType) }}</span>
            <span v-if="planData?.fallbackReason" class="fallback-note">生成时记录：{{ formatEnumText(planData.fallbackReason) }}</span>
          </div>
          <p v-if="planData?.dietPlan?.note" class="ai-note-text">{{ formatEnumText(planData.dietPlan.note) }}</p>
        </div>
      </div>

      <!-- 饮食推荐 + 运动处方 -->
      <el-row :gutter="16">
        <el-col :xs="24" :lg="15" class="col-gap">
          <el-card shadow="never" v-if="planData?.dietPlan">
            <template #header>
              <div class="section-head">
                <div class="head-tags">
                  <span class="icon-badge is-green" style="width: 28px; height: 28px; font-size: 14px;">
                    <el-icon><Bowl /></el-icon>
                  </span>
                  <strong>每日饮食方案</strong>
                  <el-tag size="small" type="info" effect="plain">v{{ planData.dietPlan.profileVersion }}</el-tag>
                </div>
                <span class="cal-summary">
                  {{ planData.dietPlan.plannedCalories }} / {{ planData.dietPlan.targetCalories }} kcal
                </span>
              </div>
            </template>

            <!-- PC 端表格 -->
            <div class="desktop-table-wrap">
              <el-table :data="planData.dietPlan.items" stripe size="small" style="width: 100%;">
                <el-table-column label="餐次" width="88">
                  <template #default="{ row }">
                    <div class="meal-chip">
                      <span class="meal-ico" :class="mealMeta(row.mealType).cls">
                        <el-icon><component :is="mealMeta(row.mealType).icon" /></el-icon>
                      </span>
                      <span>{{ mealMeta(row.mealType).label }}</span>
                    </div>
                  </template>
                </el-table-column>
                <el-table-column label="食物/菜品" min-width="126">
                  <template #default="{ row }">
                    <div class="food-title"><strong>{{ row.foodName }}</strong></div>
                    <div class="sub-reason">{{ formatEnumText(row.recommendReason) }}</div>
                  </template>
                </el-table-column>
                <el-table-column label="克重" width="56">
                  <template #default="{ row }">{{ row.portionG }}g</template>
                </el-table-column>
                <el-table-column label="热量 / 营养" width="136">
                  <template #default="{ row }">
                    <div class="tabular"><strong>{{ row.calories }}</strong> kcal</div>
                    <div class="sub-reason macro-line">C{{ row.carbsG }}/P{{ row.proteinG }}/F{{ row.fatG }}g</div>
                  </template>
                </el-table-column>
                <el-table-column label="反馈与操作" width="188">
                  <template #default="{ row }">
                    <div class="op-btns">
                      <el-button size="small" :type="row.feedbackStatus === 'LIKED' ? 'success' : 'default'" @click="sendDietFeedback(row.id, 'LIKED')">喜欢</el-button>
                      <el-button size="small" type="warning" plain @click="sendDietFeedback(row.id, 'DISLIKE_AND_REPLACE')">换菜</el-button>
                      <el-button size="small" type="primary" plain :disabled="row.feedbackStatus === 'CHECKED_IN'" @click="checkinFromDietPlan(row)">
                        {{ row.feedbackStatus === 'CHECKED_IN' ? '已打卡' : '打卡' }}
                      </el-button>
                    </div>
                  </template>
                </el-table-column>
              </el-table>
            </div>

            <!-- 移动端单列餐食卡片列表 -->
            <div class="mobile-meal-list">
              <div v-for="row in planData.dietPlan.items" :key="'m-' + row.id" class="meal-card">
                <div class="meal-card-top">
                  <div class="meal-chip">
                    <span class="meal-ico" :class="mealMeta(row.mealType).cls">
                      <el-icon><component :is="mealMeta(row.mealType).icon" /></el-icon>
                    </span>
                    <strong>{{ row.foodName }}</strong>
                  </div>
                  <span class="meal-cal tabular">{{ row.calories }} kcal</span>
                </div>
                <div class="sub-reason" style="margin-top: 6px;">
                  {{ mealMeta(row.mealType).label }} · {{ row.portionG }}g · 碳{{ row.carbsG }} / 蛋{{ row.proteinG }} / 脂{{ row.fatG }}g
                </div>
                <div class="sub-reason">{{ row.recommendReason }}</div>
                <div class="meal-card-actions">
                  <el-button size="default" :type="row.feedbackStatus === 'LIKED' ? 'success' : 'default'" @click="sendDietFeedback(row.id, 'LIKED')">喜欢</el-button>
                  <el-button size="default" type="warning" plain @click="sendDietFeedback(row.id, 'DISLIKE_AND_REPLACE')">换菜</el-button>
                  <el-button size="default" type="primary" plain :disabled="row.feedbackStatus === 'CHECKED_IN'" @click="checkinFromDietPlan(row)">
                    {{ row.feedbackStatus === 'CHECKED_IN' ? '已打卡' : '打卡' }}
                  </el-button>
                </div>
              </div>
            </div>
          </el-card>
        </el-col>

        <el-col :xs="24" :lg="9">
          <el-card shadow="never" v-if="planData?.exercisePlan">
            <template #header>
              <div class="section-head">
                <div class="head-tags">
                  <span class="icon-badge is-orange" style="width: 28px; height: 28px; font-size: 14px;">
                    <el-icon><Bicycle /></el-icon>
                  </span>
                  <strong>运动处方</strong>
                </div>
                <span class="cal-summary is-orange tabular">
                  {{ planData.exercisePlan.plannedBurnCalories }} kcal · {{ planData.exercisePlan.plannedDurationMin }}分
                </span>
              </div>
            </template>

            <div v-if="planData.exercisePlan.note" class="ex-note-bar">
              {{ formatEnumText(planData.exercisePlan.note) }}
            </div>

            <div class="ex-list">
              <div v-for="ex in planData.exercisePlan.items" :key="ex.id" class="ex-card">
                <div class="ex-top">
                  <div class="ex-title-wrap">
                    <strong>{{ ex.exerciseName }}</strong>
                    <div class="ex-sub-tags">
                      <span class="ex-mini-tag">{{ slotLabel(ex.timeSlot) }} · {{ ex.durationMin }}分</span>
                      <span v-if="ex.lowImpact" class="ex-mini-tag is-safe">低冲击</span>
                    </div>
                  </div>
                  <span class="icon-badge is-orange ex-cat-badge" :title="exerciseCategoryLabel(ex.category)">
                    <el-icon><component :is="exerciseIcon(ex.category)" /></el-icon>
                  </span>
                </div>
                <div class="ex-meta tabular">
                  MET {{ ex.metValue }} · 预计消耗 <strong style="color: #E87A3E;">{{ ex.estimatedCalories }} kcal</strong>
                </div>
                <div class="ex-reason">{{ formatEnumText(ex.recommendReason) }}</div>
                <div class="ex-tips" v-if="ex.guideTips">提示：{{ ex.guideTips }}</div>
                <div class="ex-actions">
                  <el-button size="small" plain @click="replaceExercise(ex.id)">替换运动</el-button>
                  <el-button size="small" type="primary" :disabled="ex.feedbackStatus === 'CHECKED_IN'" @click="openExCheckinDialog(ex)">
                    {{ ex.feedbackStatus === 'CHECKED_IN' ? '已打卡' : '打卡反馈' }}
                  </el-button>
                </div>
              </div>
            </div>
          </el-card>
        </el-col>
      </el-row>
    </template>

    <el-dialog v-model="exDialogVisible" title="记录运动执行与体感反馈" width="92%" style="max-width: 420px;">
      <el-form :model="exFeedbackForm" label-width="100px">
        <el-form-item label="运动项目">
          <span>{{ exFeedbackForm.exerciseName }}</span>
        </el-form-item>
        <el-form-item label="实际时长(分)">
          <el-input-number v-model="exFeedbackForm.durationMin" :min="5" :max="180" />
        </el-form-item>
        <el-form-item label="主观疲劳度">
          <el-radio-group v-model="exFeedbackForm.fatigueLevel">
            <el-radio value="EASY">轻松</el-radio>
            <el-radio value="MODERATE">适中</el-radio>
            <el-radio value="HARD">吃力</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="不适部位反馈">
          <el-select v-model="exFeedbackForm.discomfortPart" style="width: 100%">
            <el-option label="无明显不适" value="无" />
            <el-option label="膝关节" value="膝关节" />
            <el-option label="腰部" value="腰部" />
            <el-option label="踝关节" value="踝关节" />
            <el-option label="肩部" value="肩部" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="exDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submitExCheckin">提交反馈并打卡</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { api } from '../api'

const todayStr = new Date().toISOString().slice(0, 10)
const selectedDate = ref(todayStr)
const customNote = ref('')
const useDeepSeek = ref(true)
const generating = ref(false)
const planData = ref(null)

const dietDonutRef = ref(null)
const burnDonutRef = ref(null)
let dietDonut = null
let burnDonut = null

const exDialogVisible = ref(false)
const exFeedbackForm = reactive({
  exerciseId: null,
  exerciseName: '',
  durationMin: 30,
  fatigueLevel: 'MODERATE',
  discomfortPart: '无',
  fromPlanItemId: null
})

const dietPct = computed(() => {
  const planned = Number(planData.value?.dietPlan?.plannedCalories || 0)
  const target = Number(planData.value?.dietPlan?.targetCalories || 0)
  if (!target) return 0
  return Math.round((planned / target) * 100)
})

const macroSums = computed(() => {
  const items = planData.value?.dietPlan?.items || []
  const carbs = items.reduce((s, i) => s + Number(i.carbsG || 0), 0)
  const protein = items.reduce((s, i) => s + Number(i.proteinG || 0), 0)
  const fat = items.reduce((s, i) => s + Number(i.fatG || 0), 0)
  return {
    carbs: Math.round(carbs * 10) / 10,
    protein: Math.round(protein * 10) / 10,
    fat: Math.round(fat * 10) / 10
  }
})

const totalMacroCal = computed(() => {
  const v = macroSums.value.carbs * 4 + macroSums.value.protein * 4 + macroSums.value.fat * 9
  return Math.max(1, v)
})

function macroPct(cal) {
  return Math.min(100, Math.round((cal / totalMacroCal.value) * 100))
}

const isCaloriesModifiedAfterGen = computed(() => {
  const planned = planData.value?.dietPlan?.plannedCalories
  const verified = planData.value?.verifiedCalories
  return planned != null && verified != null && Number(planned) !== Number(verified)
})

function compareWidth(val) {
  const max = Math.max(
    Number(planData.value?.llmEstimatedCalories || 0),
    Number(planData.value?.verifiedCalories || planData.value?.dietPlan?.plannedCalories || 0),
    Number(planData.value?.dietPlan?.targetCalories || 0),
    1
  )
  return `${Math.max(12, Math.min(100, Math.round((Number(val || 0) / max) * 100)))}%`
}

async function loadPlan() {
  planData.value = await api.getPlan(selectedDate.value)
  await nextTick()
  renderDonuts()
}

function renderDonuts() {
  if (dietDonutRef.value && planData.value?.dietPlan) {
    if (!dietDonut) dietDonut = echarts.init(dietDonutRef.value)
    const planned = Number(planData.value.dietPlan.plannedCalories || 0)
    const target = Number(planData.value.dietPlan.targetCalories || 1)
    const remain = Math.max(0, target - planned)
    dietDonut.setOption({
      series: [
        {
          type: 'pie',
          radius: ['72%', '88%'],
          avoidLabelOverlap: false,
          label: { show: false },
          emphasis: { disabled: true },
          data: [
            { value: planned, itemStyle: { color: '#1F7A61', borderRadius: 6 } },
            { value: remain || 0.01, itemStyle: { color: '#E6EFEA' } }
          ]
        }
      ]
    })
  }
  if (burnDonutRef.value && planData.value?.exercisePlan) {
    if (!burnDonut) burnDonut = echarts.init(burnDonutRef.value)
    const planned = Number(planData.value.exercisePlan.plannedBurnCalories || 0)
    const target = Number(planData.value.exercisePlan.targetBurnCalories || 1)
    const remain = Math.max(0, target - planned)
    burnDonut.setOption({
      series: [
        {
          type: 'pie',
          radius: ['70%', '88%'],
          avoidLabelOverlap: false,
          label: { show: false },
          emphasis: { disabled: true },
          data: [
            { value: planned, itemStyle: { color: '#E87A3E', borderRadius: 6 } },
            { value: remain || 0.01, itemStyle: { color: '#FBE8DC' } }
          ]
        }
      ]
    })
  }
}

async function handleGenerate() {
  generating.value = true
  try {
    planData.value = await api.generatePlan({
      planDate: selectedDate.value,
      useDeepSeek: useDeepSeek.value,
      customPreferenceNote: customNote.value
    })
    ElMessage.success('运动饮食联合方案已生成')
    await nextTick()
    renderDonuts()
  } finally {
    generating.value = false
  }
}

async function sendDietFeedback(itemId, action) {
  planData.value = await api.feedbackDietItem(itemId, action)
  ElMessage.success(action === 'DISLIKE_AND_REPLACE' ? '已降低偏好权重并替换为合规菜品' : '已记录偏好反馈')
  await nextTick()
  renderDonuts()
}

async function checkinFromDietPlan(row) {
  await api.recordDietCheckin({
    checkinDate: selectedDate.value,
    mealType: row.mealType,
    foodId: row.foodId,
    portionG: row.portionG,
    satietyScore: 4,
    fromPlanItemId: row.id
  })
  ElMessage.success(`已完成「${row.foodName}」饮食打卡`)
  await loadPlan()
}

async function replaceExercise(itemId) {
  planData.value = await api.replaceExerciseItem(itemId)
  ElMessage.success('已切换为更合适的安全运动项目')
  await nextTick()
  renderDonuts()
}

function openExCheckinDialog(ex) {
  Object.assign(exFeedbackForm, {
    exerciseId: ex.exerciseId,
    exerciseName: ex.exerciseName,
    durationMin: ex.durationMin,
    fatigueLevel: 'MODERATE',
    discomfortPart: '无',
    fromPlanItemId: ex.id
  })
  exDialogVisible.value = true
}

async function submitExCheckin() {
  const hasDiscomfort = exFeedbackForm.discomfortPart && exFeedbackForm.discomfortPart !== '无'
  await api.recordExerciseCheckin({
    checkinDate: selectedDate.value,
    exerciseId: exFeedbackForm.exerciseId,
    durationMin: exFeedbackForm.durationMin,
    fatigueLevel: exFeedbackForm.fatigueLevel,
    rpeScore: exFeedbackForm.fatigueLevel === 'EASY' ? 2 : exFeedbackForm.fatigueLevel === 'HARD' ? 4 : 3,
    discomfortPart: exFeedbackForm.discomfortPart,
    fromPlanItemId: exFeedbackForm.fromPlanItemId
  })
  exDialogVisible.value = false
  if (hasDiscomfort) {
    ElMessage.warning(`已记录运动打卡，并即时写入「${exFeedbackForm.discomfortPart}」安全保护快照`)
  } else {
    ElMessage.success('运动打卡与体感反馈已记录')
  }
  await loadPlan()
}

function mealMeta(m) {
  const map = {
    BREAKFAST: { label: '早餐', cls: 'is-amber', icon: 'Sunrise' },
    LUNCH: { label: '午餐', cls: 'is-green', icon: 'Sunny' },
    DINNER: { label: '晚餐', cls: 'is-blue', icon: 'Moon' },
    SNACK: { label: '加餐', cls: 'is-purple', icon: 'CoffeeCup' }
  }
  return map[m] || { label: m, cls: 'is-green', icon: 'Bowl' }
}

function exerciseIcon(cat) {
  return {
    CARDIO: 'Bicycle',
    STRENGTH: 'Trophy',
    FLEXIBILITY: 'Compass',
    DAILY: 'Guide'
  }[cat] || 'Bicycle'
}

function slotLabel(s) {
  return { MORNING: '上午', AFTERNOON: '下午', EVENING: '晚间' }[s] || s
}

function sourceLabel(s) {
  return { DEEPSEEK: 'DeepSeek AI ', LOCAL_RULE: '本地规则引擎 ', LOCAL_FALLBACK: '本地规则引擎 ', DIETITIAN: '营养师定制 ' }[s] || ''
}

function providerLabel(s) {
  return {
    DEEPSEEK: 'DeepSeek 智能编排',
    LOCAL_FALLBACK: '本地规则引擎',
    LOCAL_RULE: '本地规则引擎',
    DIETITIAN: '营养师定制'
  }[s] || s || '未知引擎'
}

function exerciseCategoryLabel(cat) {
  return {
    CARDIO: '有氧运动',
    STRENGTH: '力量抗阻',
    FLEXIBILITY: '拉伸瑜伽',
    DAILY: '日常步行'
  }[cat] || cat || '运动'
}

function formatEnumText(text) {
  if (!text) return ''
  return String(text)
    .replace(/\bLOCAL_FALLBACK\b/g, '本地规则引擎')
    .replace(/\bLOCAL_RULE\b/g, '本地规则引擎')
    .replace(/\bDEEPSEEK\b/g, 'DeepSeek')
    .replace(/\bBLOOD_SUGAR_CONTROL\b/g, '低GI控糖')
    .replace(/\bMUSCLE_GAIN\b/g, '增肌塑形')
    .replace(/\bFAT_LOSS\b/g, '科学减脂')
    .replace(/\bBALANCED\b/g, '均衡维持')
    .replace(/\bBEGINNER\b/g, '新手')
    .replace(/\bINTERMEDIATE\b/g, '中级')
    .replace(/\bADVANCED\b/g, '进阶')
}

function handleResize() {
  dietDonut?.resize()
  burnDonut?.resize()
}

onMounted(() => {
  loadPlan()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  dietDonut?.dispose()
  burnDonut?.dispose()
})
</script>

<style scoped>
.toolbar {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
}
.toolbar-left,
.toolbar-right {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}
.note-input {
  width: 240px;
}

/* Hero 仪表区 */
.hero-grid {
  display: grid;
  grid-template-columns: 1.75fr 1fr;
  gap: 16px;
  margin-bottom: 14px;
}
.hero-energy-inner {
  display: grid;
  grid-template-columns: 138px 1fr 122px;
  align-items: center;
  gap: 20px;
}
.donut-block,
.burn-block {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
}
.diet-donut {
  width: 124px;
  height: 124px;
}
.burn-donut {
  width: 104px;
  height: 104px;
}
.donut-center,
.burn-center {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  pointer-events: none;
}
.donut-center {
  height: 124px;
}
.burn-center {
  height: 104px;
}
.donut-val {
  font-size: 21px;
  font-weight: 700;
  color: #1B2A24;
  line-height: 1.1;
}
.donut-unit {
  font-size: 11px;
  color: #1F7A61;
  font-weight: 600;
  margin-top: 2px;
}
.burn-val {
  font-size: 18px;
  font-weight: 700;
  color: #E87A3E;
  line-height: 1.1;
}
.burn-unit {
  font-size: 11px;
  color: #C96A34;
  margin-top: 2px;
}
.donut-caption {
  font-size: 12px;
  color: #62726B;
  margin-top: 4px;
  white-space: nowrap;
}
.burn-cap {
  color: #B96B3E;
}

.macro-panel {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.panel-title {
  font-size: 13.5px;
  font-weight: 600;
  color: #1B2A24;
}
.macro-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.macro-meta {
  display: flex;
  justify-content: space-between;
  font-size: 12.5px;
  color: #55665F;
}
.macro-meta strong {
  color: #1B2A24;
}

/* 核验双条对比卡 */
.verify-card {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}
.verify-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}
.compare-bars {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.cmp-meta {
  display: flex;
  justify-content: space-between;
  font-size: 12.5px;
  color: #55665F;
  margin-bottom: 4px;
}
.cmp-track {
  width: 100%;
  height: 10px;
  border-radius: 999px;
  background: #EEF2EF;
  overflow: hidden;
}
.cmp-fill {
  height: 100%;
  border-radius: 999px;
  transition: width 0.55s ease;
}
.cmp-fill.is-est {
  background: linear-gradient(90deg, #5A9BC2, #3A7CA5);
}
.cmp-fill.is-real {
  background: linear-gradient(90deg, #2E9B7B, #1F7A61);
}
.verify-delta-note {
  font-size: 12px;
  color: #B87226;
  background: #FFF9F2;
  border: 1px solid #F3E0C6;
  border-radius: 7px;
  padding: 5px 9px;
}
.verify-foot {
  margin-top: 14px;
  padding-top: 10px;
  border-top: 1px dashed #E4EAE6;
  display: flex;
  flex-wrap: wrap;
  gap: 8px 12px;
  font-size: 12px;
  color: #62726B;
  font-variant-numeric: tabular-nums;
}
.vf-item strong {
  color: #1B2A24;
}
.vf-item.is-warn strong {
  color: #C05252;
}

/* AI 协同说明卡 */
.ai-note-card {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 13px 16px 13px 19px;
  margin-bottom: 16px;
  border-radius: 12px;
  background: linear-gradient(100deg, #F0F8F4 0%, #FBFDFB 65%, #FFF9F5 100%);
  border: 1px solid #DFECE6;
}
.ai-note-card::before {
  content: '';
  position: absolute;
  top: 0;
  bottom: 0;
  left: 0;
  width: 3px;
  background: linear-gradient(180deg, #1F7A61 0%, #E87A3E 100%);
}
.ai-star {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: #EAF5F1;
  color: #1F7A61;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.ai-note-body {
  min-width: 0;
  flex: 1;
}
.ai-note-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  font-size: 13.5px;
  color: #1B2A24;
}
.source-pill {
  font-size: 11px;
  padding: 2px 8px;
  border-radius: 999px;
  background: #EAF5F1;
  color: #1F7A61;
  font-weight: 600;
}
.fallback-note {
  font-size: 12px;
  color: #B87226;
}
.ai-note-text {
  margin: 5px 0 0;
  font-size: 13px;
  color: #465750;
  line-height: 1.55;
}

/* 餐次与卡片 */
.section-head {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}
.head-tags {
  display: flex;
  align-items: center;
  gap: 8px;
}
.cal-summary {
  font-size: 13px;
  font-weight: 600;
  color: #1F7A61;
  white-space: nowrap;
}
.cal-summary.is-orange {
  color: #E87A3E;
}
.meal-chip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  white-space: nowrap;
}
.meal-ico {
  width: 26px;
  height: 26px;
  border-radius: 8px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  flex-shrink: 0;
}
.meal-ico.is-amber { background: #FFF6E5; color: #C9822B; }
.meal-ico.is-green { background: #EAF5F1; color: #1F7A61; }
.meal-ico.is-blue { background: #EDF4F8; color: #3A7CA5; }
.meal-ico.is-purple { background: #F3EFFA; color: #6B5B95; }

.food-title {
  line-height: 1.3;
}
.sub-reason {
  font-size: 12px;
  color: #6E7E77;
  margin-top: 2px;
  line-height: 1.35;
}
.macro-line {
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}
.op-btns {
  display: flex;
  gap: 4px;
  flex-wrap: nowrap;
}
.op-btns :deep(.el-button + .el-button) {
  margin-left: 0;
}
.op-btns :deep(.el-button) {
  padding: 5px 8px;
}

.mobile-meal-list {
  display: none;
}
.meal-card {
  border: 1px solid #E4EAE6;
  border-radius: 10px;
  padding: 12px;
  background: #F9FBFA;
}
.meal-card-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}
.meal-cal {
  font-size: 13px;
  font-weight: 600;
  color: #1B2A24;
  white-space: nowrap;
}
.meal-card-actions {
  display: flex;
  gap: 8px;
  margin-top: 10px;
}
.meal-card-actions :deep(.el-button) {
  flex: 1;
  margin-left: 0;
  min-height: 36px;
}

.ex-note-bar {
  font-size: 12.5px;
  color: #55665F;
  background: #FFF9F5;
  border: 1px solid #F6E2D5;
  border-radius: 8px;
  padding: 8px 11px;
  margin-bottom: 12px;
  line-height: 1.5;
}
.ex-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.ex-card {
  border: 1px solid #E6ECE8;
  border-radius: 11px;
  padding: 13px 14px;
  background: #FBFDFC;
  transition: border-color 0.18s ease, box-shadow 0.18s ease;
}
.ex-card:hover {
  border-color: #F0CDB8;
  box-shadow: 0 4px 14px rgba(232, 122, 62, 0.08);
}
.ex-top {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 10px;
}
.ex-title-wrap {
  min-width: 0;
}
.ex-sub-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 5px;
}
.ex-mini-tag {
  font-size: 11px;
  padding: 2px 7px;
  border-radius: 6px;
  background: #EEF2EF;
  color: #55665F;
}
.ex-mini-tag.is-safe {
  background: #EAF5F1;
  color: #1F7A61;
}
.ex-cat-badge {
  width: 36px;
  height: 36px;
  font-size: 17px;
}
.ex-meta {
  font-size: 13px;
  color: #1B2A24;
  margin: 8px 0 4px;
}
.ex-reason {
  font-size: 12.5px;
  color: #55665F;
}
.ex-tips {
  font-size: 12px;
  color: #A6691F;
  margin-top: 4px;
}
.ex-actions {
  margin-top: 10px;
  display: flex;
  gap: 8px;
}
.col-gap {
  margin-bottom: 0;
}

@media (max-width: 1100px) {
  .hero-grid {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 768px) {
  .note-input {
    width: 100%;
  }
  .toolbar-left,
  .toolbar-right {
    width: 100%;
  }
  .hero-energy-inner {
    grid-template-columns: 1fr;
    justify-items: center;
    text-align: center;
  }
  .macro-panel {
    width: 100%;
    text-align: left;
  }
  .desktop-table-wrap {
    display: none;
  }
  .mobile-meal-list {
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .col-gap {
    margin-bottom: 14px;
  }
}
</style>
