import apiClient from './apiClient'

const query = (params = {}) => {
  const values = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') values.set(key, String(value))
  })
  return values.toString()
}

const adminSupportService = {
  list: (params = {}) => apiClient.get(`/admin/support/tickets?${query(params)}`),
  metrics: () => apiClient.get('/admin/support/metrics'),
  agents: () => apiClient.get('/admin/support/agents'),
  get: (ticketId) => apiClient.get(`/admin/support/tickets/${ticketId}`),
  assign: (ticketId, assignedAdminId) => apiClient.post(`/admin/support/tickets/${ticketId}/assign`, { assignedAdminId: assignedAdminId || null }),
  update: (ticketId, payload) => apiClient.post(`/admin/support/tickets/${ticketId}/update`, payload),
  reply: (ticketId, message, internalNote) => apiClient.post(`/admin/support/tickets/${ticketId}/replies`, { message, internalNote }),
}

export default adminSupportService
