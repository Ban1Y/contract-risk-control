<template>
  <div class="app-shell">
    <el-container class="app-container">
      <el-aside :width="sidebarCollapsed ? '76px' : '244px'" class="app-aside">
        <div class="brand-area" :class="{ collapsed: sidebarCollapsed }">
          <div class="brand-mark" aria-hidden="true">
            <svg viewBox="0 0 32 32" fill="none">
              <path d="M8 5.75h10.4L24 11.3v14.95H8V5.75Z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" />
              <path d="M18.15 5.9v5.5h5.55" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" />
              <path d="M11.6 15.4h7M11.6 19h4.9" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
              <path d="m19.9 21.2 1.65 1.65 3.3-3.55" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" />
            </svg>
          </div>
          <transition name="brand-fade">
            <div v-show="!sidebarCollapsed" class="brand-copy">
              <span class="brand-name">合同风控</span>
              <span class="brand-sub">CONTRACT RISK OS</span>
            </div>
          </transition>
        </div>

        <div class="aside-scroll">
          <div v-show="!sidebarCollapsed" class="nav-caption">工作空间</div>
          <el-menu
            :default-active="activeMenu"
            :collapse="sidebarCollapsed"
            :collapse-transition="false"
            router
            class="aside-menu"
          >
            <el-menu-item index="/dashboard">
              <el-icon><HomeFilled /></el-icon>
              <template #title>首页概览</template>
            </el-menu-item>
            <el-menu-item index="/invoices">
              <el-icon><Document /></el-icon>
              <template #title>发票管理</template>
            </el-menu-item>
            <el-menu-item index="/contracts">
              <el-icon><Files /></el-icon>
              <template #title>合同管理</template>
            </el-menu-item>
            <el-menu-item index="/suppliers">
              <el-icon><OfficeBuilding /></el-icon>
              <template #title>供应商管理</template>
            </el-menu-item>
            <el-menu-item index="/reimbursements">
              <el-icon><Money /></el-icon>
              <template #title>报销管理</template>
            </el-menu-item>
            <el-menu-item index="/risk-analysis">
              <el-icon><Aim /></el-icon>
              <template #title>风控分析</template>
            </el-menu-item>
            <el-menu-item index="/review-history">
              <el-icon><Tickets /></el-icon>
              <template #title>审查历史</template>
            </el-menu-item>
          </el-menu>

          <div v-show="!sidebarCollapsed" class="engine-card">
            <div class="engine-card-head">
              <span class="engine-label">
                <span class="engine-pulse"></span>
                AI 风控引擎
              </span>
              <span class="engine-state">在线</span>
            </div>
            <p class="engine-desc">条款索引与交叉审查服务运行中</p>
            <div class="engine-meter">
              <span></span><span></span><span></span><span></span><span></span>
            </div>
          </div>
        </div>

        <div class="aside-footer" :class="{ collapsed: sidebarCollapsed }">
          <div class="aside-user" v-show="!sidebarCollapsed">
            <div class="user-avatar">{{ userInitial }}</div>
            <div class="user-detail">
              <p class="user-name">{{ userName }}</p>
              <p class="user-role">{{ userRole }}</p>
            </div>
          </div>
          <div v-show="sidebarCollapsed" class="user-avatar compact">{{ userInitial }}</div>
        </div>
      </el-aside>

      <el-container class="app-main-area">
        <el-header class="app-header">
          <div class="header-left">
            <el-button text class="collapse-btn" @click="sidebarCollapsed = !sidebarCollapsed">
              <el-icon :size="19">
                <Fold v-if="!sidebarCollapsed" />
                <Expand v-else />
              </el-icon>
            </el-button>
            <span class="header-separator"></span>
            <el-breadcrumb separator="/">
              <el-breadcrumb-item :to="{ path: '/dashboard' }">控制台</el-breadcrumb-item>
              <el-breadcrumb-item v-if="currentTitle">{{ currentTitle }}</el-breadcrumb-item>
            </el-breadcrumb>
          </div>
          <div class="header-right">
            <span class="header-status">
              <span class="header-status-dot"></span>
              服务运行正常
            </span>
            <el-tooltip content="刷新当前页面" placement="bottom">
              <el-button text class="header-action-btn" @click="handleRefresh">
                <el-icon :size="18"><Refresh /></el-icon>
              </el-button>
            </el-tooltip>
            <span class="header-separator"></span>
            <el-dropdown trigger="click" @command="handleCommand">
              <span class="header-user">
                <span class="user-badge">{{ userInitial }}</span>
                <span class="user-meta">
                  <span class="user-label">{{ userName }}</span>
                  <span class="user-role-label">{{ userRole }}</span>
                </span>
                <el-icon class="dropdown-icon"><ArrowDown /></el-icon>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="profile">
                    <el-icon><User /></el-icon>
                    个人信息
                  </el-dropdown-item>
                  <el-dropdown-item command="logout" divided>
                    <el-icon><SwitchButton /></el-icon>
                    退出登录
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>
        </el-header>

        <el-main class="app-main">
          <router-view />
        </el-main>
      </el-container>
    </el-container>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import {
  HomeFilled, Document, Files, OfficeBuilding, Money, Aim, Tickets,
  Fold, Expand, Refresh, ArrowDown,
  User, SwitchButton
} from '@element-plus/icons-vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const sidebarCollapsed = ref(false)
const activeMenu = computed(() => route.path)
const currentTitle = computed(() => route.meta?.title as string || '')
const userName = computed(() => userStore.userInfo?.realName || userStore.userInfo?.username || '管理员')
const userRole = computed(() => {
  const role = userStore.userInfo?.role
  const map: Record<string, string> = { ADMIN: '系统管理员', USER: '普通用户', REVIEWER: '风控审查员' }
  return map[role || ''] || '用户'
})
const userInitial = computed(() => userName.value.charAt(0).toUpperCase())

