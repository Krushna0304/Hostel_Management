import apiClient from './apiClient'

const systemManagementService = {
  getOverview: () => apiClient.get('/admin/system'),
  getMaintenance: () => apiClient.get('/admin/system/maintenance'),
  updateMaintenance: (payload) => apiClient.put('/admin/system/maintenance', payload),
  getMaintenanceHistory: () => apiClient.get('/admin/system/maintenance/history'),
}

export default systemManagementService
