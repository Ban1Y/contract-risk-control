<template>
  <div class="wb-page risk-page">
    <div class="wb-page-head risk-page-head">
      <div class="wb-page-heading">
        <span class="wb-eyebrow">AI RISK WORKBENCH</span>
        <h1 class="wb-title">风控分析工作台</h1>
        <p class="wb-subtitle">将合同原文与关联发票置于同一审查视图，完成金额核验、条款定位与风险处置。</p>
      </div>
      <div class="wb-actions risk-actions">
        <div class="contract-selector">
          <span class="selector-label">目标合同</span>
          <el-select
            v-model="selectedContractId"
            placeholder="选择待审查合同"
            filterable
            class="selector"
            @change="onContractChange"
          >
            <el-option
              v-for="c in contractList"
              :key="c.id"
              :label="`${c.contractName} (${c.contractNo})`"
              :value="c.id"
            />
          </el-select>
        </div>
        <el-button text :icon="Clock" class="history-btn" @click="openHistory">
          审查历史
        </el-button>
        <el-button
          v-if="userStore.canAnalyze"
          type="primary"
          :icon="Lightning"
          :loading="analyzing"
          :disabled="!selectedContractId"
          class="analyze-btn"
          @click="startAnalysis"
        >
          {{ analyzing ? '审查中...' : '启动审查' }}
        </el-button>
      </div>
    </div>

    <div class="workflow-strip">
      <div class="workflow-step" :class="{ done: !!selectedContractId, active: !selectedContractId }">
        <span class="step-index">01</span>
        <div class="step-copy">
          <strong>选择合同</strong>
          <span>{{ selectedContractId ? '已锁定审查对象' : '等待选择目标合同' }}</span>
        </div>
        <span class="step-state">{{ selectedContractId ? '完成' : '待处理' }}</span>
      </div>
      <span class="workflow-line"></span>
      <div class="workflow-step" :class="{ done: relatedInvoices.length > 0, active: !!selectedContractId && relatedInvoices.length === 0 }">
        <span class="step-index">02</span>
        <div class="step-copy">
          <strong>关联发票</strong>
          <span>{{ relatedInvoices.length ? `已识别 ${relatedInvoices.length} 张发票` : '读取合同关联数据' }}</span>
        </div>
        <span class="step-state">{{ relatedInvoices.length ? '完成' : '待处理' }}</span>
      </div>
      <span class="workflow-line"></span>
      <div class="workflow-step" :class="{ done: analysisDone, active: analyzing }">
        <span class="step-index">03</span>
        <div class="step-copy">
          <strong>AI 交叉审查</strong>
          <span>{{ analysisDone ? '审查结论已生成' : '金额与条款一致性核验' }}</span>
        </div>
        <span class="step-state">{{ analyzing ? '运行中' : analysisDone ? '完成' : '待处理' }}</span>
      </div>
    </div>

    <div class="workbench-body">
      <section class="analysis-panel">
        <div class="panel-topbar">
          <span class="panel-label">
            <el-icon :size="14"><DataAnalysis /></el-icon>
            审查上下文
          </span>
          <span class="panel-meta">{{ selectedContractId ? '数据已同步' : '尚未选择合同' }}</span>
        </div>

        <div class="panel-inner" ref="panelInnerRef">
          <template v-if="!selectedContractId">
            <div class="workbench-empty">
              <div class="empty-graphic">
                <el-icon :size="30"><Aim /></el-icon>
                <span class="empty-ring ring-one"></span>
                <span class="empty-ring ring-two"></span>
              </div>
              <h3>选择一份合同开始审查</h3>
              <p>从右上角选择目标合同，系统将自动读取关联发票并准备 AI 交叉核验。</p>
              <div class="empty-steps">
                <span>合同概况</span>
                <i></i>
                <span>发票比对</span>
                <i></i>
                <span>风险结论</span>
              </div>
            </div>
          </template>

          <template v-else>
            <section class="panel-section">
              <div class="section-head">
                <div class="section-title">
                  <span class="section-index">01</span>
                  <span>合同概况</span>
                </div>
                <el-tag :type="currentContract?.status === 1 ? 'success' : 'info'" effect="light" size="small">
                  {{ currentContract?.status === 1 ? '生效中' : '已失效' }}
                </el-tag>
              </div>

              <div class="contract-summary-card">
                <div class="contract-card-head">
                  <span class="contract-doc-mark">
                    <el-icon :size="20"><Files /></el-icon>
                  </span>
                  <div class="contract-title">
                    <h3>{{ currentContract?.contractName || '-' }}</h3>
                    <span>{{ currentContract?.contractNo || '-' }}</span>
                  </div>
                </div>

                <div class="summary-supplier">
                  <span>签约方</span>
                  <strong>{{ currentContract?.supplierName || '-' }}</strong>
                </div>

                <div class="summary-chips">
                  <div class="summary-chip">
                    <span>合同金额</span>
                    <strong class="accent">{{ formatMoney(currentContract?.contractAmount) }}</strong>
                  </div>
                  <div class="summary-chip">
                    <span>单次付款上限</span>
                    <strong>{{ currentContract?.singlePaymentLimit ? formatMoney(currentContract.singlePaymentLimit) : '无限制' }}</strong>
                  </div>
                  <div class="summary-chip">
                    <span>签订日期</span>
                    <strong>{{ currentContract?.signDate || '-' }}</strong>
                  </div>
                  <div class="summary-chip">
                    <span>到期日期</span>
                    <strong :class="{ expired: isExpired(currentContract?.expiryDate) }">
                      {{ currentContract?.expiryDate || '-' }}
                    </strong>
                  </div>
                </div>
              </div>
            </section>

            <section class="panel-section">
              <div class="section-head">
                <div class="section-title">
                  <span class="section-index">02</span>
                  <span>发票交叉比对</span>
                </div>
                <el-tag v-if="relatedInvoices.length" size="small" effect="light" type="info">
                  {{ relatedInvoices.length }} 张关联发票
                </el-tag>
              </div>

              <div class="invoice-table">
                <div class="invoice-header">
                  <span class="col col-no">发票号</span>
                  <span class="col col-amount">金额</span>
                  <span class="col col-status">状态</span>
                </div>
                <div v-for="inv in relatedInvoices" :key="inv.id" class="invoice-row">
                  <span class="col col-no">{{ inv.invoiceNo }}</span>
                  <span class="col col-amount">{{ formatMoney(inv.amount) }}</span>
                  <span class="col col-status">
                    <el-tag :type="statusTag(inv.status)" effect="light" size="small">
                      {{ statusLabel(inv.status) }}
                    </el-tag>
                  </span>
                </div>
                <div v-if="!relatedInvoices.length" class="invoice-empty">
                  暂无关联发票
                </div>
              </div>

              <div v-if="relatedInvoices.length" class="cross-summary">
                <div class="cross-stat">
                  <span>发票总额</span>
                  <strong>{{ formatMoney(chartInvoiceTotal) }}</strong>
                </div>
                <div class="cross-stat">
                  <span>合同金额</span>
                  <strong>{{ formatMoney(currentContract?.contractAmount) }}</strong>
                </div>
                <div class="cross-stat">
                  <span>累计占比</span>
                  <strong :class="ratioClass">{{ ratioText }}</strong>
                </div>
              </div>
            </section>

            <section class="panel-section">
              <div class="section-head">
                <div class="section-title">
                  <span class="section-index">03</span>
                  <span>资金占用与风险分布</span>
                </div>
                <span class="live-badge">
                  <span class="live-dot"></span>
                  实时计算
                </span>
              </div>
              <div class="chart-area">
                <div class="chart-card">
                  <span class="chart-caption">单次付款额度使用率</span>
                  <div class="chart-gauge" ref="gaugeChartRef"></div>
                </div>
                <div class="chart-card">
                  <span class="chart-caption">金额构成</span>
                  <div class="chart-bar" ref="barChartRef"></div>
                </div>
              </div>
            </section>

            <section class="panel-section">
              <div class="section-head">
                <div class="section-title">
                  <span class="section-index">04</span>
                  <span>风险画像</span>
                </div>
                <el-tag size="small" effect="light" type="info">
                  供应商信用 {{ currentSupplierCredit != null ? Number(currentSupplierCredit).toFixed(0) : '-' }}
                </el-tag>
              </div>
              <div class="chart-card radar-card">
                <span class="chart-caption">
                  五维风险画像
                  <em v-if="!analysisDone">（启动审查后补全条款与一致性维度）</em>
                </span>
                <div class="chart-radar" ref="radarChartRef"></div>
              </div>
            </section>

            <section ref="riskSectionRef" class="panel-section risk-section">
              <div class="section-head">
                <div class="section-title">
                  <span class="section-index">05</span>
                  <span>风险发现</span>
                </div>
                <el-tag v-if="analysisDone && riskItems.length" :type="riskLevelTag" effect="light" size="small">
                  {{ riskLevelText }}
                </el-tag>
              </div>

              <div v-if="!analysisDone" class="risk-prompt">
                <span class="risk-prompt-icon">
                  <el-icon :size="20"><Warning /></el-icon>
                </span>
                <div>
                  <strong>尚未生成审查结论</strong>
                  <p>点击右上角「启动审查」，由 AI 核验发票金额与合同条款的一致性。</p>
                </div>
              </div>

              <div v-else-if="!riskItems.length" class="risk-safe">
                <el-icon :size="20"><CircleCheck /></el-icon>
                当前合同与关联发票暂未发现异常
              </div>

              <template v-else>
                <div class="risk-overview">
                  <div class="risk-count high">
                    <span>高风险</span>
                    <strong>{{ riskStats.high }}</strong>
                  </div>
                  <div class="risk-count medium">
                    <span>中风险</span>
                    <strong>{{ riskStats.medium }}</strong>
                  </div>
                  <div class="risk-count low">
                    <span>低风险</span>
                    <strong>{{ riskStats.low }}</strong>
                  </div>
                </div>

                <el-collapse v-model="activeRiskIds" class="risk-collapse">
                  <el-collapse-item
                    v-for="item in riskItems"
                    :key="item.id"
                    :name="item.id"
                    :class="['risk-item', `severity-${item.severity}`]"
                  >
                    <template #title>
                      <div class="risk-item-title">
                        <el-tag
                          :type="severityTag(item.severity)"
                          effect="light"
                          size="small"
                          class="severity-tag"
                        >
                          {{ severityLabel(item.severity) }}
                        </el-tag>
                        <span class="risk-item-text">{{ item.title }}</span>
                        <el-tag v-if="item.pageRef" size="small" type="info" effect="plain" class="page-ref">
                          P.{{ item.pageRef }}
                        </el-tag>
                      </div>
                    </template>
                    <div class="risk-item-body">
                      <p class="risk-desc">{{ item.description }}</p>
                      <div v-if="item.suggestion" class="risk-suggestion">
                        <el-icon :size="14"><InfoFilled /></el-icon>
                        <span>{{ item.suggestion }}</span>
                      </div>
                      <div v-if="item.pageRef" class="risk-action">
                        <el-button size="small" text type="primary" @click.stop="handleRiskItemClick(item)">
                          <el-icon><Rank /></el-icon>
                          定位合同原文
                        </el-button>
                      </div>
                    </div>
                  </el-collapse-item>
                </el-collapse>
              </template>
            </section>
          </template>
        </div>
      </section>

      <section class="pdf-shell">
        <PdfViewer ref="pdfViewerRef" :url="pdfUrl" />
      </section>
    </div>

    <el-dialog
      v-model="historyVisible"
      title="风控审查历史"
      width="860"
      class="history-dialog"
      destroy-on-close
    >
      <el-table
        :data="historyRecords"
        v-loading="historyLoading"
        size="small"
        empty-text="暂无审查记录"
        style="width: 100%"
      >
        <el-table-column prop="createdAt" label="时间" width="152">
          <template #default="{ row }">
            <span class="history-time">{{ formatDateTime(row.createdAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="invoiceNo" label="发票号" width="132">
          <template #default="{ row }">{{ row.invoiceNo || `#${row.invoiceId}` }}</template>
        </el-table-column>
        <el-table-column prop="contractName" label="合同" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">{{ row.contractName || `#${row.contractId}` }}</template>
        </el-table-column>
        <el-table-column prop="riskLevel" label="等级" width="92" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="light" :type="historyLevelTag(row.riskLevel)">
              {{ historyLevelText(row.riskLevel) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="riskDescription" label="结论摘要" min-width="240" show-overflow-tooltip />
      </el-table>

      <template #footer>
        <el-button @click="historyVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, shallowRef, onMounted, onUnmounted, nextTick, watch } from 'vue'
import { ElMessage, ElLoading } from 'element-plus'
import { Lightning, InfoFilled, Warning, Rank, DataAnalysis, Aim, Files, CircleCheck, Clock } from '@element-plus/icons-vue'
import * as echarts from 'echarts'
import { getContractList } from '@/api/contract'
import { getInvoicesByContract } from '@/api/invoice'
import { getActiveSuppliers, type SupplierItem } from '@/api/supplier'
import { analyzeRisk, getRiskRecords, type RiskAnalysisResult, type RiskRecordItem } from '@/api/risk'
import type { ContractItem } from '@/api/contract'
import type { InvoiceItem } from '@/api/invoice'
import { useUserStore } from '@/stores/user'
import PdfViewer from '@/components/PdfViewer.vue'

interface RiskItem {
  id: string
  severity: 'HIGH' | 'MEDIUM' | 'LOW'
  title: string
  description: string
  suggestion?: string
  pageRef?: number
}

const contractList = ref<ContractItem[]>([])
const supplierList = ref<SupplierItem[]>([])
const analysisResult = ref<RiskAnalysisResult | null>(null)
const selectedContractId = ref<number | undefined>(undefined)
const currentContract = ref<ContractItem | null>(null)
const relatedInvoices = ref<InvoiceItem[]>([])
const userStore = useUserStore()
const analyzing = ref(false)
const analysisDone = ref(false)
const activeRiskIds = ref<string[]>([])
const pdfUrl = ref('')
const pdfViewerRef = ref<InstanceType<typeof PdfViewer> | null>(null)
const panelInnerRef = ref<HTMLElement | null>(null)
const riskSectionRef = ref<HTMLElement | null>(null)

const historyVisible = ref(false)
const historyLoading = ref(false)
const historyRecords = ref<RiskRecordItem[]>([])

const gaugeChartRef = ref<HTMLElement | null>(null)
const barChartRef = ref<HTMLElement | null>(null)
const radarChartRef = ref<HTMLElement | null>(null)
const gaugeInstance = shallowRef<echarts.ECharts | null>(null)
const barInstance = shallowRef<echarts.ECharts | null>(null)
const radarInstance = shallowRef<echarts.ECharts | null>(null)

const chartInvoiceTotal = computed(() => {
  return relatedInvoices.value.reduce((sum, inv) => sum + inv.amount, 0)
})

const paymentLimitBase = computed(() => {
  return currentContract.value?.singlePaymentLimit || currentContract.value?.contractAmount || 0
})

const maxSingleInvoice = computed(() => {
  return relatedInvoices.value.reduce((max, inv) => Math.max(max, inv.amount), 0)
})

const gaugeRatio = computed(() => {
  if (!paymentLimitBase.value) return 0
  return Math.min((maxSingleInvoice.value / paymentLimitBase.value) * 100, 200)
})

const gaugeColor = computed(() => {
  if (gaugeRatio.value > 100) return '#d45050'
  if (gaugeRatio.value > 80) return '#d99414'
  return '#0d9488'
})

const currentSupplierCredit = computed<number | null>(() => {
  const fromResult = analysisResult.value?.supplierCreditScore
  if (fromResult != null && !Number.isNaN(Number(fromResult))) {
    return Number(fromResult)
  }
  const supplier = supplierList.value.find(s => s.id === currentContract.value?.supplierId)
  return supplier?.creditScore != null ? Number(supplier.creditScore) : null
})

const riskItems = reactive<RiskItem[]>([])

const riskStats = computed(() => ({
  high: riskItems.filter(item => item.severity === 'HIGH').length,
  medium: riskItems.filter(item => item.severity === 'MEDIUM').length,
  low: riskItems.filter(item => item.severity === 'LOW').length
}))

const riskLevelTag = computed(() => {
  const hasHigh = riskItems.some(i => i.severity === 'HIGH')
  const hasMed = riskItems.some(i => i.severity === 'MEDIUM')
  if (hasHigh) return 'danger'
  if (hasMed) return 'warning'
  return 'info'
})

const riskLevelText = computed(() => {
  const hasHigh = riskItems.some(i => i.severity === 'HIGH')
  const hasMed = riskItems.some(i => i.severity === 'MEDIUM')
  if (hasHigh) return '高风险'
  if (hasMed) return '中风险'
  return '低风险'
})

const ratioText = computed(() => {
  if (!currentContract.value?.contractAmount || !chartInvoiceTotal.value) return '0%'
  const pct = (chartInvoiceTotal.value / currentContract.value.contractAmount) * 100
  return `${pct.toFixed(1)}%`
})

const ratioClass = computed(() => {
  if (!currentContract.value?.contractAmount) return ''
  const pct = (chartInvoiceTotal.value / currentContract.value.contractAmount) * 100
  if (pct < 30 || pct > 120) return 'risk-high'
  if (pct < 60) return 'risk-mid'
  return 'risk-safe'
})

function formatMoney(val?: number): string {
  if (val === undefined || val === null) return '-'
  return `¥${val.toLocaleString('zh-CN', { minimumFractionDigits: 2 })}`
}

function isExpired(dateStr?: string): boolean {
  if (!dateStr) return false
  try { return new Date(dateStr) < new Date() } catch { return false }
}

function statusTag(status: string): 'primary' | 'success' | 'warning' | 'info' | 'danger' {
  const map: Record<string, 'primary' | 'success' | 'warning' | 'info' | 'danger'> = { PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger' }
  return map[status] || 'info'
}

function statusLabel(status: string): string {
  const map: Record<string, string> = { PENDING: '待审核', APPROVED: '已通过', REJECTED: '已拒绝' }
  return map[status] || status
}

function severityTag(s: string): 'primary' | 'success' | 'warning' | 'info' | 'danger' {
  const map: Record<string, 'primary' | 'success' | 'warning' | 'info' | 'danger'> = { HIGH: 'danger', MEDIUM: 'warning', LOW: 'info' }
  return map[s] || 'info'
}

function severityLabel(s: string): string {
  const map: Record<string, string> = { HIGH: '高风险', MEDIUM: '中风险', LOW: '低风险' }
  return map[s] || s
}

function historyLevelText(level: string): string {
  const map: Record<string, string> = { HIGH: '高风险', MEDIUM: '中风险', LOW: '低风险' }
  return map[level] || '未判定'
}

function historyLevelTag(level: string): 'primary' | 'success' | 'warning' | 'info' | 'danger' {
  const map: Record<string, 'primary' | 'success' | 'warning' | 'info' | 'danger'> = {
    HIGH: 'danger',
    MEDIUM: 'warning',
    LOW: 'success'
  }
  return map[level] || 'info'
}

function formatDateTime(value?: string): string {
  if (!value) return '-'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return date.toLocaleString('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit'
  })
}

async function openHistory() {
  historyVisible.value = true
  historyLoading.value = true
  try {
    const res = await getRiskRecords({ pageNum: 1, pageSize: 20 })
    historyRecords.value = res.records || []
  } catch {
    historyRecords.value = []
  } finally {
    historyLoading.value = false
  }
}

function initCharts() {
  if (gaugeChartRef.value) {
    gaugeInstance.value = echarts.init(gaugeChartRef.value)
    gaugeInstance.value.setOption(buildGaugeOption())
  }
  if (barChartRef.value) {
    barInstance.value = echarts.init(barChartRef.value)
    barInstance.value.setOption(buildBarOption())
  }
  if (radarChartRef.value) {
    radarInstance.value = echarts.init(radarChartRef.value)
    radarInstance.value.setOption(buildRadarOption())
  }
  window.addEventListener('resize', handleResize)
}

function buildGaugeOption(): echarts.EChartsOption {
  const ratio = gaugeRatio.value
  const overspent = ratio > 100
  return {
    series: [
      {
        type: 'gauge',
        center: ['50%', '56%'],
        radius: '88%',
        startAngle: 220,
        endAngle: -40,
        min: 0,
        max: 200,
        splitNumber: 4,
        progress: {
          show: true,
          width: 10,
          itemStyle: {
            color: overspent
              ? '#d45050'
              : {
                  type: 'linear',
                  x: 0,
                  y: 0,
                  x2: 1,
                  y2: 0,
                  colorStops: [
                    { offset: 0, color: '#0f766e' },
                    { offset: 1, color: gaugeColor.value }
                  ]
                }
          }
        },
        axisLine: {
          lineStyle: {
            width: 10,
            color: [[0.5, '#d9f3ee'], [0.8, '#f6e7c8'], [1, '#f3d9d9']]
          }
        },
        axisTick: { show: false },
        splitLine: { length: 6, lineStyle: { width: 1, color: '#dbe3eb' } },
        axisLabel: { distance: 14, color: '#94a3b8', fontSize: 9, formatter: (v: number) => v + '%' },
        pointer: { length: '52%', width: 3, itemStyle: { color: overspent ? '#d45050' : '#334155' } },
        anchor: { show: true, size: 7, itemStyle: { color: '#ffffff', borderColor: overspent ? '#d45050' : '#334155', borderWidth: 2 } },
        detail: {
          valueAnimation: true,
          formatter: (v: number) => (v > 200 ? '>200' : v.toFixed(1)) + '%',
          color: overspent ? '#d45050' : '#0f172a',
          fontSize: 17,
          fontWeight: 700,
          fontFamily: 'Consolas, monospace',
          offsetCenter: [0, '52%']
        },
        title: {
          offsetCenter: [0, '82%'],
          fontSize: 10,
          color: '#94a3b8'
        },
        data: [{ value: ratio, name: '单次付款额度使用率' }]
      }
    ]
  }
}

function buildBarOption(): echarts.EChartsOption {
  const contractAmt = currentContract.value?.contractAmount || 0
  const invoicedAmt = chartInvoiceTotal.value
  const reviewAmt = relatedInvoices.value
    .filter(inv => inv.status === 'PENDING')
    .reduce((s, inv) => s + inv.amount, 0)

  return {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      backgroundColor: '#0f172a',
      borderWidth: 0,
      textStyle: { color: '#e2e8f0', fontSize: 11 },
      formatter: (params: any) => {
        const p = Array.isArray(params) ? params[0] : params
        return `${p.name}<br/>¥${p.value.toLocaleString('zh-CN', { minimumFractionDigits: 2 })}`
      }
    },
    grid: { left: 48, right: 14, top: 26, bottom: 26 },
    xAxis: {
      type: 'category',
      data: ['合同', '已开票', '待审'],
      axisLine: { lineStyle: { color: '#e4eaf1' } },
      axisTick: { show: false },
      axisLabel: { color: '#7b8a9e', fontSize: 9 }
    },
    yAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: '#eef2f6', type: 'dashed' } },
      axisLabel: {
        color: '#94a3b8',
        fontSize: 9,
        formatter: (v: number) => v >= 10000 ? (v / 10000).toFixed(0) + 'w' : v.toString()
      }
    },
    series: [
      {
        type: 'bar',
        barWidth: 20,
        data: [
          { value: contractAmt, itemStyle: { color: '#0f766e', borderRadius: [4, 4, 0, 0] } },
          { value: invoicedAmt, itemStyle: { color: '#d99414', borderRadius: [4, 4, 0, 0] } },
          { value: reviewAmt, itemStyle: { color: '#3b82f6', borderRadius: [4, 4, 0, 0] } }
        ],
        label: {
          show: true,
          position: 'top',
          color: '#64748b',
          fontSize: 9,
          fontFamily: 'Consolas, monospace',
          formatter: (p: any) => p.value >= 10000 ? (p.value / 10000).toFixed(1) + 'w' : p.value.toString()
        }
      }
    ]
  }
}

function buildRadarOption(): echarts.EChartsOption {
  const credit = currentSupplierCredit.value ?? 60
  const ratio = gaugeRatio.value
  const amountScore = ratio <= 100 ? 100 : Math.max(0, Math.round(100 - (ratio - 100) * 2))
  const result = analysisResult.value

  const clauseScore = !analysisDone.value ? 0 : result?.degraded ? 55 : (result?.contractReference ? 92 : 72)
  const consistencyScore = !analysisDone.value ? 0 : (result?.isMatch ? 95 : 60)
  const trustScore = !analysisDone.value ? 0 : result?.analysisMode === 'LLM' ? 95 : 55

  return {
    radar: {
      center: ['50%', '52%'],
      radius: '66%',
      splitNumber: 4,
      axisName: { color: '#64748b', fontSize: 10 },
      splitLine: { lineStyle: { color: '#e6edf4' } },
      splitArea: { areaStyle: { color: ['#ffffff', '#f8fbfd'] } },
      axisLine: { lineStyle: { color: '#e6edf4' } },
      indicator: [
        { name: '金额合规', max: 100 },
        { name: '条款完备', max: 100 },
        { name: '供应商信用', max: 100 },
        { name: '发票一致', max: 100 },
        { name: '审查可信度', max: 100 }
      ]
    },
    series: [
      {
        type: 'radar',
        symbolSize: 4,
        data: [
          {
            value: [amountScore, clauseScore, credit, consistencyScore, trustScore],
            name: '风险画像',
            areaStyle: { color: 'rgba(15, 118, 110, 0.16)' },
            lineStyle: { color: '#0f766e', width: 2 },
            itemStyle: { color: '#0f766e' }
          }
        ]
      }
    ]
  }
}

function renderCharts() {
  if (gaugeInstance.value) {
    gaugeInstance.value.setOption(buildGaugeOption(), true)
  }
  if (barInstance.value) {
    barInstance.value.setOption(buildBarOption(), true)
  }
  if (radarInstance.value) {
    radarInstance.value.setOption(buildRadarOption(), true)
  }
}

function handleResize() {
  gaugeInstance.value?.resize()
  barInstance.value?.resize()
  radarInstance.value?.resize()
}

function disposeCharts() {
  gaugeInstance.value?.dispose()
  barInstance.value?.dispose()
  radarInstance.value?.dispose()
  gaugeInstance.value = null
  barInstance.value = null
  radarInstance.value = null
  window.removeEventListener('resize', handleResize)
}

function handleRiskItemClick(item: RiskItem) {
  if (!item.pageRef) {
    ElMessage.info('该风险项未定位到具体页码，请下载原文后人工核对')
    return
  }
  if (!pdfUrl.value) {
    ElMessage.warning('当前合同未上传可预览的文件，无法定位原文')
    return
  }
  const located = pdfViewerRef.value?.scrollToPage(item.pageRef)
  if (located) {
    ElMessage.success(`已定位到第 ${item.pageRef} 页`)
  } else {
    ElMessage.info(`未找到第 ${item.pageRef} 页，请下载原文查看`)
  }
}

function parsePageReference(ref: string | null): number | undefined {
  if (!ref) return undefined
  const match = ref.match(/第(\d+)页/)
  if (match) {
    return parseInt(match[1], 10)
  }
  return undefined
}

function mapSeverity(value?: string | null): 'HIGH' | 'MEDIUM' | 'LOW' {
  const text = (value || '').trim()
  const upper = text.toUpperCase()
  if (text === '高风险' || upper === 'HIGH') return 'HIGH'
  if (text === '中风险' || upper === 'MEDIUM') return 'MEDIUM'
  return 'LOW'
}

function defaultSuggestion(severity: 'HIGH' | 'MEDIUM' | 'LOW'): string {
  if (severity === 'HIGH') return '建议立即暂停付款流程并提交法务复核。'
  if (severity === 'MEDIUM') return '建议核实合同具体条款后再审批。'
  return '当前未发现需要拦截的问题，可按流程继续审批。'
}

function buildRiskItemsFromResult(result: RiskAnalysisResult): RiskItem[] {
  const items: RiskItem[] = []
  const pageRef = parsePageReference(result.contractReference)

  if (result.degraded) {
    items.push({
      id: 'risk-degraded',
      severity: 'MEDIUM',
      title: '本次结论为降级结果，合同条款未完成语义核验',
      description: result.riskDescription || 'AI 分析服务未能完成合同原文核验，仅返回金额层面的参考信息。',
      suggestion: '请人工复核合同付款条款后再审批；若为 AI 服务不可用，请稍后重新发起审查以获取完整结论。',
      pageRef
    })
  }

  // 优先渲染后端返回的结构化风险项，前端不再自行推算等级
  const backendRisks = result.risks || []
  if (backendRisks.length) {
    backendRisks.forEach((risk, index) => {
      const severity = mapSeverity(risk.severity)
      items.push({
        id: `risk-backend-${index}`,
        severity,
        title: risk.type || '风险项',
        description: risk.evidence || result.riskDescription || '暂无详细说明',
        suggestion: risk.suggestion || defaultSuggestion(severity),
        pageRef: risk.page ?? pageRef
      })
    })
    return items
  }

  if (result.degraded) {
    return items
  }

  const invoiceAmt = result.invoiceAmount || 0
  const contractAmt = result.contractLimit || 0
  const diffPercent = contractAmt > 0
    ? ((invoiceAmt - contractAmt) / contractAmt * 100).toFixed(1)
    : 0

  if (!result.isMatch) {
    let severity: 'HIGH' | 'MEDIUM' | 'LOW' = 'HIGH'
    if (parseFloat(String(diffPercent)) <= 10) {
      severity = 'MEDIUM'
    }

    items.push({
      id: 'risk-amount-exceed',
      severity,
      title: '发票金额超出合同限额',
      description: result.riskDescription || `发票金额 ¥${invoiceAmt.toLocaleString()} 超出合同限额 ¥${contractAmt.toLocaleString()}`,
      suggestion: severity === 'HIGH'
        ? '建议立即暂停付款流程，核实发票金额与合同条款的一致性，必要时提交法务复核。'
        : '建议核实合同具体条款后审批，确认是否需要补充协议。',
      pageRef
    })
  } else {
    items.push({
      id: 'risk-pass',
      severity: 'LOW',
      title: '发票金额在合同限额内',
      description: result.riskDescription || `发票金额 ¥${invoiceAmt.toLocaleString()} 在合同限额 ¥${contractAmt.toLocaleString()} 范围内`,
      suggestion: '发票金额符合合同约定，可继续后续审批流程。',
      pageRef
    })
  }

  return items
}

async function onContractChange(contractId: number) {
  selectedContractId.value = contractId
  analysisDone.value = false
  activeRiskIds.value = []
  riskItems.length = 0
  analysisResult.value = null

  const found = contractList.value.find(c => c.id === contractId)
  currentContract.value = found || null

  pdfUrl.value = found?.presignedFileUrl || ''

  if (contractId) {
    try {
      const invoices = await getInvoicesByContract(contractId)
      relatedInvoices.value = invoices
    } catch {
      relatedInvoices.value = []
    }
  } else {
    relatedInvoices.value = []
  }

  await nextTick()
  if (panelInnerRef.value) {
    panelInnerRef.value.scrollTop = 0
  }
}

async function startAnalysis() {
  if (!selectedContractId.value) {
    ElMessage.warning('请先选择一份合同')
    return
  }

  if (!relatedInvoices.value.length) {
    ElMessage.warning('该合同暂无关联发票，无法进行风控分析')
    return
  }

  const loadingInstance = ElLoading.service({
    lock: true,
    text: '正在进行 AI 风控分析，请稍候...',
    background: 'rgba(255, 255, 255, 0.85)'
  })

  analyzing.value = true
  analysisDone.value = false
  activeRiskIds.value = []
  riskItems.length = 0

  try {
    const firstInvoice = relatedInvoices.value[0]

    const result = await analyzeRisk({
      invoiceId: firstInvoice.id,
      contractId: selectedContractId.value
    })
    analysisResult.value = result

    const newItems = buildRiskItemsFromResult(result)
    riskItems.length = 0
    riskItems.push(...newItems)

    analysisDone.value = true
    activeRiskIds.value = newItems.map(r => r.id)

    await nextTick()
    renderCharts()
    riskSectionRef.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })

    const levelMap: Record<string, string> = { HIGH: '高风险', MEDIUM: '中风险', LOW: '低风险', '高风险': '高风险', '中风险': '中风险', '低风险': '低风险' }
    const displayLevel = levelMap[result.riskLevel] || '待人工复核'

    if (result.degraded) {
      ElMessage.warning({
        message: `风控分析完成（降级）：${displayLevel}，本次未完成合同原文语义核验`,
        duration: 5000
      })
    } else {
      ElMessage.success({
        message: `风控分析完成：${displayLevel}`,
        duration: 3000
      })
    }
  } catch (err: any) {
    let errorMsg = '风控分析服务暂时不可用，请稍后重试'

    if (err?.code === 'ECONNABORTED' || err?.message?.includes('timeout')) {
      errorMsg = 'AI 分析请求超时，请稍后重试'
    } else if (err?.response?.status === 500) {
      errorMsg = err?.response?.data?.message || '服务器内部错误，请稍后重试'
    } else if (err?.response?.status === 404) {
      errorMsg = '风控分析接口未找到，请检查后端服务'
    } else if (err?.response?.data?.message) {
      errorMsg = err.response.data.message
    } else if (err?.message) {
      errorMsg = err.message
    }

    ElMessage.error({
      message: errorMsg,
      duration: 5000
    })
    analysisDone.value = false
  } finally {
    analyzing.value = false
    loadingInstance.close()
  }
}

