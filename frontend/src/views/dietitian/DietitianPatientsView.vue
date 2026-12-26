<template>
  <div class="page-wrap">
    <!-- 顶部 3 个汇总卡 -->
    <div class="kpi-grid-3">
      <el-card shadow="never">
        <div class="kpi-top">
          <span class="k-label">绑定学员总数</span>
          <span class="icon-badge is-green"><el-icon><UserFilled /></el-icon></span>
        </div>
        <div class="k-val">{{ patients.length }}</div>
      </el-card>
      <el-card shadow="never">
        <div class="kpi-top">
          <span class="k-label">高风险预警人数</span>
          <span class="icon-badge is-danger"><el-icon><WarningFilled /></el-icon></span>
        </div>
        <div class="k-val" :class="{ 'val-danger': highRiskCount > 0 }">{{ highRiskCount }}</div>
      </el-card>
      <el-card shadow="never">
        <div class="kpi-top">
          <span class="k-label">7 天锁定期人数</span>
          <span class="icon-badge is-orange"><el-icon><Lock /></el-icon></span>
        </div>
        <div class="k-val" :class="{ 'val-warm': lockedCount > 0 }">{{ lockedCount }}</div>
      </el-card>
    </div>

    <el-card shadow="never" style="margin-top: 16px;">
      <template #header>
        <div class="head-row">
          <div class="title-cluster">
            <span class="head-title">学员风险监测列表</span>
            <el-popover trigger="click" placement="bottom" :width="290">
              <template #reference>
                <button type="button" class="info-icon-btn" aria-label="预警规则说明">
                  <el-icon><InfoFilled /></el-icon>
                </button>
              </template>
              <div class="popover-copy">
                <div>实时置顶权重：极端体征异常(+40)、近 7 天关节不适(+30)、近期体重骤降(+20)、依从率 &lt; 50%(+10)。</div>
                <div style="margin-top: 6px;">人工干预下发后开启 <strong>7 天锁定期</strong>，期间冻结自动校准覆盖。</div>
              </div>
            </el-popover>
          </div>
        </div>
      </template>

      <div class="table-scroll">
        <el-table :data="patients" size="small" :row-class-name="rowClassName">
          <el-table-column prop="nickname" label="学员" min-width="148">
            <template #default="{ row }">
              <div class="patient-cell">
                <span class="avatar-dot" :class="avatarClass(row.riskLevel)">
                  {{ (row.nickname || '?').slice(0, 1) }}
                </span>
                <div class="patient-meta">
                  <strong>{{ row.nickname }}</strong>
                  <small>{{ row.username }}</small>
                </div>
              </div>
            </template>
          </el-table-column>

          <el-table-column label="风险预警" min-width="210">
            <template #default="{ row }">
              <div class="risk-top">
                <el-tag size="small" :type="riskTagType(row.riskLevel)" effect="plain">
                  {{ riskLabel(row.riskLevel) }} · {{ row.riskScore || 0 }}
                </el-tag>
                <el-tag v-if="row.lockedByDietitian" size="small" type="warning" effect="plain">
                  锁定剩 {{ row.lockRemainingDays }} 天
                </el-tag>
              </div>
              <div v-if="row.riskReasons?.length" class="risk-reasons">
                {{ row.riskReasons.join(' · ') }}
              </div>
            </template>
          </el-table-column>

          <el-table-column label="画像 / 目标" width="140">
            <template #default="{ row }">
              <span class="tabular">v{{ row.profile?.version }}</span> · {{ goalLabel(row.profile?.goalType) }}
            </template>
          </el-table-column>

          <el-table-column label="饮食 / 运动目标" width="160">
            <template #default="{ row }">
              <div class="tabular">{{ row.profile?.dailyCalorieTarget }} kcal</div>
              <div class="sub-muted tabular">运动 {{ row.profile?.dailyExerciseBurnTarget }} kcal</div>
            </template>
          </el-table-column>

          <!-- 拉宽依从率列改为双行紧凑小进度条，避免文字换行 -->
          <el-table-column label="近 7 天依从率" width="190">
            <template #default="{ row }">
              <div class="adh-rows">
                <div class="adh-line">
                  <span class="adh-name">饮食</span>
                  <el-progress
                    :percentage="clampPct(row.weeklySummary?.dietAdherencePercent)"
                    :stroke-width="6"
                    :show-text="false"
                    color="#3A7CA5"
                    class="adh-bar"
                  />
                  <span class="adh-val">{{ formatPct(row.weeklySummary?.dietAdherencePercent) }}%</span>
                </div>
                <div class="adh-line">
                  <span class="adh-name">运动</span>
                  <el-progress
                    :percentage="clampPct(row.weeklySummary?.exerciseAdherencePercent)"
                    :stroke-width="6"
                    :show-text="false"
                    color="#E87A3E"
                    class="adh-bar"
                  />
                  <span class="adh-val">{{ formatPct(row.weeklySummary?.exerciseAdherencePercent) }}%</span>
                </div>
              </div>
            </template>
          </el-table-column>

          <el-table-column label="操作" width="175">
            <template #default="{ row }">
              <div class="op-btns">
                <el-button size="small" plain @click="$router.push(`/dietitian/patients/${row.userId}`)">查看详情</el-button>
                <el-button size="small" type="primary" @click="openIntervene(row)">干预微调</el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </el-card>

    <el-dialog v-model="interveneDialog" title="营养师人工干预微调" width="92%" style="max-width: 480px;">
      <el-form :model="interveneForm" label-width="125px">
        <el-form-item label="目标学员">{{ interveneForm.nickname }}</el-form-item>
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
          <el-input v-model="interveneForm.reason" type="textarea" :rows="3" placeholder="说明本次调整目的，下发后开启 7 天锁定期" />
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
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../../api'

