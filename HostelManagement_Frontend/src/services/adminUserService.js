import apiClient from './apiClient'

const buildQuery = (params = {}) => {
  const query = new URLSearchParams()
  if (params.search) query.set('search', params.search)
  if (params.role) query.set('role', params.role)
  if (params.accountStatus) query.set('accountStatus', params.accountStatus)
  if (params.page !== undefined) query.set('page', String(params.page))
  if (params.size !== undefined) query.set('size', String(params.size))
  return query.toString()
}

const adminUserService = {
  list: (params = {}) => apiClient.get(`/admin/users?${buildQuery(params)}`),
  listCreatableRoles: () => apiClient.get('/admin/users/roles'),
  create: (payload) => apiClient.post('/admin/users', payload),
  activate: (userId) => apiClient.post(`/admin/users/${userId}/activate`),
  deactivate: (userId) => apiClient.post(`/admin/users/${userId}/deactivate`),
}

export default adminUserService
