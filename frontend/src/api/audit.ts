import request from './request'

export interface AuditLogItem {
  id: number
  traceId?: string
  username?: string
  role?: string
  httpMethod: string
  requestUri: string
  action?: string
  params?: string
  success: number
  errorMessage?: string
  elapsedMs?: number
  clientIp?: string
  createdAt: string
}

export interface AuditLogPage {
  records: AuditLogItem[]
  total: number
  current: number
  size: number
}

export function getAuditLogs(params: {
  pageNum?: number
  pageSize?: number
  username?: string
  requestUri?: string
  success?: number
}): Promise<AuditLogPage> {
  return request.get('/api/audit-logs', { params })
}
