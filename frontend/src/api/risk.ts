import request from './request'

export interface RiskItem {
  type: string
  severity: string
  page?: number | null
  evidence?: string | null
  suggestion?: string | null
}

export interface RiskAnalysisResult {
  isMatch: boolean
  invoiceAmount: number
  contractLimit: number | null
  riskLevel: string
  riskDescription: string
  contractReference: string | null
  analysisMode?: string
  degraded?: boolean
  risks?: RiskItem[]
  supplierCreditScore?: number | null
}

export interface RiskRecordItem {
  id: number
  invoiceId: number
  contractId: number
  invoiceNo?: string
  contractName?: string
  isMatch: number
  riskLevel: string
  riskDescription: string
  contractAmount?: number
  invoiceAmount?: number
  createdAt: string
}

export interface RiskRecordPage {
  records: RiskRecordItem[]
  total: number
  current: number
  size: number
}

export function analyzeRisk(params: {
  invoiceId: number
  contractId: number
}): Promise<RiskAnalysisResult> {
  return request.post('/api/risk/analyze', null, {
    params,
    timeout: 90000,
  })
}

export function getRiskRecords(params: {
  pageNum?: number
  pageSize?: number
  riskLevel?: string
}): Promise<RiskRecordPage> {
  return request.get('/api/risk/records', { params })
}
