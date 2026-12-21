<template>
  <div class="wb-page reimbursement-page">
    <div class="wb-page-head">
      <div class="wb-page-heading">
        <span class="wb-eyebrow">EXPENSE WORKFLOW</span>
        <h1 class="wb-title">报销管理</h1>
        <p class="wb-subtitle">基于已录入发票发起报销申请，并由财务完成通过或拒绝审批。</p>
      </div>
      <div class="wb-actions">
        <el-button type="primary" :icon="Plus" @click="openCreateDialog">新增报销单</el-button>
      </div>
    </div>

    <section class="filter-card">
      <div class="filter-head">
        <div class="filter-heading">
          <span class="filter-title">筛选条件</span>
          <span class="filter-hint">按报销单号或审批状态快速定位</span>
        </div>
        <el-button text :icon="Refresh" @click="handleReset">清空条件</el-button>
      </div>
      <el-form :model="filterForm" inline label-width="auto" class="filter-form">
        <el-form-item label="报销单号">
          <el-input v-model="filterForm.reimbursementNo" placeholder="输入单号搜索" clearable class="filter-input" />
        </el-form-item>
        <el-form-item label="审批状态">
          <el-select v-model="filterForm.status" placeholder="全部状态" clearable class="filter-select">
            <el-option label="待审批" value="PENDING" />
            <el-option label="已通过" value="APPROVED" />
            <el-option label="已拒绝" value="REJECTED" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        </el-form-item>
      </el-form>
    </section>

    <section class="table-card">
      <el-table :data="tableData" v-loading="loading" row-key="id" class="reimbursement-table">
        <el-table-column prop="reimbursementNo" label="报销单号" width="170" show-overflow-tooltip />
        <el-table-column prop="invoiceNo" label="关联发票" width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.invoiceNo || `#${row.invoiceId}` }}</template>
        </el-table-column>
        <el-table-column prop="applicantName" label="申请人" width="110">
          <template #default="{ row }">{{ row.applicantName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="department" label="部门" width="120">
          <template #default="{ row }">{{ row.department || '-' }}</template>
        </el-table-column>
        <el-table-column prop="amount" label="报销金额" width="126" align="right">
          <template #default="{ row }">{{ formatMoney(row.amount) }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="96" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" effect="light" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="approvedBy" label="审批人" width="110">
          <template #default="{ row }">{{ row.approvedBy || '-' }}</template>
        </el-table-column>
        <el-table-column prop="approvedAt" label="审批时间" width="168">
          <template #default="{ row }">{{ formatTime(row.approvedAt) }}</template>
        </el-table-column>
        <el-table-column prop="description" label="报销说明" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.description || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="196" align="center">
          <template #default="{ row }">
            <template v-if="userStore.canManage && row.status === 'PENDING'">
              <el-button text type="success" size="small" @click="handleReview(row, 'APPROVED')">通过</el-button>
              <el-button text type="danger" size="small" @click="handleReview(row, 'REJECTED')">拒绝</el-button>
            </template>
            <el-popconfirm
              v-if="userStore.canManage"
              title="确定删除此报销单？"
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

    <el-dialog v-model="dialogVisible" title="新增报销单" :width="560" destroy-on-close>
      <el-form ref="formRef" :model="formData" :rules="formRules" label-position="top">
        <el-form-item label="报销单号" prop="reimbursementNo">
          <el-input v-model="formData.reimbursementNo" placeholder="如 BX-2024-001" />
        </el-form-item>
        <el-form-item label="关联发票" prop="invoiceId">
          <el-select
            v-model="formData.invoiceId"
            placeholder="选择已录入发票"
            filterable
            style="width: 100%"
            @change="handleInvoiceChange"
          >
            <el-option
              v-for="inv in invoiceList"
              :key="inv.id"
              :label="`${inv.invoiceNo}（¥${formatMoney(inv.totalAmount)}）`"
              :value="inv.id"
            />
          </el-select>
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="报销金额" prop="amount">
              <el-input v-model.number="formData.amount" type="number" :min="0">
                <template #append>元</template>
              </el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="部门" prop="department">
              <el-input v-model="formData.department" placeholder="申请人所属部门" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="报销说明" prop="description">
          <el-input v-model="formData.description" type="textarea" :rows="3" placeholder="填写报销事由" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="handleSubmit">提交报销单</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Search, Refresh, Delete } from '@element-plus/icons-vue'
