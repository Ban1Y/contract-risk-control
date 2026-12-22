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
  rejectReason?: string
  reviewedBy?: string
  reviewedAt?: string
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
  invoiceType?: string
  sortField?: string
  sortOrder?: string
}): Promise<InvoicePageResult> {
  return request.get('/api/invoices', { params })
}

export function getInvoiceById(id: number): Promise<InvoiceItem> {
  return request.get(`/api/invoices/${id}`)
}

export function createInvoice(data: CreateInvoiceParams): Promise<InvoiceItem> {
  return request.post('/api/invoices', data)
}

export function updateInvoiceStatus(id: number, status: string, rejectReason?: string): Promise<void> {
  const params: Record<string, string> = { status }
  if (rejectReason) params.rejectReason = rejectReason
  return request.put(`/api/invoices/${id}/status`, null, { params })
}

export function deleteInvoice(id: number): Promise<void> {
  return request.delete(`/api/invoices/${id}`)
}

export function getInvoicesBySupplier(supplierId: number): Promise<InvoiceItem[]> {
  return request.get(`/api/invoices/supplier/${supplierId}`)
}

export interface InvoiceOcrResult {
  invoiceNo?: string
  invoiceDate?: string
  supplierName?: string
  supplierTaxNo?: string
  amount?: number
  taxAmount?: number
  totalAmount?: number
  invoiceType?: string
  confidence?: number
  warnings?: string[]
  textPreview?: string
  engine?: string
}

export function getInvoicesByContract(contractId: number): Promise<InvoiceItem[]> {
  return request.get(`/api/invoices/contract/${contractId}`)
}

export function ocrInvoice(file: File): Promise<InvoiceOcrResult> {
  const form = new FormData()
  form.append('file', file)
  return request.post('/api/invoices/ocr', form, {
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 90000
  })
}