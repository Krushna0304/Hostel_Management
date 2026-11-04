import apiClient from './apiClient'

export const subscriptionService = {
  // Owner Registration with Subscription
  registerOwnerWithSubscription: (registrationData) =>
    apiClient.post('/api/subscriptions/register', registrationData),

  // Subscription Plan Management
  getSubscriptionPlans: () =>
    apiClient.get('/api/subscriptions/plans'),

  getSubscriptionPlanVersions: (planId) =>
    apiClient.get(`/api/subscriptions/plans/${planId}/versions`),

  getCurrentSubscription: () =>
    apiClient.get('/api/owner/subscription/current'),

  getSubscriptionSummary: () =>
    apiClient.get('/api/owner/subscription/summary'),

  // Payment Flow
  createPaymentOrder: (orderData, accessToken) =>
    apiClient.post('/api/owner/subscription/create-payment-order', orderData, {
      headers: { Authorization: `Bearer ${accessToken}` },
    }),

  verifyPayment: (verificationData, accessToken) =>
    apiClient.post('/api/owner/subscription/verify-payment', verificationData, {
      headers: { Authorization: `Bearer ${accessToken}` },
    }),

  recordPaymentFailure: (failureData, accessToken) =>
    apiClient.post('/api/owner/subscription/payment-failed', failureData, {
      headers: accessToken ? { Authorization: `Bearer ${accessToken}` } : undefined,
    }),

  activateFreePlan: (planData) =>
    apiClient.post('/api/owner/subscription/activate-free', planData),

  // Subscription Management
  upgradeSubscription: (upgradeData) =>
    apiClient.post('/api/owner/subscription/upgrade', upgradeData),

  downgradeSubscription: (downgradeData) =>
    apiClient.post('/api/owner/subscription/downgrade', downgradeData),

  getPendingTransitions: () =>
    apiClient.get('/api/owner/subscription/pending-transitions'),

  cancelPendingDowngrade: (transitionId) =>
    apiClient.delete(`/api/owner/subscription/pending-transitions/${transitionId}`),

  getFeatureUsage: () =>
    apiClient.get('/api/owner/subscription/usage'),

  getAuditTrail: (page = 0, pageSize = 20) =>
    apiClient.get('/api/owner/subscription/audit-trail', {
      params: { page, pageSize }
    }),

  getSubscriptionFeatures: () =>
    apiClient.get('/api/owner/subscription/features'),
}

export default subscriptionService
