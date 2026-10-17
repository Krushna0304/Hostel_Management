import apiClient from './apiClient'

const adminRevenueTrendService = {
  getTrend: (params = {}) => {
    const queryParams = new URLSearchParams()

    if (params.dateFrom) queryParams.append('dateFrom', params.dateFrom)
    if (params.dateTo) queryParams.append('dateTo', params.dateTo)
    if (params.groupBy) queryParams.append('groupBy', params.groupBy)
    if (params.comparisonType) queryParams.append('comparisonType', params.comparisonType)

    return apiClient.get(`/admin/revenue-trend/trend?${queryParams.toString()}`)
      .then((response) => response.data)
  },
}

export default adminRevenueTrendService
