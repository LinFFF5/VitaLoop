<template>
  <div class="page-wrap">
    <!-- 极端体征医疗边界警示条（仅命中时直出） -->
    <el-alert
      v-if="profile?.extremeRiskFlag && profile?.medicalWarnings?.length"
      type="error"
      show-icon
      :closable="false"
      title="极端体征医疗边界拦截提示"
      style="margin-bottom: 14px;"
    >
      <template #default>
        <div v-for="(w, idx) in profile.medicalWarnings" :key="idx" class="warn-line">{{ w }}</div>
      </template>
    </el-alert>

    <!-- Hero 主卡 + BMI 分段色条指针卡 -->
    <div v-if="profile" class="profile-hero-grid">
      <div class="hero-dark-card hero-main">
        <div class="hero-inner">
          <div class="hero-top-row">
            <div class="hero-badges">
              <span class="hero-pill">画像 v{{ profile.version }}</span>
              <span class="hero-pill is-soft">{{ goalLabel(profile.goalType) }}</span>
              <span class="hero-pill is-soft">体能 · {{ fitnessLabel(profile.fitnessLevel) }}</span>
            </div>
            <button type="button" class="hero-link" @click="$router.push('/timeline')">前往校准 →</button>
          </div>

          <div class="hero-metrics">
            <div class="hm-item">
              <div class="hm-label">每日饮食目标</div>
              <div class="hm-val tabular">{{ profile.dailyCalorieTarget }} <small>kcal</small></div>
              <div class="hm-sub tabular">BMR {{ profile.bmr }} · TDEE {{ profile.tdee }}</div>
            </div>
            <div class="hm-divider"></div>
            <div class="hm-item">
              <div class="hm-label">每日运动消耗</div>
              <div class="hm-val is-warm tabular">{{ profile.dailyExerciseBurnTarget }} <small>kcal</small></div>
              <div class="hm-sub tabular">体重 {{ profile.weightKg }} kg</div>
            </div>
          </div>

          <div class="hero-status-row">
            <span class="hs-tag">
              {{ profile.inColdStart
                ? `冷启动观察期 ${profile.validCheckinDays}/${profile.coldStartThresholdDays} 天`
                : `周期校准已激活（${profile.validCheckinDays} 天）` }}
            </span>
            <span class="hs-tag" :class="{ 'is-locked': profile.lockedByDietitian }">
              {{ profile.lockedByDietitian
                ? `人工干预锁定期 · 剩 ${profile.lockRemainingDays} 天`
                : '自动校准未锁定' }}
            </span>
            <el-popover trigger="click" placement="bottom" :width="280">
              <template #reference>
                <button type="button" class="hero-info-btn" aria-label="规则说明">
                  <el-icon><InfoFilled /></el-icon>
                </button>
              </template>
              <div class="popover-copy">
                <div><strong>5 天冷启动</strong>：按饮食与运动打卡去重日期统计，未满 5 天方案走本地基准引擎且暂不触发自动校准。</div>
                <div style="margin-top: 6px;"><strong>7 天锁定期</strong>：营养师下发干预后 168 小时内冻结自动校准覆盖（关节不适即时保护不受阻断）。</div>
              </div>
            </el-popover>
          </div>
        </div>
      </div>

      <!-- 右侧 BMI 分段色条指针卡 -->
      <el-card shadow="never" class="bmi-card">
        <div class="bmi-head">
          <div>
            <div class="bmi-title">身体质量指数 BMI</div>
            <div class="bmi-sub">评估区间：<strong>{{ profile.bmiLevel }}</strong></div>
          </div>
          <div class="bmi-num tabular" :class="bmiColorClass">{{ profile.bmi }}</div>
        </div>

        <div class="bmi-meter">
          <div class="bmi-pointer" :style="{ left: bmiPointerPct + '%' }">
            <span class="pointer-dot"></span>
          </div>
          <div class="bmi-segments">
            <span class="seg seg-under" style="width: 22%;"></span>
            <span class="seg seg-normal" style="width: 30%;"></span>
            <span class="seg seg-over" style="width: 24%;"></span>
            <span class="seg seg-obese" style="width: 24%;"></span>
          </div>
          <div class="bmi-ticks tabular">
            <span>15</span>
            <span>18.5</span>
            <span>24.0</span>
            <span>28.0</span>
            <span>34+</span>
          </div>
        </div>

        <div class="bmi-legend">
          <span><i style="background:#7AA8C4"></i>偏瘦</span>
          <span><i style="background:#2E9B7B"></i>正常</span>
          <span><i style="background:#E89A4B"></i>超重</span>
          <span><i style="background:#C96B6B"></i>肥胖</span>
        </div>
      </el-card>
    </div>

    <el-row :gutter="18" style="margin-top: 16px;">
      <el-col :xs="24" :lg="14" class="col-gap">
        <el-card shadow="never">
          <template #header>
            <div class="card-head">
              <span>{{ profile ? '更新基础健康参数' : '首次建立个人健康画像' }}</span>
              <el-button type="primary" size="small" :loading="saving" @click="saveProfile">
                保存健康档案
              </el-button>
            </div>
          </template>

          <el-form :model="form" label-position="top">
            <el-row :gutter="12">
              <el-col :xs="24" :sm="12">
                <el-form-item label="性别">
                  <el-radio-group v-model="form.gender">
                    <el-radio value="MALE">男</el-radio>
                    <el-radio value="FEMALE">女</el-radio>
                  </el-radio-group>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :sm="12">
                <el-form-item label="出生日期">
                  <el-date-picker v-model="form.birthDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :xs="24" :sm="8">
                <el-form-item label="身高 (cm)">
                  <el-input-number v-model="form.heightCm" :min="120" :max="230" :step="1" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :xs="24" :sm="8">
                <el-form-item label="体重 (kg)">
                  <el-input-number v-model="form.weightKg" :min="35" :max="200" :step="0.5" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :xs="24" :sm="8">
                <el-form-item label="目标体重 (kg)">
                  <el-input-number v-model="form.targetWeightKg" :min="35" :max="200" :step="0.5" style="width: 100%" />
                </el-form-item>
              </el-col>
            </el-row>

            <el-row :gutter="12">
              <el-col :xs="24" :sm="8">
                <el-form-item label="日常活动水平">
                  <el-select v-model="form.activityLevel" style="width: 100%">
                    <el-option label="久坐为主 (1.2)" value="SEDENTARY" />
                    <el-option label="轻度活动 (1.375)" value="LIGHT" />
                    <el-option label="中度活动 (1.55)" value="MODERATE" />
                    <el-option label="高强度活动 (1.725)" value="ACTIVE" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :sm="8">
                <el-form-item label="运动体能基础">
                  <el-select v-model="form.fitnessLevel" style="width: 100%">
                    <el-option label="运动新手" value="BEGINNER" />
                    <el-option label="有一定基础" value="INTERMEDIATE" />
                    <el-option label="经常锻炼" value="ADVANCED" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :sm="8">
                <el-form-item label="核心健康目标">
                  <el-select v-model="form.goalType" style="width: 100%">
                    <el-option label="科学减脂" value="FAT_LOSS" />
                    <el-option label="增肌塑形" value="MUSCLE_GAIN" />
                    <el-option label="低GI控糖" value="BLOOD_SUGAR_CONTROL" />
                    <el-option label="均衡维持" value="BALANCED" />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>

            <el-form-item label="食物过敏与忌口">
              <el-select v-model="form.allergens" multiple allow-create filterable placeholder="选择或输入忌口" style="width: 100%">
                <el-option v-for="a in allergenOptions" :key="a" :label="a" :value="a" />
              </el-select>
            </el-form-item>

            <el-form-item label="运动禁忌与关节">
              <el-select v-model="form.jointRestrictions" multiple allow-create filterable placeholder="如有不适部位请选择" style="width: 100%">
                <el-option v-for="j in jointOptions" :key="j" :label="j" :value="j" />
              </el-select>
            </el-form-item>

            <el-form-item label="偏好运动类型">
              <el-checkbox-group v-model="form.preferredExerciseTypes">
                <el-checkbox value="CARDIO">有氧运动</el-checkbox>
                <el-checkbox value="STRENGTH">力量抗阻</el-checkbox>
                <el-checkbox value="FLEXIBILITY">拉伸瑜伽</el-checkbox>
                <el-checkbox value="DAILY">日常步行</el-checkbox>
              </el-checkbox-group>
            </el-form-item>

            <el-form-item label="绑定指导营养师">
              <el-select v-model="form.boundDietitianId" clearable placeholder="可选绑定营养师" style="width: 100%">
                <el-option
                  v-for="d in dietitians"
                  :key="d.userId"
                  :label="`${d.realName}（${d.specialty}）`"
                  :value="d.userId"
                />
              </el-select>
            </el-form-item>

            <el-form-item>
              <el-button plain @click="$router.push('/plans')">去生成今日运动饮食方案</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="10">
        <el-card shadow="never" v-if="profile">
          <template #header><span style="font-weight: 600;">三大营养素配比与偏好权重</span></template>

          <div class="macro-donut-wrap">
            <div ref="macroDonutRef" class="macro-donut"></div>
            <div class="macro-center">
              <div class="mc-val tabular">{{ profile.dailyCalorieTarget }}</div>
              <div class="mc-sub">kcal</div>
            </div>
          </div>

          <div class="macro-bars">
            <div class="macro-row">
              <div class="macro-head">
                <span>碳水化合物</span>
                <strong class="tabular">{{ profile.carbRatio }}% · {{ profile.carbTargetG }}g</strong>
              </div>
              <el-progress :percentage="profile.carbRatio" :stroke-width="10" color="#3A7CA5" :show-text="false" />
            </div>
            <div class="macro-row">
              <div class="macro-head">
                <span>蛋白质</span>
                <strong class="tabular">{{ profile.proteinRatio }}% · {{ profile.proteinTargetG }}g</strong>
              </div>
              <el-progress :percentage="profile.proteinRatio" :stroke-width="10" color="#1F7A61" :show-text="false" />
            </div>
            <div class="macro-row">
              <div class="macro-head">
                <span>脂肪</span>
                <strong class="tabular">{{ profile.fatRatio }}% · {{ profile.fatTargetG }}g</strong>
              </div>
              <el-progress :percentage="profile.fatRatio" :stroke-width="10" color="#E87A3E" :show-text="false" />
            </div>
          </div>

          <div class="side-section-title">安全硬约束标签</div>
          <div class="tag-group">
            <el-tag v-for="a in profile.allergens" :key="'a-' + a" type="danger" effect="plain">忌口: {{ a }}</el-tag>
            <el-tag v-for="j in profile.jointRestrictions" :key="'j-' + j" type="warning" effect="plain">护关节: {{ j }}</el-tag>
            <span v-if="!profile.allergens?.length && !profile.jointRestrictions?.length" class="muted">暂无特殊禁忌</span>
          </div>

          <div class="side-section-title">动态画像标签权重</div>
          <div class="tag-group">
            <el-tag v-for="(val, key) in profile.tagWeights" :key="key" type="info" effect="plain">
              {{ key }} : {{ Number(val).toFixed(2) }}
            </el-tag>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { api } from '../api'

