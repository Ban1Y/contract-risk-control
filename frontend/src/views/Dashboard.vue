<template>
  <div class="wb-page dashboard-page">
    <div class="wb-page-head">
      <div class="wb-page-heading">
        <span class="wb-eyebrow">OPERATIONS OVERVIEW</span>
        <h1 class="wb-title">{{ greeting }}，{{ userName }}</h1>
        <p class="wb-subtitle">掌握待办、合同与风险信号，优先处理最需要关注的事项。</p>
      </div>
      <div class="wb-actions dashboard-actions">
        <div class="date-display">
          <span>今天</span>
          <strong>{{ currentDate }}</strong>
        </div>
        <span class="wb-status">系统运行正常</span>
      </div>
    </div>

    <div class="stats-grid" v-loading="statsLoading">
      <article
        v-for="card in metricCards"
        :key="card.key"
        class="metric-card"
        :class="[`tone-${card.tone}`, { 'has-alert': card.tone === 'danger' && stats.riskWarnings > 0 }]"
        @click="router.push(card.path)"
      >
        <div class="metric-top">
          <div class="metric-icon">
            <el-icon :size="20"><component :is="card.icon" /></el-icon>
          </div>
          <span class="metric-index">{{ card.index }}</span>
        </div>
        <div class="metric-value">
          {{ card.value }}
          <span>项</span>
        </div>
        <div class="metric-footer">
          <span class="metric-label">{{ card.label }}</span>
          <span class="metric-hint">{{ card.hint }}</span>
        </div>
      </article>
    </div>

    <div class="dashboard-grid">
      <section class="wb-card activity-card">
        <div class="wb-card-head">
          <div class="wb-card-title">
            <el-icon :size="17"><Bell /></el-icon>
            最近动态
          </div>
          <span class="live-caption"><span></span>实时更新</span>
        </div>

        <div class="activity-list" v-loading="activitiesLoading">
          <div v-if="activities.length === 0 && !activitiesLoading" class="wb-empty">
            <el-empty description="暂无活动记录" :image-size="72" />
          </div>

          <div
            v-for="activity in activities"
            :key="activity.id + '-' + activity.type"
            class="activity-item"
          >
            <div class="activity-rail">
              <span :class="['activity-dot', getDotClass(activity.type)]"></span>
            </div>
            <div class="activity-content">
              <div class="activity-meta">
                <span :class="['activity-type', getDotClass(activity.type)]">{{ getTypeLabel(activity.type) }}</span>
                <span class="activity-time">{{ formatRelativeTime(activity.timestamp) }}</span>
              </div>
              <p class="activity-text">{{ activity.content }}</p>
            </div>
          </div>
        </div>
      </section>

      <aside class="dashboard-aside">
        <section class="wb-card quick-card">
          <div class="wb-card-head">
            <div class="wb-card-title">
              <el-icon :size="17"><Grid /></el-icon>
              快捷操作
            </div>
          </div>
          <div class="quick-actions">
            <button
              v-for="action in quickActions"
              :key="action.label"
              class="action-item"
              :class="`action-${action.tone}`"
              @click="router.push(action.path)"
            >
              <span class="action-icon">
                <el-icon :size="18"><component :is="action.icon" /></el-icon>
              </span>
              <span class="action-content">
                <strong>{{ action.label }}</strong>
                <small>{{ action.desc }}</small>
              </span>
              <el-icon class="action-arrow" :size="14"><Right /></el-icon>
            </button>
          </div>
        </section>

        <section class="insight-card" :class="{ 'is-warning': stats.riskWarnings > 0 }">
          <div class="insight-head">
            <span class="insight-icon">
              <el-icon :size="17"><Aim /></el-icon>
            </span>
            <span class="insight-eyebrow">风控建议</span>
          </div>
          <h3 v-if="stats.riskWarnings > 0">当前有 {{ stats.riskWarnings }} 项风险预警待关注</h3>
          <h3 v-else>当前未发现高风险预警</h3>
          <p v-if="stats.riskWarnings > 0">建议优先进入风控分析工作台，核对高风险合同的金额与付款条款。</p>
          <p v-else>建议定期复核即将到期的合同与待审核发票，保持审查链路完整。</p>
          <button class="insight-link" @click="router.push('/risk-analysis')">
            进入风控分析
            <el-icon :size="13"><Right /></el-icon>
          </button>
        </section>
      </aside>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  CircleCheck, Clock, Files, Warning, Plus, Upload,
  DataAnalysis, Aim, Bell, Grid, Right
} from '@element-plus/icons-vue'
import { getDashboardStats, getRecentActivities, DashboardStats, ActivityItem } from '@/api/dashboard'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()

