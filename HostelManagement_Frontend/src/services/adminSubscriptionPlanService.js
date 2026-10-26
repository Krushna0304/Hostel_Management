/**
 * Admin Subscription Plan Service
 * Centralized API calls for subscription plan management
 * Handles all CRUD operations, versioning, and feature management
 */

import apiClient from './apiClient';

const API_BASE_URL = '/admin/subscription-plans';

/**
 * List all subscription plans with filtering and pagination
 * @param {Object} params - Query parameters
 * @param {string} params.search - Search term (name or slug)
 * @param {boolean} params.isActive - Filter by active status
 * @param {boolean} params.isCustom - Filter by custom flag
 * @param {number} params.page - Page number (0-indexed)
 * @param {number} params.size - Page size
 * @param {string} params.sortBy - Sort field (name, createdAt, etc.)
 * @param {string} params.sortDir - Sort direction (ASC, DESC)
 * @returns {Promise<Object>} List response with pagination metadata
 */
export const listSubscriptionPlans = async (params = {}) => {
  try {
    const queryParams = new URLSearchParams();

    if (params.search) queryParams.append('search', params.search);
    if (params.isActive !== undefined && params.isActive !== null) {
      queryParams.append('isActive', params.isActive);
    }
    if (params.isCustom !== undefined && params.isCustom !== null) {
      queryParams.append('isCustom', params.isCustom);
    }
    if (params.page !== undefined) queryParams.append('pageNumber', params.page);
    if (params.size !== undefined) queryParams.append('pageSize', params.size);
    if (params.sortBy) queryParams.append('sortBy', params.sortBy);
    if (params.sortDir) queryParams.append('sortDirection', params.sortDir);

    const queryString = queryParams.toString();
    const url = queryString ? `${API_BASE_URL}/list?${queryString}` : `${API_BASE_URL}/list`;

    const response = await apiClient.get(url);
    return response.data;
  } catch (error) {
    console.error('Error fetching subscription plans:', error);
    throw error;
  }
};

/**
 * Get subscription plan details by ID
 * @param {string} planId - UUID of the subscription plan
 * @returns {Promise<Object>} Plan detail response
 */
export const getSubscriptionPlanDetail = async (planId) => {
  try {
    const response = await apiClient.get(`${API_BASE_URL}/${planId}`);
    return response.data;
  } catch (error) {
    console.error('Error fetching subscription plan detail:', error);
    throw error;
  }
};

/**
 * Create new subscription plan (logical plan without pricing/features)
 * @param {Object} planData - Plan data
 * @param {string} planData.name - Plan name
 * @param {string} planData.slug - Plan slug (unique identifier)
 * @param {string} planData.description - Plan description (optional)
 * @param {boolean} planData.isCustom - Whether this is a custom plan (optional)
 * @param {boolean} planData.isDefaultPlan - Set as default plan (optional)
 * @param {Object} planData.metadata - Additional metadata (optional)
 * @returns {Promise<Object>} Action response with created plan ID
 */
export const createSubscriptionPlan = async (planData) => {
  try {
    const response = await apiClient.post(`${API_BASE_URL}/create`, planData);
    return response.data;
  } catch (error) {
    console.error('Error creating subscription plan:', error);
    throw error;
  }
};

/**
 * Update subscription plan (updates logical plan, not pricing/features)
 * @param {string} planId - UUID of the subscription plan
 * @param {Object} updateData - Updated plan data
 * @returns {Promise<Object>} Action response
 */
export const updateSubscriptionPlan = async (planId, updateData) => {
  try {
    const response = await apiClient.put(`${API_BASE_URL}/${planId}`, updateData);
    return response.data;
  } catch (error) {
    console.error('Error updating subscription plan:', error);
    throw error;
  }
};

/**
 * Activate subscription plan
 * @param {string} planId - UUID of the subscription plan
 * @param {Object} activationData - Activation data with optional reason
 * @returns {Promise<Object>} Action response
 */
export const activateSubscriptionPlan = async (planId, activationData = {}) => {
  try {
    const response = await apiClient.post(`${API_BASE_URL}/${planId}/activate`, activationData);
    return response.data;
  } catch (error) {
    console.error('Error activating subscription plan:', error);
    throw error;
  }
};

/**
 * Deactivate subscription plan
 * @param {string} planId - UUID of the subscription plan
 * @param {Object} deactivationData - Deactivation data with optional reason
 * @returns {Promise<Object>} Action response
 */
export const deactivateSubscriptionPlan = async (planId, deactivationData = {}) => {
  try {
    const response = await apiClient.post(`${API_BASE_URL}/${planId}/deactivate`, deactivationData);
    return response.data;
  } catch (error) {
    console.error('Error deactivating subscription plan:', error);
    throw error;
  }
};

/**
 * Delete subscription plan (custom plans only)
 * @param {string} planId - UUID of the subscription plan
 * @returns {Promise<Object>} Action response
 */
export const deleteSubscriptionPlan = async (planId) => {
  try {
    const response = await apiClient.delete(`${API_BASE_URL}/${planId}`);
    return response.data;
  } catch (error) {
    console.error('Error deleting subscription plan:', error);
    throw error;
  }
};

