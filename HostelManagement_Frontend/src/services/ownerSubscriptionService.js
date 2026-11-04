/**
 * Owner Subscription Service
 * API calls for owner subscription management and viewing
 */

import apiClient from './apiClient'

const API_BASE_URL = '/api/owner/subscription'

/**
 * Get current subscription details
 * @returns {Promise<Object>} Current subscription with plan, usage, dates
 */
export const getCurrentSubscription = async () => {
  try {
    const response = await apiClient.get(`${API_BASE_URL}/current`)
    return response.data
  } catch (error) {
    console.error('Error fetching current subscription:', error)
    throw error
  }
}

/**
 * Get subscription summary (quick overview)
 * @returns {Promise<Object>} Summary with status, plan, renewal date, upgrade/downgrade options
 */
export const getSubscriptionSummary = async () => {
  try {
    const response = await apiClient.get(`${API_BASE_URL}/summary`)
    return response.data
  } catch (error) {
    console.error('Error fetching subscription summary:', error)
    throw error
  }
}

/**
 * Get usage and limits information
 * @returns {Promise<Object>} Usage stats with percentages and limits
 */
export const getUsageInfo = async () => {
  try {
    const response = await apiClient.get(`${API_BASE_URL}/usage`)
    return response.data
  } catch (error) {
    console.error('Error fetching usage info:', error)
    throw error
  }
}

/**
 * Renew subscription
 * @param {Object} renewalData - Renewal configuration
 * @returns {Promise<Object>} Action response
 */
export const renewSubscription = async (renewalData) => {
  try {
    const response = await apiClient.post(`${API_BASE_URL}/renew`, renewalData)
    return response.data
  } catch (error) {
    console.error('Error renewing subscription:', error)
    throw error
  }
}

/** Creates a Razorpay mandate checkout for unattended recurring billing. */
export const beginAutoRenewal = async () => {
  const response = await apiClient.post(`${API_BASE_URL}/auto-renew/enable`)
  return response.data
}

export const authorizeAutoRenewal = async (payload) => {
  const response = await apiClient.post(`${API_BASE_URL}/auto-renew/authorize`, payload)
  return response.data
}

export const disableAutoRenewal = async () => {
  const response = await apiClient.post(`${API_BASE_URL}/auto-renew/disable`)
  return response.data
}

/**
 * Upgrade subscription to higher tier plan
 * @param {Object} upgradeData - New plan and effective date
 * @returns {Promise<Object>} Action response
 */
export const upgradeSubscription = async (upgradeData) => {
  try {
    const response = await apiClient.post(`${API_BASE_URL}/upgrade`, upgradeData)
    return response.data
  } catch (error) {
    console.error('Error upgrading subscription:', error)
    throw error
  }
}

export const getUpgradeQuote = async (targetVersionId) => {
  const response = await apiClient.get(`${API_BASE_URL}/upgrade/quote`, { params: { targetVersionId } })
  return response.data
}

/**
 * Downgrade subscription to lower tier plan
 * @param {Object} downgradeData - New plan and effective date
 * @returns {Promise<Object>} Action response
 */
export const downgradeSubscription = async (downgradeData) => {
  try {
    const response = await apiClient.post(`${API_BASE_URL}/downgrade`, downgradeData)
    return response.data
  } catch (error) {
    console.error('Error downgrading subscription:', error)
    throw error
  }
}

export const getChangeOptions = async (type) => {
  const response = await apiClient.get(`${API_BASE_URL}/change-options`, { params: { type } })
  return response.data
}

export const getPendingTransitions = async () => {
  const response = await apiClient.get(`${API_BASE_URL}/pending-transitions`)
  return response.data
}

export const cancelPendingDowngrade = async (transitionId, reason) => {
  const response = await apiClient.delete(`${API_BASE_URL}/pending-transitions/${transitionId}`, { data: { reason } })
  return response.data
}

export const confirmPendingTransition = async (transitionId) => {
  const response = await apiClient.post(`${API_BASE_URL}/pendingTransition/confirm/${transitionId}`)
  return response.data
}

export const changeBillingCycle = async (targetBillingCycle) => {
  const response = await apiClient.post(`${API_BASE_URL}/billing-cycle-change`, targetBillingCycle)
  return response.data
}

export const getTransitionPreview = async (payload) => {
  const response = await apiClient.post(`${API_BASE_URL}/transition-preview`, payload)
  return response.data
}

/**
 * Get payment history
 * @param {Object} params - Query parameters (page, size, etc.)
 * @returns {Promise<Object>} Paginated payment history
 */
export const getPaymentHistory = async (params = {}) => {
  try {
    const queryParams = new URLSearchParams()
    if (params.page) queryParams.append('page', params.page)
    if (params.size) queryParams.append('size', params.size)
    if (params.status) queryParams.append('status', params.status)

    const queryString = queryParams.toString()
    const url = queryString ? `${API_BASE_URL}/payments?${queryString}` : `${API_BASE_URL}/payments`

    const response = await apiClient.get(url)
    return response.data
  } catch (error) {
    console.error('Error fetching payment history:', error)
    throw error
  }
}

/**
 * Get invoices
 * @param {Object} params - Query parameters (page, size, status, etc.)
 * @returns {Promise<Object>} Paginated invoices
 */
export const getInvoices = async (params = {}) => {
  try {
    const queryParams = new URLSearchParams()
    if (params.page) queryParams.append('page', params.page)
    if (params.size) queryParams.append('size', params.size)
    if (params.status) queryParams.append('status', params.status)

    const queryString = queryParams.toString()
    const url = queryString ? `${API_BASE_URL}/invoices?${queryString}` : `${API_BASE_URL}/invoices`

    const response = await apiClient.get(url)
    return response.data
  } catch (error) {
    console.error('Error fetching invoices:', error)
    throw error
  }
}

/**
 * Download invoice PDF
 * @param {string} invoiceId - Invoice UUID
 * @returns {Promise<Blob>} PDF blob
 */
export const downloadInvoice = async (invoiceId) => {
  try {
    const response = await apiClient.get(`${API_BASE_URL}/invoices/${invoiceId}/download`, {
      responseType: 'blob',
    })
    return response.data
  } catch (error) {
    console.error('Error downloading invoice:', error)
    throw error
  }
}

const ownerSubscriptionService = {
  getCurrentSubscription,
  getSubscriptionSummary,
  getUsageInfo,
  renewSubscription,
  beginAutoRenewal,
  authorizeAutoRenewal,
  disableAutoRenewal,
  upgradeSubscription,
  getUpgradeQuote,
  downgradeSubscription,
  getChangeOptions,
  getPendingTransitions,
  cancelPendingDowngrade,
  confirmPendingTransition,
  changeBillingCycle,
  getTransitionPreview,
  getPaymentHistory,
  getInvoices,
  downloadInvoice,
}

export { ownerSubscriptionService }
export default ownerSubscriptionService