const statsLoading = ref(true)
const activitiesLoading = ref(true)

const stats = reactive<DashboardStats>({
  pendingInvoices: 0,
  totalContracts: 0,
  riskWarnings: 0,
  monthlyApproved: 0
})

const activities = ref<ActivityItem[]>([])

const userName = computed(() => userStore.userInfo?.realName || userStore.userInfo?.username || '管理员')
const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})
const currentDate = computed(() => {
  return new Intl.DateTimeFormat('zh-CN', {
    month: 'long',
    day: 'numeric',
    weekday: 'long'
  }).format(new Date())
})

const metricCards = computed(() => [
  {
    key: 'pending',
    index: '01',
    label: '待审核发票',
    value: stats.pendingInvoices,
    hint: '需尽快处理',
    tone: 'warning',
    icon: Clock,
    path: '/invoices'
  },
  {
    key: 'contracts',
    index: '02',
    label: '合同总数',
    value: stats.totalContracts,
    hint: '累计归档',
    tone: 'info',
    icon: Files,
    path: '/contracts'
  },
  {
    key: 'risk',
    index: '03',
    label: '风险预警',
    value: stats.riskWarnings,
    hint: '高优先级',
    tone: 'danger',
    icon: Warning,
    path: '/risk-analysis'
  },
  {
    key: 'approved',
    index: '04',
    label: '本月审核通过',
    value: stats.monthlyApproved,
    hint: '本月累计',
    tone: 'success',
    icon: CircleCheck,
    path: '/invoices'
  }
])

const quickActions = [
  { label: '新增发票', desc: '录入发票与税额信息', path: '/invoices', tone: 'teal', icon: Plus },
  { label: '上传合同', desc: '归档 PDF 合同文件', path: '/contracts', tone: 'blue', icon: Upload },
  { label: '风控审查', desc: '发起 AI 交叉分析', path: '/risk-analysis', tone: 'red', icon: Aim },
  { label: '业务报表', desc: '查看统计分析', path: '/invoices', tone: 'amber', icon: DataAnalysis }
]

function getDotClass(type: string): string {
  const typeMap: Record<string, string> = {
    contract: 'created',
    invoice_approved: 'approved',
    invoice_rejected: 'rejected',
    invoice_created: 'created',
    risk_high: 'danger',
    risk_medium: 'warning',
    risk_low: 'approved'
  }
  return typeMap[type] || 'created'
}

function getTypeLabel(type: string): string {
  if (type.startsWith('risk')) return '风险'
  if (type.startsWith('invoice')) return '发票'
  if (type === 'contract') return '合同'
  return '动态'
}

function formatRelativeTime(timestamp: string): string {
  if (!timestamp) return ''

  const date = new Date(timestamp)
  const now = new Date()
  const diffMs = now.getTime() - date.getTime()

  const diffSeconds = Math.floor(diffMs / 1000)
  const diffMinutes = Math.floor(diffSeconds / 60)
  const diffHours = Math.floor(diffMinutes / 60)
  const diffDays = Math.floor(diffHours / 24)

  if (diffSeconds < 60) {
    return '刚刚'
  } else if (diffMinutes < 60) {
    return `${diffMinutes} 分钟前`
  } else if (diffHours < 24) {
    return `${diffHours} 小时前`
  } else if (diffDays < 7) {
    return `${diffDays} 天前`
  } else {
    const year = date.getFullYear()
    const month = String(date.getMonth() + 1).padStart(2, '0')
    const day = String(date.getDate()).padStart(2, '0')
    return `${year}-${month}-${day}`
  }
}

onMounted(async () => {
  try {
    const data = await getDashboardStats()
    stats.pendingInvoices = data.pendingInvoices
    stats.totalContracts = data.totalContracts
    stats.riskWarnings = data.riskWarnings
    stats.monthlyApproved = data.monthlyApproved
  } catch (err) {
    ElMessage.error('获取统计数据失败')
  } finally {
    statsLoading.value = false
  }

  try {
    const data = await getRecentActivities(10)
    activities.value = data
  } catch (err) {
    ElMessage.error('获取活动记录失败')
  } finally {
    activitiesLoading.value = false
  }
})
</script>

<style scoped>
.dashboard-actions {
  align-items: center;
}

.date-display {
  display: flex;
  align-items: baseline;
  gap: 7px;
  padding-right: 14px;
  border-right: 1px solid var(--line);
}