/**
 * Get subscription plan statistics overview
 * @returns {Promise<Object>} Statistics response
 */
export const getSubscriptionPlanStatistics = async () => {
  try {
    const response = await apiClient.get(`${API_BASE_URL}/statistics`);
    return response.data;
  } catch (error) {
    console.error('Error fetching subscription plan statistics:', error);
    throw error;
  }
};

/**
 * Create a new plan version with pricing and features
 * @param {string} planId - UUID of the subscription plan
 * @param {Object} versionData - Version data
 * @param {number} versionData.priceMonthly - Monthly price
 * @param {number} versionData.priceAnnual - Annual price (optional)
 * @param {number} versionData.priceQuarterly - Quarterly price (optional)
 * @param {number} versionData.trialDays - Trial days (optional)
 * @param {number} versionData.gracePeriodDays - Grace period days (optional)
 * @param {Array} versionData.features - Array of features
 * @param {Object} versionData.metadata - Additional metadata (optional)
 * @returns {Promise<Object>} Action response with version ID
 */
export const createPlanVersion = async (planId, versionData) => {
  try {
    const response = await apiClient.post(
      `${API_BASE_URL}/${planId}/versions`,
      versionData
    );
    return response.data;
  } catch (error) {
    console.error('Error creating plan version:', error);
    throw error;
  }
};

/**
 * List all versions for a plan
 * @param {string} planId - UUID of the subscription plan
 * @param {number} pageNumber - Page number (0-indexed)
 * @param {number} pageSize - Page size
 * @param {string} sortBy - Sort field
 * @param {string} sortDirection - Sort direction
 * @returns {Promise<Object>} Paginated list response
 */
export const listPlanVersions = async (
  planId,
  pageNumber = 0,
  pageSize = 10,
  sortBy = 'versionNumber',
  sortDirection = 'DESC'
) => {
  try {
    const queryParams = new URLSearchParams();
    queryParams.append('pageNumber', pageNumber);
    queryParams.append('pageSize', pageSize);
    queryParams.append('sortBy', sortBy);
    queryParams.append('sortDirection', sortDirection);

    const response = await apiClient.get(
      `${API_BASE_URL}/${planId}/versions?${queryParams.toString()}`
    );
    return response.data;
  } catch (error) {
    console.error('Error fetching plan versions:', error);
    throw error;
  }
};

/**
 * Get a specific plan version
 * @param {string} planId - UUID of the subscription plan
 * @param {string} versionId - UUID of the version
 * @returns {Promise<Object>} Version detail response
 */
export const getPlanVersion = async (planId, versionId) => {
  try {
    const response = await apiClient.get(
      `${API_BASE_URL}/${planId}/versions/${versionId}`
    );
    return response.data;
  } catch (error) {
    console.error('Error fetching plan version:', error);
    throw error;
  }
};

/**
 * Update a plan version (only if not locked)
 * @param {string} planId - UUID of the subscription plan
 * @param {string} versionId - UUID of the version
 * @param {Object} updateData - Updated version data
 * @returns {Promise<Object>} Action response
 */
export const updatePlanVersion = async (planId, versionId, updateData) => {
  try {
    const response = await apiClient.put(
      `${API_BASE_URL}/${planId}/versions/${versionId}`,
      updateData
    );
    return response.data;
  } catch (error) {
    console.error('Error updating plan version:', error);
    throw error;
  }
};

/**
 * Delete a plan version (only if not current and not locked)
 * @param {string} planId - UUID of the subscription plan
 * @param {string} versionId - UUID of the version
 * @returns {Promise<Object>} Action response
 */
export const deletePlanVersion = async (planId, versionId) => {
  try {
    const response = await apiClient.delete(
      `${API_BASE_URL}/${planId}/versions/${versionId}`
    );
    return response.data;
  } catch (error) {
    console.error('Error deleting plan version:', error);
    throw error;
  }
};

/**
 * Set a plan version as the current version
 * Only one version can be current per plan
 * @param {string} planId - UUID of the subscription plan
 * @param {string} versionId - UUID of the version to set as current
 * @param {string} reason - Optional reason for the change
 * @returns {Promise<Object>} Action response
 */
export const setCurrentPlanVersion = async (planId, versionId, reason = '') => {
  try {
    const requestData = {
      versionId,
      reason: reason || undefined,
    };
    const response = await apiClient.post(
      `${API_BASE_URL}/${planId}/versions/set-current`,
      requestData
    );
    return response.data;
  } catch (error) {
    console.error('Error setting current plan version:', error);
    throw error;
  }
};

export default {
  listSubscriptionPlans,
  getSubscriptionPlanDetail,
  createSubscriptionPlan,
  updateSubscriptionPlan,
  activateSubscriptionPlan,
  deactivateSubscriptionPlan,
  deleteSubscriptionPlan,
  getSubscriptionPlanStatistics,
  createPlanVersion,
  listPlanVersions,
  getPlanVersion,
  updatePlanVersion,
  deletePlanVersion,
  setCurrentPlanVersion,
};
