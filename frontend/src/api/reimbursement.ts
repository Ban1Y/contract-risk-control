import request from './request'

export interface ReimbursementItem {
  id: number
  reimbursementNo: string
  invoiceId: number
  invoiceNo?: string
  applicantName?: string
  department?: string
  amount: number
  description?: string
  status: string
  approvedBy?: string
  approvedAt?: string
  createdAt: string
}

export interface ReimbursementPage {
  records: ReimbursementItem[]
  total: number
  current: number
  size: number
}

export function getReimbursementList(params: {
  pageNum?: number
  pageSize?: number
  reimbursementNo?: string
  status?: string
}): Promise<ReimbursementPage> {
  return request.get('/api/reimbursements', { params })
}

export function createReimbursement(data: {
  reimbursementNo: string
  invoiceId: number
  department?: string
  amount: number
  description?: string
}): Promise<ReimbursementItem> {
  return request.post('/api/reimbursements', data)
}

export function updateReimbursementStatus(id: number, status: string): Promise<void> {
  return request.put(`/api/reimbursements/${id}/status`, null, { params: { status } })
}

export function deleteReimbursement(id: number): Promise<void> {
  return request.delete(`/api/reimbursements/${id}`)
}
