export type ReportType = 'invoices' | 'contracts' | 'reimbursements' | 'risk'

export const REPORT_TYPE_LABELS: Record<ReportType, string> = {
  invoices: '发票台账',
  contracts: '合同台账',
  reimbursements: '报销单台账',
  risk: '风控审查记录'
}

/**
 * 报表导出使用原生 fetch 获取二进制文件：axios 拦截器会把响应拆成 body.data，不适合文件下载。
 */
export async function downloadReport(type: ReportType, status?: string): Promise<string> {
  const params = new URLSearchParams()
  params.set('type', type)
  if (status) params.set('status', status)

  const token = localStorage.getItem('token')
  const response = await fetch(`/api/reports/export?${params.toString()}`, {
    method: 'GET',
    headers: token ? { Authorization: `Bearer ${token}` } : {}
  })

  const contentType = response.headers.get('content-type') || ''
  if (!response.ok || !contentType.includes('text/csv')) {
    let message = '报表导出失败，请稍后重试'
    try {
      const data = await response.json()
      if (data?.message) message = data.message
    } catch {
      // 非 JSON 响应保持默认提示
    }
    throw new Error(message)
  }

  const blob = await response.blob()
  const disposition = response.headers.get('content-disposition') || ''
  const match = disposition.match(/filename="?([^";]+)"?/i)
  const filename = match ? decodeURIComponent(match[1]) : `report_${type}.csv`

  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
  return filename
}
