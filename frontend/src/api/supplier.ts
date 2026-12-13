import request from './request'

export interface SupplierItem {
  id: number
  supplierName: string
  taxNo?: string
  contactPerson?: string
  contactPhone?: string
  address?: string
  creditScore?: number
  status: number
  createdAt: string
}

export interface SupplierPageResult {
  records: SupplierItem[]
  total: number
  current: number
  size: number
}

export function getSupplierList(params: {
  pageNum?: number
  pageSize?: number
  supplierName?: string
  status?: number
}): Promise<SupplierPageResult> {
  return request.get('/api/suppliers', { params })
}

export function getActiveSuppliers(): Promise<SupplierItem[]> {
  return request.get('/api/suppliers/active')
}

export function getSupplierById(id: number): Promise<SupplierItem> {
  return request.get(`/api/suppliers/${id}`)
}

export function createSupplier(data: {
  supplierName: string
  taxNo?: string
  contactPerson?: string
  contactPhone?: string
  address?: string
  creditScore?: number
}): Promise<SupplierItem> {
  return request.post('/api/suppliers', data)
}

export function updateSupplier(id: number, data: Partial<SupplierItem>): Promise<SupplierItem> {
  return request.put(`/api/suppliers/${id}`, data)
}

export function updateSupplierStatus(id: number, status: number): Promise<void> {
  return request.put(`/api/suppliers/${id}/status`, null, { params: { status } })
}

export function deleteSupplier(id: number): Promise<void> {
  return request.delete(`/api/suppliers/${id}`)
}
