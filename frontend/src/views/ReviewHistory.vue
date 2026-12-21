<template>
  <div class="wb-page history-page">
    <div class="wb-page-head">
      <div class="wb-page-heading">
        <span class="wb-eyebrow">AUDIT &amp; TRACE</span>
        <h1 class="wb-title">审查历史</h1>
        <p class="wb-subtitle">追溯每一次风控审查的结论与操作审计记录，为复核与责任界定提供依据。</p>
      </div>
      <div class="wb-actions">
        <el-button :icon="Refresh" @click="refreshAll">刷新</el-button>
      </div>
    </div>

    <section class="filter-card">
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
        <el-tab-pane label="风控审查历史" name="risk">
          <div class="filter-bar">
            <el-form inline class="filter-form">
              <el-form-item label="风险等级">
                <el-select v-model="riskQuery.riskLevel" placeholder="全部等级" clearable class="filter-select">
                  <el-option label="低风险" value="低风险" />
                  <el-option label="中风险" value="中风险" />
                  <el-option label="高风险" value="高风险" />
                </el-select>
              </el-form-item>
            </el-form>
            <div class="filter-actions">
              <el-button @click="handleRiskReset">重置</el-button>
              <el-button type="primary" @click="handleRiskSearch">查询</el-button>
            </div>
          </div>

          <el-table :data="riskRecords" v-loading="riskLoading" class="history-table" empty-text="暂无审查记录">
            <el-table-column prop="createdAt" label="审查时间" width="168">
              <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
            </el-table-column>
            <el-table-column prop="invoiceNo" label="发票号码" width="146" show-overflow-tooltip>
              <template #default="{ row }">{{ row.invoiceNo || '-' }}</template>
            </el-table-column>
            <el-table-column prop="contractName" label="合同名称" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">{{ row.contractName || '-' }}</template>
            </el-table-column>
            <el-table-column prop="invoiceAmount" label="发票金额" width="120" align="right">
              <template #default="{ row }">{{ formatAmount(row.invoiceAmount) }}</template>
            </el-table-column>
            <el-table-column prop="riskLevel" label="风险等级" width="104" align="center">
              <template #default="{ row }">
                <el-tag :type="riskTagType(row.riskLevel)" effect="light" size="small">{{ row.riskLevel || '-' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="isMatch" label="金额匹配" width="96" align="center">
              <template #default="{ row }">
                <el-tag :type="row.isMatch === 1 ? 'success' : 'danger'" effect="plain" size="small">
                  {{ row.isMatch === 1 ? '匹配' : '超限' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="riskDescription" label="风险描述" min-width="240" show-overflow-tooltip>
              <template #default="{ row }">{{ row.riskDescription || '-' }}</template>
            </el-table-column>
          </el-table>

          <div class="pager">
            <el-pagination
              v-model:current-page="riskQuery.pageNum"
              v-model:page-size="riskQuery.pageSize"
              :total="riskTotal"
              layout="total, prev, pager, next"
              @current-change="fetchRiskRecords"
            />
          </div>
        </el-tab-pane>

        <el-tab-pane v-if="isAdmin" label="操作审计" name="audit">
          <div class="filter-bar">
            <el-form inline class="filter-form">
              <el-form-item label="操作人">
                <el-input v-model="auditQuery.username" placeholder="输入用户名" clearable class="filter-input" />
              </el-form-item>
              <el-form-item label="执行结果">
                <el-select v-model="auditQuery.success" placeholder="全部结果" clearable class="filter-select">
                  <el-option label="成功" :value="1" />
                  <el-option label="失败" :value="0" />
                </el-select>
              </el-form-item>
            </el-form>
            <div class="filter-actions">
              <el-button @click="handleAuditReset">重置</el-button>
              <el-button type="primary" @click="handleAuditSearch">查询</el-button>
            </div>
          </div>

          <el-table :data="auditLogs" v-loading="auditLoading" class="history-table" empty-text="暂无审计记录">
            <el-table-column type="expand">
              <template #default="{ row }">
                <div class="audit-detail">
                  <p><span>请求参数：</span>{{ row.params || '-' }}</p>
                  <p v-if="row.errorMessage"><span>异常信息：</span>{{ row.errorMessage }}</p>
                  <p><span>traceId：</span>{{ row.traceId || '-' }}</p>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="createdAt" label="时间" width="168">
              <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
            </el-table-column>
            <el-table-column prop="username" label="操作人" width="118">
              <template #default="{ row }">{{ row.username || '-' }}</template>
            </el-table-column>
            <el-table-column prop="role" label="角色" width="120">
              <template #default="{ row }">{{ row.role || '-' }}</template>
            </el-table-column>
            <el-table-column label="请求" min-width="240" show-overflow-tooltip>
              <template #default="{ row }">
                <span class="method-tag">{{ row.httpMethod }}</span>
                {{ row.requestUri }}
              </template>
            </el-table-column>
            <el-table-column prop="success" label="结果" width="86" align="center">
              <template #default="{ row }">
                <el-tag :type="row.success === 1 ? 'success' : 'danger'" effect="plain" size="small">
                  {{ row.success === 1 ? '成功' : '失败' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="elapsedMs" label="耗时" width="92" align="right">
              <template #default="{ row }">{{ row.elapsedMs != null ? `${row.elapsedMs}ms` : '-' }}</template>
            </el-table-column>
            <el-table-column prop="clientIp" label="IP" width="132" show-overflow-tooltip>
              <template #default="{ row }">{{ row.clientIp || '-' }}</template>
            </el-table-column>
          </el-table>

          <div class="pager">
            <el-pagination
              v-model:current-page="auditQuery.pageNum"
              v-model:page-size="auditQuery.pageSize"
              :total="auditTotal"
              layout="total, prev, pager, next"
              @current-change="fetchAuditLogs"
            />
          </div>
        </el-tab-pane>
      </el-tabs>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { getRiskRecords } from '@/api/risk'
import type { RiskRecordItem } from '@/api/risk'
import { getAuditLogs } from '@/api/audit'
import type { AuditLogItem } from '@/api/audit'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()
const isAdmin = computed(() => userStore.role === 'ADMIN')

const activeTab = ref<'risk' | 'audit'>('risk')

const riskLoading = ref(false)
const riskRecords = ref<RiskRecordItem[]>([])
const riskTotal = ref(0)
const riskQuery = ref({
  pageNum: 1,
  pageSize: 10,
  riskLevel: '' as string
})

const auditLoading = ref(false)
const auditLogs = ref<AuditLogItem[]>([])
const auditTotal = ref(0)
const auditQuery = ref({
  pageNum: 1,
  pageSize: 10,
  username: '',
  success: undefined as number | undefined
})

async function fetchRiskRecords() {
  riskLoading.value = true
  try {
    const res = await getRiskRecords({
      pageNum: riskQuery.value.pageNum,
      pageSize: riskQuery.value.pageSize,
      riskLevel: riskQuery.value.riskLevel || undefined
    })
    riskRecords.value = res.records
    riskTotal.value = res.total
  } catch {
    riskRecords.value = []
    riskTotal.value = 0
  } finally {
    riskLoading.value = false
  }
}

async function fetchAuditLogs() {
  if (!isAdmin.value) return
  auditLoading.value = true
  try {
    const res = await getAuditLogs({
      pageNum: auditQuery.value.pageNum,
      pageSize: auditQuery.value.pageSize,
      username: auditQuery.value.username || undefined,
      success: auditQuery.value.success
    })
    auditLogs.value = res.records
    auditTotal.value = res.total
  } catch {
    auditLogs.value = []
    auditTotal.value = 0
  } finally {
    auditLoading.value = false
  }
}

function handleRiskSearch() {
  riskQuery.value.pageNum = 1
  fetchRiskRecords()
}

function handleRiskReset() {
  riskQuery.value.riskLevel = ''
  riskQuery.value.pageNum = 1
  fetchRiskRecords()
}

function handleAuditSearch() {
  auditQuery.value.pageNum = 1
  fetchAuditLogs()
}

function handleAuditReset() {
  auditQuery.value.username = ''
  auditQuery.value.success = undefined
  auditQuery.value.pageNum = 1
  fetchAuditLogs()
}

function handleTabChange(name: string | number) {
  if (name === 'audit') {
    fetchAuditLogs()
  } else {
    fetchRiskRecords()
  }
}

function refreshAll() {
  if (activeTab.value === 'audit') {
    fetchAuditLogs()
  } else {
    fetchRiskRecords()
  }
  ElMessage.success('已刷新')
}

function riskTagType(level?: string): 'danger' | 'warning' | 'success' | 'info' {
  if (level === '高风险') return 'danger'
  if (level === '中风险') return 'warning'
  if (level === '低风险') return 'success'
  return 'info'
}

function formatAmount(value?: number | null): string {
  if (value === undefined || value === null) return '-'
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

onMounted(() => {
  fetchRiskRecords()
  if (isAdmin.value) {
    fetchAuditLogs()
  }
})
</script>

<style scoped>
.history-page {
  padding-bottom: 8px;
}

.filter-bar {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.filter-form {
  margin-bottom: 0;
}

.filter-actions {
  display: flex;
  gap: 10px;
  padding-bottom: 18px;
}

.history-table {
  width: 100%;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.method-tag {
  display: inline-block;
  min-width: 52px;
  margin-right: 8px;
  padding: 0 6px;
  border-radius: 4px;
  background: var(--fill-soft, rgba(20, 184, 166, 0.1));
  color: var(--brand, #0f766e);
  font-size: 12px;
  text-align: center;
}

.audit-detail {
  padding: 4px 18px 10px;
  font-size: 13px;
  line-height: 1.8;
  color: var(--text-secondary, #475569);
  word-break: break-all;
}

.audit-detail span {
  color: var(--text-tertiary, #64748b);
}
</style>
