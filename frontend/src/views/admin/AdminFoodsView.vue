<template>
  <div class="page-wrap">
    <el-card shadow="never">
      <template #header>
        <div class="card-head">
          <div class="filters">
            <el-input v-model="query.keyword" placeholder="搜索食物名称" clearable style="width: 180px;" @keyup.enter="loadFoods" @clear="loadFoods" />
            <el-select v-model="query.category" placeholder="全部分类" clearable style="width: 130px;" @change="loadFoods">
              <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
            </el-select>
            <el-select v-model="query.enabled" placeholder="全部状态" clearable style="width: 115px;" @change="loadFoods">
              <el-option label="正常" :value="1" />
              <el-option label="已停用" :value="0" />
            </el-select>
            <el-button @click="loadFoods">筛选</el-button>
          </div>
          <el-button type="primary" @click="openEdit(null)">新增食物</el-button>
        </div>
      </template>

      <div class="table-scroll">
        <el-table :data="foods" size="small" stripe max-height="560" style="width: 100%;">
          <el-table-column prop="id" label="ID" width="50" />
          <el-table-column prop="name" label="食物名称" min-width="120" show-overflow-tooltip />
          <el-table-column prop="category" label="分类" width="84" />
          <el-table-column prop="caloriesPer100g" label="热量" width="66" />
          <el-table-column prop="carbsPer100g" label="碳水" width="60" />
          <el-table-column prop="proteinPer100g" label="蛋白" width="60" />
          <el-table-column prop="fatPer100g" label="脂肪" width="60" />
          <el-table-column prop="giLevel" label="GI" width="72" />
          <el-table-column label="适用餐次" width="110">
            <template #default="{ row }">{{ formatMealTypes(row.mealTypes) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="72">
            <template #default="{ row }">
              <el-tag size="small" :type="row.enabled === 1 ? 'success' : 'info'" effect="plain">
                {{ row.enabled === 1 ? '正常' : '已停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="156">
            <template #default="{ row }">
              <div class="op-btns">
                <el-button size="small" plain @click="openEdit(row)">编辑</el-button>
                <el-popconfirm title="若已被引用将自动安全停用，确认继续？" @confirm="removeFood(row.id)">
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑食物条目' : '新增食物条目'" width="92%" style="max-width: 520px;">
      <el-form :model="form" label-width="105px">
        <el-form-item label="食物名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="分类">
          <el-select v-model="form.category" style="width: 100%">
            <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-row :gutter="10">
          <el-col :xs="24" :sm="12">
            <el-form-item label="热量/100g"><el-input-number v-model="form.caloriesPer100g" :min="0" :max="950" style="width: 100%" /></el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="碳水/100g"><el-input-number v-model="form.carbsPer100g" :min="0" :max="100" :step="0.5" style="width: 100%" /></el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="蛋白/100g"><el-input-number v-model="form.proteinPer100g" :min="0" :max="100" :step="0.5" style="width: 100%" /></el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="脂肪/100g"><el-input-number v-model="form.fatPer100g" :min="0" :max="100" :step="0.5" style="width: 100%" /></el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="10">
          <el-col :xs="24" :sm="12">
            <el-form-item label="GI 等级">
              <el-select v-model="form.giLevel" style="width: 100%">
                <el-option label="LOW (低)" value="LOW" />
                <el-option label="MEDIUM (中)" value="MEDIUM" />
                <el-option label="HIGH (高)" value="HIGH" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="默认克重(g)">
              <el-input-number v-model="form.defaultPortionG" :min="10" :max="600" :step="10" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="适用餐次"><el-input v-model="form.mealTypes" placeholder="BREAKFAST,LUNCH,DINNER,SNACK" /></el-form-item>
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

const categories = ['主食', '肉蛋奶', '蔬菜水果', '豆制品坚果', '复合菜肴', '饮品汤品']
const foods = ref([])
const dialogVisible = ref(false)
const query = reactive({ keyword: '', category: '', enabled: null })

const emptyForm = () => ({
  id: null,
  name: '',
  category: '主食',
  caloriesPer100g: 100,
  carbsPer100g: 15,
  proteinPer100g: 5,
  fatPer100g: 2,
  giLevel: 'MEDIUM',
  defaultPortionG: 150,
  mealTypes: 'LUNCH,DINNER',
  tagsJson: '[]',
  allergensJson: '[]',
  enabled: 1
})
const form = reactive(emptyForm())

async function loadFoods() {
  const params = {}
  if (query.keyword) params.keyword = query.keyword
  if (query.category) params.category = query.category
  if (query.enabled !== null && query.enabled !== '') params.enabled = query.enabled
  foods.value = (await api.adminFoods(params)) || []
}

function openEdit(row) {
  Object.assign(form, row ? { ...row } : emptyForm())
  dialogVisible.value = true
}

async function save() {
  await api.saveFood({ ...form })
  dialogVisible.value = false
  ElMessage.success('食物条目已保存')
  await loadFoods()
}

async function removeFood(id) {
  const res = await api.deleteFood(id)
  ElMessage.success(res?.message || '操作成功')
  await loadFoods()
}

function formatMealTypes(raw) {
  if (!raw) return '-'
  const map = { BREAKFAST: '早', LUNCH: '午', DINNER: '晚', SNACK: '加' }
  return String(raw)
    .split(',')
    .map((s) => map[s.trim().toUpperCase()] || s.trim())
    .join(' / ')
}

onMounted(loadFoods)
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
