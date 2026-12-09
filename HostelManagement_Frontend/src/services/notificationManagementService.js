import apiClient from './apiClient'

const base = '/admin/notification-management'

export default {
  getEvents: () => apiClient.get(`${base}/events`),
  createEvent: (payload) => apiClient.post(`${base}/events`, payload),
  getSettings: () => apiClient.get(`${base}/settings`),
  getProviderStatus: () => apiClient.get(`${base}/provider-status`),
  updateSettings: (payload) => apiClient.put(`${base}/settings`, payload),
  getPolicies: () => apiClient.get(`${base}/policies`),
  savePolicy: (payload) => apiClient.put(`${base}/policies`, payload),
  getTemplates: () => apiClient.get(`${base}/templates`),
  createTemplate: (payload) => apiClient.post(`${base}/templates`, payload),
  updateTemplate: (templateId, payload) => apiClient.put(`${base}/templates/${templateId}`, payload),
  testTemplate: (templateId, payload) => apiClient.post(`${base}/templates/${templateId}/test`, payload),
  getTemplateTestStatus: (testId) => apiClient.get(`${base}/templates/test/${testId}`),
  syncTemplate: (templateId) => apiClient.post(`${base}/templates/${templateId}/sync`),
  assignTemplateEvent: (templateId, notificationType) =>
    apiClient.put(`${base}/templates/${templateId}/event`, { notificationType }),
  syncAllTemplates: () => apiClient.post(`${base}/templates/sync-all`),
  syncTemplatesWithProvider: () => apiClient.post(`${base}/templates/sync-provider`),
  getOutboxSummary: () => apiClient.get(`${base}/outbox/summary`),
}