watch([currentContract, relatedInvoices], () => {
  nextTick(() => {
    if (gaugeInstance.value && barInstance.value) {
      renderCharts()
    } else {
      initCharts()
    }
  })
}, { deep: false })

onMounted(async () => {
  try {
    const [contractRes, suppliers] = await Promise.all([
      getContractList({ pageNum: 1, pageSize: 100 }),
      getActiveSuppliers().catch(() => [] as SupplierItem[])
    ])
    contractList.value = contractRes.records
    supplierList.value = suppliers
  } catch {
    contractList.value = []
  }
  nextTick(() => initCharts())
})

onUnmounted(() => {
  disposeCharts()
})
</script>

<style scoped>
.risk-page {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 132px);
  min-height: 640px;
}

.risk-page-head {
  flex-shrink: 0;
  margin-bottom: 16px;
  padding-bottom: 18px;
}

.risk-actions {
  align-items: flex-end;
}

.contract-selector {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.selector-label {
  color: var(--text-subtle);
  font-size: 10px;
  font-weight: 600;
}

.selector {
  width: 320px;
}

.analyze-btn {
  min-width: 118px;
}

.history-btn {
  margin-right: 4px;
}

.history-time {
  color: var(--text-muted);
  font-family: var(--font-mono);
  font-size: 10px;
}

.workflow-strip {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px 16px;
  margin-bottom: 16px;
  flex-shrink: 0;
  background: var(--surface);
  border: 1px solid var(--line);
  border-radius: 13px;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.02);
}

