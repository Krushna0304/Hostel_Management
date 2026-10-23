import apiClient from './apiClient'

const adminAuditService = {
  listSecurityEvents: (params) => apiClient.get('/admin/audit/security-events', { params }),
}

export default adminAuditService
