import request from './request'

export interface NotificationItem {
  id: number
  username: string
  title: string
  content?: string
  type: string
  bizType?: string
  bizId?: number
  isRead: number
  createdAt: string
}

export interface NotificationPage {
  records: NotificationItem[]
  total: number
  current: number
  size: number
}

export function getNotifications(params: {
  pageNum?: number
  pageSize?: number
  unreadOnly?: boolean
}): Promise<NotificationPage> {
  return request.get('/api/notifications', { params })
}

export function getUnreadCount(): Promise<number> {
  return request.get('/api/notifications/unread-count')
}

export function markNotificationRead(id: number): Promise<void> {
  return request.put(`/api/notifications/${id}/read`)
}

export function markAllNotificationsRead(): Promise<void> {
  return request.put('/api/notifications/read-all')
}