.workflow-step {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  flex: 1;
}

.step-index {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  flex-shrink: 0;
  color: #9aa9ba;
  background: #f6f8fb;
  border: 1px solid #e7edf4;
  border-radius: 8px;
  font-family: var(--font-mono);
  font-size: 9px;
  font-weight: 700;
  transition: all 0.18s ease;
}

.workflow-step.done .step-index {
  color: var(--brand-700);
  background: var(--brand-50);
  border-color: #cde8e4;
}

.workflow-step.active .step-index {
  color: #b45309;
  background: var(--warning-soft);
  border-color: #f1ddb9;
}

.step-copy {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.step-copy strong {
  color: var(--text-main);
  font-size: 11px;
  font-weight: 600;
}

.step-copy span {
  overflow: hidden;
  color: var(--text-subtle);
  font-size: 9px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.step-state {
  margin-left: auto;
  color: #a8b5c4;
  font-size: 9px;
  font-weight: 600;
  white-space: nowrap;
}

.workflow-step.done .step-state {
  color: var(--success);
}

.workflow-step.active .step-state {
  color: var(--warning);
}

.workflow-line {
  width: 28px;
  height: 1px;
  flex-shrink: 0;
  background: #e5ebf2;
}

.workbench-body {
  display: grid;
  grid-template-columns: minmax(450px, 0.94fr) minmax(0, 1.06fr);
  gap: 16px;
  flex: 1;
  min-height: 0;
}

.analysis-panel,
.pdf-shell {
  min-height: 0;
  overflow: hidden;
  background: var(--surface);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-card);
}

.analysis-panel {
  display: flex;
  flex-direction: column;
}

.panel-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  height: 46px;
  padding: 0 18px;
  flex-shrink: 0;
  background: #fbfcfd;
  border-bottom: 1px solid var(--line);
}

