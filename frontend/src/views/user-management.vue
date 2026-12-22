<template>
  <div class="wb-page user-page">
    <div class="wb-page-head">
      <div class="wb-page-heading">
        <span class="wb-eyebrow">ACCESS GOVERNANCE</span>
        <h1 class="wb-title">用户管理</h1>
        <p class="wb-subtitle">管理员维护系统账号，分配角色权限、启停账号并处理密码重置。</p>
      </div>
    </div>

    <section class="filter-card">
      <div class="filter-head">
        <div class="filter-heading">
          <span class="filter-title">筛选条件</span>
          <span class="filter-hint">按用户名、姓名、邮箱、角色或状态查询</span>
        </div>
        <el-button text :icon="Refresh" @click="handleReset">清空条件</el-button>
      </div>
      <el-form :model="filterForm" inline label-width="auto" class="filter-form">
        <el-form-item label="关键字">
          <el-input v-model="filterForm.keyword" placeholder="用户名 / 姓名 / 邮箱" clearable class="filter-input" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="filterForm.role" placeholder="全部角色" clearable class="filter-select">
            <el-option v-for="item in roleOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filterForm.status" placeholder="全部状态" clearable class="filter-select">
            <el-option label="已启用" :value="1" />
            <el-option label="已禁用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        </el-form-item>
      </el-form>
    </section>

    <section class="table-card">
      <div class="table-toolbar">
        <div class="toolbar-left">
          <span class="toolbar-title">账号列表</span>
          <span v-if="tableData.length" class="count-pill">共 {{ pagination.total }} 条</span>
        </div>
        <el-button text :icon="Refresh" @click="fetchData">刷新</el-button>
      </div>

      <el-table :data="tableData" v-loading="loading" style="width: 100%" empty-text="暂无用户数据">
        <el-table-column prop="username" label="用户名" min-width="140">
          <template #default="{ row }">
            <span class="username-text">{{ row.username }}</span>
            <el-tag v-if="row.username === currentUsername" size="small" type="info" effect="plain" class="self-tag">
              当前账号
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="realName" label="姓名" min-width="110">
          <template #default="{ row }">{{ row.realName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="email" label="邮箱 / 电话" min-width="190">
          <template #default="{ row }">
            <div class="contact-cell">
              <span>{{ row.email || '-' }}</span>
              <small v-if="row.phone">{{ row.phone }}</small>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="role" label="角色" width="160">
          <template #default="{ row }">
            <el-select
              :model-value="row.role"
              size="small"
              :disabled="row.username === currentUsername"
              style="width: 130px"
              @change="(value: string) => handleRoleChange(row, value)"
            >
              <el-option v-for="item in roleOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="110" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status"
              :active-value="1"
              :inactive-value="0"
              :disabled="row.username === currentUsername"
              @change="(value: number | string | boolean) => handleStatusChange(row, Number(value))"
            />
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="170">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right" align="center">
          <template #default="{ row }">
            <el-button text type="warning" size="small" :icon="Key" @click="handleResetPassword(row)">重置密码</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="pagination.current"
          v-model:page-size="pagination.pageSize"
          :page-sizes="[10, 20, 50]"
          :total="pagination.total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Key } from '@element-plus/icons-vue'
import { getUserList, updateUserRole, updateUserStatus, resetUserPassword } from '@/api/user'
import type { UserItem } from '@/api/user'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()
const currentUsername = userStore.userInfo?.username || ''

const roleOptions = [
  { value: 'ADMIN', label: '管理员 ADMIN' },
  { value: 'FINANCE', label: '财务 FINANCE' },
  { value: 'LEGAL', label: '法务 LEGAL' },
  { value: 'USER', label: '普通用户 USER' }
]

const loading = ref(false)
const tableData = ref<UserItem[]>([])
const filterForm = reactive({
  keyword: '',
  role: '',
  status: undefined as number | undefined
})
const pagination = reactive({ current: 1, pageSize: 10, total: 0 })

