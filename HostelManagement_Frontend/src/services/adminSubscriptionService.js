import apiClient from './apiClient'

const cleanParams = (params) => Object.fromEntries(
  Object.entries(params).filter(([, value]) => value !== '' && value != null),
)

const adminSubscriptionService = {
  list: (params = {}) => apiClient.get('/admin/subscriptions', { params: cleanParams(params) }),
  getDetails: (subscriptionId) => apiClient.get(`/admin/subscriptions/${subscriptionId}`),
  getActivity: (params = {}) => apiClient.get('/admin/subscriptions/activity', { params: cleanParams(params) }),
  getOwnerActivity: (ownerId, params = {}) => apiClient.get(`/admin/subscriptions/audit/owner/${ownerId}`, { params: cleanParams(params) }),
  deactivate: (subscriptionId, reason) => apiClient.post(`/admin/subscriptions/${subscriptionId}/deactivate`, { reason }),
}

export default adminSubscriptionService
