import request from './request'

export interface DashboardStats {
  pendingInvoices: number
  totalContracts: number
  riskWarnings: number
  monthlyApproved: number
}

export interface ActivityItem {
  id: number
  type: string
  content: string
  timestamp: string
}

export function getDashboardStats(): Promise<DashboardStats> {
  return request.get('/api/dashboard/stats')
}

export function getRecentActivities(limit: number = 10): Promise<ActivityItem[]> {
  return request.get('/api/dashboard/activities', { params: { limit } })
}