.panel-label {
  display: flex;
  align-items: center;
  gap: 7px;
  color: var(--text-main);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.01em;
}

.panel-label .el-icon {
  color: var(--brand-700);
}

.panel-meta {
  color: var(--text-subtle);
  font-size: 9px;
}

.panel-inner {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
}

.workbench-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  min-height: 100%;
  padding: 48px 32px;
  text-align: center;
}

.empty-graphic {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 74px;
  height: 74px;
  margin-bottom: 24px;
  color: var(--brand-700);
  background: var(--brand-50);
  border: 1px solid #d9eeeb;
  border-radius: 20px;
}

.empty-ring {
  position: absolute;
  border: 1px solid rgba(13, 148, 136, 0.1);
  border-radius: 26px;
}

.ring-one {
  inset: -9px;
}

.ring-two {
  inset: -18px;
  opacity: 0.55;
}

.workbench-empty h3 {
  margin: 0;
  color: var(--text-strong);
  font-size: 17px;
  font-weight: 700;
  letter-spacing: -0.02em;
}

.workbench-empty p {
  max-width: 340px;
  margin: 9px 0 24px;
  color: var(--text-muted);
  font-size: 11px;
  line-height: 1.75;
}

.empty-steps {
  display: flex;
  align-items: center;
  gap: 9px;
  color: var(--text-subtle);
  font-size: 9px;
}

