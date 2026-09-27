import apiClient from './apiClient'

export const adminDashboardService = {
  // Get complete dashboard with all analytics
  getDashboard: () => apiClient.get('/admin/dashboard'),

  // Get dashboard metrics only (lightweight)
  getMetrics: () => apiClient.get('/admin/dashboard/metrics'),

  // Get admin profile
  getProfile: () => apiClient.get('/admin/profile'),

  // Get system health
  getHealth: () => apiClient.get('/admin/health'),
}

export default adminDashboardService