let viewportQuery: MediaQueryList | null = null

function syncSidebar(event: MediaQueryList | MediaQueryListEvent) {
  if (event.matches) sidebarCollapsed.value = true
}

function handleRefresh() {
  router.go(0)
}

function handleCommand(command: string) {
  if (command === 'logout') {
    userStore.logout()
    ElMessage.success('已退出登录')
    router.push('/login')
  } else if (command === 'profile') {
    ElMessage.info('个人信息功能开发中')
  }
}

onMounted(() => {
  viewportQuery = window.matchMedia('(max-width: 1180px)')
  syncSidebar(viewportQuery)
  viewportQuery.addEventListener('change', syncSidebar)
})

onBeforeUnmount(() => {
  viewportQuery?.removeEventListener('change', syncSidebar)
})
</script>

<style scoped>
.app-shell {
  height: 100vh;
  overflow: hidden;
  background: var(--canvas);
}

.app-container {
  height: 100%;
}

.app-aside {
  position: relative;
  z-index: 20;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background:
    radial-gradient(circle at 20% 0%, rgba(20, 184, 166, 0.12), transparent 35%),
    linear-gradient(180deg, #0a1729 0%, #071321 100%);
  border-right: 1px solid rgba(148, 163, 184, 0.12);
  box-shadow: 10px 0 36px rgba(7, 17, 31, 0.05);
  transition: width 0.26s cubic-bezier(0.4, 0, 0.2, 1);
}

.brand-area {
  display: flex;
  align-items: center;
  gap: 12px;
  height: 78px;
  padding: 0 20px;
  flex-shrink: 0;
  border-bottom: 1px solid rgba(148, 163, 184, 0.1);
}

.brand-area.collapsed {
  justify-content: center;
  padding: 0;
}

.brand-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  flex-shrink: 0;
  color: #d6fffa;
  background: linear-gradient(145deg, rgba(20, 184, 166, 0.28), rgba(13, 148, 136, 0.12));
  border: 1px solid rgba(94, 234, 212, 0.26);
  border-radius: 12px;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.08), 0 6px 18px rgba(3, 18, 26, 0.3);
}

.brand-mark svg {
  width: 27px;
  height: 27px;
}

.brand-copy {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.brand-name {
  color: #f4fbfa;
  font-size: 16px;
  font-weight: 700;
  letter-spacing: 0.04em;
  white-space: nowrap;
}

.brand-sub {
  color: #5d7b8c;
  font-family: var(--font-mono);
  font-size: 8px;
  font-weight: 600;
  letter-spacing: 0.16em;
  white-space: nowrap;
}

.brand-fade-enter-active,
.brand-fade-leave-active {
  transition: opacity 0.16s ease;
}

.brand-fade-enter-from,
.brand-fade-leave-to {
  opacity: 0;
}

.aside-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 20px 0 12px;
}