.empty-steps i {
  width: 14px;
  height: 1px;
  background: #dbe4ee;
}

.panel-section {
  padding: 18px;
  border-bottom: 1px solid #eef2f6;
}

.panel-section:last-child {
  border-bottom: 0;
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 13px;
}

.section-title {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--text-strong);
  font-size: 12px;
  font-weight: 700;
}

.section-index {
  color: #b3c0cd;
  font-family: var(--font-mono);
  font-size: 9px;
  font-weight: 600;
}

.contract-summary-card {
  overflow: hidden;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.contract-card-head {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 14px;
  background:
    radial-gradient(circle at 90% 0%, rgba(13, 148, 136, 0.07), transparent 40%),
    #f8fbfb;
  border-bottom: 1px solid #e7f0ee;
}

.contract-doc-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  color: var(--brand-700);
  background: #ffffff;
  border: 1px solid #dcebe9;
  border-radius: 9px;
}

.contract-title {
  min-width: 0;
}

.contract-title h3 {
  margin: 0;
  overflow: hidden;
  color: var(--text-strong);
  font-size: 13px;
  font-weight: 700;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.contract-title span {
  display: block;
  margin-top: 3px;
  color: var(--text-muted);
  font-family: var(--font-mono);
  font-size: 9px;
}

.summary-supplier {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 11px 14px;
  border-bottom: 1px solid #eef2f6;
}

.summary-supplier span {
  color: var(--text-subtle);
  font-size: 10px;
}

.summary-supplier strong {
  color: var(--text-main);
  font-size: 11px;
  font-weight: 600;
}

.summary-chips {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 1px;
  background: #eef2f6;
}

.summary-chip {
  padding: 11px 14px;
  background: #ffffff;
}

.summary-chip span {
  display: block;
  margin-bottom: 5px;
  color: var(--text-subtle);
  font-size: 9px;
}

.summary-chip strong {
  display: block;
  overflow: hidden;
  color: var(--text-main);
  font-family: var(--font-mono);
  font-size: 11px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.summary-chip strong.accent {
  color: var(--brand-700);
}

.summary-chip strong.expired {
  color: var(--danger);
}

.invoice-table {
  overflow: hidden;
  border: 1px solid var(--line);
  border-radius: 10px;
}

.invoice-header,
.invoice-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 12px;
}

.invoice-header {
  color: var(--text-subtle);
  background: #f8fafc;
  border-bottom: 1px solid var(--line);
  font-size: 9px;
  font-weight: 700;
  letter-spacing: 0.03em;
}

.invoice-row {
  min-height: 40px;
  border-bottom: 1px solid #f0f3f7;
  font-size: 10px;
}

.invoice-row:last-child {
  border-bottom: 0;
}

.invoice-row:hover {
  background: #fbfcfd;
}

.col-no {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  color: var(--text-main);
  font-family: var(--font-mono);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.col-amount {
  width: 104px;
  color: var(--text-main);
  font-family: var(--font-mono);
  font-size: 10px;
  text-align: right;
}

.col-status {
  display: flex;
  justify-content: flex-end;
  width: 67px;
}

.invoice-empty {
  padding: 22px;
  color: var(--text-subtle);
  font-size: 10px;
  text-align: center;
}

.cross-summary {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 1px;
  margin-top: 10px;
  overflow: hidden;
  background: #e8eef4;
  border: 1px solid #e8eef4;
  border-radius: 9px;
}

.cross-stat {
  padding: 9px 11px;
  background: #f9fbfc;
}

.cross-stat span {
  display: block;
  margin-bottom: 3px;
  color: var(--text-subtle);
  font-size: 8px;
}

.cross-stat strong {
  color: var(--text-main);
  font-family: var(--font-mono);
  font-size: 10px;
  font-weight: 650;
}

.cross-stat strong.risk-high { color: var(--danger); }
.cross-stat strong.risk-mid { color: var(--warning); }
.cross-stat strong.risk-safe { color: var(--success); }

.live-badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--text-subtle);
  font-size: 9px;
}

