import { useState, useEffect, useRef } from 'react'
import { useNavigate } from 'react-router-dom'
import AuthLayout from '../../layouts/AuthLayout'
import { Alert, Button } from '../../components/ui'
import authService from '../../services/authService'

const MfaVerify = ({ onAuthenticated }) => {
  const navigate = useNavigate()
  const [challengeToken, setChallengeToken] = useState('')
  const [mfaMethod, setMfaMethod] = useState('')
  const [pendingRole, setPendingRole] = useState('')
  const [activeTab, setActiveTab] = useState('totp')
  const [totpCode, setTotpCode] = useState('')
  const [smsCode, setSmsCode] = useState('')
  const [recoveryCode, setRecoveryCode] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [smsLoading, setSmsLoading] = useState(false)
  const [smsSent, setSmsSent] = useState(false)
  const [cooldown, setCooldown] = useState(0)
  const [verifyLockCountdown, setVerifyLockCountdown] = useState(0)
  const [recoveryLockCountdown, setRecoveryLockCountdown] = useState(0)
  
  const totpInputRef = useRef(null)
  const smsInputRef = useRef(null)

  const completeAuthentication = (response) => {
    const { token, subscriptionStatus } = response.data
    if (!token || !pendingRole) {
      throw new Error('Authentication response is missing the session token or account role.')
    }

    localStorage.setItem('authToken', token)
    localStorage.setItem('userRole', pendingRole)
    onAuthenticated?.(pendingRole)

    sessionStorage.removeItem('mfaChallengeToken')
    sessionStorage.removeItem('mfaMethod')
    sessionStorage.removeItem('pendingRole')

    if (pendingRole === 'OWNER' && subscriptionStatus && subscriptionStatus !== 'ALLOWED') {
      navigate(`/owner/subscription/recover?status=${encodeURIComponent(subscriptionStatus)}`, {
        replace: true,
        state: { subscriptionStatus },
      })
      return
    }

    const dashboardPath = {
      OWNER: '/owner/dashboard',
      TENANT: '/tenant-portal/dashboard',
      ADMIN: '/admin/dashboard',
      MCP: '/mcp/payment-monitoring',
    }[pendingRole] || '/login'
    navigate(dashboardPath, { replace: true })
  }

  useEffect(() => {
    // Read challenge token from sessionStorage
    const token = sessionStorage.getItem('mfaChallengeToken')
    const method = sessionStorage.getItem('mfaMethod')
    const role = sessionStorage.getItem('pendingRole')

    if (!token) {
      navigate('/login', { replace: true })
      return
    }

    // Validate token expiry (JWT format: header.payload.signature)
    try {
      const payload = JSON.parse(atob(token.split('.')[1]))
      const expiryTime = payload.exp * 1000 // Convert to milliseconds
      if (Date.now() >= expiryTime) {
        // Token expired - clear and redirect
        sessionStorage.clear()
        navigate('/login', { replace: true, state: { message: 'MFA session expired. Please log in again.' } })
        return
      }
    } catch (err) {
      // Invalid token format - clear and redirect
      sessionStorage.clear()
      navigate('/login', { replace: true })
      return
    }

    setChallengeToken(token)
    setMfaMethod(method || 'TOTP')
    setPendingRole(role || 'OWNER')

    // Set initial tab based on method
    if (method === 'SMS') {
      setActiveTab('sms')
    }

    // Cleanup on unmount
    return () => {
      // Clear session storage if user navigates away without completing verification
      const currentPath = window.location.pathname
      if (!currentPath.includes('/dashboard') && !currentPath.includes('/subscription')) {
        sessionStorage.removeItem('mfaChallengeToken')
        sessionStorage.removeItem('mfaMethod')
        sessionStorage.removeItem('pendingRole')
      }
    }
  }, [navigate])

  useEffect(() => {
    // Auto-focus input when tab changes
    if (activeTab === 'totp' && totpInputRef.current) {
      totpInputRef.current.focus()
    } else if (activeTab === 'sms' && smsInputRef.current) {
      smsInputRef.current.focus()
    }
  }, [activeTab])

  useEffect(() => {
    // Cooldown timer
    if (cooldown > 0) {
      const timer = setTimeout(() => setCooldown(cooldown - 1), 1000)
      return () => clearTimeout(timer)
    }
  }, [cooldown])

  useEffect(() => {
    if (verifyLockCountdown > 0) {
      const timer = setTimeout(() => setVerifyLockCountdown((seconds) => Math.max(0, seconds - 1)), 1000)
      return () => clearTimeout(timer)
    }
  }, [verifyLockCountdown])

  useEffect(() => {
    if (recoveryLockCountdown > 0) {
      const timer = setTimeout(() => setRecoveryLockCountdown((seconds) => Math.max(0, seconds - 1)), 1000)
      return () => clearTimeout(timer)
    }
  }, [recoveryLockCountdown])

  const handleTotpChange = (e) => {
    const value = e.target.value.replace(/\D/g, '').slice(0, 6)
    setTotpCode(value)
    setError('')

    // Auto-submit when 6 digits entered
    if (value.length === 6) {
      if (verifyLockCountdown === 0) handleVerifyTotp(value)
    }
  }

  const handleSmsChange = (e) => {
    const value = e.target.value.replace(/\D/g, '').slice(0, 6)
    setSmsCode(value)
    setError('')

    // Auto-submit when 6 digits entered
    if (value.length === 6) {
      handleVerifySms(value)
    }
  }

  const handleRecoveryChange = (e) => {
    setRecoveryCode(e.target.value.toUpperCase())
    setError('')
  }

  const handleVerifyTotp = async (code = totpCode) => {
    if (!code || code.length !== 6 || loading || verifyLockCountdown > 0) {
      if (verifyLockCountdown > 0) return
      if (loading) return
      setError('Please enter a 6-digit code')
      return
    }

    setLoading(true)
    setError('')

    try {
      const response = await authService.verifyMfa(
        { totpCode: code },
        challengeToken
      )

      completeAuthentication(response)
    } catch (err) {
      const status = err.response?.status
      const message = err.response?.data?.message

      if (status === 429) {
        const retryAfter = Number(err.response?.data?.retryAfterSeconds || err.response?.headers?.['retry-after'] || 300)
        setVerifyLockCountdown(retryAfter)
        setError('Too many incorrect attempts. Please wait before trying again.')
      } else if (status === 401) {
        try {
          const payload = JSON.parse(atob(challengeToken.split('.')[1]))
          if (Date.now() >= payload.exp * 1000) {
            sessionStorage.removeItem('mfaChallengeToken')
            sessionStorage.removeItem('mfaMethod')
            sessionStorage.removeItem('pendingRole')
            navigate('/login', { replace: true, state: { message: 'MFA session expired. Please log in again.' } })
            return
          }
        } catch {
          navigate('/login', { replace: true, state: { message: 'MFA session expired. Please log in again.' } })
          return
        }
        setError(message || 'Invalid 6-digit code. Please check your authenticator app and try again.')
      } else {
        setError(message || 'Verification failed. Please try again.')
      }
      setTotpCode('')
    } finally {
      setLoading(false)
    }
  }

  const handleSendSms = async () => {
    setSmsLoading(true)
    setError('')

    try {
      await authService.sendSmsOtp(challengeToken)
      setSmsSent(true)
      setCooldown(60)
      setError('')
    } catch (err) {
      const status = err.response?.status
      const message = err.response?.data?.message

      if (status === 429) {
        setError('Please wait before requesting a new code.')
        setCooldown(60)
      } else {
        setError(message || 'Failed to send SMS. Please try again.')
      }
    } finally {
      setSmsLoading(false)
    }
  }

  const handleVerifySms = async (code = smsCode) => {
    if (!code || code.length !== 6) {
      setError('Please enter a 6-digit code')
      return
    }

    setLoading(true)
    setError('')

    try {
      const response = await authService.verifySmsOtp(
        { otpCode: code },
        challengeToken
      )

      completeAuthentication(response)
    } catch (err) {
      const status = err.response?.status
      const message = err.response?.data?.message

      if (status === 429) {
        setError('Too many attempts. Please try again later.')
      } else if (status === 401) {
        setError('Invalid or expired code. Please try again.')
      } else {
        setError(message || 'Verification failed. Please try again.')
      }
      setSmsCode('')
    } finally {
      setLoading(false)
    }
  }

  const handleVerifyRecovery = async (e) => {
    e.preventDefault()

    if (recoveryLockCountdown > 0 || loading) return
    if (!recoveryCode.trim()) {
      setError('Please enter a recovery code')
      return
    }

    setLoading(true)
    setError('')

    try {
      const response = await authService.verifyMfa(
        { recoveryCode: recoveryCode.trim() },
        challengeToken
      )

      completeAuthentication(response)
    } catch (err) {
      const status = err.response?.status
      const message = err.response?.data?.message

      if (status === 429) {
        const retryAfter = Number(err.response?.data?.retryAfterSeconds || err.response?.headers?.['retry-after'] || 300)
        setRecoveryLockCountdown(retryAfter)
        setError('Too many failed attempts.')
      } else if (status === 401) {
        try {
          const payload = JSON.parse(atob(challengeToken.split('.')[1]))
          if (Date.now() >= payload.exp * 1000) {
            sessionStorage.removeItem('mfaChallengeToken')
            sessionStorage.removeItem('mfaMethod')
            sessionStorage.removeItem('pendingRole')
            navigate('/login', { replace: true, state: { message: 'MFA session expired. Please log in again.' } })
            return
          }
        } catch {
          navigate('/login', { replace: true, state: { message: 'MFA session expired. Please log in again.' } })
          return
        }
        setError(message || 'Invalid recovery code.')
      } else {
        setError(message || 'Verification failed. Please try again.')
      }
      setRecoveryCode('')
    } finally {
      setLoading(false)
    }
  }

  return (
    <AuthLayout
      title="Verify your identity"
      subtitle="Complete two-factor authentication to access your account."
    >
      <div className="space-y-5">
        {error && activeTab !== 'totp' && activeTab !== 'recovery' && <Alert tone="error">{error}</Alert>}

        {/* Tab Navigation */}
        <div className="flex gap-2 border-b border-slate-200">
          <button
            type="button"
            onClick={() => setActiveTab('totp')}
            className={`px-4 py-2 text-sm font-medium transition border-b-2 ${
              activeTab === 'totp'
                ? 'border-sky-600 text-sky-600'
                : 'border-transparent text-slate-500 hover:text-slate-700'
            }`}
          >
            Authenticator App
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('sms')}
            className={`px-4 py-2 text-sm font-medium transition border-b-2 ${
              activeTab === 'sms'
                ? 'border-sky-600 text-sky-600'
                : 'border-transparent text-slate-500 hover:text-slate-700'
            }`}
          >
            Text Message
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('recovery')}
            className={`px-4 py-2 text-sm font-medium transition border-b-2 ${
              activeTab === 'recovery'
                ? 'border-sky-600 text-sky-600'
                : 'border-transparent text-slate-500 hover:text-slate-700'
            }`}
          >
            Recovery Code
          </button>
        </div>

        {/* TOTP Tab */}
        {activeTab === 'totp' && (
          <div className="space-y-4">
            <p className="text-sm text-slate-600">
              Enter the 6-digit code from your authenticator app.
            </p>
            <div>
              <input
                ref={totpInputRef}
                type="text"
                inputMode="numeric"
                pattern="[0-9]*"
                maxLength="6"
                value={totpCode}
                onChange={handleTotpChange}
                placeholder="000000"
                disabled={loading || verifyLockCountdown > 0}
                aria-invalid={Boolean(error)}
                aria-describedby={error ? 'totp-error' : undefined}
                className={`h-16 w-full rounded-2xl border bg-white px-4 text-center text-2xl font-mono tracking-[0.5em] text-slate-900 shadow-sm outline-none transition placeholder:text-slate-300 placeholder:tracking-normal focus:ring-4 disabled:opacity-60 disabled:cursor-not-allowed ${error ? 'border-red-400 focus:border-red-400 focus:ring-red-100' : 'border-slate-200 focus:border-sky-400 focus:ring-sky-100'}`}
              />
              {error && (
                <p id="totp-error" role="alert" className="mt-2 text-sm text-red-600">
                  {error}{verifyLockCountdown > 0 ? ` Try again in ${Math.floor(verifyLockCountdown / 60)}:${String(verifyLockCountdown % 60).padStart(2, '0')}.` : ''}
                </p>
              )}
            </div>
            <Button
              type="button"
              onClick={() => handleVerifyTotp()}
              loading={loading}
              disabled={totpCode.length !== 6 || verifyLockCountdown > 0 || loading}
              fullWidth
              size="lg"
            >
              {verifyLockCountdown > 0 ? `Try again in ${Math.floor(verifyLockCountdown / 60)}:${String(verifyLockCountdown % 60).padStart(2, '0')}` : 'Verify Code'}
            </Button>
          </div>
        )}

        {/* SMS Tab */}
        {activeTab === 'sms' && (
          <div className="space-y-4">
            {!smsSent ? (
              <>
                <p className="text-sm text-slate-600">
                  We'll send a 6-digit code to your registered phone number.
                </p>
                <Button
                  type="button"
                  onClick={handleSendSms}
                  loading={smsLoading}
                  disabled={cooldown > 0}
                  fullWidth
                  size="lg"
                >
                  {cooldown > 0 ? `Wait ${cooldown}s` : 'Send Code'}
                </Button>
              </>
            ) : (
              <>
                <p className="text-sm text-slate-600">
                  Enter the 6-digit code sent to your phone.
                </p>
                <div>
                  <input
                    ref={smsInputRef}
                    type="text"
                    inputMode="numeric"
                    pattern="[0-9]*"
                    maxLength="6"
                    value={smsCode}
                    onChange={handleSmsChange}
                    placeholder="000000"
                    disabled={loading}
                    className="h-16 w-full rounded-2xl border border-slate-200 bg-white px-4 text-center text-2xl font-mono tracking-[0.5em] text-slate-900 shadow-sm outline-none transition placeholder:text-slate-300 placeholder:tracking-normal focus:border-sky-400 focus:ring-4 focus:ring-sky-100 disabled:opacity-60 disabled:cursor-not-allowed"
                  />
                </div>
                <Button
                  type="button"
                  onClick={() => handleVerifySms()}
                  loading={loading}
                  disabled={smsCode.length !== 6}
                  fullWidth
                  size="lg"
                >
                  Verify Code
                </Button>
                <button
                  type="button"
                  onClick={handleSendSms}
                  disabled={cooldown > 0 || smsLoading}
                  className="w-full text-center text-sm text-sky-600 hover:text-sky-700 disabled:opacity-50 disabled:cursor-not-allowed transition"
                >
                  {cooldown > 0 ? `Resend in ${cooldown}s` : 'Resend Code'}
                </button>
              </>
            )}
          </div>
        )}

        {/* Recovery Code Tab */}
        {activeTab === 'recovery' && (
          <form onSubmit={handleVerifyRecovery} className="space-y-4">
            <p className="text-sm text-slate-600">
              Enter one of your recovery codes (format: XXXX-XXXX-XXXX).
            </p>
            <div>
              <input
                type="text"
                value={recoveryCode}
                onChange={handleRecoveryChange}
                placeholder="XXXX-XXXX-XXXX"
                disabled={loading || recoveryLockCountdown > 0}
                aria-invalid={Boolean(error)}
                aria-describedby={error ? 'recovery-error' : undefined}
                className={`h-16 w-full rounded-2xl border bg-white px-4 text-center text-xl font-mono tracking-wider text-slate-900 shadow-sm outline-none transition placeholder:text-slate-300 placeholder:tracking-normal focus:ring-4 disabled:opacity-60 disabled:cursor-not-allowed ${error ? 'border-red-400 focus:border-red-400 focus:ring-red-100' : 'border-slate-200 focus:border-sky-400 focus:ring-sky-100'}`}
              />
              {error && (
                <p id="recovery-error" role="alert" className="mt-2 text-sm text-red-600">
                  {error}{recoveryLockCountdown > 0 ? ` Please try again in ${Math.floor(recoveryLockCountdown / 60)}:${String(recoveryLockCountdown % 60).padStart(2, '0')}.` : ''}
                </p>
              )}
            </div>
            <Button
              type="submit"
              loading={loading}
              disabled={!recoveryCode.trim() || recoveryLockCountdown > 0 || loading}
              fullWidth
              size="lg"
            >
              {recoveryLockCountdown > 0 ? `Try again in ${Math.floor(recoveryLockCountdown / 60)}:${String(recoveryLockCountdown % 60).padStart(2, '0')}` : 'Verify Recovery Code'}
            </Button>
          </form>
        )}

        <div className="pt-4 border-t border-slate-100">
          <button
            type="button"
            onClick={() => {
              sessionStorage.clear()
              navigate('/login', { replace: true })
            }}
            className="text-sm text-slate-500 hover:text-slate-700 transition"
          >
            ← Back to login
          </button>
        </div>
      </div>
    </AuthLayout>
  )
}

export default MfaVerify
