import apiClient from './apiClient'

const adminNotificationService = {
  getSummary: () => apiClient.get('/admin/notifications/summary'),
  list: (params) => apiClient.get('/admin/notifications', { params }),
}

export default adminNotificationService
