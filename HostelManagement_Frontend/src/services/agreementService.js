import apiClient from "./apiClient";

const agreementService = {
  createRoomAgreement: (data) => apiClient.post("/api/agreements/room", data),
  createFlatAgreement: (data) => apiClient.post("/api/agreements/flat", data),
  onboardExistingTenants: (data) => apiClient.post("/api/agreements/onboard-existing", data),
  getAgreementByQrToken: (token) => apiClient.get(`/api/agreements/qr/${token}`),
  getQrCodeImage: (token) => apiClient.get(`/api/agreements/qr/${token}/image`),
  acceptAgreement: (agreementId, data) => apiClient.post(`/api/agreements/${agreementId}/accept`, data),
  rejectAgreement: (agreementId) => apiClient.post(`/api/agreements/${agreementId}/reject`),
  getAllAgreements: () => apiClient.get("/api/agreements"),
  getMyAgreement: () => apiClient.get("/api/agreements/my/current"),
  getTenantAgreements: () => apiClient.get("/api/agreements/my"),
  getAgreementCards: () => apiClient.get("/api/agreements/cards"),
  getAgreementById: (agreementId) => apiClient.get(`/api/agreements/${agreementId}`),
  getActivePlans: (planType) => {
    // ROOM was the legacy agreement label. Plans and current agreements use PG_ROOM.
    const normalizedPlanType = planType === 'ROOM' ? 'PG_ROOM' : planType
    return apiClient.get(normalizedPlanType ? `/api/plans/active?planType=${normalizedPlanType}` : '/api/plans/active')
  },
  getPlanById: (planId) => apiClient.get(`/api/plans/${planId}`),
};

export const planService = {
  getMyPlans: () => apiClient.get("/api/plans/my"),
  createPlan: (data) => apiClient.post("/api/plans", data),
  updatePlan: (planId, data) => apiClient.put(`/api/plans/${planId}`, data),
  deletePlan: (planId) => apiClient.delete(`/api/plans/${planId}`),
  activatePlan: (planId) => apiClient.post(`/api/plans/${planId}/activate`),
  deactivatePlan: (planId) => apiClient.post(`/api/plans/${planId}/deactivate`),
  getPaymentBreakdown: (planId) => apiClient.get(`/api/plans/${planId}/payment-breakdown`),
  getEnhancedBreakdown: (planId) => apiClient.get(`/api/plans/${planId}/enhanced-breakdown`),
  calculateInstallments: (data) => apiClient.post("/api/plans/calculate-installments", data),
};

export const tenantService = {
  getDashboard: () => apiClient.get("/tenant/dashboard"),
  getPaymentSchedule: () => apiClient.get("/tenant/payment-schedule"),
  recordPayment: (scheduleId, data) => apiClient.post(`/tenant/pay/${scheduleId}`, data),
  markArrival: (allotmentId) => apiClient.post(`/tenant/allotments/${allotmentId}/arrival`),
  confirmLeft: (allotmentId) => apiClient.post(`/tenant/allotments/${allotmentId}/confirm-left`),
};

export const ownerReportService = {
  getCollectionSummary: () => apiClient.get("/owner/reports/collections"),
  getTenantInstallments: (tenantId, planId) => apiClient.get(`/owner/reports/tenant/${tenantId}/installments`, { params: planId ? { planId } : undefined }),
  getTenantPaymentHistory: (tenantId, planId) => apiClient.get(`/owner/reports/tenant/${tenantId}/payment-history`, { params: planId ? { planId } : undefined }),
  collectPayment: (scheduleId, data) => apiClient.post(`/owner/reports/collect-payment/${scheduleId}`, data),
  sendInstallmentOtp: (scheduleId) => apiClient.post(`/tenant/cash-payment-otp/send-installment/${scheduleId}`),
};

export default agreementService;