const profile = ref(null)
const dietitians = ref([])
const saving = ref(false)
const macroDonutRef = ref(null)
let macroDonut = null

const allergenOptions = ['花生', '海鲜', '乳制品', '鸡蛋', '大豆', '坚果', '麸质', '鱼类']
const jointOptions = ['膝关节不适', '腰部劳损', '肩袖损伤', '踝关节不适', '高血压']

const form = reactive({
  gender: 'MALE',
  birthDate: '2003-01-01',
  heightCm: 175,
  weightKg: 75,
  targetWeightKg: 68,
  activityLevel: 'LIGHT',
  fitnessLevel: 'BEGINNER',
  goalType: 'FAT_LOSS',
  allergens: [],
  jointRestrictions: [],
  preferredExerciseTypes: ['CARDIO', 'STRENGTH'],
  boundDietitianId: null
})

// 将 BMI 15~34 映射到 0%~100% 色条位置（分段宽度对应 22% / 30% / 24% / 24%）
const bmiPointerPct = computed(() => {
  const bmi = Number(profile.value?.bmi || 22)
  let pct
  if (bmi < 18.5) {
    pct = ((bmi - 15) / (18.5 - 15)) * 22
  } else if (bmi < 24.0) {
    pct = 22 + ((bmi - 18.5) / (24.0 - 18.5)) * 30
  } else if (bmi < 28.0) {
    pct = 52 + ((bmi - 24.0) / (28.0 - 24.0)) * 24
  } else {
    pct = 76 + ((bmi - 28.0) / (34.0 - 28.0)) * 24
  }
  return Math.max(2, Math.min(98, Math.round(pct * 10) / 10))
})

