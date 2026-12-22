import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'
import AppLayout from '@/layouts/AppLayout.vue'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login.vue'),
    meta: { requiresAuth: false }
  },
  {
    path: '/',
    component: AppLayout,
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/Dashboard.vue'),
        meta: { requiresAuth: true, title: '首页概览' }
      },
      {
        path: 'invoices',
        name: 'Invoices',
        component: () => import('@/views/invoice-management.vue'),
        meta: { requiresAuth: true, title: '发票管理' }
      },
      {
        path: 'contracts',
        name: 'Contracts',
        component: () => import('@/views/contract-management.vue'),
        meta: { requiresAuth: true, title: '合同管理' }
      },
      {
        path: 'suppliers',
        name: 'Suppliers',
        component: () => import('@/views/supplier-management.vue'),
        meta: { requiresAuth: true, title: '供应商管理' }
      },
      {
        path: 'reimbursements',
        name: 'Reimbursements',
        component: () => import('@/views/reimbursement-management.vue'),
        meta: { requiresAuth: true, title: '报销管理' }
      },
      {
        path: 'risk-analysis',
        name: 'RiskAnalysis',
        component: () => import('@/views/RiskAnalysis.vue'),
        meta: { requiresAuth: true, title: '风控分析' }
      },
      {
        path: 'review-history',
        name: 'ReviewHistory',
        component: () => import('@/views/ReviewHistory.vue'),
        meta: { requiresAuth: true, title: '审查历史' }
      },
      {
        path: 'reports',
        name: 'Reports',
        component: () => import('@/views/reports.vue'),
        meta: { requiresAuth: true, title: '报表导出' }
      },
      {
        path: 'users',
        name: 'Users',
        component: () => import('@/views/user-management.vue'),
        meta: { requiresAuth: true, title: '用户管理' }
      }
    ]
  },
  {
    path: '/not-found',
    name: 'NotFound',
    component: () => import('@/views/NotFound.vue'),
    meta: { requiresAuth: false, title: '页面不存在' }
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/not-found'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, _from, next) => {
  const token = localStorage.getItem('token')

  if (to.meta.title) {
    document.title = `${to.meta.title} - 智能财务/法务合同双向风控系统`
  }

  if (to.meta.requiresAuth && !token) {
    next({ path: '/login', query: { redirect: to.fullPath } })
  } else if (to.path === '/login' && token) {
    next('/dashboard')
  } else {
    next()
  }
})

export default router