.date-display span {
  color: var(--text-subtle);
  font-size: 10px;
  font-weight: 600;
}

.date-display strong {
  color: var(--text-main);
  font-size: 12px;
  font-weight: 600;
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 18px;
  margin-bottom: 24px;
}

.metric-card {
  position: relative;
  min-height: 172px;
  padding: 20px;
  overflow: hidden;
  cursor: pointer;
  background: var(--surface);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-card);
  transition: transform 0.22s ease, box-shadow 0.22s ease, border-color 0.22s ease;
}

.metric-card::after {
  position: absolute;
  top: 0;
  left: 20px;
  width: 44px;
  height: 2px;
  background: var(--metric-color);
  border-radius: 0 0 3px 3px;
  content: "";
  opacity: 0.75;
}

.metric-card:hover {
  border-color: #d9e5e8;
  box-shadow: 0 10px 30px rgba(15, 23, 42, 0.07);
  transform: translateY(-2px);
}

.metric-card.tone-warning { --metric-color: #d99414; --metric-soft: #fff8e9; }
.metric-card.tone-info { --metric-color: #3b82f6; --metric-soft: #eff6ff; }
.metric-card.tone-danger { --metric-color: #d45050; --metric-soft: #fef2f2; }
.metric-card.tone-success { --metric-color: #22a463; --metric-soft: #edfdf4; }

.metric-card.has-alert {
  background: linear-gradient(145deg, #ffffff 0%, #fffbfb 100%);
  border-color: #f0d7d7;
}

.metric-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.metric-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  color: var(--metric-color);
  background: var(--metric-soft);
  border-radius: 10px;
}

.metric-index {
  color: #c2ccd8;
  font-family: var(--font-mono);
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.08em;
}

.metric-value {
  margin-top: 22px;
  color: var(--text-strong);
  font-family: var(--font-mono);
  font-size: 38px;
  font-weight: 700;
  letter-spacing: -0.05em;
  line-height: 1;
  font-variant-numeric: tabular-nums;
}

.metric-value span {
  margin-left: 5px;
  color: var(--text-subtle);
  font-family: var(--font-sans);
  font-size: 11px;
  font-weight: 500;
  letter-spacing: 0;
}

.metric-footer {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 8px;
  margin-top: 19px;
}

.metric-label {
  color: var(--text-main);
  font-size: 13px;
  font-weight: 600;
}

.metric-hint {
  color: var(--text-subtle);
  font-size: 10px;
  white-space: nowrap;
}

.dashboard-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.65fr) minmax(320px, 0.75fr);
  gap: 18px;
  align-items: start;
}

.activity-card {
  min-height: 480px;
}

.live-caption {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--text-subtle);
  font-size: 10px;
}

.live-caption span {
  width: 5px;
  height: 5px;
  background: #22a463;
  border-radius: 50%;
  box-shadow: 0 0 0 3px rgba(34, 164, 99, 0.1);
}

.activity-list {
  min-height: 360px;
  padding: 8px 22px 14px;
}

.activity-item {
  display: flex;
  gap: 14px;
  padding: 15px 4px;
  border-bottom: 1px solid #f0f3f7;
  transition: background-color 0.18s ease;
}

.activity-item:last-child {
  border-bottom: 0;
}

.activity-rail {
  position: relative;
  display: flex;
  justify-content: center;
  width: 16px;
  flex-shrink: 0;
  padding-top: 7px;
}

.activity-rail::after {
  position: absolute;
  top: 18px;
  bottom: -26px;
  left: 50%;
  width: 1px;
  background: #e9eef3;
  content: "";
  transform: translateX(-50%);
}

.activity-item:last-child .activity-rail::after {
  display: none;
}

.activity-dot {
  position: relative;
  z-index: 1;
  width: 8px;
  height: 8px;
  background: #3b82f6;
  border: 2px solid #ffffff;
  border-radius: 50%;
  box-shadow: 0 0 0 1px rgba(59, 130, 246, 0.4);
}

.activity-dot.approved { background: #22a463; box-shadow: 0 0 0 1px rgba(34, 164, 99, 0.36); }
.activity-dot.warning { background: #d99414; box-shadow: 0 0 0 1px rgba(217, 148, 20, 0.36); }
.activity-dot.danger { background: #d45050; box-shadow: 0 0 0 1px rgba(212, 80, 80, 0.36); }
.activity-dot.rejected { background: #94a3b8; box-shadow: 0 0 0 1px rgba(148, 163, 184, 0.4); }

.activity-content {
  flex: 1;
  min-width: 0;
}

.activity-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 5px;
}

.activity-type {
  color: #3b82f6;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.06em;
}

.activity-type.approved { color: #15803d; }
.activity-type.warning { color: #b45309; }
.activity-type.danger { color: #b91c1c; }
.activity-type.rejected { color: #64748b; }

.activity-time {
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: 9px;
  white-space: nowrap;
}

.activity-text {
  margin: 0;
  color: var(--text-main);
  font-size: 13px;
  line-height: 1.6;
}

.dashboard-aside {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.quick-actions {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 10px;
}

.action-item {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 12px;
  text-align: left;
  cursor: pointer;
  background: transparent;
  border: 1px solid transparent;
  border-radius: 11px;
  transition: background-color 0.18s ease, border-color 0.18s ease;
}

.action-item:hover {
  background: var(--surface-soft);
  border-color: var(--line);
}

.action-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  color: var(--brand-700);
  background: var(--brand-50);
  border-radius: 9px;
}

.action-blue .action-icon { color: #2563eb; background: #eff6ff; }
.action-red .action-icon { color: #c24141; background: #fef2f2; }
.action-amber .action-icon { color: #b45309; background: #fff7e6; }

.action-content {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.action-content strong {
  color: var(--text-strong);
  font-size: 12px;
  font-weight: 600;
}

.action-content small {
  color: var(--text-subtle);
  font-size: 10px;
}

.action-arrow {
  color: #c1cbd7;
  transition: color 0.18s ease, transform 0.18s ease;
}

.action-item:hover .action-arrow {
  color: var(--brand-700);
  transform: translateX(2px);
}

.insight-card {
  position: relative;
  overflow: hidden;
  padding: 22px;
  color: #e6f4f1;
  background:
    radial-gradient(circle at 90% 10%, rgba(94, 234, 212, 0.15), transparent 35%),
    linear-gradient(145deg, #0a1a2c 0%, #0b2430 100%);
  border: 1px solid rgba(94, 234, 212, 0.1);
  border-radius: var(--radius-lg);
  box-shadow: 0 12px 28px rgba(7, 17, 31, 0.12);
}

.insight-card.is-warning {
  background:
    radial-gradient(circle at 90% 10%, rgba(251, 191, 36, 0.14), transparent 35%),
    linear-gradient(145deg, #131c2a 0%, #2a1d1b 100%);
}

.insight-head {
  display: flex;
  align-items: center;
  gap: 9px;
  margin-bottom: 22px;
}

.insight-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  color: #5eead4;
  background: rgba(20, 184, 166, 0.12);
  border: 1px solid rgba(94, 234, 212, 0.12);
  border-radius: 8px;
}

.is-warning .insight-icon {
  color: #fbbf24;
  background: rgba(251, 191, 36, 0.1);
  border-color: rgba(251, 191, 36, 0.12);
}

.insight-eyebrow {
  color: #87a5b6;
  font-family: var(--font-mono);
  font-size: 9px;
  font-weight: 600;
  letter-spacing: 0.12em;
}

.insight-card h3 {
  margin: 0;
  color: #f0f8f8;
  font-size: 17px;
  font-weight: 650;
  letter-spacing: -0.02em;
  line-height: 1.5;
}

.insight-card p {
  margin: 10px 0 20px;
  color: #7e9aa9;
  font-size: 11px;
  line-height: 1.75;
}

.insight-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 0;
  color: #5eead4;
  cursor: pointer;
  background: transparent;
  border: 0;
  font-family: inherit;
  font-size: 11px;
  font-weight: 600;
}

.is-warning .insight-link {
  color: #fbbf24;
}

.insight-link:hover {
  text-decoration: underline;
  text-underline-offset: 3px;
}

@media (max-width: 1280px) {
  .stats-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .dashboard-grid {
    grid-template-columns: minmax(0, 1.35fr) minmax(310px, 0.8fr);
  }
}

@media (max-width: 980px) {
  .dashboard-grid {
    grid-template-columns: 1fr;
  }

  .dashboard-aside {
    display: grid;
    grid-template-columns: 1fr 1fr;
  }
}

@media (max-width: 720px) {
  .stats-grid {
    grid-template-columns: 1fr;
  }

  .dashboard-actions {
    align-items: flex-start;
    flex-direction: column;
  }

  .date-display {
    padding-right: 0;
    border-right: 0;
  }

  .dashboard-aside {
    display: flex;
  }

  .activity-list {
    padding: 8px 16px 14px;
  }
}
</style>
