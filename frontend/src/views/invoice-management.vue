<template>
  <div class="wb-page invoice-page">
    <div class="wb-page-head">
      <div class="wb-page-heading">
        <span class="wb-eyebrow">FINANCE OPERATIONS</span>
        <h1 class="wb-title">发票管理</h1>
        <p class="wb-subtitle">集中管理供应商发票，完成录入、审核与状态追踪，为合同交叉核验提供数据基础。</p>
      </div>
      <div class="wb-actions">
        <el-button v-if="userStore.canManage" :icon="Upload" @click="openOcrDialog">OCR 识别</el-button>
        <el-button v-if="userStore.canManage" type="primary" @click="openCreateDialog">
          <el-icon class="btn-icon"><Plus /></el-icon>
          新增发票
        </el-button>
      </div>
    </div>

    <section class="filter-card">
      <div class="filter-head">
        <div class="filter-heading">
          <span class="filter-title">筛选条件</span>
          <span class="filter-hint">按发票号码、状态或类型快速定位</span>
        </div>
        <el-button text :icon="Refresh" @click="handleReset">清空条件</el-button>
      </div>
      <el-form :model="filterForm" inline label-width="auto" class="filter-form">
        <el-form-item label="发票号码">
          <el-input v-model="filterForm.invoiceNo" placeholder="输入发票号搜索" clearable class="filter-input" />
        </el-form-item>
        <el-form-item label="审核状态">
          <el-select v-model="filterForm.status" placeholder="全部状态" clearable class="filter-select">
            <el-option label="待审核" value="PENDING" />
            <el-option label="已通过" value="APPROVED" />
            <el-option label="已拒绝" value="REJECTED" />
          </el-select>
        </el-form-item>
        <el-form-item label="发票类型">
          <el-select v-model="filterForm.invoiceType" placeholder="全部类型" clearable class="filter-select">
            <el-option label="增值税专用发票" value="SPECIAL" />
            <el-option label="增值税普通发票" value="NORMAL" />
            <el-option label="电子发票" value="ELECTRONIC" />
          </el-select>
        </el-form-item>
        <el-form-item class="filter-actions">
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        </el-form-item>
      </el-form>
    </section>

    <section class="table-card">
      <div class="table-toolbar">
        <div class="toolbar-left">
          <span class="toolbar-title">发票台账</span>
          <span v-if="tableData.length" class="count-pill">共 {{ pagination.total }} 条</span>
        </div>
        <div class="toolbar-right">
          <el-button text :icon="Refresh" @click="fetchData">刷新</el-button>
        </div>
      </div>

      <el-table
        :data="tableData"
        v-loading="loading"
        style="width: 100%"
        @sort-change="handleSortChange"
        empty-text="暂无发票数据"
      >
        <el-table-column type="index" label="#" width="44" align="center" />
        <el-table-column prop="invoiceNo" label="发票号码" width="146" sortable="custom">
          <template #default="{ row }">
            <span class="invoice-no">{{ row.invoiceNo }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="supplierName" label="供应商" width="132" show-overflow-tooltip />
        <el-table-column prop="amount" label="金额 / 税额" width="128" align="right" sortable="custom">
          <template #default="{ row }">
            <div class="amount-cell">
              <span class="money">{{ formatAmount(row.amount) }}</span>
              <span class="tax-note">税 {{ formatAmount(row.taxAmount) }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="totalAmount" label="价税合计" width="126" align="right" sortable="custom">
          <template #default="{ row }">
            <span class="money total">¥{{ formatAmount(row.totalAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="invoiceType" label="类型" width="82" align="center">
          <template #default="{ row }">
            <el-tag :type="invoiceTypeTag(row.invoiceType || '')" effect="plain" size="small">
              {{ invoiceTypeLabel(row.invoiceType || '') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="审核状态" width="106" align="center" sortable="custom">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" effect="light" size="small" class="status-tag">
              {{ statusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="132" sortable="custom">
          <template #default="{ row }">
            <span class="time-text">{{ formatTime(row.createdAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="218" align="center">
          <template #default="{ row }">
            <el-button text type="primary" size="small" :icon="View" @click="handleView(row)">查看</el-button>
            <el-button
              v-if="userStore.canManage"
              text
              type="warning"
              size="small"
              :icon="Edit"
              :disabled="row.status !== 'PENDING'"
              @click="handleEdit(row)"
            >审核</el-button>
            <el-popconfirm
              v-if="userStore.canManage"
              title="确定删除此发票？"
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
          :page-sizes="[10, 20, 50, 100]"
          :total="pagination.total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogMode === 'create' ? '新增发票' : '发票详情'"
      :width="640"
      class="invoice-dialog"
      destroy-on-close
    >
      <el-alert
        v-if="dialogMode === 'view' && formData.status === 'PENDING'"
        title="该发票仍处于待审核状态，核对信息无误后可审核通过或拒绝。"
        type="warning"
        :closable="false"
        show-icon
        class="dialog-alert"
      />

      <el-alert
        v-if="formData.status === 'REJECTED'"
        :title="`该发票已被拒绝${formData.reviewedBy ? `（审核人：${formData.reviewedBy}）` : ''}`"
        :description="formData.rejectReason || '未填写拒绝原因'"
        type="error"
        :closable="false"
        show-icon
        class="dialog-alert"
      />

      <el-alert
        v-else-if="formData.status === 'APPROVED' && formData.reviewedBy"
        :title="`审核人：${formData.reviewedBy}`"
        type="success"
        :closable="false"
        show-icon
        class="dialog-alert"
      />

      <el-form
        ref="formRef"
        :model="formData"
        :rules="formRules"
        label-position="top"
        class="invoice-form"
      >
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="发票号码" prop="invoiceNo">
              <el-input v-model="formData.invoiceNo" placeholder="如 INV-2024-001" :disabled="isViewMode" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="供应商" prop="supplierId">
              <el-select v-model="formData.supplierId" placeholder="选择供应商" filterable clearable :disabled="isViewMode" style="width: 100%">
                <el-option
                  v-for="supplier in supplierList"
                  :key="supplier.id"
                  :label="supplier.supplierName"
                  :value="supplier.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="发票金额" prop="amount">
              <el-input v-model.number="formData.amount" placeholder="不含税金额" type="number" :min="0" :disabled="isViewMode">
                <template #append>元</template>
              </el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="税额" prop="taxAmount">
              <el-input v-model.number="formData.taxAmount" placeholder="税额" type="number" :min="0" :disabled="isViewMode">
                <template #append>元</template>
              </el-input>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="发票日期" prop="invoiceDate">
              <el-date-picker
                v-model="formData.invoiceDate"
                type="date"
                placeholder="选择日期"
                style="width: 100%"
                value-format="YYYY-MM-DD"
                :disabled="isViewMode"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="发票类型" prop="invoiceType">
              <el-select v-model="formData.invoiceType" placeholder="选择类型" :disabled="isViewMode" style="width: 100%">
                <el-option label="增值税专用发票" value="SPECIAL" />
                <el-option label="增值税普通发票" value="NORMAL" />
                <el-option label="电子发票" value="ELECTRONIC" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="关联合同" prop="contractId">
          <el-select v-model="formData.contractId" placeholder="可选，选择关联合同" filterable clearable :disabled="isViewMode" style="width: 100%">
            <el-option
              v-for="contract in contractList"
              :key="contract.id"
              :label="`[${contract.contractNo}] ${contract.contractName}`"
              :value="contract.id"
            />
          </el-select>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">{{ isViewMode ? '关闭' : '取消' }}</el-button>
        <el-button
          v-if="dialogMode === 'create'"
          type="primary"
          :loading="submitLoading"
          @click="handleSubmit"
        >确认创建</el-button>
        <el-button
          v-else-if="formData.status === 'PENDING' && userStore.canManage"
          type="danger"
          plain
          :loading="submitLoading"
          @click="handleReject"
        >审核拒绝</el-button>
        <el-button
          v-else-if="formData.status === 'PENDING' && userStore.canManage"
          type="primary"
          :loading="submitLoading"
          @click="handleApprove"
        >审核通过</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="ocrVisible" title="发票 OCR 识别" :width="640" destroy-on-close>
      <el-upload
        drag
        action="#"
        accept=".pdf,.png,.jpg,.jpeg"
        :auto-upload="false"
        :show-file-list="false"
        :limit="1"
        :on-change="handleOcrFileChange"
      >
        <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
        <div class="el-upload__text">拖拽发票 PDF / 图片到此处，或 <em>点击选择文件</em></div>
        <template #tip>
          <div class="el-upload__tip">支持电子发票 PDF（含文本层）与 PNG/JPG 图片；单个文件不超过 10MB</div>
        </template>
      </el-upload>

      <div v-if="ocrFileName" class="ocr-file-row">
        <span>已选择：{{ ocrFileName }}</span>
        <el-button type="primary" :loading="ocrLoading" @click="handleOcrRecognize">开始识别</el-button>
      </div>

      <el-alert v-if="ocrError" :title="ocrError" type="error" :closable="false" show-icon class="ocr-error" />

      <div v-if="ocrResult" class="ocr-result">
        <div class="ocr-result-head">
          <strong>识别结果</strong>
          <span>置信度 {{ ocrResult.confidence ?? 0 }}% · 引擎 {{ ocrResult.engine || '-' }}</span>
        </div>
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="发票号码">{{ ocrResult.invoiceNo || '未识别' }}</el-descriptions-item>
          <el-descriptions-item label="开票日期">{{ ocrResult.invoiceDate || '未识别' }}</el-descriptions-item>
          <el-descriptions-item label="销售方">{{ ocrResult.supplierName || '未识别' }}</el-descriptions-item>
          <el-descriptions-item label="销售方税号">{{ ocrResult.supplierTaxNo || '未识别' }}</el-descriptions-item>
          <el-descriptions-item label="不含税金额">{{ ocrResult.amount ?? '未识别' }}</el-descriptions-item>
          <el-descriptions-item label="税额">{{ ocrResult.taxAmount ?? '未识别' }}</el-descriptions-item>
          <el-descriptions-item label="价税合计">{{ ocrResult.totalAmount ?? '未识别' }}</el-descriptions-item>
          <el-descriptions-item label="发票类型">{{ invoiceTypeLabel(ocrResult.invoiceType || '') || '未识别' }}</el-descriptions-item>
        </el-descriptions>
        <el-alert
          v-if="ocrResult.warnings && ocrResult.warnings.length"
          :title="ocrResult.warnings.join('；')"
          type="warning"
          :closable="false"
          show-icon
          class="ocr-warnings"
        />
      </div>

      <template #footer>
        <el-button @click="ocrVisible = false">关闭</el-button>
        <el-button v-if="ocrResult" type="primary" @click="applyOcrResult">回填到新增表单</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Refresh, View, Edit, Delete, Upload, UploadFilled } from '@element-plus/icons-vue'
import type { UploadFile } from 'element-plus'
import {
  getInvoiceList,
  createInvoice,
  updateInvoiceStatus,
  deleteInvoice,
  ocrInvoice
} from '@/api/invoice'
import type { InvoiceOcrResult } from '@/api/invoice'
import { getActiveContracts } from '@/api/contract'
import { getActiveSuppliers } from '@/api/supplier'
import { useUserStore } from '@/stores/user'
import type { InvoiceItem } from '@/api/invoice'
import type { ContractItem } from '@/api/contract'
import type { SupplierItem } from '@/api/supplier'

const userStore = useUserStore()

const loading = ref(false)
const submitLoading = ref(false)
const tableData = ref<InvoiceItem[]>([])
const contractList = ref<ContractItem[]>([])
const supplierList = ref<SupplierItem[]>([])
const dialogVisible = ref(false)
const dialogMode = ref<'create' | 'view'>('create')
const isViewMode = computed(() => dialogMode.value === 'view')

const ocrVisible = ref(false)
const ocrLoading = ref(false)
const ocrFileName = ref('')
const ocrFile = ref<File | null>(null)
const ocrResult = ref<InvoiceOcrResult | null>(null)
const ocrError = ref('')

const filterForm = reactive({
  invoiceNo: '',
  status: '',
  invoiceType: ''
})

const pagination = reactive({
  current: 1,
  pageSize: 10,
  total: 0
})

const sortField = ref('')
const sortOrder = ref('')

const formRef = ref()
const formData = reactive({
  id: 0,
  invoiceNo: '',
  supplierId: undefined as number | undefined,
  contractId: undefined as number | undefined,
  amount: undefined as number | undefined,
  taxAmount: undefined as number | undefined,
  totalAmount: 0,
  invoiceDate: '',
  invoiceType: 'SPECIAL',
  status: 'PENDING',
  rejectReason: '',
  reviewedBy: '',
  reviewedAt: '',
  createdAt: ''
})

const formRules = {
  invoiceNo: [{ required: true, message: '请输入发票号码', trigger: 'blur' }],
  supplierId: [{ required: true, message: '请选择供应商', trigger: 'change' }],
  amount: [{ required: true, message: '请输入发票金额', trigger: 'blur' }],
  taxAmount: [{ required: true, message: '请输入税额', trigger: 'blur' }]
}

function statusTag(status: string): 'primary' | 'success' | 'warning' | 'info' | 'danger' {
  const map: Record<string, 'primary' | 'success' | 'warning' | 'info' | 'danger'> = { PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger' }
  return map[status] || 'info'
}

function statusLabel(status: string): string {
  const map: Record<string, string> = { PENDING: '待审核', APPROVED: '已通过', REJECTED: '已拒绝' }
  return map[status] || status
}

function invoiceTypeTag(type: string): 'primary' | 'success' | 'warning' | 'info' | 'danger' {
  const map: Record<string, 'primary' | 'success' | 'warning' | 'info' | 'danger'> = { SPECIAL: 'primary', NORMAL: 'success', ELECTRONIC: 'success' }
  return map[type] || 'info'
}

function invoiceTypeLabel(type: string): string {
  const map: Record<string, string> = { SPECIAL: '专票', NORMAL: '普票', ELECTRONIC: '电子票' }
  return map[type] || type
}

function formatAmount(value?: number): string {
  if (value === undefined || value === null) return '0.00'
  return value.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

function formatTime(t: string): string {
  if (!t) return '-'
  try {
    const d = new Date(t)
    return d.toLocaleString('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' })
  } catch {
    return t
  }
}

function buildParams() {
  const params: Record<string, any> = {
    pageNum: pagination.current,
    pageSize: pagination.pageSize
  }
  if (filterForm.invoiceNo) params.invoiceNo = filterForm.invoiceNo
  if (filterForm.status) params.status = filterForm.status
  if (filterForm.invoiceType) params.invoiceType = filterForm.invoiceType
  if (sortField.value) params.sortField = sortField.value
  if (sortOrder.value) params.sortOrder = sortOrder.value
  return params
}

async function fetchData() {
  loading.value = true
  try {
    const res = await getInvoiceList(buildParams())
    tableData.value = res.records
    pagination.total = res.total
    pagination.current = res.current
  } catch {
    tableData.value = []
  } finally {
    loading.value = false
  }
}

async function fetchContractList() {
  try {
    contractList.value = await getActiveContracts()
  } catch {
    contractList.value = []
  }
}

async function fetchSupplierList() {
  try {
    supplierList.value = await getActiveSuppliers()
  } catch {
    supplierList.value = []
  }
}

function handleSearch() {
  pagination.current = 1
  fetchData()
}

function handleReset() {
  filterForm.invoiceNo = ''
  filterForm.status = ''
  filterForm.invoiceType = ''
  pagination.current = 1
  fetchData()
}

function handleSortChange({ prop, order }: { prop?: string; order?: string }) {
  sortField.value = prop || ''
  sortOrder.value = order === 'ascending' ? 'asc' : order === 'descending' ? 'desc' : ''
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
  dialogMode.value = 'create'
  formData.id = 0
  formData.invoiceNo = ''
  formData.supplierId = undefined
  formData.contractId = undefined
  formData.amount = undefined
  formData.taxAmount = undefined
  formData.totalAmount = 0
  formData.invoiceDate = ''
  formData.invoiceType = 'SPECIAL'
  formData.status = 'PENDING'
  formData.rejectReason = ''
  formData.reviewedBy = ''
  formData.reviewedAt = ''
  dialogVisible.value = true
}

async function handleSubmit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitLoading.value = true
  try {
    await createInvoice({
      invoiceNo: formData.invoiceNo,
      supplierId: formData.supplierId!,
      contractId: formData.contractId,
      amount: formData.amount!,
      taxAmount: formData.taxAmount!,
      invoiceDate: formData.invoiceDate || undefined,
      invoiceType: formData.invoiceType
    })
    ElMessage.success('发票创建成功')
    dialogVisible.value = false
    fetchData()
  } catch {
    // Error handled by interceptor
  } finally {
    submitLoading.value = false
  }
}

function handleView(row: InvoiceItem) {
  dialogMode.value = 'view'
  Object.assign(formData, row)
  dialogVisible.value = true
}

function handleEdit(row: InvoiceItem) {
  handleView(row)
}

async function handleApprove() {
  submitLoading.value = true
  try {
    await updateInvoiceStatus(formData.id, 'APPROVED')
    ElMessage.success('审核通过')
    dialogVisible.value = false
    fetchData()
  } catch {
    // Error handled by interceptor
  } finally {
    submitLoading.value = false
  }
}

async function handleReject() {
  try {
    const { value } = await ElMessageBox.prompt(
      '请填写拒绝原因，该原因会随发票审核信息一并保存。',
      '审核拒绝',
      {
        confirmButtonText: '确认拒绝',
        cancelButtonText: '取消',
        inputPlaceholder: '例如：发票金额超出合同单笔付款限额，且缺少验收单',
        inputValidator: (input: string) =>
          input && input.trim().length >= 2 ? true : '拒绝原因至少 2 个字'
      }
    )

    submitLoading.value = true
    await updateInvoiceStatus(formData.id, 'REJECTED', value.trim())
    ElMessage.success('已拒绝该发票')
    dialogVisible.value = false
    fetchData()
  } catch {
    // 用户取消输入或接口异常（接口异常由拦截器提示）
  } finally {
    submitLoading.value = false
  }
}

function openOcrDialog() {
  ocrFileName.value = ''
  ocrFile.value = null
  ocrResult.value = null
  ocrError.value = ''
  ocrVisible.value = true
}

function handleOcrFileChange(uploadFile: UploadFile) {
  ocrFile.value = uploadFile.raw || null
  ocrFileName.value = uploadFile.name || ''
  ocrResult.value = null
  ocrError.value = ''
}

async function handleOcrRecognize() {
  if (!ocrFile.value) {
    ElMessage.warning('请先选择发票文件')
    return
  }
  ocrLoading.value = true
  ocrError.value = ''
  ocrResult.value = null
  try {
    ocrResult.value = await ocrInvoice(ocrFile.value)
    ElMessage.success('发票识别完成，请核对识别结果')
  } catch (error) {
    ocrError.value = error instanceof Error ? error.message : '发票识别失败，请稍后重试'
  } finally {
    ocrLoading.value = false
  }
}

function normalizeOcrInvoiceType(type?: string): string {
  if (type === 'NORMAL' || type === 'ELECTRONIC' || type === 'SPECIAL') return type
  return 'SPECIAL'
}

function applyOcrResult() {
  const result = ocrResult.value
  if (!result) return

  ocrVisible.value = false
  openCreateDialog()

  if (result.invoiceNo) formData.invoiceNo = result.invoiceNo
  if (result.invoiceDate) formData.invoiceDate = result.invoiceDate
  if (result.amount !== undefined && result.amount !== null) formData.amount = Number(result.amount)
  if (result.taxAmount !== undefined && result.taxAmount !== null) formData.taxAmount = Number(result.taxAmount)
  formData.invoiceType = normalizeOcrInvoiceType(result.invoiceType)

  if (result.supplierName) {
    const target = result.supplierName
    const matched = supplierList.value.find(supplier => {
      const name = supplier.supplierName || ''
      return name && (name === target || name.includes(target) || target.includes(name))
    })
    if (matched) {
      formData.supplierId = matched.id
    } else {
      ElMessage.info(`未匹配到供应商「${target}」，请手动选择供应商`)
    }
  }
  ElMessage.success('已回填识别结果，请核对后创建发票')
}

async function handleDelete(row: InvoiceItem) {
  try {
    await deleteInvoice(row.id)
    ElMessage.success('删除成功')
    fetchData()
  } catch {
    // Error handled by interceptor
  }
}

onMounted(() => {
  fetchData()
  fetchContractList()
  fetchSupplierList()
})
</script>

<style scoped>
.btn-icon {
  margin-right: 5px;
}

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

.filter-form :deep(.el-form-item) {
  margin-right: 20px;
  margin-bottom: 0;
}

.filter-form :deep(.el-form-item__label) {
  color: var(--text-muted);
  font-size: 12px;
  font-weight: 500;
}

.filter-input {
  width: 208px;
}

.filter-select {
  width: 168px;
}

.filter-actions {
  margin-right: 0 !important;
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

.invoice-no {
  color: var(--text-main);
  font-family: var(--font-mono);
  font-size: 12px;
  font-weight: 500;
  letter-spacing: -0.01em;
}

.money {
  color: var(--text-main);
  font-family: var(--font-mono);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}

.amount-cell {
  display: flex;
  align-items: flex-end;
  flex-direction: column;
  gap: 2px;
}

.tax-note {
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: 9px;
  white-space: nowrap;
}

.money.muted {
  color: var(--text-muted);
}

.money.total {
  color: var(--text-strong);
  font-weight: 650;
}

.time-text {
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: 10px;
}

.status-tag {
  min-width: 64px;
  justify-content: center;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  padding: 17px 22px;
  border-top: 1px solid var(--line);
}

.dialog-alert {
  margin-bottom: 20px;
}

.invoice-form :deep(.el-form-item) {
  margin-bottom: 19px;
}

.invoice-form :deep(.el-form-item__label) {
  height: auto;
  padding-bottom: 7px;
  color: var(--text-main);
  font-size: 12px;
  font-weight: 600;
  line-height: 1.4;
}

.invoice-form :deep(.el-select),
.invoice-form :deep(.el-date-editor) {
  width: 100%;
}

.ocr-file-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 14px;
  padding: 10px 14px;
  color: var(--text-main);
  font-size: 12px;
  background: var(--surface-soft, #f8fafc);
  border: 1px solid var(--line, #e2e8f0);
  border-radius: 8px;
}

.ocr-error {
  margin-top: 14px;
}

.ocr-result {
  margin-top: 16px;
}

.ocr-result-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
  color: var(--text-strong);
  font-size: 13px;
}

.ocr-result-head span {
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: 11px;
}

.ocr-warnings {
  margin-top: 12px;
}

@media (max-width: 1100px) {
  .filter-form :deep(.el-form-item) {
    margin-bottom: 12px;
  }
}

@media (max-width: 720px) {
  .filter-heading {
    align-items: flex-start;
    flex-direction: column;
    gap: 3px;
  }

  .filter-input,
  .filter-select {
    width: 100%;
  }

  .filter-form :deep(.el-form-item) {
    display: flex;
    width: 100%;
    margin-right: 0;
  }

  .filter-form :deep(.el-form-item__content) {
    flex: 1;
  }

  .pagination-wrap {
    justify-content: center;
    overflow-x: auto;
  }
}
</style>
