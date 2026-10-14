import apiClient from './apiClient'

const API_BASE_URL = '/admin/features'

/**
 * Create a new feature
 * @param {Object} featureData - Feature creation data
 * @returns {Promise<Object>} Created feature response
 */
export const createFeature = async (featureData) => {
  try {
    const response = await apiClient.post(`${API_BASE_URL}`, featureData)
    return response.data
  } catch (error) {
    console.error('Error creating feature:', error)
    throw error.response?.data || error
  }
}

/**
 * Get all features with pagination
 * @param {number} page - Page number (0-indexed)
 * @param {number} size - Page size
 * @param {string} sort - Sort criteria (e.g., 'createdAt,desc')
 * @returns {Promise<Object>} Paginated features
 */
export const getAllFeatures = async (page = 0, size = 10, sort = 'createdAt,desc') => {
  try {
    const response = await apiClient.get(`${API_BASE_URL}/list`, {
      params: { page, size, sort }
    })
    return response.data
  } catch (error) {
    console.error('Error fetching features:', error)
    throw error.response?.data || error
  }
}

/**
 * Get active features with pagination
 * @param {number} page - Page number (0-indexed)
 * @param {number} size - Page size
 * @returns {Promise<Object>} Paginated active features
 */
export const getActiveFeatures = async (page = 0, size = 10) => {
  try {
    const response = await apiClient.get(`${API_BASE_URL}/active`, {
      params: { page, size }
    })
    return response.data
  } catch (error) {
    console.error('Error fetching active features:', error)
    throw error.response?.data || error
  }
}

/**
 * Search features by name or code
 * @param {string} search - Search term
 * @param {number} page - Page number (0-indexed)
 * @param {number} size - Page size
 * @returns {Promise<Object>} Search results
 */
export const searchFeatures = async (search, page = 0, size = 10) => {
  try {
    const response = await apiClient.get(`${API_BASE_URL}/search`, {
      params: { q: search, page, size }
    })
    return response.data
  } catch (error) {
    console.error('Error searching features:', error)
    throw error.response?.data || error
  }
}

/**
 * Get single feature by ID
 * @param {string} featureMasterId - Feature ID
 * @returns {Promise<Object>} Feature details
 */
export const getFeatureById = async (featureMasterId) => {
  try {
    const response = await apiClient.get(`${API_BASE_URL}/${featureMasterId}`)
    return response.data
  } catch (error) {
    console.error('Error fetching feature:', error)
    throw error.response?.data || error
  }
}

/**
 * Update a feature
 * @param {string} featureMasterId - Feature ID
 * @param {Object} updateData - Update data
 * @returns {Promise<Object>} Updated feature response
 */
export const updateFeature = async (featureMasterId, updateData) => {
  try {
    const response = await apiClient.put(`${API_BASE_URL}/${featureMasterId}`, updateData)
    return response.data
  } catch (error) {
    console.error('Error updating feature:', error)
    throw error.response?.data || error
  }
}

/**
 * Activate a feature
 * @param {string} featureMasterId - Feature ID
 * @returns {Promise<Object>} Activation response
 */
export const activateFeature = async (featureMasterId) => {
  try {
    const response = await apiClient.patch(`${API_BASE_URL}/${featureMasterId}/activate`)
    return response.data
  } catch (error) {
    console.error('Error activating feature:', error)
    throw error.response?.data || error
  }
}

/**
 * Deactivate a feature
 * @param {string} featureMasterId - Feature ID
 * @returns {Promise<Object>} Deactivation response
 */
export const deactivateFeature = async (featureMasterId) => {
  try {
    const response = await apiClient.patch(`${API_BASE_URL}/${featureMasterId}/deactivate`)
    return response.data
  } catch (error) {
    console.error('Error deactivating feature:', error)
    throw error.response?.data || error
  }
}

/**
 * Toggle feature status (active/inactive)
 * @param {string} featureMasterId - Feature ID
 * @returns {Promise<Object>} Toggle response
 */
export const toggleFeatureStatus = async (featureMasterId) => {
  try {
    const response = await apiClient.patch(`${API_BASE_URL}/${featureMasterId}/toggle`)
    return response.data
  } catch (error) {
    console.error('Error toggling feature status:', error)
    throw error.response?.data || error
  }
}

/**
 * Delete a feature
 * @param {string} featureMasterId - Feature ID
 * @returns {Promise<Object>} Deletion response
 */
export const deleteFeature = async (featureMasterId) => {
  try {
    const response = await apiClient.delete(`${API_BASE_URL}/${featureMasterId}`)
    return response.data
  } catch (error) {
    console.error('Error deleting feature:', error)
    throw error.response?.data || error
  }
}

/**
 * Get feature statistics
 * @returns {Promise<Object>} Statistics data
 */
export const getFeatureStatistics = async () => {
  try {
    const response = await apiClient.get(`${API_BASE_URL}/statistics`)
    return response.data
  } catch (error) {
    console.error('Error fetching feature statistics:', error)
    throw error.response?.data || error
  }
}

export const adminFeatureMasterService = {
  createFeature,
  getAllFeatures,
  getActiveFeatures,
  searchFeatures,
  getFeatureById,
  updateFeature,
  activateFeature,
  deactivateFeature,
  toggleFeatureStatus,
  deleteFeature,
  getFeatureStatistics
}

export default adminFeatureMasterService