import {
  getReimbursementList,
  createReimbursement,
  updateReimbursementStatus,
  deleteReimbursement
} from '@/api/reimbursement'
import type { ReimbursementItem } from '@/api/reimbursement'
import { getInvoiceList } from '@/api/invoice'
import type { InvoiceItem } from '@/api/invoice'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()

const loading = ref(false)
const submitLoading = ref(false)
const tableData = ref<ReimbursementItem[]>([])
const invoiceList = ref<InvoiceItem[]>([])
const dialogVisible = ref(false)

const filterForm = reactive({
  reimbursementNo: '',
  status: ''
})

const pagination = reactive({
  current: 1,
  pageSize: 10,
  total: 0
})

const formRef = ref()
const formData = reactive({
  reimbursementNo: '',
  invoiceId: undefined as number | undefined,
  department: '',
  amount: undefined as number | undefined,
  description: ''
})

const formRules = {
  reimbursementNo: [{ required: true, message: '请输入报销单号', trigger: 'blur' }],
  invoiceId: [{ required: true, message: '请选择关联发票', trigger: 'change' }],
  amount: [{ required: true, message: '请输入报销金额', trigger: 'blur' }]
}

async function fetchData() {
  loading.value = true
  try {
    const res = await getReimbursementList({
      pageNum: pagination.current,
      pageSize: pagination.pageSize,
      reimbursementNo: filterForm.reimbursementNo || undefined,
      status: filterForm.status || undefined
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

async function fetchInvoices() {
  try {
    const res = await getInvoiceList({ pageNum: 1, pageSize: 100 })
    invoiceList.value = res.records
  } catch {
    invoiceList.value = []
  }
}

function handleSearch() {
  pagination.current = 1
  fetchData()
}

function handleReset() {
  filterForm.reimbursementNo = ''
  filterForm.status = ''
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

function openCreateDialog() {
  formData.reimbursementNo = `BX-${Date.now()}`
  formData.invoiceId = undefined
  formData.department = ''
  formData.amount = undefined
  formData.description = ''
  fetchInvoices()
  dialogVisible.value = true
}

function handleInvoiceChange(invoiceId: number) {
  const invoice = invoiceList.value.find(item => item.id === invoiceId)
  if (invoice && formData.amount === undefined) {
    formData.amount = invoice.totalAmount
  }
}

async function handleSubmit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitLoading.value = true
  try {
    await createReimbursement({
      reimbursementNo: formData.reimbursementNo,
      invoiceId: formData.invoiceId!,
      department: formData.department || undefined,
      amount: formData.amount!,
      description: formData.description || undefined
    })
    ElMessage.success('报销单已提交，等待财务审批')
    dialogVisible.value = false
    fetchData()
  } catch {
    // Error handled by interceptor
  } finally {
    submitLoading.value = false
  }
}

async function handleReview(row: ReimbursementItem, status: string) {
  try {
    await updateReimbursementStatus(row.id, status)
    ElMessage.success(status === 'APPROVED' ? '报销单已通过' : '报销单已拒绝')
    fetchData()
  } catch {
    // Error handled by interceptor
  }
}

async function handleDelete(row: ReimbursementItem) {
  try {
    await deleteReimbursement(row.id)
    ElMessage.success('报销单已删除')
    fetchData()
  } catch {
    // Error handled by interceptor
  }
}

function statusTag(status: string): 'success' | 'warning' | 'danger' | 'info' {
  const map: Record<string, 'success' | 'warning' | 'danger' | 'info'> = {
    PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger', DRAFT: 'info'
  }
  return map[status] || 'info'
}

function statusLabel(status: string): string {
  const map: Record<string, string> = {
    PENDING: '待审批', APPROVED: '已通过', REJECTED: '已拒绝', DRAFT: '草稿'
  }
  return map[status] || status
}

function formatMoney(value?: number): string {
  if (value === undefined || value === null) return '0.00'
  return value.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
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
.reimbursement-table {
  width: 100%;
}
</style>
