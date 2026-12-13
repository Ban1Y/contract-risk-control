import request from './request'

export interface RiskAnalysisResult {
  isMatch: boolean
  invoiceAmount: number
  contractLimit: number
  riskLevel: string
  riskDescription: string
  contractReference: string | null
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
