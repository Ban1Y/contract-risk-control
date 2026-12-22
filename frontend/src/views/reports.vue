<template>
  <div class="wb-page reports-page">
    <div class="wb-page-head">
      <div class="wb-page-heading">
        <span class="wb-eyebrow">DATA EXPORT</span>
        <h1 class="wb-title">报表导出</h1>
        <p class="wb-subtitle">按业务台账导出 CSV 报表（UTF-8 BOM，Excel 可直接打开），支持按状态筛选，单次最多导出 5000 条。</p>
      </div>
    </div>

    <div class="report-grid">
      <section v-for="card in cards" :key="card.type" class="report-card">
        <div class="report-card-head">
          <div class="report-icon">
            <el-icon :size="22"><component :is="card.icon" /></el-icon>
          </div>
          <div>
            <h3>{{ card.title }}</h3>
            <p>{{ card.description }}</p>
          </div>
        </div>

        <div class="report-controls">
          <el-select v-model="statusMap[card.type]" placeholder="全部状态" clearable class="status-select">
            <el-option
              v-for="option in card.statusOptions"
              :key="option.value"
              :label="option.label"
              :value="option.value"
            />
          </el-select>
          <el-button
            type="primary"
            :icon="Download"
            :loading="exporting === card.type"
            @click="handleExport(card.type)"
          >导出 CSV</el-button>
        </div>
        <p class="report-columns">包含字段：{{ card.fields }}</p>
      </section>
    </div>

    <el-alert
      title="导出说明"
      type="info"
      :closable="false"
      show-icon
      description="导出的 CSV 使用 UTF-8 BOM 编码并做了表格公式注入防护；敏感文件请按企业数据安全规范妥善保管。"
    />
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Download, Tickets, Files, Money, Aim } from '@element-plus/icons-vue'
import type { Component } from 'vue'
import { downloadReport } from '@/api/report'
import type { ReportType } from '@/api/report'

interface ReportCard {
  type: ReportType
  title: string
  description: string
  icon: Component
  fields: string
  statusOptions: { label: string; value: string }[]
}

const cards: ReportCard[] = [
  {
    type: 'invoices',
    title: '发票台账',
    description: '导出发票号码、供应商、金额税额、审核状态与审核留痕。',
    icon: Tickets,
    fields: '发票号码、供应商、类型、金额、税额、价税合计、开票日期、状态、拒绝原因、审核人、审核时间、创建时间',
    statusOptions: [
      { label: '待审核', value: 'PENDING' },
      { label: '已通过', value: 'APPROVED' },
      { label: '已拒绝', value: 'REJECTED' }
    ]
  },
  {
    type: 'contracts',
    title: '合同台账',
    description: '导出合同编号、供应商、合同金额、单次付款上限与有效期状态。',
    icon: Files,
    fields: '合同编号、合同名称、供应商、合同总金额、单次付款上限、签订日期、到期日期、状态、创建时间',
    statusOptions: [
      { label: '生效', value: '1' },
      { label: '失效', value: '0' }
    ]
  },
  {
    type: 'reimbursements',
    title: '报销单台账',
    description: '导出报销单号、关联发票、申请人、金额、审批状态与审批人。',
    icon: Money,
    fields: '报销单号、关联发票号、申请人、部门、报销金额、状态、审批人、审批时间、报销说明、创建时间',
    statusOptions: [
      { label: '待审批', value: 'PENDING' },
      { label: '已通过', value: 'APPROVED' },
      { label: '已拒绝', value: 'REJECTED' }
    ]
  },
  {
    type: 'risk',
    title: '风控审查记录',
    description: '导出历史风控分析结论、风险等级与金额比对结果。',
    icon: Aim,
    fields: '记录ID、发票ID、发票号码、合同ID、合同名称、是否匹配、风险等级、风险描述、发票金额、合同限额、审查时间',
    statusOptions: [
      { label: '低风险', value: 'LOW' },
      { label: '中风险', value: 'MEDIUM' },
      { label: '高风险', value: 'HIGH' }
    ]
  }
]

const statusMap = reactive<Record<ReportType, string>>({
  invoices: '',
  contracts: '',
  reimbursements: '',
  risk: ''
})
const exporting = ref<ReportType | ''>('')

async function handleExport(type: ReportType) {
  exporting.value = type
  try {
    const filename = await downloadReport(type, statusMap[type] || undefined)
    ElMessage.success(`报表已导出：${filename}`)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '报表导出失败')
  } finally {
    exporting.value = ''
  }
}
</script>

<style scoped>
.report-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(340px, 1fr));
  gap: 18px;
  margin-bottom: 18px;
}

.report-card {
  padding: 22px;
  background: var(--surface);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-card);
}

.report-card-head {
  display: flex;
  gap: 14px;
  align-items: flex-start;
  margin-bottom: 18px;
}

.report-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  flex-shrink: 0;
  color: #0f766e;
  background: rgba(20, 184, 166, 0.1);
  border: 1px solid rgba(20, 184, 166, 0.2);
  border-radius: 12px;
}

.report-card h3 {
  margin: 0 0 4px;
  color: var(--text-strong);
  font-size: 15px;
}

.report-card p {
  margin: 0;
  color: var(--text-muted);
  font-size: 12px;
  line-height: 1.6;
}

.report-controls {
  display: flex;
  gap: 10px;
  margin-bottom: 12px;
}

.status-select {
  flex: 1;
}

.report-columns {
  padding-top: 10px;
  border-top: 1px dashed var(--line);
  color: var(--text-subtle) !important;
  font-size: 11px !important;
}
</style>