.nav-caption {
  padding: 0 24px 10px;
  color: #526a7f;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.16em;
  text-transform: uppercase;
}

.aside-menu {
  width: 100%;
  padding: 0 12px;
  background: transparent;
  border-right: 0;
}

.aside-menu:not(.el-menu--collapse) {
  width: 100%;
}

.aside-menu.el-menu--collapse {
  width: 100%;
  padding: 0 10px;
}

.aside-menu :deep(.el-menu-item) {
  position: relative;
  height: 46px;
  margin: 4px 0;
  padding: 0 12px !important;
  overflow: hidden;
  color: #93a7ba;
  background: transparent;
  border-radius: 10px;
  font-size: 13px;
  font-weight: 500;
  line-height: 46px;
  transition: color 0.18s ease, background-color 0.18s ease;
}

.aside-menu :deep(.el-menu-item .el-icon) {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  margin-right: 10px;
  color: #7f97aa;
  background: rgba(148, 163, 184, 0.06);
  border-radius: 8px;
  transition: color 0.18s ease, background-color 0.18s ease;
}

.aside-menu :deep(.el-menu-item:hover) {
  color: #e9f4f4;
  background: rgba(148, 186, 196, 0.08);
}

.aside-menu :deep(.el-menu-item:hover .el-icon) {
  color: #c9f5ef;
  background: rgba(20, 184, 166, 0.1);
}

.aside-menu :deep(.el-menu-item.is-active) {
  color: #ffffff;
  background: linear-gradient(90deg, rgba(20, 184, 166, 0.22), rgba(20, 184, 166, 0.07));
  box-shadow: inset 0 0 0 1px rgba(94, 234, 212, 0.1);
}

.aside-menu :deep(.el-menu-item.is-active::before) {
  position: absolute;
  top: 13px;
  left: 0;
  width: 3px;
  height: 20px;
  background: #2dd4bf;
  border-radius: 0 3px 3px 0;
  content: "";
}

.aside-menu :deep(.el-menu-item.is-active .el-icon) {
  color: #5eead4;
  background: rgba(20, 184, 166, 0.16);
}

.aside-menu :deep(.el-menu-tooltip__trigger) {
  padding: 0 !important;
}

.aside-menu.el-menu--collapse :deep(.el-menu-item) {
  justify-content: center;
  padding: 0 !important;
}

.aside-menu.el-menu--collapse :deep(.el-menu-item .el-icon) {
  margin: 0;
}

.aside-menu.el-menu--collapse :deep(.el-menu-item.is-active::before) {
  left: 0;
}

.engine-card {
  margin: 24px 16px 0;
  padding: 14px;
  background: linear-gradient(145deg, rgba(20, 184, 166, 0.09), rgba(148, 163, 184, 0.03));
  border: 1px solid rgba(94, 234, 212, 0.12);
  border-radius: 12px;
}

.engine-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.engine-label {
  display: flex;
  align-items: center;
  gap: 7px;
  color: #d5e6e7;
  font-size: 11px;
  font-weight: 600;
}

.engine-pulse {
  width: 6px;
  height: 6px;
  background: #2dd4bf;
  border-radius: 50%;
  box-shadow: 0 0 0 0 rgba(45, 212, 191, 0.4);
  animation: engine-pulse 2.4s ease-out infinite;
}

@keyframes engine-pulse {
  0% { box-shadow: 0 0 0 0 rgba(45, 212, 191, 0.38); }
  65%, 100% { box-shadow: 0 0 0 7px rgba(45, 212, 191, 0); }
}

.engine-state {
  color: #5eead4;
  font-family: var(--font-mono);
  font-size: 9px;
  font-weight: 700;
  letter-spacing: 0.08em;
}

.engine-desc {
  margin: 8px 0 12px;
  color: #688294;
  font-size: 10px;
  line-height: 1.55;
}

.engine-meter {
  display: flex;
  gap: 3px;
  align-items: flex-end;
  height: 14px;
}

.engine-meter span {
  flex: 1;
  height: 4px;
  background: rgba(45, 212, 191, 0.19);
  border-radius: 2px;
}

.engine-meter span:nth-child(2) { height: 7px; }
.engine-meter span:nth-child(3) { height: 5px; }
.engine-meter span:nth-child(4) { height: 10px; }
.engine-meter span:nth-child(5) { height: 13px; background: rgba(45, 212, 191, 0.55); }

