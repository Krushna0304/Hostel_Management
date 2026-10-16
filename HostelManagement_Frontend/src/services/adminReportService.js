import apiClient from './apiClient'

export const adminReportService = {
  // Get revenue report
  getRevenueReport: (params = {}) => {
    const queryParams = new URLSearchParams()
    
    if (params.dateFrom) queryParams.append('dateFrom', params.dateFrom)
    if (params.dateTo) queryParams.append('dateTo', params.dateTo)
    if (params.groupBy) queryParams.append('groupBy', params.groupBy)
    if (params.ownerId) queryParams.append('ownerId', params.ownerId)
    
    return apiClient.get(`/admin/reports/revenue-report?${queryParams.toString()}`)
  },

  // Get payment report
  getPaymentReport: (params = {}) => {
    const queryParams = new URLSearchParams()
    
    if (params.dateFrom) queryParams.append('dateFrom', params.dateFrom)
    if (params.dateTo) queryParams.append('dateTo', params.dateTo)
    if (params.status) queryParams.append('status', params.status)
    if (params.mode) queryParams.append('mode', params.mode)
    
    return apiClient.get(`/admin/reports/payment-report?${queryParams.toString()}`)
  },

  // Get collection report
  getCollectionReport: (params = {}) => {
    const queryParams = new URLSearchParams()
    
    if (params.dateFrom) queryParams.append('dateFrom', params.dateFrom)
    if (params.dateTo) queryParams.append('dateTo', params.dateTo)
    if (params.ownerId) queryParams.append('ownerId', params.ownerId)
    
    return apiClient.get(`/admin/reports/collection-report?${queryParams.toString()}`)
  },

  // Get user report
  getUserReport: (params = {}) => {
    const queryParams = new URLSearchParams()
    
    if (params.dateFrom) queryParams.append('dateFrom', params.dateFrom)
    if (params.dateTo) queryParams.append('dateTo', params.dateTo)
    
    return apiClient.get(`/admin/reports/user-report?${queryParams.toString()}`)
  },

  // Get settlement report
  getSettlementReport: (params = {}) => {
    const queryParams = new URLSearchParams()
    
    if (params.dateFrom) queryParams.append('dateFrom', params.dateFrom)
    if (params.dateTo) queryParams.append('dateTo', params.dateTo)
    
    return apiClient.get(`/admin/reports/settlement-report?${queryParams.toString()}`)
  },

  // Get agreement report
  getAgreementReport: (params = {}) => {
    const queryParams = new URLSearchParams()
    
    if (params.dateFrom) queryParams.append('dateFrom', params.dateFrom)
    if (params.dateTo) queryParams.append('dateTo', params.dateTo)
    
    return apiClient.get(`/admin/reports/agreement-report?${queryParams.toString()}`)
  },

  // Export report
  exportReport: (body) => apiClient.post('/admin/reports/export', body),

  // Check health of admin reports endpoint
  checkHealth: () => apiClient.get('/admin/reports/health'),
}

export default adminReportService