async function fetchData() {
  loading.value = true
  try {
    const res = await getUserList({
      pageNum: pagination.current,
      pageSize: pagination.pageSize,
      keyword: filterForm.keyword || undefined,
      role: filterForm.role || undefined,
      status: filterForm.status
    })
    tableData.value = res.records
    pagination.total = res.total
    pagination.current = res.current
  } catch {
    tableData.value = []
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  pagination.current = 1
  fetchData()
}

function handleReset() {
  filterForm.keyword = ''
  filterForm.role = ''
  filterForm.status = undefined
  pagination.current = 1
  fetchData()
}

function handleSizeChange(size: number) {
  pagination.pageSize = size
  pagination.current = 1
  fetchData()
}

function handleCurrentChange(page: number) {
  pagination.current = page
  fetchData()
}

async function handleRoleChange(row: UserItem, role: string) {
  if (role === row.role) return
  try {
    await ElMessageBox.confirm(
      `确定将用户「${row.username}」的角色调整为 ${roleLabel(role)} 吗？`,
      '分配角色',
      { confirmButtonText: '确认调整', cancelButtonText: '取消', type: 'warning' }
    )
    await updateUserRole(row.id, role)
    ElMessage.success('角色已更新')
  } catch {
    // 取消或接口异常（接口异常由拦截器提示）
  } finally {
    fetchData()
  }
}

async function handleStatusChange(row: UserItem, status: number) {
  const label = status === 1 ? '启用' : '禁用'
  try {
    await ElMessageBox.confirm(
      `确定${label}账号「${row.username}」吗？`,
      `${label}账号`,
      { confirmButtonText: `确认${label}`, cancelButtonText: '取消', type: 'warning' }
    )
    await updateUserStatus(row.id, status)
    ElMessage.success(`账号已${label}`)
  } catch {
    // 取消或接口异常
  } finally {
    fetchData()
  }
}

async function handleResetPassword(row: UserItem) {
  try {
    const { value } = await ElMessageBox.prompt(
      `为用户「${row.username}」设置新密码（6~64 位）`,
      '重置密码',
      {
        confirmButtonText: '确认重置',
        cancelButtonText: '取消',
        inputValue: '123456',
        inputValidator: (input: string) => {
          if (!input || input.length < 6 || input.length > 64) return '密码长度需为 6~64 位'
          return true
        }
      }
    )
    await resetUserPassword(row.id, value)
    ElMessage.success('密码已重置，请通知用户尽快修改')
  } catch {
    // 取消或接口异常
  }
}

function roleLabel(role: string): string {
  return roleOptions.find(item => item.value === role)?.label || role
}

function formatTime(value?: string): string {
  if (!value) return '-'
  try {
    return new Date(value).toLocaleString('zh-CN', {
      year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit'
    })
  } catch {
    return value
  }
}

onMounted(fetchData)
</script>

<style scoped>
.filter-card {
  margin-bottom: 18px;
  padding: 0 22px 20px;
  background: var(--surface);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-card);
}

.filter-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 17px 0 15px;
  margin-bottom: 17px;
  border-bottom: 1px solid #eef2f6;
}

.filter-heading {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.filter-title {
  color: var(--text-strong);
  font-size: 13px;
  font-weight: 700;
}

.filter-hint {
  color: var(--text-subtle);
  font-size: 10px;
}

.filter-input {
  width: 220px;
}

.filter-select {
  width: 160px;
}

.table-card {
  overflow: hidden;
  background: var(--surface);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-card);
}

.table-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 17px 22px;
  border-bottom: 1px solid var(--line);
}

.toolbar-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.toolbar-title {
  color: var(--text-strong);
  font-size: 14px;
  font-weight: 700;
}

.count-pill {
  padding: 2px 8px;
  color: var(--text-muted);
  background: var(--surface-soft);
  border: 1px solid var(--line);
  border-radius: 999px;
  font-family: var(--font-mono);
  font-size: 9px;
}

.username-text {
  font-weight: 600;
  color: var(--text-main);
}

.self-tag {
  margin-left: 6px;
}

.contact-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.contact-cell small {
  color: var(--text-subtle);
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  padding: 17px 22px;
  border-top: 1px solid var(--line);
}
</style>