const bmiColorClass = computed(() => {
  const bmi = Number(profile.value?.bmi || 22)
  if (bmi < 18.5) return 'is-under'
  if (bmi < 24.0) return 'is-normal'
  if (bmi < 28.0) return 'is-over'
  return 'is-obese'
})

function syncForm(p) {
  if (!p) return
  Object.assign(form, {
    gender: p.gender,
    birthDate: p.birthDate,
    heightCm: Number(p.heightCm),
    weightKg: Number(p.weightKg),
    targetWeightKg: p.targetWeightKg ? Number(p.targetWeightKg) : null,
    activityLevel: p.activityLevel,
    fitnessLevel: p.fitnessLevel,
    goalType: p.goalType,
    allergens: p.allergens || [],
    jointRestrictions: p.jointRestrictions || [],
    preferredExerciseTypes: p.preferredExerciseTypes || ['CARDIO', 'STRENGTH'],
    boundDietitianId: p.boundDietitianId
  })
}

function renderMacroDonut() {
  if (!macroDonutRef.value || !profile.value) return
  if (!macroDonut) macroDonut = echarts.init(macroDonutRef.value)
  macroDonut.setOption({
    tooltip: { trigger: 'item', formatter: '{b}: {c}%' },
    series: [
      {
        type: 'pie',
        radius: ['64%', '86%'],
        itemStyle: { borderColor: '#FFFFFF', borderWidth: 2, borderRadius: 4 },
        label: { show: false },
        data: [
          { name: '碳水', value: profile.value.carbRatio, itemStyle: { color: '#3A7CA5' } },
          { name: '蛋白质', value: profile.value.proteinRatio, itemStyle: { color: '#1F7A61' } },
          { name: '脂肪', value: profile.value.fatRatio, itemStyle: { color: '#E87A3E' } }
        ]
      }
    ]
  })
}

