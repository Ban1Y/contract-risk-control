<template>
  <div class="wb-page supplier-page">
    <div class="wb-page-head">
      <div class="wb-page-heading">
        <span class="wb-eyebrow">VENDOR GOVERNANCE</span>
        <h1 class="wb-title">供应商管理</h1>
        <p class="wb-subtitle">维护供应商基础信息与信用评分，信用分将参与合同风控等级判定。</p>
      </div>
      <div class="wb-actions">
        <el-button v-if="userStore.canManage" type="primary" :icon="Plus" @click="openCreateDialog">
          新增供应商
        </el-button>
      </div>
    </div>

    <section class="filter-card">
      <div class="filter-head">
        <div class="filter-heading">
          <span class="filter-title">筛选条件</span>
          <span class="filter-hint">按供应商名称或状态快速定位</span>
        </div>
        <el-button text :icon="Refresh" @click="handleReset">清空条件</el-button>
      </div>
      <el-form :model="filterForm" inline label-width="auto" class="filter-form">
        <el-form-item label="供应商名称">
          <el-input v-model="filterForm.supplierName" placeholder="输入名称搜索" clearable class="filter-input" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filterForm.status" placeholder="全部状态" clearable class="filter-select">
            <el-option label="启用" :value="1" />
            <el-option label="禁用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        </el-form-item>
      </el-form>
    </section>

    <section class="table-card">
      <el-table :data="tableData" v-loading="loading" row-key="id" class="supplier-table">
        <el-table-column prop="supplierName" label="供应商名称" min-width="180" show-overflow-tooltip />
        <el-table-column prop="taxNo" label="税号" width="170" show-overflow-tooltip>
          <template #default="{ row }">{{ row.taxNo || '-' }}</template>
        </el-table-column>
        <el-table-column prop="contactPerson" label="联系人" width="110">
          <template #default="{ row }">{{ row.contactPerson || '-' }}</template>
        </el-table-column>
        <el-table-column prop="contactPhone" label="联系电话" width="136">
          <template #default="{ row }">{{ row.contactPhone || '-' }}</template>
        </el-table-column>
        <el-table-column prop="creditScore" label="信用分" width="104" align="center">
          <template #default="{ row }">
            <el-tag :type="creditTagType(row.creditScore)" effect="light" size="small">
              {{ row.creditScore != null ? Number(row.creditScore).toFixed(0) : '-' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="92" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="light" size="small">
              {{ row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="168">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="220" align="center">
          <template #default="{ row }">
            <el-button
              v-if="userStore.canManage"
              text
              type="primary"
              size="small"
              :icon="Edit"
              @click="openEditDialog(row)"
            >编辑</el-button>
            <el-switch
              v-if="userStore.canManage"
              :model-value="row.status === 1"
              :loading="statusLoading === row.id"
              size="small"
              @change="(val: string | number | boolean) => handleToggleStatus(row, val as boolean)"
            />
            <el-popconfirm
              v-if="userStore.canManage"
              title="确定删除此供应商？"
              confirm-button-text="确认删除"
              cancel-button-text="取消"
              @confirm="handleDelete(row)"
            >
              <template #reference>
                <el-button text type="danger" size="small" :icon="Delete">删除</el-button>
              </template>
            </el-popconfirm>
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

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑供应商' : '新增供应商'"
      :width="560"
      destroy-on-close
    >
      <el-form ref="formRef" :model="formData" :rules="formRules" label-position="top">
        <el-form-item label="供应商名称" prop="supplierName">
          <el-input v-model="formData.supplierName" placeholder="输入供应商全称" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="税号" prop="taxNo">
              <el-input v-model="formData.taxNo" placeholder="统一社会信用代码" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="信用分" prop="creditScore">
              <el-input v-model.number="formData.creditScore" type="number" :min="0" :max="100" placeholder="0-100" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="联系人" prop="contactPerson">
              <el-input v-model="formData.contactPerson" placeholder="联系人姓名" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话" prop="contactPhone">
              <el-input v-model="formData.contactPhone" placeholder="手机或座机" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="地址" prop="address">
          <el-input v-model="formData.address" placeholder="供应商办公地址" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="handleSubmit">
          {{ editingId ? '保存修改' : '确认创建' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Search, Refresh, Edit, Delete } from '@element-plus/icons-vue'
import {
  getSupplierList,
  createSupplier,
  updateSupplier,
  updateSupplierStatus,
  deleteSupplier
} from '@/api/supplier'
import type { SupplierItem } from '@/api/supplier'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()

const loading = ref(false)
const submitLoading = ref(false)
const statusLoading = ref(0)
const tableData = ref<SupplierItem[]>([])
const dialogVisible = ref(false)
const editingId = ref<number | undefined>(undefined)

const filterForm = reactive({
  supplierName: '',
  status: undefined as number | undefined
})

const pagination = reactive({
  current: 1,
  pageSize: 10,
  total: 0
})

const formRef = ref()
const formData = reactive({
  supplierName: '',
  taxNo: '',
  contactPerson: '',
  contactPhone: '',
  address: '',
  creditScore: undefined as number | undefined
})

const formRules = {
  supplierName: [{ required: true, message: '请输入供应商名称', trigger: 'blur' }],
  creditScore: [{ type: 'number' as const, min: 0, max: 100, message: '信用分需在 0-100 之间', trigger: 'blur' }]
}

async function fetchData() {
  loading.value = true
  try {
    const res = await getSupplierList({
      pageNum: pagination.current,
      pageSize: pagination.pageSize,
      supplierName: filterForm.supplierName || undefined,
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
  filterForm.supplierName = ''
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

function resetForm() {
  formData.supplierName = ''
  formData.taxNo = ''
  formData.contactPerson = ''
  formData.contactPhone = ''
  formData.address = ''
  formData.creditScore = undefined
}

function openCreateDialog() {
  editingId.value = undefined
  resetForm()
  dialogVisible.value = true
}

function openEditDialog(row: SupplierItem) {
  editingId.value = row.id
  formData.supplierName = row.supplierName
  formData.taxNo = row.taxNo || ''
  formData.contactPerson = row.contactPerson || ''
  formData.contactPhone = row.contactPhone || ''
  formData.address = row.address || ''
  formData.creditScore = row.creditScore != null ? Number(row.creditScore) : undefined
  dialogVisible.value = true
}

async function handleSubmit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitLoading.value = true
  try {
    const payload = {
      supplierName: formData.supplierName,
      taxNo: formData.taxNo || undefined,
      contactPerson: formData.contactPerson || undefined,
      contactPhone: formData.contactPhone || undefined,
      address: formData.address || undefined,
      creditScore: formData.creditScore
    }
    if (editingId.value) {
      await updateSupplier(editingId.value, payload)
      ElMessage.success('供应商更新成功')
    } else {
      await createSupplier(payload)
      ElMessage.success('供应商创建成功')
    }
    dialogVisible.value = false
    fetchData()
  } catch {
    // Error handled by interceptor
  } finally {
    submitLoading.value = false
  }
}

async function handleToggleStatus(row: SupplierItem, enabled: boolean) {
  statusLoading.value = row.id
  try {
    await updateSupplierStatus(row.id, enabled ? 1 : 0)
    ElMessage.success(enabled ? '供应商已启用' : '供应商已禁用')
    fetchData()
  } catch {
    // Error handled by interceptor
  } finally {
    statusLoading.value = 0
  }
}

async function handleDelete(row: SupplierItem) {
  try {
    await deleteSupplier(row.id)
    ElMessage.success('供应商已删除')
    fetchData()
  } catch {
    // Error handled by interceptor
  }
}

function creditTagType(score?: number): 'success' | 'warning' | 'danger' | 'info' {
  if (score === undefined || score === null) return 'info'
  const value = Number(score)
  if (value >= 80) return 'success'
  if (value >= 60) return 'warning'
  return 'danger'
}

function formatTime(value?: string): string {
  if (!value) return '-'
  try {
    return new Date(value).toLocaleString('zh-CN', {
      year: 'numeric', month: '2-digit', day: '2-digit',
      hour: '2-digit', minute: '2-digit'
    })
  } catch {
    return value
  }
}

onMounted(fetchData)
</script>

<style scoped>
.supplier-table {
  width: 100%;
}
</style>
