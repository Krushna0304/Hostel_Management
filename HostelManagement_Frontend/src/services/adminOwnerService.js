import apiClient from './apiClient'

export const adminOwnerService = {
  // Get list of owners with filters, search, and pagination
  listOwners: (params = {}) => {
    const queryParams = new URLSearchParams()
    
    if (params.search) queryParams.append('search', params.search)
    if (params.status) queryParams.append('status', params.status)
    if (params.subscriptionTier) queryParams.append('subscriptionTier', params.subscriptionTier)
    if (params.page) queryParams.append('page', params.page)
    if (params.pageSize) queryParams.append('pageSize', params.pageSize)
    if (params.sortBy) queryParams.append('sortBy', params.sortBy)
    if (params.sortDir) queryParams.append('sortDir', params.sortDir)
    
    return apiClient.get(`/admin/owners/list?${queryParams.toString()}`)
  },

  // Get owner details with statistics
  getOwnerDetail: (ownerId) => apiClient.get(`/admin/owners/${ownerId}`),

  // Suspend an owner
  suspendOwner: (ownerId, reason) => 
    apiClient.post(`/admin/owners/${ownerId}/suspend`, { reason }),

  // Reactivate a suspended owner
  reactivateOwner: (ownerId, reason) => 
    apiClient.post(`/admin/owners/${ownerId}/reactivate`, { reason }),

  // Check health of admin endpoint
  checkHealth: () => apiClient.get('/admin/owners/health'),
}

export default adminOwnerService