.live-dot {
  width: 5px;
  height: 5px;
  background: #22a463;
  border-radius: 50%;
  animation: live-pulse 2s ease-in-out infinite;
}

@keyframes live-pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.3; }
}

.chart-area {
  display: grid;
  grid-template-columns: 0.9fr 1.1fr;
  gap: 8px;
}

.chart-card {
  min-width: 0;
  overflow: hidden;
  background: #fbfcfd;
  border: 1px solid #eef2f6;
  border-radius: 9px;
}

.chart-caption {
  display: block;
  padding: 9px 11px 0;
  color: var(--text-subtle);
  font-size: 9px;
  font-weight: 600;
}

.chart-gauge,
.chart-bar {
  width: 100%;
  height: 176px;
}

.radar-card {
  width: 100%;
}

.chart-radar {
  width: 100%;
  height: 288px;
}

.chart-caption em {
  margin-left: 6px;
  color: #94a3b8;
  font-size: 9px;
  font-style: normal;
  font-weight: 400;
}

.risk-section {
  min-height: 150px;
}

.risk-prompt {
  display: flex;
  align-items: flex-start;
  gap: 11px;
  padding: 15px;
  background: #f8fafc;
  border: 1px dashed #dce5ef;
  border-radius: 10px;
}

.risk-prompt-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  color: #b45309;
  background: var(--warning-soft);
  border-radius: 8px;
}

