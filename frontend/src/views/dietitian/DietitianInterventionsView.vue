<template>
  <div class="page-wrap">
    <div class="kpi-grid-3">
      <el-card shadow="never">
        <div class="k-label">累计人工干预次数</div>
        <div class="k-val">{{ records.length }}</div>
      </el-card>
      <el-card shadow="never">
        <div class="k-label">当前锁定中学员</div>
        <div class="k-val">{{ lockedCount }}</div>
      </el-card>
      <el-card shadow="never">
        <div class="k-label">绑定学员总数</div>
        <div class="k-val">{{ patients.length }}</div>
      </el-card>
    </div>

    <el-card shadow="never" style="margin-top: 16px;">
      <template #header>
        <div class="card-head">
          <div class="title-cluster">
            <span class="head-title">干预与 7 天锁定记录</span>
            <el-popover trigger="click" placement="bottom" :width="280">
              <template #reference>
                <button type="button" class="info-icon-btn" aria-label="锁定记录说明">
                  <el-icon><InfoFilled /></el-icon>
                </button>
              </template>
              <div class="popover-copy">
                基于绑定学员演进快照实时汇总历次人工干预记录；自最近一次干预起 168 小时内自动校准处于冻结状态。
              </div>
            </el-popover>
          </div>
          <el-button size="small" plain @click="$router.push('/dietitian/patients')">去学员列表发起干预</el-button>
        </div>
      </template>

      <el-empty v-if="!loading && !records.length" description="暂无人工干预历史记录">
        <el-button type="primary" plain @click="$router.push('/dietitian/patients')">前往学员监测与预警</el-button>
      </el-empty>

      <div v-else class="table-scroll">
        <el-table :data="records" size="small" stripe v-loading="loading">
          <el-table-column label="学员" width="130">
            <template #default="{ row }">
              <a class="subtle-link" @click="$router.push(`/dietitian/patients/${row.userId}`)">
                {{ row.nickname }}
              </a>
            </template>
          </el-table-column>
          <el-table-column label="版本" width="66">
            <template #default="{ row }">v{{ row.version }}</template>
          </el-table-column>
          <el-table-column label="饮食目标变更" width="150">
            <template #default="{ row }">
              {{ row.prevCalorieTarget ? `${row.prevCalorieTarget} → ` : '' }}{{ row.newCalorieTarget }} kcal
            </template>
          </el-table-column>
          <el-table-column label="运动目标变更" width="150">
            <template #default="{ row }">
              {{ row.prevExerciseBurnTarget ? `${row.prevExerciseBurnTarget} → ` : '' }}{{ row.newExerciseBurnTarget }} kcal
            </template>
          </el-table-column>
          <el-table-column label="当前锁定状态" width="128">
            <template #default="{ row }">
              <el-tag v-if="row.lockedByDietitian" size="small" type="warning" effect="plain">
                锁定剩 {{ row.lockRemainingDays }} 天
              </el-tag>
              <el-tag v-else size="small" type="info" effect="plain">已解锁</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="triggerReason" label="干预说明" min-width="200" />
          <el-table-column label="下发时间" width="142">
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
        </el-table>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../../api'

const patients = ref([])
const records = ref([])
const loading = ref(false)

const lockedCount = computed(() => patients.value.filter((p) => p.lockedByDietitian).length)

async function loadData() {
  loading.value = true
  try {
    const pList = (await api.dietitianPatients()) || []
    patients.value = pList
    const details = await Promise.all(
      pList.map((p) => api.dietitianPatientDetail(p.userId).catch(() => null))
    )
    const rows = []
    for (const d of details) {
      if (!d?.history) continue
      for (const h of d.history) {
        if (h.triggerType === 'DIETITIAN_INTERVENTION') {
          rows.push({
            id: `${d.userId}-${h.id}`,
            userId: d.userId,
            nickname: d.nickname,
            version: h.version,
            prevCalorieTarget: h.prevCalorieTarget,
            newCalorieTarget: h.newCalorieTarget,
            prevExerciseBurnTarget: h.prevExerciseBurnTarget,
            newExerciseBurnTarget: h.newExerciseBurnTarget,
            triggerReason: h.triggerReason,
            createdAt: h.createdAt,
            lockedByDietitian: d.lockedByDietitian,
            lockRemainingDays: d.lockRemainingDays
          })
        }
      }
    }
    rows.sort((a, b) => String(b.createdAt || '').localeCompare(String(a.createdAt || '')))
    records.value = rows
  } finally {
    loading.value = false
  }
}

function formatTime(dt) {
  return dt ? String(dt).replace('T', ' ').slice(0, 16) : '-'
}

onMounted(loadData)
</script>

<style scoped>
.k-label {
  font-size: 13px;
  color: var(--app-text-secondary);
}
.k-val {
  font-size: 25px;
  font-weight: 700;
  color: var(--app-text);
  margin-top: 8px;
}
.card-head {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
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
</style>
