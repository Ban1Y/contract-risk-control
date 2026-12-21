import request from './request'

export interface ContractItem {
  id: number
  contractNo: string
  contractName: string
  supplierId: number
  supplierName?: string
  contractAmount: number
  singlePaymentLimit?: number
  signDate?: string
  expiryDate?: string
  fileUrl?: string
  fileMd5?: string
  presignedFileUrl?: string
  status: number
  createdAt: string
}

export interface ContractPageResult {
  records: ContractItem[]
  total: number
  current: number
  size: number
}

export interface FileUploadResponse {
  fileName: string
  fileUrl: string
  fileMd5: string
  fileSize: number
  contentType: string
}

export function getContractList(params: {
  pageNum?: number
  pageSize?: number
  contractNo?: string
  contractName?: string
  supplierId?: number
  status?: number
  sortField?: string
  sortOrder?: string
}): Promise<ContractPageResult> {
  return request.get('/api/contracts', { params })
}

export function getContractById(id: number): Promise<ContractItem> {
  return request.get(`/api/contracts/${id}`)
}

export function createContract(data: {
  contractNo: string
  contractName: string
  supplierId: number
  contractAmount: number
  singlePaymentLimit?: number
  signDate?: string
  expiryDate?: string
  file?: File
}): Promise<ContractItem> {
  const formData = new FormData()
  Object.entries(data).forEach(([key, value]) => {
    if (value !== undefined && value !== null) {
      if (key === 'file') {
        formData.append(key, value as File)
      } else {
        formData.append(key, String(value))
      }
    }
  })
  return request.post('/api/contracts/with-file', formData)
}

export function updateContract(id: number, data: {
  contractNo: string
  contractName: string
  supplierId: number
  contractAmount: number
  singlePaymentLimit?: number
  signDate?: string
  expiryDate?: string
  file?: File
}): Promise<ContractItem> {
  const formData = new FormData()
  Object.entries(data).forEach(([key, value]) => {
    if (value !== undefined && value !== null) {
      if (key === 'file') {
        formData.append(key, value as File)
      } else {
        formData.append(key, String(value))
      }
    }
  })
  return request.put(`/api/contracts/${id}`, formData)
}

export function deleteContract(id: number): Promise<void> {
  return request.delete(`/api/contracts/${id}`)
}

export function getContractsBySupplier(supplierId: number): Promise<ContractItem[]> {
  return request.get(`/api/contracts/supplier/${supplierId}`)
}

export function getActiveContracts(): Promise<ContractItem[]> {
  return request.get('/api/contracts/active')
}

export function getExpiredContracts(): Promise<ContractItem[]> {
  return request.get('/api/contracts/expired')
}

export function updateContractStatus(id: number, status: number): Promise<void> {
  return request.put(`/api/contracts/${id}/status`, null, { params: { status } })
}

export function uploadContractFile(file: File): Promise<FileUploadResponse> {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/api/files/upload/contract', formData)
}