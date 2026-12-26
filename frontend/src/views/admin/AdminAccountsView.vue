<template>
  <div class="page-wrap">
    <el-card shadow="never" style="margin-bottom: 16px;">
      <template #header>
        <div class="card-head">
          <span class="head-title">营养师资质审核</span>
          <span class="head-count">共 {{ dietitians.length }} 人</span>
        </div>
      </template>

      <div class="table-scroll">
        <el-table :data="dietitians" size="small" stripe>
          <el-table-column prop="realName" label="姓名" width="110" />
          <el-table-column prop="certNo" label="资质编号" width="150" />
          <el-table-column prop="specialty" label="擅长方向" min-width="200" />
          <el-table-column label="审核状态" width="110">
            <template #default="{ row }">
              <el-tag
                size="small"
                :type="row.auditStatus === 'APPROVED' ? 'success' : row.auditStatus === 'REJECTED' ? 'danger' : 'warning'"
                effect="plain"
              >
                {{ auditLabel(row.auditStatus) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="160">
            <template #default="{ row }">
              <div class="op-btns">
                <el-button size="small" type="primary" plain :disabled="row.auditStatus === 'APPROVED'" @click="audit(row.id, 'APPROVED')">通过</el-button>
                <el-button size="small" type="danger" plain :disabled="row.auditStatus === 'REJECTED'" @click="audit(row.id, 'REJECTED')">驳回</el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </el-card>

    <el-card shadow="never">
      <template #header>
        <div class="card-head">
          <span class="head-title">全平台账号管理</span>
          <span class="head-count">共 {{ users.length }} 个账号</span>
        </div>
      </template>

      <div class="table-scroll">
        <el-table :data="users" size="small" stripe>
          <el-table-column prop="username" label="用户名" width="140" />
          <el-table-column prop="nickname" label="昵称" min-width="150" />
          <el-table-column label="角色" width="110">
            <template #default="{ row }">{{ roleLabel(row.role) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 1 ? 'success' : 'danger'" effect="plain">
                {{ row.status === 1 ? '正常' : '已禁用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="110">
            <template #default="{ row }">
              <el-button size="small" plain @click="toggleUser(row)">
                {{ row.status === 1 ? '禁用' : '启用' }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../../api'

const dietitians = ref([])
const users = ref([])

async function loadAll() {
  const [d, u] = await Promise.all([api.adminDietitians(), api.adminUsers()])
  dietitians.value = d || []
  users.value = u || []
}

async function audit(id, auditStatus) {
  await api.auditDietitian(id, {
    auditStatus,
    auditRemark: auditStatus === 'APPROVED' ? '管理员核验通过' : '资质材料待补充'
  })
  ElMessage.success('审核状态已更新')
  await loadAll()
}

async function toggleUser(row) {
  await api.toggleUserStatus(row.id, row.status === 1 ? 0 : 1)
  ElMessage.success('账号状态已更新')
  await loadAll()
}

function auditLabel(s) {
  return { APPROVED: '已通过', REJECTED: '已驳回', PENDING: '待审核' }[s] || s
}

function roleLabel(r) {
  return { ADMIN: '管理员', DIETITIAN: '营养师', USER: '普通用户' }[r] || r
}

onMounted(loadAll)
</script>

<style scoped>
.card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.head-title {
  font-weight: 600;
  font-size: 14.5px;
}
.head-count {
  font-size: 12.5px;
  color: var(--app-text-muted);
  font-variant-numeric: tabular-nums;
}
.op-btns {
  display: flex;
  gap: 6px;
}
.op-btns :deep(.el-button + .el-button) {
  margin-left: 0;
}
</style>
