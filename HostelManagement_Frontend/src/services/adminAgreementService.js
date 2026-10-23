import apiClient from './apiClient'

const adminAgreementService = {
  listAll: () => apiClient.get('/admin/agreements'),
}

export default adminAgreementService
