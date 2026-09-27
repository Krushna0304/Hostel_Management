import apiClient from './apiClient'

export const adminHostelService = {
  // Get list of hostels with filters, search, and pagination
  listHostels: (params = {}) => {
    const queryParams = new URLSearchParams()
    
    if (params.search) queryParams.append('search', params.search)
    if (params.status) queryParams.append('status', params.status)
    if (params.ownerId) queryParams.append('ownerId', params.ownerId)
    if (params.page !== undefined) queryParams.append('page', params.page)
    if (params.pageSize) queryParams.append('size', params.pageSize)
    if (params.sortBy) queryParams.append('sortBy', params.sortBy)
    if (params.sortDir) queryParams.append('sortDir', params.sortDir)
    
    return apiClient.get(`/admin/hostels/list?${queryParams.toString()}`)
  },

  // Get hostels by status (ACTIVE, SUSPENDED, PENDING_APPROVAL)
  getHostelsByStatus: (status, params = {}) => {
    const queryParams = new URLSearchParams()
    
    if (params.search) queryParams.append('search', params.search)
    if (params.page !== undefined) queryParams.append('page', params.page)
    if (params.pageSize) queryParams.append('size', params.pageSize)
    if (params.sortBy) queryParams.append('sortBy', params.sortBy)
    if (params.sortDir) queryParams.append('sortDir', params.sortDir)
    
    return apiClient.get(`/admin/hostels/status/${status}?${queryParams.toString()}`)
  },

  // Get hostel details with rooms, tenants, agreements
  getHostelDetail: (hostelId) => apiClient.get(`/admin/hostels/${hostelId}`),

  // Approve a hostel
  approveHostel: (hostelId, reason = '') => 
    apiClient.post(`/admin/hostels/${hostelId}/approve`, { reason }),

  // Suspend a hostel
  suspendHostel: (hostelId, reason) => 
    apiClient.post(`/admin/hostels/${hostelId}/suspend`, { reason }),

  // Reactivate a suspended hostel
  reactivateHostel: (hostelId, reason = '') => 
    apiClient.post(`/admin/hostels/${hostelId}/reactivate`, { reason }),

  // Check health of admin endpoint
  checkHealth: () => apiClient.get('/admin/hostels/health'),
}

export default adminHostelService
