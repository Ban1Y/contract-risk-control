<template>
  <div class="wb-page reimbursement-page">
    <div class="wb-page-head">
      <div class="wb-page-heading">
        <span class="wb-eyebrow">EXPENSE WORKFLOW</span>
        <h1 class="wb-title">报销管理</h1>
        <p class="wb-subtitle">基于已录入发票发起报销申请，按金额进入「财务初审 → 管理员终审」多级审批流。</p>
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
        <el-table-column prop="approvedBy" label="当前/最终审批人" width="130">
          <template #default="{ row }">{{ row.approvedBy || '-' }}</template>
        </el-table-column>
        <el-table-column prop="approvedAt" label="审批时间" width="168">
          <template #default="{ row }">{{ formatTime(row.approvedAt) }}</template>
        </el-table-column>
        <el-table-column prop="description" label="报销说明" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.description || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="250" align="center">
          <template #default="{ row }">
            <el-button text type="primary" size="small" :icon="View" @click="openProgressDialog(row)">审批进度</el-button>
            <template v-if="userStore.canManage && row.status === 'PENDING'">
              <el-button text type="success" size="small" @click="openApproveDialog(row, 'APPROVE')">通过</el-button>
              <el-button text type="danger" size="small" @click="openApproveDialog(row, 'REJECT')">拒绝</el-button>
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

    <el-dialog
      v-model="approvalVisible"
      :title="approvalTitle"
      :width="600"
      destroy-on-close
      class="approval-dialog"
    >
      <div v-if="selectedRow" class="approval-summary">
        <div>
          <span class="summary-label">报销单号</span>
          <strong>{{ selectedRow.reimbursementNo }}</strong>
        </div>
        <div>
          <span class="summary-label">金额</span>
          <strong>¥{{ formatMoney(selectedRow.amount) }}</strong>
        </div>
        <div>
          <span class="summary-label">状态</span>
          <el-tag :type="statusTag(selectedRow.status)" size="small">{{ statusLabel(selectedRow.status) }}</el-tag>
        </div>
      </div>

      <el-alert
        v-if="selectedRow && selectedRow.status === 'PENDING' && currentPendingTask"
        :title="`当前待审批环节：${currentPendingTask.stepName}（需 ${roleLabel(currentPendingTask.requiredRole)} 角色，管理员可越级）`"
        type="warning"
        :closable="false"
        show-icon
        class="approval-alert"
      />

      <el-skeleton v-if="approvalLoading" :rows="3" animated />
      <template v-else>
        <el-timeline v-if="approvalTasks.length" class="approval-timeline">
          <el-timeline-item
            v-for="task in approvalTasks"
            :key="task.id"
            :timestamp="task.actedAt ? formatTime(task.actedAt) : '待处理'"
            :type="timelineType(task.status)"
            placement="top"
          >
            <div class="task-card" :class="{ active: task.status === 'PENDING' }">
              <div class="task-head">
                <strong>{{ task.stepNo }}. {{ task.stepName }}</strong>
                <el-tag :type="taskStatusTag(task.status)" size="small" effect="light">
                  {{ taskStatusLabel(task.status) }}
                </el-tag>
              </div>
              <p class="task-meta">
                审批角色：{{ roleLabel(task.requiredRole) }} · 审批人：{{ task.approver || '待审批' }}
              </p>
              <p v-if="task.comment" class="task-comment">审批意见：{{ task.comment }}</p>
            </div>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else description="暂无审批任务（存量单据将按单步审批处理）" :image-size="64" />

        <div v-if="decisionMode" class="decision-panel">
          <div class="decision-title">
            {{ decisionMode === 'REJECT' ? '填写拒绝意见（必填）' : '填写审批意见（可选）' }}
          </div>
          <el-input
            v-model="approvalComment"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            :placeholder="decisionMode === 'REJECT' ? '请说明拒绝原因，便于申请人修改后重新提交' : '可补充审批通过说明'"
          />
        </div>
      </template>

      <template #footer>
        <el-button @click="approvalVisible = false">关闭</el-button>
        <template v-if="selectedRow && selectedRow.status === 'PENDING' && userStore.canManage">
          <template v-if="!decisionMode">
            <el-button type="danger" plain @click="decisionMode = 'REJECT'">拒绝</el-button>
            <el-button type="primary" @click="decisionMode = 'APPROVE'">通过当前环节</el-button>
          </template>
          <template v-else>
            <el-button @click="decisionMode = null">返回</el-button>
            <el-button
              :type="decisionMode === 'REJECT' ? 'danger' : 'primary'"
              :loading="deciding"
              @click="submitDecision"
            >{{ decisionMode === 'REJECT' ? '确认拒绝' : '确认通过' }}</el-button>
          </template>
        </template>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Search, Refresh, Delete, View } from '@element-plus/icons-vue'
import {
  getReimbursementList,
  createReimbursement,
  getReimbursementApprovals,
  approveReimbursement,
  deleteReimbursement
} from '@/api/reimbursement'
import type { ApprovalTaskItem, ReimbursementItem } from '@/api/reimbursement'
import { getInvoiceList } from '@/api/invoice'
import type { InvoiceItem } from '@/api/invoice'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()

