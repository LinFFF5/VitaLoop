<template>
  <el-row :gutter="18">
    <el-col :xs="24" :lg="10">
      <el-card shadow="never">
        <template #header><strong>向营养师发起运动饮食咨询</strong></template>
        <el-form :model="form" label-position="top">
          <el-form-item label="选择已认证营养师">
            <el-select v-model="form.dietitianId" placeholder="请选择营养师" style="width: 100%">
              <el-option
                v-for="d in dietitians"
                :key="d.userId"
                :label="`${d.realName}（${d.specialty}）`"
                :value="d.userId"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="咨询主题">
            <el-input v-model="form.questionTitle" placeholder="例如：运动后饥饿感明显如何微调晚餐？" />
          </el-form-item>
          <el-form-item label="问题描述">
            <el-input v-model="form.questionContent" type="textarea" :rows="4" placeholder="请描述近期饮食执行或运动体感情况" />
          </el-form-item>
          <el-button type="primary" :loading="submitting" @click="submit">提交咨询</el-button>
        </el-form>
      </el-card>
    </el-col>

    <el-col :xs="24" :lg="14">
      <el-card shadow="never">
        <template #header><strong>我的咨询与干预回复记录</strong></template>
        <el-empty v-if="!list.length" description="暂无咨询记录" />
        <div v-else class="consult-list">
          <div v-for="c in list" :key="c.id" class="consult-item">
            <div class="consult-top">
              <strong>{{ c.questionTitle }}</strong>
              <el-tag size="small" :type="c.status === 'REPLIED' ? 'success' : 'warning'" effect="plain">
                {{ c.status === 'REPLIED' ? '已回复' : '待回复' }}
              </el-tag>
            </div>
            <p class="q-text">{{ c.questionContent }}</p>
            <el-alert
              v-if="c.replyContent"
              :title="`营养师回复：${c.replyContent}`"
              type="success"
              :closable="false"
            />
          </div>
        </div>
      </el-card>
    </el-col>
  </el-row>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'

const dietitians = ref([])
const list = ref([])
const submitting = ref(false)
const form = reactive({ dietitianId: null, questionTitle: '', questionContent: '' })

async function loadData() {
  const [dList, cList] = await Promise.all([api.listApprovedDietitians(), api.myConsultations()])
  dietitians.value = dList || []
  if (dietitians.value.length && !form.dietitianId) {
    form.dietitianId = dietitians.value[0].userId
  }
  list.value = cList || []
}

async function submit() {
  if (!form.dietitianId || !form.questionTitle || !form.questionContent) {
    return ElMessage.warning('请完整填写咨询信息')
  }
  submitting.value = true
  try {
    await api.createConsultation(form)
    form.questionTitle = ''
    form.questionContent = ''
    ElMessage.success('咨询已发送给营养师')
    await loadData()
  } finally {
    submitting.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.consult-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.consult-item {
  border: 1px solid var(--app-border);
  border-radius: 10px;
  padding: 14px;
  background: var(--app-surface-muted);
}
.consult-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.q-text {
  font-size: 13px;
  color: #475569;
  margin: 8px 0;
}
</style>
