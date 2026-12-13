import request from './request'

export interface InvoiceItem {
  id: number
  invoiceNo: string
  supplierId: number
  supplierName?: string
  contractId?: number
  amount: number
  taxAmount: number
  totalAmount: number
  invoiceDate?: string
  invoiceType: string
  status: string
  createdAt: string
}

export interface InvoicePageResult {
  records: InvoiceItem[]
  total: number
  current: number
  size: number
}

export interface CreateInvoiceParams {
  invoiceNo: string
  supplierId: number
  contractId?: number
  amount: number
  taxAmount: number
  invoiceDate?: string
  invoiceType?: string
}

export function getInvoiceList(params: {
  pageNum?: number
  pageSize?: number
  invoiceNo?: string
  status?: string
  supplierId?: number
}): Promise<InvoicePageResult> {
  return request.get('/api/invoices', { params })
}

export function getInvoiceById(id: number): Promise<InvoiceItem> {
  return request.get(`/api/invoices/${id}`)
}

export function createInvoice(data: CreateInvoiceParams): Promise<InvoiceItem> {
  return request.post('/api/invoices', data)
}

export function updateInvoiceStatus(id: number, status: string): Promise<void> {
  return request.put(`/api/invoices/${id}/status`, null, { params: { status } })
}

export function deleteInvoice(id: number): Promise<void> {
  return request.delete(`/api/invoices/${id}`)
}

export function getInvoicesBySupplier(supplierId: number): Promise<InvoiceItem[]> {
  return request.get(`/api/invoices/supplier/${supplierId}`)
}

export function getInvoicesByContract(contractId: number): Promise<InvoiceItem[]> {
  return request.get(`/api/invoices/contract/${contractId}`)
}