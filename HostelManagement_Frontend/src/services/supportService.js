import apiClient from './apiClient'

const supportService = {
  listMine: (params = {}) => apiClient.get(`/api/support/tickets?page=${params.page ?? 0}&size=${params.size ?? 20}`),
  getMine: (ticketId) => apiClient.get(`/api/support/tickets/${ticketId}`),
  create: (payload) => apiClient.post('/api/support/tickets', payload),
  reply: (ticketId, message) => apiClient.post(`/api/support/tickets/${ticketId}/replies`, { message, internalNote: false }),
  submitExternal: (payload) => apiClient.post('/api/support/external/requests', payload),
  verifyExternal: (token) => apiClient.post(`/api/support/external/verify?token=${encodeURIComponent(token)}`),
  getExternal: (ticketId, token) => apiClient.get(`/api/support/external/tickets/${ticketId}`, { headers: { 'X-Support-Access-Token': token } }),
  replyExternal: (ticketId, token, message) => apiClient.post(`/api/support/external/tickets/${ticketId}/replies`, { message, internalNote: false }, { headers: { 'X-Support-Access-Token': token } }),
}

export default supportService
