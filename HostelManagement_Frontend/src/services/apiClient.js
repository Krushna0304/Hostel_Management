import axios from 'axios'

// Use import.meta.env for Vite projects
const API_BASE_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080'

const apiClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 30000, // 30 second timeout
  headers: {
    'Content-Type': 'application/json',
  },
})

// Add JWT token to requests
apiClient.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('authToken')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

// Handle response errors
apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    // Handle timeout errors
    if (error.code === 'ECONNABORTED') {
      console.error('Request timeout:', error)
      error.message = 'Request timeout. Please try again.'
    }
    
    // Handle network errors
    if (error.message === 'Network Error') {
      console.error('Network error:', error)
      error.message = 'Network error. Please check your connection.'
    }
    
    if (error.response?.status === 401) {
      // During login itself, let the error bubble up so the login page can display the message.
      // Only redirect to /login when an already-authenticated request receives a 401 (expired/invalid token).
      const isLoginRequest = error.config?.url?.includes('/users/login')
      // A rejected MFA code also returns 401. Keep the challenge page mounted so it
      // can show the remaining-attempts message and allow the next attempt.
      const isMfaVerificationRequest = /\/api\/mfa\/(verify|sms\/verify)$/.test(error.config?.url || '')
      const isMfaDisableRequest = /\/api\/mfa\/totp\/disable$/.test(error.config?.url || '')
      const isInactiveAccount = /account is inactive/i.test(error.response?.data?.message || '')
      if (isInactiveAccount || (!isLoginRequest && !isMfaVerificationRequest && !isMfaDisableRequest)) {
        localStorage.removeItem('authToken')
        localStorage.removeItem('userRole')
        sessionStorage.removeItem('mfaChallengeToken')
        sessionStorage.removeItem('mfaMethod')
        sessionStorage.removeItem('pendingRole')
        if (window.location.pathname !== '/login') {
          window.location.href = '/login'
        }
      }
    }

    if (error.response?.status === 402 && error.response?.data?.subscriptionStatus) {
      const recoveryPath = '/owner/subscription/recover'
      if (window.location.pathname !== recoveryPath) {
        const status = encodeURIComponent(error.response.data.subscriptionStatus)
        window.location.assign(`${recoveryPath}?status=${status}`)
      }
    }

    if (error.response?.status === 503 && error.response?.data?.maintenanceMode) {
      const maintenancePath = '/maintenance'
      if (window.location.pathname !== maintenancePath) {
        sessionStorage.setItem('maintenanceMessage', error.response.data.message || '')
        window.location.assign(maintenancePath)
      }
    }

    return Promise.reject(error)
  }
)

export default apiClient
