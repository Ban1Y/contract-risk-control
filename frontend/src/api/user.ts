import request from './request'

export interface UserItem {
  id: number
  username: string
  realName?: string
  email?: string
  phone?: string
  role: string
  status: number
  createdAt?: string
  updatedAt?: string
}

export interface UserPage {
  records: UserItem[]
  total: number
  current: number
  size: number
}

export function getUserList(params: {
  pageNum?: number
  pageSize?: number
  keyword?: string
  role?: string
  status?: number
}): Promise<UserPage> {
  return request.get('/api/users', { params })
}

export function updateUserRole(id: number, role: string): Promise<UserItem> {
  return request.put(`/api/users/${id}/role`, null, { params: { role } })
}

export function updateUserStatus(id: number, status: number): Promise<UserItem> {
  return request.put(`/api/users/${id}/status`, null, { params: { status } })
}

export function resetUserPassword(id: number, newPassword = '123456'): Promise<void> {
  return request.put(`/api/users/${id}/reset-password`, null, { params: { newPassword } })
}
