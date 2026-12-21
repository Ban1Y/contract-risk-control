import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'

// 隔离登录接口依赖，避免单元测试加载 axios 拦截器与 Element Plus 样式
vi.mock('@/api/auth', () => ({
  loginApi: vi.fn()
}))

import { useUserStore } from '../user'
import type { UserInfo } from '@/api/auth'

function buildUser(role: string): UserInfo {
  return { id: 1, username: role.toLowerCase(), realName: role, role }
}

describe('用户状态与角色权限', () => {
  beforeEach(() => {
    localStorage.clear()
    setActivePinia(createPinia())
  })

  it('管理员可维护业务数据，也可发起风控审查', () => {
    const store = useUserStore()
    store.setUserInfo(buildUser('ADMIN'))

    expect(store.canManage).toBe(true)
    expect(store.canAnalyze).toBe(true)
  })

  it('法务可发起风控审查，但不能维护发票与合同', () => {
    const store = useUserStore()
    store.setUserInfo(buildUser('LEGAL'))

    expect(store.canManage).toBe(false)
    expect(store.canAnalyze).toBe(true)
  })

  it('普通员工无管理权限，也不能发起风控审查', () => {
    const store = useUserStore()
    store.setUserInfo(buildUser('USER'))

    expect(store.canManage).toBe(false)
    expect(store.canAnalyze).toBe(false)
  })

  it('登出后清空令牌与本地缓存', () => {
    const store = useUserStore()
    store.setUserInfo(buildUser('FINANCE'))
    localStorage.setItem('token', 'mock-token')

    store.logout()

    expect(store.token).toBe('')
    expect(store.userInfo).toBeNull()
    expect(localStorage.getItem('token')).toBeNull()
    expect(localStorage.getItem('userInfo')).toBeNull()
  })
})