const loading = ref(false)
const submitLoading = ref(false)
const tableData = ref<ReimbursementItem[]>([])
const invoiceList = ref<InvoiceItem[]>([])
const dialogVisible = ref(false)

const approvalVisible = ref(false)
const approvalLoading = ref(false)
const deciding = ref(false)
const approvalTasks = ref<ApprovalTaskItem[]>([])
const selectedRow = ref<ReimbursementItem | null>(null)
const decisionMode = ref<'APPROVE' | 'REJECT' | null>(null)
const approvalComment = ref('')

const currentPendingTask = computed(() =>
  approvalTasks.value.find(task => task.status === 'PENDING') || null
)
const approvalTitle = computed(() => {
  if (decisionMode.value === 'APPROVE') return '审批通过'
  if (decisionMode.value === 'REJECT') return '审批拒绝'
  return '审批进度'
})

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
    ElMessage.success('报销单已提交，已进入多级审批流程')
    dialogVisible.value = false
    fetchData()
  } catch {
    // Error handled by interceptor
  } finally {
    submitLoading.value = false
  }
}

async function loadApprovalTasks(id: number) {
  approvalLoading.value = true
  try {
    approvalTasks.value = await getReimbursementApprovals(id)
  } catch {
    approvalTasks.value = []
  } finally {
    approvalLoading.value = false
  }
}

async function openProgressDialog(row: ReimbursementItem) {
  selectedRow.value = row
  decisionMode.value = null
  approvalComment.value = ''
  approvalVisible.value = true
  await loadApprovalTasks(row.id)
}

async function openApproveDialog(row: ReimbursementItem, decision: 'APPROVE' | 'REJECT') {
  selectedRow.value = row
  decisionMode.value = decision
  approvalComment.value = ''
  approvalVisible.value = true
  await loadApprovalTasks(row.id)
}

async function submitDecision() {
  if (!selectedRow.value || !decisionMode.value) return
  if (decisionMode.value === 'REJECT' && approvalComment.value.trim().length < 2) {
    ElMessage.warning('拒绝审批时请填写至少 2 个字的意见')
    return
  }

  deciding.value = true
  try {
    const updated = await approveReimbursement(selectedRow.value.id, {
      decision: decisionMode.value,
      comment: approvalComment.value.trim() || undefined
    })
    ElMessage.success(
      updated.status === 'APPROVED'
        ? '报销单已全部审批通过'
        : updated.status === 'REJECTED'
          ? '报销单已拒绝'
          : '当前环节已通过，已流转至下一级审批'
    )
    approvalVisible.value = false
    fetchData()
  } catch {
    // Error handled by interceptor
  } finally {
    deciding.value = false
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

function taskStatusTag(status: string): 'success' | 'warning' | 'danger' | 'info' {
  const map: Record<string, 'success' | 'warning' | 'danger' | 'info'> = {
    APPROVED: 'success', REJECTED: 'danger', PENDING: 'warning', SKIPPED: 'info'
  }
  return map[status] || 'info'
}

function taskStatusLabel(status: string): string {
  const map: Record<string, string> = {
    APPROVED: '已通过', REJECTED: '已拒绝', PENDING: '待审批', SKIPPED: '已跳过'
  }
  return map[status] || status
}

function timelineType(status: string): 'success' | 'warning' | 'danger' | 'primary' | 'info' {
  const map: Record<string, 'success' | 'warning' | 'danger' | 'primary' | 'info'> = {
    APPROVED: 'success', REJECTED: 'danger', PENDING: 'primary', SKIPPED: 'info'
  }
  return map[status] || 'info'
}

function roleLabel(role: string): string {
  const map: Record<string, string> = {
    ADMIN: '管理员', FINANCE: '财务', LEGAL: '法务', USER: '普通用户'
  }
  return map[role] || role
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

.approval-summary {
  display: flex;
  flex-wrap: wrap;
  gap: 24px;
  padding: 14px 16px;
  margin-bottom: 14px;
  background: var(--surface-soft, #f8fafc);
  border: 1px solid var(--line, #e2e8f0);
  border-radius: 10px;
}

.approval-summary > div {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.summary-label {
  color: var(--text-subtle, #64748b);
  font-size: 11px;
}

.approval-alert {
  margin-bottom: 16px;
}

.approval-timeline {
  padding: 4px 4px 0;
  max-height: 380px;
  overflow-y: auto;
}

.task-card {
  padding: 12px 14px;
  background: var(--surface, #fff);
  border: 1px solid var(--line, #e2e8f0);
  border-radius: 10px;
}

.task-card.active {
  border-color: rgba(20, 184, 166, 0.45);
  box-shadow: 0 0 0 3px rgba(20, 184, 166, 0.08);
}

.task-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 6px;
}

.task-meta,
.task-comment {
  margin: 0;
  color: var(--text-muted, #64748b);
  font-size: 12px;
  line-height: 1.7;
}

.task-comment {
  margin-top: 4px;
  color: var(--text-main, #0f172a);
}

.decision-panel {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px dashed var(--line, #e2e8f0);
}

.decision-title {
  margin-bottom: 8px;
  color: var(--text-strong, #0f172a);
  font-size: 13px;
  font-weight: 600;
}
</style>