.aside-footer {
  flex-shrink: 0;
  padding: 14px 16px 18px;
  border-top: 1px solid rgba(148, 163, 184, 0.1);
}

.aside-footer.collapsed {
  display: flex;
  justify-content: center;
  padding: 14px 0 18px;
}

.aside-user {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px;
  background: rgba(148, 163, 184, 0.05);
  border: 1px solid rgba(148, 163, 184, 0.08);
  border-radius: 11px;
}

.user-avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  color: #effffc;
  background: linear-gradient(145deg, #0f766e, #14b8a6);
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 10px;
  font-size: 13px;
  font-weight: 700;
}

.user-avatar.compact {
  width: 36px;
  height: 36px;
}

.user-detail {
  min-width: 0;
  overflow: hidden;
}

.user-name {
  margin: 0;
  overflow: hidden;
  color: #dbe9eb;
  font-size: 12px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-role {
  margin: 2px 0 0;
  overflow: hidden;
  color: #688294;
  font-size: 10px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.app-main-area {
  display: flex;
  flex-direction: column;
  min-width: 0;
  overflow: hidden;
}

.app-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 68px;
  padding: 0 28px;
  flex-shrink: 0;
  background: rgba(255, 255, 255, 0.88);
  border-bottom: 1px solid var(--line);
  backdrop-filter: blur(14px);
}

.header-left,
.header-right {
  display: flex;
  align-items: center;
}

.header-left {
  gap: 14px;
  min-width: 0;
}

.header-right {
  gap: 10px;
}

.collapse-btn {
  width: 34px;
  height: 34px;
  padding: 0;
  color: var(--text-muted);
  border-radius: 8px;
}

.collapse-btn:hover {
  color: var(--brand-700);
  background: var(--brand-50);
}

.header-separator {
  width: 1px;
  height: 22px;
  background: var(--line);
}

.app-header :deep(.el-breadcrumb__inner) {
  color: var(--text-subtle);
  font-size: 12px;
  font-weight: 500;
}

.app-header :deep(.el-breadcrumb__item:last-child .el-breadcrumb__inner) {
  color: var(--text-main);
  font-weight: 600;
}

.app-header :deep(.el-breadcrumb__separator) {
  color: #c0cad6;
  font-size: 11px;
}

.header-status {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 28px;
  padding: 0 10px;
  color: #3d6f63;
  background: #f1faf7;
  border: 1px solid #d8eee9;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  white-space: nowrap;
}

.header-status-dot {
  width: 6px;
  height: 6px;
  background: #22a463;
  border-radius: 50%;
  box-shadow: 0 0 0 3px rgba(34, 164, 99, 0.1);
}

.header-action-btn {
  width: 34px;
  height: 34px;
  padding: 0;
  color: var(--text-muted);
  border-radius: 8px;
}

.header-action-btn:hover {
  color: var(--brand-700);
  background: var(--brand-50);
}

.header-user {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 4px 6px 4px 4px;
  cursor: pointer;
  border-radius: 9px;
  outline: none;
  transition: background-color 0.18s ease;
}

.header-user:hover {
  background: var(--surface-soft);
}

.user-badge {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  color: #ffffff;
  background: linear-gradient(145deg, #0f766e, #14b8a6);
  border-radius: 9px;
  font-size: 12px;
  font-weight: 700;
}

.user-meta {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}

.user-label {
  color: var(--text-strong);
  font-size: 12px;
  font-weight: 600;
  line-height: 1.2;
}

.user-role-label {
  color: var(--text-subtle);
  font-size: 9px;
  line-height: 1.2;
}

.dropdown-icon {
  color: var(--text-subtle);
  font-size: 11px;
}

.app-main {
  flex: 1;
  padding: 28px 30px 36px;
  overflow-y: auto;
  background:
    radial-gradient(circle at 100% 0%, rgba(13, 148, 136, 0.045), transparent 32%),
    linear-gradient(180deg, #f7f9fc 0%, var(--canvas) 220px);
}

@media (max-width: 1280px) {
  .app-header {
    padding: 0 22px;
  }

  .app-main {
    padding: 24px 24px 32px;
  }
}

@media (max-width: 900px) {
  .header-status,
  .user-meta {
    display: none;
  }

  .app-header {
    padding: 0 16px;
  }

  .app-main {
    padding: 20px 16px 28px;
  }
}
</style>
