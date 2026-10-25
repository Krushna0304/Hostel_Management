import { useState, useEffect } from 'react'
import { Alert, Button } from '../../components/ui'
import authService from '../../services/authService'
import MfaEnrollmentModal from '../../components/MfaEnrollmentModal'
import MfaRecoveryCodesDisplay from '../../components/MfaRecoveryCodesDisplay'
import InputField from '../../components/ui/InputField'

const MfaSecurity = () => {
  const [mfaStatus, setMfaStatus] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [showEnrollmentModal, setShowEnrollmentModal] = useState(false)
  const [showDisableModal, setShowDisableModal] = useState(false)
  const [showRecoveryCodes, setShowRecoveryCodes] = useState(false)
  const [recoveryCodes, setRecoveryCodes] = useState([])
  
  // Disable form state
  const [disableForm, setDisableForm] = useState({
    password: '',
    totpCode: '',
    recoveryCode: '',
  })
  const [disableLoading, setDisableLoading] = useState(false)
  const [disableError, setDisableError] = useState('')
  const [disableLockCountdown, setDisableLockCountdown] = useState(0)

  useEffect(() => {
    loadMfaStatus()
  }, [])

  useEffect(() => {
    if (disableLockCountdown > 0) {
      const timer = setTimeout(() => setDisableLockCountdown((seconds) => Math.max(0, seconds - 1)), 1000)
      return () => clearTimeout(timer)
    }
  }, [disableLockCountdown])

  const loadMfaStatus = async () => {
    setLoading(true)
    setError('')

    try {
      const response = await authService.getMfaStatus()
      setMfaStatus(response.data)
    } catch (err) {
      setError('Failed to load MFA status')
      console.error('MFA status error:', err)
    } finally {
      setLoading(false)
    }
  }

  const handleEnrollmentComplete = (codes) => {
    setRecoveryCodes(codes)
    setShowEnrollmentModal(false)
    setShowRecoveryCodes(true)
    setSuccess('MFA has been enabled successfully!')
    loadMfaStatus()
  }

  const handleDisableSubmit = async (e) => {
    e.preventDefault()
    
    if (!disableForm.password) {
      setDisableError('Password is required')
      return
    }

    if (!disableForm.totpCode && !disableForm.recoveryCode) {
      setDisableError('Please provide either a TOTP code or recovery code')
      return
    }

    setDisableLoading(true)
    setDisableError('')

    try {
      await authService.disableTotpMfa(
        disableForm.password,
        disableForm.totpCode,
        disableForm.recoveryCode
      )
      
      setShowDisableModal(false)
      setSuccess('MFA has been disabled successfully')
      setDisableForm({ password: '', totpCode: '', recoveryCode: '' })
      loadMfaStatus()
    } catch (err) {
      const message = err.response?.data?.message
      if (err.response?.status === 429) {
        const retryAfter = Number(err.response?.data?.retryAfterSeconds || err.response?.headers?.['retry-after'] || 300)
        setDisableLockCountdown(retryAfter)
        setDisableError('Too many incorrect attempts.')
      } else {
        setDisableError(message || 'Failed to disable MFA')
      }
    } finally {
      setDisableLoading(false)
    }
  }

  const handleRegenerateRecoveryCodes = async () => {
    setLoading(true)
    setError('')

    try {
      const response = await authService.generateRecoveryCodes()
      setRecoveryCodes(response.data.recoveryCodes)
      setShowRecoveryCodes(true)
      setSuccess('Recovery codes regenerated successfully')
    } catch (err) {
      setError('Failed to regenerate recovery codes')
    } finally {
      setLoading(false)
    }
  }

  if (loading) {
    return (
      <div className="max-w-4xl mx-auto p-6">
        <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
          <p className="text-slate-500">Loading MFA settings...</p>
        </div>
      </div>
    )
  }

  return (
    <div className="max-w-4xl mx-auto p-6 space-y-6">
      <div>
        <h1 className="text-3xl font-bold text-slate-900">Multi-Factor Authentication</h1>
        <p className="mt-2 text-sm text-slate-600">
          Add an extra layer of security to your account by enabling two-factor authentication.
        </p>
      </div>

      {error && <Alert tone="error">{error}</Alert>}
      {success && <Alert tone="success">{success}</Alert>}

      <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm space-y-6">
        {!mfaStatus?.mfaEnabled ? (
          <>
            <div className="flex items-start gap-4">
              <div className="flex-shrink-0 w-12 h-12 rounded-xl bg-sky-50 flex items-center justify-center">
                <svg className="w-6 h-6 text-sky-600" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 15v2m-6 4h12a2 2 0 002-2v-6a2 2 0 00-2-2H6a2 2 0 00-2 2v6a2 2 0 002 2zm10-10V7a4 4 0 00-8 0v4h8z" />
                </svg>
              </div>
              <div className="flex-1">
                <h2 className="text-lg font-semibold text-slate-900">MFA Not Enabled</h2>
                <p className="mt-1 text-sm text-slate-600">
                  Protect your account with time-based one-time passwords (TOTP) using an authenticator app like Google Authenticator or Microsoft Authenticator.
                </p>
              </div>
            </div>
            
            <Button
              onClick={() => setShowEnrollmentModal(true)}
              variant="primary"
              size="lg"
            >
              Enable MFA
            </Button>
          </>
        ) : (
          <>
            <div className="flex items-start gap-4">
              <div className="flex-shrink-0 w-12 h-12 rounded-xl bg-emerald-50 flex items-center justify-center">
                <svg className="w-6 h-6 text-emerald-600" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0112 2.944a11.955 11.955 0 01-8.618 3.04A12.02 12.02 0 003 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z" />
                </svg>
              </div>
              <div className="flex-1">
                <h2 className="text-lg font-semibold text-slate-900">MFA Enabled</h2>
                <p className="mt-1 text-sm text-slate-600">
                  Your account is protected with {mfaStatus.mfaMethod === 'TOTP' ? 'authenticator app' : 'SMS'} verification.
                </p>
                <div className="mt-4 flex items-center gap-2">
                  <span className="inline-flex items-center px-3 py-1 rounded-full text-xs font-medium bg-emerald-50 text-emerald-700 border border-emerald-200">
                    {mfaStatus.mfaMethod}
                  </span>
                  {mfaStatus.hasRecoveryCodes && (
                    <span className="inline-flex items-center px-3 py-1 rounded-full text-xs font-medium bg-sky-50 text-sky-700 border border-sky-200">
                      Recovery codes available
                    </span>
                  )}
                </div>
              </div>
            </div>

            <div className="flex gap-3">
              <Button
                onClick={handleRegenerateRecoveryCodes}
                variant="secondary"
                size="md"
              >
                Regenerate Recovery Codes
              </Button>
              <Button
                onClick={() => setShowDisableModal(true)}
                variant="danger"
                size="md"
              >
                Disable MFA
              </Button>
            </div>
          </>
        )}
      </div>

      {/* Enrollment Modal */}
      {showEnrollmentModal && (
        <MfaEnrollmentModal
          onClose={() => setShowEnrollmentModal(false)}
          onComplete={handleEnrollmentComplete}
        />
      )}

      {/* Disable Modal */}
      {showDisableModal && (
        <div className="fixed inset-0 bg-black/50 flex items-center justify-center z-50 p-4">
          <div className="bg-white rounded-2xl shadow-2xl max-w-md w-full p-6 space-y-4">
            <h3 className="text-xl font-bold text-slate-900">Disable MFA</h3>
            <p className="text-sm text-slate-600">
              To disable MFA, please verify your password and provide either a TOTP code or recovery code.
            </p>

            {disableError && (
              <Alert tone="error">
                {disableError}{disableLockCountdown > 0 ? ` Please try again in ${Math.floor(disableLockCountdown / 60)}:${String(disableLockCountdown % 60).padStart(2, '0')}.` : ''}
              </Alert>
            )}

            <form onSubmit={handleDisableSubmit} className="space-y-4">
              <InputField
                label="Password"
                type="password"
                value={disableForm.password}
                onChange={(e) => {
                  setDisableForm({ ...disableForm, password: e.target.value })
                  setDisableError('')
                }}
                placeholder="Enter your password"
                required
                disabled={disableLoading || disableLockCountdown > 0}
              />

              <InputField
                label="TOTP Code (optional)"
                type="text"
                value={disableForm.totpCode}
                onChange={(e) => {
                  setDisableForm({ ...disableForm, totpCode: e.target.value.replace(/\D/g, '').slice(0, 6) })
                  setDisableError('')
                }}
                placeholder="000000"
                maxLength="6"
                disabled={disableLoading || disableLockCountdown > 0}
              />

              <InputField
                label="Recovery Code (optional)"
                type="text"
                value={disableForm.recoveryCode}
                onChange={(e) => {
                  setDisableForm({ ...disableForm, recoveryCode: e.target.value.toUpperCase() })
                  setDisableError('')
                }}
                placeholder="XXXX-XXXX-XXXX"
                disabled={disableLoading || disableLockCountdown > 0}
              />

              <div className="flex gap-3">
                <Button
                  type="button"
                  onClick={() => {
                    setShowDisableModal(false)
                    setDisableForm({ password: '', totpCode: '', recoveryCode: '' })
                    setDisableError('')
                  }}
                  variant="secondary"
                  fullWidth
                >
                  Cancel
                </Button>
                <Button
                  type="submit"
                  variant="danger"
                  loading={disableLoading}
                  disabled={disableLockCountdown > 0}
                  fullWidth
                >
                  {disableLockCountdown > 0 ? `Try again in ${Math.floor(disableLockCountdown / 60)}:${String(disableLockCountdown % 60).padStart(2, '0')}` : 'Disable MFA'}
                </Button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Recovery Codes Display */}
      {showRecoveryCodes && recoveryCodes.length > 0 && (
        <MfaRecoveryCodesDisplay
          codes={recoveryCodes}
          onClose={() => {
            setShowRecoveryCodes(false)
            setRecoveryCodes([])
          }}
        />
      )}
    </div>
  )
}

export default MfaSecurity
