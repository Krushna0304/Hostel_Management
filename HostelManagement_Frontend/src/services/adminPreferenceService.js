import apiClient from './apiClient'

const adminPreferenceService = {
  get: () => apiClient.get('/admin/settings'),
  update: (preferences) => apiClient.put('/admin/settings', preferences),
}

export default adminPreferenceService