async function loadData() {
  const [p, dList] = await Promise.all([api.getProfile(), api.listApprovedDietitians()])
  profile.value = p
  dietitians.value = dList || []
  syncForm(p)
  await nextTick()
  renderMacroDonut()
}

async function saveProfile() {
  saving.value = true
  try {
    profile.value = await api.upsertProfile(form)
    ElMessage.success(`健康画像已保存（当前版本 v${profile.value.version}）`)
    await nextTick()
    renderMacroDonut()
  } finally {
    saving.value = false
  }
}

function goalLabel(g) {
  return { FAT_LOSS: '科学减脂', MUSCLE_GAIN: '增肌塑形', BLOOD_SUGAR_CONTROL: '低GI控糖', BALANCED: '均衡维持' }[g] || g
}
function fitnessLabel(f) {
  return { BEGINNER: '新手', INTERMEDIATE: '中级', ADVANCED: '进阶' }[f] || f
}
function handleResize() {
  macroDonut?.resize()
}

onMounted(() => {
  loadData()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  macroDonut?.dispose()
})
</script>

<style scoped>
.profile-hero-grid {
  display: grid;
  grid-template-columns: 1.55fr 1fr;
  gap: 16px;
}
.hero-main {
  padding: 20px 22px;
}
.hero-inner {
  position: relative;
  z-index: 1;
}
.hero-top-row {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}
.hero-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
}
.hero-pill {
  font-size: 12px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.20);
  color: #FFFFFF;
}
.hero-pill.is-soft {
  background: rgba(255, 255, 255, 0.12);
  font-weight: 500;
}
.hero-link {
  border: none;
  background: transparent;
  color: #E2F5EE;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  padding: 2px 4px;
}
.hero-link:hover {
  color: #FFFFFF;
  text-decoration: underline;
}
.hero-metrics {
  display: flex;
  align-items: center;
  gap: 28px;
  margin: 18px 0 16px;
  flex-wrap: wrap;
}
.hm-label {
  font-size: 12.5px;
  color: rgba(255, 255, 255, 0.78);
}
.hm-val {
  font-size: 32px;
  font-weight: 700;
  line-height: 1.15;
  margin: 4px 0 3px;
}
.hm-val small {
  font-size: 14px;
  font-weight: 500;
  opacity: 0.85;
}
.hm-val.is-warm {
  color: #FFD0B3;
}
.hm-sub {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.72);
}
.hm-divider {
  width: 1px;
  height: 52px;
  background: rgba(255, 255, 255, 0.18);
}
.hero-status-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}
.hs-tag {
  font-size: 12px;
  padding: 3px 10px;
  border-radius: 6px;
  background: rgba(255, 255, 255, 0.12);
  color: #EAF7F2;
  font-variant-numeric: tabular-nums;
}
.hs-tag.is-locked {
  background: rgba(232, 122, 62, 0.34);
  color: #FFE7D8;
}
.hero-info-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  padding: 0;
  border-radius: 50%;
  border: 1px solid rgba(255, 255, 255, 0.36);
  background: rgba(255, 255, 255, 0.12);
  color: #FFFFFF;
  cursor: pointer;
}

