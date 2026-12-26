<template>
  <div class="page-wrap">
    <el-card shadow="never">
      <template #header>
        <div class="card-head">
          <div class="filters">
            <el-input v-model="query.keyword" placeholder="搜索运动名称" clearable style="width: 170px;" @keyup.enter="loadExercises" @clear="loadExercises" />
            <el-select v-model="query.category" placeholder="全部分类" clearable style="width: 120px;" @change="loadExercises">
              <el-option label="CARDIO 有氧" value="CARDIO" />
              <el-option label="STRENGTH 力量" value="STRENGTH" />
              <el-option label="FLEXIBILITY 拉伸" value="FLEXIBILITY" />
              <el-option label="DAILY 日常" value="DAILY" />
            </el-select>
            <el-select v-model="query.intensity" placeholder="全部强度" clearable style="width: 112px;" @change="loadExercises">
              <el-option label="LOW 低" value="LOW" />
              <el-option label="MEDIUM 中" value="MEDIUM" />
              <el-option label="HIGH 高" value="HIGH" />
            </el-select>
            <el-select v-model="query.enabled" placeholder="全部状态" clearable style="width: 110px;" @change="loadExercises">
              <el-option label="正常" :value="1" />
              <el-option label="已停用" :value="0" />
            </el-select>
            <el-button @click="loadExercises">筛选</el-button>
          </div>
          <el-button type="primary" @click="openEdit(null)">新增运动</el-button>
        </div>
      </template>

      <div class="table-scroll">
        <el-table :data="exercises" size="small" stripe max-height="560">
          <el-table-column prop="id" label="ID" width="58" />
          <el-table-column prop="name" label="运动名称" min-width="165" />
          <el-table-column prop="category" label="分类" width="108" />
          <el-table-column prop="metValue" label="MET" width="70" />
          <el-table-column prop="intensity" label="强度" width="80" />
          <el-table-column prop="defaultDurationMin" label="默认时长(分)" width="104" />
          <el-table-column prop="guideTips" label="动作指导与提示" min-width="180" />
          <el-table-column label="状态" width="78">
            <template #default="{ row }">
              <el-tag size="small" :type="row.enabled === 1 ? 'success' : 'info'" effect="plain">
                {{ row.enabled === 1 ? '正常' : '已停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="150">
            <template #default="{ row }">
              <div class="op-btns">
                <el-button size="small" plain @click="openEdit(row)">编辑</el-button>
                <el-popconfirm title="若已被引用将自动安全停用，确认继续？" @confirm="removeExercise(row.id)">
                  <template #reference>
                    <el-button size="small" type="danger" plain>删除/停用</el-button>
                  </template>
                </el-popconfirm>
              </div>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑运动项目' : '新增运动项目'" width="92%" style="max-width: 520px;">
      <el-form :model="form" label-width="105px">
        <el-form-item label="运动名称"><el-input v-model="form.name" /></el-form-item>
        <el-row :gutter="10">
          <el-col :xs="24" :sm="12">
            <el-form-item label="分类">
              <el-select v-model="form.category" style="width: 100%">
                <el-option label="CARDIO" value="CARDIO" />
                <el-option label="STRENGTH" value="STRENGTH" />
                <el-option label="FLEXIBILITY" value="FLEXIBILITY" />
                <el-option label="DAILY" value="DAILY" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="强度">
              <el-select v-model="form.intensity" style="width: 100%">
                <el-option label="LOW" value="LOW" />
                <el-option label="MEDIUM" value="MEDIUM" />
                <el-option label="HIGH" value="HIGH" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="MET 值"><el-input-number v-model="form.metValue" :min="1" :max="18" :step="0.2" style="width: 100%" /></el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="默认时长(分)"><el-input-number v-model="form.defaultDurationMin" :min="5" :max="180" :step="5" style="width: 100%" /></el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="低冲击护关节">
          <el-radio-group v-model="form.lowImpact">
            <el-radio :value="1">是</el-radio>
            <el-radio :value="0">否</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="动作提示"><el-input v-model="form.guideTips" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.enabled">
            <el-radio :value="1">正常</el-radio>
            <el-radio :value="0">已停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../../api'

const exercises = ref([])
const dialogVisible = ref(false)
const query = reactive({ keyword: '', category: '', intensity: '', enabled: null })

const emptyForm = () => ({
  id: null,
  name: '',
  category: 'CARDIO',
  metValue: 4.5,
  intensity: 'MEDIUM',
  defaultDurationMin: 30,
  lowImpact: 1,
  contraindicationsJson: '[]',
  tagsJson: '[]',
  guideTips: '',
  enabled: 1
})
const form = reactive(emptyForm())

async function loadExercises() {
  const params = {}
  if (query.keyword) params.keyword = query.keyword
  if (query.category) params.category = query.category
  if (query.intensity) params.intensity = query.intensity
  if (query.enabled !== null && query.enabled !== '') params.enabled = query.enabled
  exercises.value = (await api.adminExercises(params)) || []
}

function openEdit(row) {
  Object.assign(form, row ? { ...row } : emptyForm())
  dialogVisible.value = true
}

async function save() {
  await api.saveExercise({ ...form })
  dialogVisible.value = false
  ElMessage.success('运动项目已保存')
  await loadExercises()
}

async function removeExercise(id) {
  const res = await api.deleteExercise(id)
  ElMessage.success(res?.message || '操作成功')
  await loadExercises()
}

onMounted(loadExercises)
</script>

<style scoped>
.card-head {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
}
.filters {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.op-btns {
  display: flex;
  gap: 6px;
}
.op-btns :deep(.el-button + .el-button) {
  margin-left: 0;
}
</style>