const patients = ref([])
const interveneDialog = ref(false)

const highRiskCount = computed(() => patients.value.filter((p) => p.riskLevel === 'HIGH').length)
const lockedCount = computed(() => patients.value.filter((p) => p.lockedByDietitian).length)

const interveneForm = reactive({
  userId: null,
  nickname: '',
  bmr: 900,
  dailyCalorieTarget: 1800,
  dailyExerciseBurnTarget: 300,
  carbRatio: 40,
  proteinRatio: 35,
  fatRatio: 25,
  reason: ''
})

async function loadData() {
  patients.value = (await api.dietitianPatients()) || []
}

function rowClassName({ row }) {
  return row.riskLevel === 'HIGH' ? 'risk-row-high' : ''
}

function openIntervene(row) {
  Object.assign(interveneForm, {
    userId: row.userId,
    nickname: row.nickname,
    bmr: row.profile?.bmr || 900,
    dailyCalorieTarget: row.profile.dailyCalorieTarget,
    dailyExerciseBurnTarget: row.profile.dailyExerciseBurnTarget,
    carbRatio: row.profile.carbRatio,
    proteinRatio: row.profile.proteinRatio,
    fatRatio: row.profile.fatRatio,
    reason: ''
  })
  interveneDialog.value = true
}

async function submitIntervene() {
  await api.interveneUser(interveneForm)
  interveneDialog.value = false
  ElMessage.success('已下发营养师干预并开启 7 天保护锁定期')
  await loadData()
}

function clampPct(v) {
  const n = Number(v || 0)
  return Math.max(0, Math.min(100, Math.round(n)))
}
function formatPct(v) {
  return Number(v || 0).toFixed(1)
}
function riskLabel(lvl) {
  return { HIGH: '高风险', MEDIUM: '中风险', NORMAL: '正常' }[lvl] || '正常'
}
function riskTagType(lvl) {
  return lvl === 'HIGH' ? 'danger' : lvl === 'MEDIUM' ? 'warning' : 'success'
}
function avatarClass(lvl) {
  return lvl === 'HIGH' ? 'is-high' : lvl === 'MEDIUM' ? 'is-med' : 'is-norm'
}
function goalLabel(g) {
  return { FAT_LOSS: '减脂', MUSCLE_GAIN: '增肌', BLOOD_SUGAR_CONTROL: '控糖', BALANCED: '均衡' }[g] || g
}

onMounted(loadData)
</script>

<style scoped>
.kpi-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}
.k-label {
  font-size: 13px;
  color: var(--app-text-secondary);
}
.k-val {
  font-size: 27px;
  font-weight: 700;
  color: var(--app-text);
  margin-top: 8px;
}
.val-danger {
  color: #C05252;
}
.val-warm {
  color: #E87A3E;
}
.patient-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}
.avatar-dot {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 700;
  flex-shrink: 0;
}
.avatar-dot.is-high {
  background: #F9E6E6;
  color: #B44848;
}
.avatar-dot.is-med {
  background: #FFF1E5;
  color: #C96A2E;
}
.avatar-dot.is-norm {
  background: #E8F4EF;
  color: #1F7A61;
}
.patient-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}
.patient-meta small {
  font-size: 11px;
  color: var(--app-text-muted);
}
.head-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.title-cluster {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}
.head-title {
  font-weight: 600;
  font-size: 14.5px;
}
.risk-top {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.risk-reasons {
  font-size: 12px;
  color: #9A4848;
  margin-top: 4px;
}
.sub-muted {
  font-size: 12px;
  color: var(--app-text-muted);
}
.adh-rows {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.adh-line {
  display: flex;
  align-items: center;
  gap: 8px;
  white-space: nowrap;
}
.adh-name {
  font-size: 12px;
  color: var(--app-text-secondary);
  width: 26px;
  flex-shrink: 0;
}
.adh-bar {
  flex: 1;
  min-width: 72px;
}
.adh-val {
  font-size: 12px;
  color: var(--app-text);
  width: 44px;
  text-align: right;
  font-variant-numeric: tabular-nums;
  flex-shrink: 0;
}
.op-btns {
  display: flex;
  gap: 6px;
}
.op-btns :deep(.el-button + .el-button) {
  margin-left: 0;
}
.bmr-hint {
  font-size: 12px;
  color: var(--app-text-muted);
  margin-top: 4px;
}
</style>
