<template>
  <div class="wb-page contract-page">
    <div class="wb-page-head">
      <div class="wb-page-heading">
        <span class="wb-eyebrow">CONTRACT LIFECYCLE</span>
        <h1 class="wb-title">合同管理</h1>
        <p class="wb-subtitle">集中归档供应商合同与 PDF 原文，追踪生效状态、金额上限与到期时间。</p>
      </div>
      <div class="wb-actions">
        <el-button v-if="userStore.canManage" type="primary" @click="openCreateDialog">
          <el-icon class="btn-icon"><Plus /></el-icon>
          新增合同
        </el-button>
      </div>
    </div>

    <section class="filter-card">
      <div class="filter-head">
        <div class="filter-heading">
          <span class="filter-title">筛选条件</span>
          <span class="filter-hint">按合同编号、名称或状态定位档案</span>
        </div>
        <el-button text :icon="Refresh" @click="handleReset">清空条件</el-button>
      </div>
      <el-form :model="filterForm" inline label-width="auto" class="filter-form">
        <el-form-item label="合同编号">
          <el-input v-model="filterForm.contractNo" placeholder="输入编号搜索" clearable class="filter-input" />
        </el-form-item>
        <el-form-item label="合同名称">
          <el-input v-model="filterForm.contractName" placeholder="输入名称搜索" clearable class="filter-input" />
        </el-form-item>
        <el-form-item label="合同状态">
          <el-select v-model="filterForm.status" placeholder="全部状态" clearable class="filter-select">
            <el-option label="生效" :value="1" />
            <el-option label="失效" :value="0" />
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
          <span class="toolbar-title">合同台账</span>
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
        empty-text="暂无合同数据"
      >
        <el-table-column type="index" label="#" width="44" align="center" />
        <el-table-column prop="contractNo" label="合同编号" width="124" sortable="custom">
          <template #default="{ row }">
            <span class="contract-no">{{ row.contractNo }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="contractName" label="合同名称" min-width="220">
          <template #default="{ row }">
            <div class="contract-name-cell">
              <span :class="['file-mark', { empty: !row.fileUrl }]">
                <el-icon :size="14"><Files /></el-icon>
              </span>
              <div class="contract-name-copy">
                <span class="contract-name">{{ row.contractName }}</span>
                <span class="file-caption">{{ row.fileUrl ? 'PDF 已归档' : '未上传文件' }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="supplierName" label="签约方" width="108" show-overflow-tooltip />
        <el-table-column prop="contractAmount" label="合同金额" width="120" align="right" sortable="custom">
          <template #default="{ row }">
            <span class="money total">¥{{ formatAmount(row.contractAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="singlePaymentLimit" label="单次付款上限" width="120" align="right">
          <template #default="{ row }">
            <span v-if="row.singlePaymentLimit" class="money">¥{{ formatAmount(row.singlePaymentLimit) }}</span>
            <span v-else class="no-limit">无限制</span>
          </template>
        </el-table-column>
        <el-table-column prop="expiryDate" label="到期日期" width="100" align="center" sortable="custom">
          <template #default="{ row }">
            <span class="date-text" :class="{ 'expired-warning': isExpired(row.expiryDate) }">
              {{ row.expiryDate || '-' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="86" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="light" size="small" class="status-tag">
              {{ row.status === 1 ? '生效' : '失效' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="264" align="center">
          <template #default="{ row }">
            <el-button text type="primary" size="small" :icon="View" @click="handleView(row)">查看</el-button>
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
              title="确定删除此合同？"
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
      :title="editingId ? '编辑合同' : '新增合同'"
      :width="680"
      class="contract-dialog"
      destroy-on-close
    >
      <el-form
        ref="formRef"
        :model="formData"
        :rules="formRules"
        label-position="top"
        class="contract-form"
      >
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="合同编号" prop="contractNo">
              <el-input v-model="formData.contractNo" placeholder="如 CT-2024-001" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="合同名称" prop="contractName">
              <el-input v-model="formData.contractName" placeholder="输入合同名称" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="供应商" prop="supplierId">
              <el-select v-model="formData.supplierId" placeholder="选择供应商" filterable style="width: 100%">
                <el-option
                  v-for="supplier in supplierList"
                  :key="supplier.id"
                  :label="supplier.supplierName"
                  :value="supplier.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="合同金额" prop="contractAmount">
              <el-input v-model.number="formData.contractAmount" placeholder="合同总金额" type="number" :min="0">
                <template #append>元</template>
              </el-input>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="单次付款上限" prop="singlePaymentLimit">
              <el-input v-model.number="formData.singlePaymentLimit" placeholder="可选" type="number" :min="0">
                <template #append>元</template>
              </el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="签订日期" prop="signDate">
              <el-date-picker
                v-model="formData.signDate"
                type="date"
                placeholder="选择日期"
                style="width: 100%"
                value-format="YYYY-MM-DD"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="到期日期" prop="expiryDate">
              <el-date-picker
                v-model="formData.expiryDate"
                type="date"
                placeholder="选择日期"
                style="width: 100%"
                value-format="YYYY-MM-DD"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="合同文件">
          <el-upload
            ref="uploadRef"
            drag
            :auto-upload="false"
            :show-file-list="true"
            :limit="1"
            accept=".pdf"
            class="contract-upload"
            @change="handleFileChange"
          >
            <div class="upload-inner">
              <span class="upload-icon">
                <el-icon :size="21"><UploadFilled /></el-icon>
              </span>
              <div class="upload-copy">
                <strong>拖拽 PDF 至此处，或点击选择</strong>
                <span>仅支持 PDF 格式，单次上传 1 个文件</span>
              </div>
            </div>
          </el-upload>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="handleSubmit">
          {{ editingId ? '保存修改' : '确认创建' }}
        </el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="viewDialogVisible"
      title="合同详情"
      :width="680"
      class="contract-dialog"
      destroy-on-close
    >
      <div v-if="viewData" class="contract-detail">
        <div class="detail-hero">
          <div class="detail-doc-mark">
            <el-icon :size="25"><Files /></el-icon>
          </div>
          <div class="detail-hero-copy">
            <span class="detail-kicker">CONTRACT RECORD</span>
            <h3>{{ viewData.contractName }}</h3>
            <p>{{ viewData.contractNo }}</p>
          </div>
          <el-tag :type="viewData.status === 1 ? 'success' : 'info'" effect="light">
            {{ viewData.status === 1 ? '生效中' : '已失效' }}
          </el-tag>
        </div>

        <div class="detail-grid">
          <div v-for="item in detailItems" :key="item.label" class="detail-item">
            <span class="detail-label">{{ item.label }}</span>
            <span class="detail-value" :class="{ mono: item.mono, warning: item.warning }">
              {{ item.value }}
            </span>
          </div>
        </div>

        <div class="file-block">
          <div class="file-block-head">
            <span class="detail-label">合同文件</span>
            <span v-if="viewData.fileUrl" class="file-state">已归档</span>
          </div>
          <div v-if="viewData.fileUrl" class="file-card">
            <span class="file-icon-box">
              <el-icon :size="19"><Files /></el-icon>
            </span>
            <div class="file-copy">
              <span class="file-name">{{ viewData.fileUrl.split('/').pop() }}</span>
              <span v-if="viewData.fileMd5" class="file-hash">MD5 {{ viewData.fileMd5.slice(0, 16) }}...</span>
              <span v-else class="file-hash">PDF 文档</span>
            </div>
            <el-button text type="primary" :icon="Download" @click="handleDownload(viewData)">下载</el-button>
          </div>
          <div v-else class="file-empty">
            <el-icon :size="17"><Files /></el-icon>
            该合同暂未上传文件
          </div>
        </div>

        <p class="detail-created">创建时间：{{ formatTime(viewData.createdAt) }}</p>
      </div>
      <template #footer>
        <el-button type="primary" @click="viewDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Search, Refresh, View, Download, Delete, UploadFilled, Files, Edit } from '@element-plus/icons-vue'
import { getContractList, createContract, updateContract, updateContractStatus, deleteContract } from '@/api/contract'
import { getActiveSuppliers } from '@/api/supplier'
import { useUserStore } from '@/stores/user'
import type { ContractItem } from '@/api/contract'
import type { SupplierItem } from '@/api/supplier'

const userStore = useUserStore()
const loading = ref(false)
const submitLoading = ref(false)
const statusLoading = ref(0)
const tableData = ref<ContractItem[]>([])
const supplierList = ref<SupplierItem[]>([])
const dialogVisible = ref(false)
const editingId = ref<number | undefined>(undefined)
const viewDialogVisible = ref(false)
const viewData = ref<ContractItem | null>(null)
const selectedFile = ref<File | null>(null)
const uploadRef = ref()

const filterForm = reactive({
  contractNo: '',
  contractName: '',
  status: undefined as number | undefined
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
  contractNo: '',
  contractName: '',
  supplierId: undefined as number | undefined,
  contractAmount: undefined as number | undefined,
  singlePaymentLimit: undefined as number | undefined,
  signDate: '',
  expiryDate: ''
})

const formRules = {
  contractNo: [{ required: true, message: '请输入合同编号', trigger: 'blur' }],
  contractName: [{ required: true, message: '请输入合同名称', trigger: 'blur' }],
  supplierId: [{ required: true, message: '请选择供应商', trigger: 'change' }],
  contractAmount: [{ required: true, message: '请输入合同金额', trigger: 'blur' }]
}

const detailItems = computed(() => {
  const data = viewData.value
  if (!data) return []
  return [
    { label: '签约方', value: data.supplierName || '-', mono: false, warning: false },
    { label: '合同金额', value: `¥${formatAmount(data.contractAmount)}`, mono: true, warning: false },
    { label: '单次付款上限', value: data.singlePaymentLimit ? `¥${formatAmount(data.singlePaymentLimit)}` : '无限制', mono: true, warning: false },
    { label: '签订日期', value: data.signDate || '-', mono: false, warning: false },
    { label: '到期日期', value: data.expiryDate || '-', mono: false, warning: isExpired(data.expiryDate) },
    { label: '合同编号', value: data.contractNo, mono: true, warning: false }
  ]
})

function isExpired(dateStr?: string): boolean {
  if (!dateStr) return false
  try {
    return new Date(dateStr) < new Date()
  } catch {
    return false
  }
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
  if (filterForm.contractNo) params.contractNo = filterForm.contractNo
  if (filterForm.contractName) params.contractName = filterForm.contractName
  if (filterForm.status !== undefined) params.status = filterForm.status
  if (sortField.value) params.sortField = sortField.value
  if (sortOrder.value) params.sortOrder = sortOrder.value
  return params
}

async function fetchData() {
  loading.value = true
  try {
    const res = await getContractList(buildParams())
    tableData.value = res.records
    pagination.total = res.total
    pagination.current = res.current
  } catch {
    tableData.value = []
  } finally {
    loading.value = false
  }
}

async function fetchSuppliers() {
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
  filterForm.contractNo = ''
  filterForm.contractName = ''
  filterForm.status = undefined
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

function handleFileChange(file: any) {
  selectedFile.value = file.raw || null
}

function openCreateDialog() {
  editingId.value = undefined
  formData.contractNo = ''
  formData.contractName = ''
  formData.supplierId = undefined
  formData.contractAmount = undefined
  formData.singlePaymentLimit = undefined
  formData.signDate = ''
  formData.expiryDate = ''
  selectedFile.value = null
  if (uploadRef.value) {
    uploadRef.value.clearFiles()
  }
  dialogVisible.value = true
}

async function handleSubmit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  const payload = {
    contractNo: formData.contractNo,
    contractName: formData.contractName,
    supplierId: formData.supplierId!,
    contractAmount: formData.contractAmount!,
    singlePaymentLimit: formData.singlePaymentLimit || undefined,
    signDate: formData.signDate || undefined,
    expiryDate: formData.expiryDate || undefined,
    file: selectedFile.value || undefined
  }

  submitLoading.value = true
  try {
    if (editingId.value) {
      await updateContract(editingId.value, payload)
      ElMessage.success('合同更新成功')
    } else {
      await createContract(payload)
      ElMessage.success('合同创建成功')
    }
    dialogVisible.value = false
    fetchData()
  } catch {
    // Error handled by interceptor
  } finally {
    submitLoading.value = false
  }
}

function openEditDialog(row: ContractItem) {
  editingId.value = row.id
  formData.contractNo = row.contractNo
  formData.contractName = row.contractName
  formData.supplierId = row.supplierId
  formData.contractAmount = row.contractAmount
  formData.singlePaymentLimit = row.singlePaymentLimit
  formData.signDate = row.signDate || ''
  formData.expiryDate = row.expiryDate || ''
  selectedFile.value = null
  if (uploadRef.value) {
    uploadRef.value.clearFiles()
  }
  dialogVisible.value = true
}

function handleView(row: ContractItem) {
  viewData.value = row
  viewDialogVisible.value = true
}

function handleDownload(row: ContractItem) {
  if (row.presignedFileUrl) {
    window.open(row.presignedFileUrl, '_blank')
  } else if (row.fileUrl) {
    ElMessage.warning('文件预签名链接不可用，请刷新页面后重试')
  } else {
    ElMessage.warning('该合同暂无文件')
  }
}

async function handleToggleStatus(row: ContractItem, enabled: boolean) {
  statusLoading.value = row.id
  try {
    await updateContractStatus(row.id, enabled ? 1 : 0)
    ElMessage.success(enabled ? '合同已生效' : '合同已失效')
    fetchData()
  } catch {
    // Error handled by interceptor
  } finally {
    statusLoading.value = 0
  }
}

async function handleDelete(row: ContractItem) {
  try {
    await deleteContract(row.id)
    ElMessage.success('删除成功')
    fetchData()
  } catch {
    // Error handled by interceptor
  }
}

onMounted(() => {
  fetchData()
  fetchSuppliers()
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
  width: 190px;
}

.filter-select {
  width: 150px;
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

.contract-no {
  color: var(--text-main);
  font-family: var(--font-mono);
  font-size: 12px;
  font-weight: 500;
}

.contract-name-cell {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.file-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  color: var(--brand-700);
  background: var(--brand-50);
  border-radius: 8px;
}

.file-mark.empty {
  color: var(--text-subtle);
  background: var(--surface-soft);
}

.contract-name-copy {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.contract-name {
  overflow: hidden;
  color: var(--text-strong);
  font-size: 12px;
  font-weight: 550;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-caption {
  color: var(--text-subtle);
  font-size: 9px;
}

.money {
  color: var(--text-main);
  font-family: var(--font-mono);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}

.money.total {
  color: var(--text-strong);
  font-weight: 650;
}

.no-limit {
  color: var(--text-subtle);
  font-size: 11px;
}

.date-text {
  color: var(--text-muted);
  font-family: var(--font-mono);
  font-size: 10px;
}

.expired-warning {
  color: var(--danger) !important;
  font-weight: 600;
}

.status-tag {
  min-width: 54px;
  justify-content: center;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  padding: 17px 22px;
  border-top: 1px solid var(--line);
}

.contract-form :deep(.el-form-item) {
  margin-bottom: 19px;
}

.contract-form :deep(.el-form-item__label) {
  height: auto;
  padding-bottom: 7px;
  color: var(--text-main);
  font-size: 12px;
  font-weight: 600;
  line-height: 1.4;
}

.contract-upload {
  width: 100%;
}

.contract-upload :deep(.el-upload) {
  width: 100%;
}

.contract-upload :deep(.el-upload-dragger) {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  padding: 20px;
  background: #fafcfd;
  border: 1px dashed #cad8e5;
  border-radius: 12px;
  transition: border-color 0.18s ease, background-color 0.18s ease;
}

.contract-upload :deep(.el-upload-dragger:hover) {
  background: var(--brand-50);
  border-color: #8ccbc4;
}

.upload-inner {
  display: flex;
  align-items: center;
  gap: 14px;
}

.upload-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 42px;
  height: 42px;
  color: var(--brand-700);
  background: var(--brand-50);
  border-radius: 10px;
}

.upload-copy {
  display: flex;
  flex-direction: column;
  gap: 4px;
  text-align: left;
}

.upload-copy strong {
  color: var(--text-main);
  font-size: 12px;
  font-weight: 600;
}

.upload-copy span {
  color: var(--text-subtle);
  font-size: 10px;
}

.contract-upload :deep(.el-upload-list) {
  margin-top: 8px;
}

.contract-upload :deep(.el-upload-list__item) {
  border-radius: 8px;
  font-size: 12px;
}

.detail-hero {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px;
  margin-bottom: 20px;
  background:
    radial-gradient(circle at 90% 0%, rgba(13, 148, 136, 0.08), transparent 38%),
    #f8fbfb;
  border: 1px solid #e1eeec;
  border-radius: 13px;
}

.detail-doc-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  flex-shrink: 0;
  color: var(--brand-700);
  background: #ffffff;
  border: 1px solid #dcebe9;
  border-radius: 12px;
  box-shadow: 0 4px 12px rgba(15, 118, 110, 0.06);
}

.detail-hero-copy {
  flex: 1;
  min-width: 0;
}

.detail-kicker {
  display: block;
  margin-bottom: 4px;
  color: var(--brand-700);
  font-family: var(--font-mono);
  font-size: 8px;
  font-weight: 700;
  letter-spacing: 0.12em;
}

.detail-hero-copy h3 {
  margin: 0;
  overflow: hidden;
  color: var(--text-strong);
  font-size: 16px;
  font-weight: 700;
  letter-spacing: -0.02em;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.detail-hero-copy p {
  margin: 4px 0 0;
  color: var(--text-muted);
  font-family: var(--font-mono);
  font-size: 10px;
}

.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 1px;
  overflow: hidden;
  background: var(--line);
  border: 1px solid var(--line);
  border-radius: 12px;
}

.detail-item {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 15px 16px;
  background: var(--surface);
}

.detail-label {
  color: var(--text-subtle);
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.detail-value {
  color: var(--text-strong);
  font-size: 13px;
  font-weight: 500;
}

.detail-value.mono {
  font-family: var(--font-mono);
  font-variant-numeric: tabular-nums;
}

.detail-value.warning {
  color: var(--danger);
  font-weight: 600;
}

.file-block {
  margin-top: 20px;
}

.file-block-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 9px;
}

.file-state {
  color: var(--success);
  font-size: 9px;
  font-weight: 600;
}

.file-card {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 12px 14px;
  background: var(--surface-soft);
  border: 1px solid var(--line);
  border-radius: 10px;
}

.file-icon-box {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  color: var(--brand-700);
  background: #ffffff;
  border: 1px solid var(--line);
  border-radius: 8px;
}

.file-copy {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.file-name {
  overflow: hidden;
  color: var(--text-main);
  font-size: 12px;
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-hash {
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: 8px;
}

.file-empty {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 18px;
  color: var(--text-subtle);
  background: var(--surface-soft);
  border: 1px dashed var(--line-strong);
  border-radius: 10px;
  font-size: 11px;
}

.detail-created {
  margin: 18px 0 0;
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: 9px;
  text-align: right;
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

  .detail-grid {
    grid-template-columns: 1fr;
  }

  .pagination-wrap {
    justify-content: center;
    overflow-x: auto;
  }
}
</style>
