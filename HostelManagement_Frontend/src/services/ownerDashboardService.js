import apiClient from './apiClient'

const ownerDashboardService = {
  getSummary: ({ hostelId, from, to }, signal) => apiClient.get('/owner/dashboard/summary', {
    params: { ...(hostelId ? { hostelId } : {}), from, to },
    signal,
  }),
}

export default ownerDashboardService