/* BMI 分段色条指针卡 */
.bmi-card {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}
.bmi-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 10px;
}
.bmi-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--app-text);
}
.bmi-sub {
  font-size: 12.5px;
  color: var(--app-text-secondary);
  margin-top: 3px;
}
.bmi-num {
  font-size: 32px;
  font-weight: 700;
  line-height: 1;
}
.bmi-num.is-under { color: #5B8BA6; }
.bmi-num.is-normal { color: #1F7A61; }
.bmi-num.is-over { color: #E87A3E; }
.bmi-num.is-obese { color: #C05252; }

.bmi-meter {
  position: relative;
  padding-top: 16px;
  margin: 14px 0 10px;
}
.bmi-pointer {
  position: absolute;
  top: 2px;
  transform: translateX(-50%);
  transition: left 0.45s ease;
}
.pointer-dot {
  display: block;
  width: 12px;
  height: 12px;
  border-radius: 50%;
  background: #1B2A24;
  border: 2px solid #FFFFFF;
  box-shadow: 0 2px 6px rgba(0, 0, 0, 0.25);
}
.bmi-segments {
  display: flex;
  height: 10px;
  border-radius: 999px;
  overflow: hidden;
  gap: 2px;
}
.seg {
  height: 100%;
}
.seg-under { background: #7AA8C4; }
.seg-normal { background: #2E9B7B; }
.seg-over { background: #E89A4B; }
.seg-obese { background: #C96B6B; }
.bmi-ticks {
  display: flex;
  justify-content: space-between;
  font-size: 11px;
  color: var(--app-text-muted);
  margin-top: 6px;
}
.bmi-legend {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: var(--app-text-secondary);
}
.bmi-legend span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}
.bmi-legend i {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
}

/* 营养素环形图 */
.macro-donut-wrap {
  position: relative;
  display: flex;
  justify-content: center;
  margin-bottom: 12px;
}
.macro-donut {
  width: 150px;
  height: 150px;
}
.macro-center {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  pointer-events: none;
}
.mc-val {
  font-size: 20px;
  font-weight: 700;
  color: var(--app-text);
  line-height: 1.1;
}
.mc-sub {
  font-size: 11px;
  color: var(--app-text-muted);
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
  gap: 10px;
}
.macro-bars {
  display: flex;
  flex-direction: column;
  gap: 15px;
}
.macro-head {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
  color: var(--app-text-secondary);
  margin-bottom: 8px;
}
.macro-head strong {
  color: var(--app-text);
}
.side-section-title {
  margin: 18px 0 10px;
  padding-top: 14px;
  border-top: 1px solid #EAEEEC;
  text-align: left;
  font-size: 13px;
  font-weight: 600;
  color: var(--app-text);
}
.tag-group {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.muted {
  font-size: 13px;
  color: var(--app-text-muted);
}
.warn-line {
  font-size: 13px;
  line-height: 1.5;
}
.col-gap {
  margin-bottom: 0;
}

@media (max-width: 1050px) {
  .profile-hero-grid {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 1200px) {
  .col-gap {
    margin-bottom: 14px;
  }
}
@media (max-width: 520px) {
  .hm-divider {
    display: none;
  }
}
</style>
