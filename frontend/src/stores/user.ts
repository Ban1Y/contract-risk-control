import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { loginApi, logoutApi } from '@/api/auth'
import type { LoginParams, UserInfo } from '@/api/auth'

export const useUserStore = defineStore('user', () => {

  const token = ref<string>(localStorage.getItem('token') || '')
  const userInfo = ref<UserInfo | null>(readUserInfo())

  const isAuthenticated = computed(() => !!token.value)
  const role = computed(() => userInfo.value?.role || '')
  // 财务/管理员：可维护发票、合同、供应商
  const canManage = computed(() => ['ADMIN', 'FINANCE'].includes(role.value))
  // 财务/管理员/法务：可发起风控审查
  const canAnalyze = computed(() => ['ADMIN', 'FINANCE', 'LEGAL'].includes(role.value))
  // 财务/管理员/法务：可导出业务台账报表
  const canExport = computed(() => ['ADMIN', 'FINANCE', 'LEGAL'].includes(role.value))
  // 仅管理员：可进入用户管理分配角色
  const isAdmin = computed(() => role.value === 'ADMIN')

  function readUserInfo(): UserInfo | null {
    const saved = localStorage.getItem('userInfo')
    if (!saved) return null
    try {
      return JSON.parse(saved) as UserInfo
    } catch {
      return null
    }
  }

  function getToken(): string {
    return token.value
  }

  async function login(loginParams: LoginParams): Promise<void> {
    const res = await loginApi(loginParams)
    token.value = res.token
    userInfo.value = res.userInfo
    localStorage.setItem('token', res.token)
    localStorage.setItem('userInfo', JSON.stringify(res.userInfo))
  }

  function setUserInfo(info: UserInfo) {
    userInfo.value = info
    localStorage.setItem('userInfo', JSON.stringify(info))
  }

  function logout() {
    // 先通知服务端把令牌加入黑名单；失败也不阻塞本地登出
    if (token.value) {
      void logoutApi().catch(() => undefined)
    }
    token.value = ''
    userInfo.value = null
    localStorage.removeItem('token')
    localStorage.removeItem('userInfo')
  }

  function initFromStorage() {
    const savedToken = localStorage.getItem('token')
    const savedUserInfo = localStorage.getItem('userInfo')
    if (savedToken) {
      token.value = savedToken
    }
    if (savedUserInfo) {
      try {
        userInfo.value = JSON.parse(savedUserInfo)
      } catch {
        userInfo.value = null
      }
    }
  }

  return {
    token,
    userInfo,
    isAuthenticated,
    role,
    canManage,
    canAnalyze,
    canExport,
    isAdmin,
    getToken,
    login,
    setUserInfo,
    logout,
    initFromStorage
  }
})
