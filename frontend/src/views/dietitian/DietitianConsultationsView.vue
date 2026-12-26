<template>
  <div class="page-wrap">
    <el-card shadow="never">
      <template #header>
        <div class="card-head">
          <span class="head-title">学员咨询处理</span>
          <el-radio-group v-model="statusFilter" size="small">
            <el-radio-button value="ALL">全部 ({{ consultations.length }})</el-radio-button>
            <el-radio-button value="OPEN">待回复 ({{ openCount }})</el-radio-button>
            <el-radio-button value="REPLIED">已回复 ({{ repliedCount }})</el-radio-button>
          </el-radio-group>
        </div>
      </template>

      <div class="table-scroll">
        <el-table :data="filteredList" size="small" stripe>
          <el-table-column label="提问学员" width="135">
            <template #default="{ row }">
              <span>{{ patientName(row.userId) }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="questionTitle" label="咨询主题" min-width="180" />
          <el-table-column prop="questionContent" label="具体描述" min-width="220" />
          <el-table-column label="提交时间" width="142">
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="88">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 'REPLIED' ? 'success' : 'warning'" effect="plain">
                {{ row.status === 'REPLIED' ? '已回复' : '待回复' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="108">
            <template #default="{ row }">
              <el-button size="small" plain @click="openReply(row)">
                {{ row.status === 'REPLIED' ? '修改回复' : '回复建议' }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </el-card>

    <el-dialog v-model="replyDialog" title="回复学员咨询" width="92%" style="max-width: 480px;">
      <el-form :model="replyForm" label-position="top">
        <el-form-item label="咨询主题">
          <div style="font-size: 13px; color: #3B4A43;">{{ replyForm.questionTitle }}</div>
        </el-form-item>
        <el-form-item label="回复内容">
          <el-input v-model="replyForm.replyContent" type="textarea" :rows="4" placeholder="填写专业指导建议" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="replyDialog = false">取消</el-button>
        <el-button type="primary" @click="submitReply">发送回复</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../../api'

const consultations = ref([])
const nameMap = ref({})
const statusFilter = ref('ALL')
const replyDialog = ref(false)
const replyForm = reactive({ id: null, questionTitle: '', replyContent: '' })

const openCount = computed(() => consultations.value.filter((c) => c.status !== 'REPLIED').length)
const repliedCount = computed(() => consultations.value.filter((c) => c.status === 'REPLIED').length)
const filteredList = computed(() => {
  if (statusFilter.value === 'OPEN') return consultations.value.filter((c) => c.status !== 'REPLIED')
  if (statusFilter.value === 'REPLIED') return consultations.value.filter((c) => c.status === 'REPLIED')
  return consultations.value
})

async function loadData() {
  const [cList, pList] = await Promise.all([api.dietitianConsultations(), api.dietitianPatients()])
  consultations.value = cList || []
  const map = {}
  for (const p of (pList || [])) {
    map[p.userId] = p.nickname
  }
  nameMap.value = map
}

function patientName(userId) {
  return nameMap.value[userId] || `学员 #${userId}`
}

function openReply(row) {
  replyForm.id = row.id
  replyForm.questionTitle = row.questionTitle
  replyForm.replyContent = row.replyContent || ''
  replyDialog.value = true
}

async function submitReply() {
  await api.replyConsultation(replyForm.id, { replyContent: replyForm.replyContent })
  replyDialog.value = false
  ElMessage.success('回复已保存')
  await loadData()
}

function formatTime(dt) {
  return dt ? String(dt).replace('T', ' ').slice(0, 16) : '-'
}

onMounted(loadData)
</script>

<style scoped>
.card-head {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
}
.head-title {
  font-weight: 600;
  font-size: 14.5px;
}
</style>
