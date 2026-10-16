import apiClient from './apiClient'

const cleanParams = (params = {}) => Object.fromEntries(
  Object.entries(params).filter(([, value]) => value !== undefined && value !== null && value !== '')
)

const adminPaymentService = {
  list: (params = {}) => apiClient.get('/admin/payments', { params: cleanParams(params) }),
  summary: (params = {}) => apiClient.get('/admin/payments/summary', { params: cleanParams(params) }),
  owners: () => apiClient.get('/admin/payments/owners'),
  gatewayHealth: () => apiClient.get('/admin/payments/gateway-health'),
  get: (sourceType, sourceId) => apiClient.get(`/admin/payments/${sourceType}/${sourceId}`),
  review: (sourceType, sourceId, payload) => apiClient.post(`/admin/payments/${sourceType}/${sourceId}/review`, payload),
}

export default adminPaymentService