.risk-prompt strong {
  display: block;
  margin: 2px 0 4px;
  color: var(--text-main);
  font-size: 11px;
  font-weight: 600;
}

.risk-prompt p {
  margin: 0;
  color: var(--text-muted);
  font-size: 10px;
  line-height: 1.65;
}

.risk-safe {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 14px;
  color: var(--success);
  background: var(--success-soft);
  border: 1px solid #d5eee0;
  border-radius: 10px;
  font-size: 11px;
}

.risk-overview {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
  margin-bottom: 12px;
}

.risk-count {
  padding: 9px 11px;
  border: 1px solid var(--line);
  border-radius: 9px;
}

.risk-count span {
  display: block;
  margin-bottom: 3px;
  color: var(--text-subtle);
  font-size: 8px;
}

.risk-count strong {
  color: var(--text-main);
  font-family: var(--font-mono);
  font-size: 16px;
  font-weight: 700;
}

.risk-count.high { background: #fffafa; border-color: #f2dddd; }
.risk-count.high strong { color: var(--danger); }
.risk-count.medium { background: #fffdf8; border-color: #f2e6cb; }
.risk-count.medium strong { color: var(--warning); }
.risk-count.low { background: #f9fdfb; border-color: #deeee4; }
.risk-count.low strong { color: var(--success); }

.risk-collapse :deep(.el-collapse-item__header) {
  height: auto;
  min-height: 44px;
  padding: 7px 0;
  border-bottom: 1px solid #eef2f6;
  line-height: 1.4;
}

.risk-collapse :deep(.el-collapse-item__wrap) {
  border-bottom: 1px solid #eef2f6;
}

.risk-collapse :deep(.el-collapse-item__content) {
  padding: 6px 0 13px;
}

.risk-item {
  border-left: 2px solid transparent;
  padding-left: 10px;
}

.risk-item.severity-HIGH { border-left-color: #d45050; }
.risk-item.severity-MEDIUM { border-left-color: #d99414; }
.risk-item.severity-LOW { border-left-color: #94a3b8; }

.risk-item-title {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1;
  min-width: 0;
}

.severity-tag {
  flex-shrink: 0;
}

.risk-item-text {
  flex: 1;
  overflow: hidden;
  color: var(--text-main);
  font-size: 11px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.page-ref {
  flex-shrink: 0;
  font-family: var(--font-mono);
  font-size: 8px;
}

.risk-desc {
  margin: 0 0 10px;
  color: var(--text-muted);
  font-size: 10px;
  line-height: 1.75;
}

.risk-suggestion {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  padding: 9px 10px;
  color: #31536a;
  background: #f2f8fc;
  border-left: 2px solid #93c5fd;
  border-radius: 0 7px 7px 0;
  font-size: 10px;
  line-height: 1.65;
}

.risk-suggestion .el-icon {
  margin-top: 2px;
  flex-shrink: 0;
  color: #3b82f6;
}

.risk-action {
  margin-top: 7px;
}

.pdf-shell {
  background: #eef2f7;
}

.pdf-shell :deep(.pdf-viewer) {
  height: 100%;
  border: 0;
  border-radius: var(--radius-lg);
}

.pdf-shell :deep(.pdf-toolbar) {
  height: 46px;
  padding: 0 16px;
  background: #fbfcfd;
}

.pdf-shell :deep(.toolbar-title) {
  color: var(--text-main);
  font-size: 11px;
  font-weight: 700;
}

.pdf-shell :deep(.pdf-body) {
  background:
    linear-gradient(rgba(148, 163, 184, 0.06) 1px, transparent 1px),
    linear-gradient(90deg, rgba(148, 163, 184, 0.06) 1px, transparent 1px),
    #eef2f7;
  background-size: 24px 24px;
}

.pdf-shell :deep(.pdf-content) {
  padding: 22px 0;
}

.pdf-shell :deep(.pdf-content .vue-pdf-embed) {
  border-radius: 3px;
  box-shadow: 0 10px 30px rgba(15, 23, 42, 0.12);
}

@media (max-width: 1320px) {
  .selector {
    width: 270px;
  }

  .workflow-step .step-copy span {
    display: none;
  }
}

@media (max-width: 1120px) {
  .risk-page {
    height: auto;
    min-height: 0;
  }

  .workbench-body {
    grid-template-columns: 1fr;
  }

  .analysis-panel {
    max-height: 760px;
  }

  .pdf-shell {
    height: 720px;
  }
}

@media (max-width: 820px) {
  .risk-actions {
    align-items: stretch;
    flex-direction: column;
    width: 100%;
  }

  .contract-selector,
  .selector {
    width: 100%;
  }

  .workflow-strip {
    align-items: flex-start;
    flex-direction: column;
  }

  .workflow-step {
    width: 100%;
  }

  .workflow-line {
    width: 1px;
    height: 10px;
    margin-left: 14px;
  }

  .chart-area {
    grid-template-columns: 1fr;
  }

  .summary-chips {
    grid-template-columns: 1fr;
  }
}
</style>
