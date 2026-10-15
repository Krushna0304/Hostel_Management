import apiClient from './apiClient'

const buildQuery = (params = {}) => {
  const query = new URLSearchParams()
  if (params.search) query.set('search', params.search)
  if (params.accountStatus) query.set('accountStatus', params.accountStatus)
  if (params.association) query.set('association', params.association)
  if (params.ownerId) query.set('ownerId', params.ownerId)
  if (params.page !== undefined) query.set('page', String(params.page))
  if (params.size !== undefined) query.set('size', String(params.size))
  return query.toString()
}

const adminTenantService = {
  list: (params = {}) => apiClient.get(`/admin/tenants/list?${buildQuery(params)}`),
  listOwnerOptions: () => apiClient.get('/admin/tenants/owners'),
  getDetail: (tenantId) => apiClient.get(`/admin/tenants/${tenantId}`),
  suspend: (tenantId, reason) => apiClient.post(`/admin/tenants/${tenantId}/suspend`, { reason }),
  reactivate: (tenantId, reason) => apiClient.post(`/admin/tenants/${tenantId}/reactivate`, { reason }),
}

export default adminTenantService
