import { useState, useEffect, useRef } from 'react'
import { Alert, Button } from './ui'
import authService from '../services/authService'

const MfaEnrollmentModal = ({ onClose, onComplete }) => {
  const [step, setStep] = useState(1)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [qrCodeDataUrl, setQrCodeDataUrl] = useState('')
  const [manualEntryKey, setManualEntryKey] = useState('')
  const [totpCode, setTotpCode] = useState('')
  const [copied, setCopied] = useState(false)
  const [submittingCode, setSubmittingCode] = useState(false)
  const [lockCountdown, setLockCountdown] = useState(0)
  const [lockActive, setLockActive] = useState(false)
  const codeInputRef = useRef(null)

  useEffect(() => {
    startEnrollment()
  }, [])

  useEffect(() => {
    if (step === 2 && codeInputRef.current) {
      codeInputRef.current.focus()
    }
  }, [step])

  useEffect(() => {
    if (lockCountdown <= 0) return undefined
    const timer = window.setInterval(() => {
      setLockCountdown((remaining) => Math.max(remaining - 1, 0))
    }, 1000)
    return () => window.clearInterval(timer)
  }, [lockCountdown > 0])

  useEffect(() => {
    if (lockCountdown === 0 && lockActive && step === 2 && codeInputRef.current) {
      setLockActive(false)
      setError('You can try another verification code now.')
      codeInputRef.current.focus()
    }
  }, [lockCountdown, lockActive, step])

  const startEnrollment = async () => {
    setLoading(true)
    setError('')

    try {
      const response = await authService.startTotpEnrollment()
      setQrCodeDataUrl(response.data.qrCodeDataUrl)
      setManualEntryKey(response.data.manualEntryKey)
    } catch (err) {
      setError('Failed to start enrollment. Please try again.')
      console.error('Enrollment error:', err)
    } finally {
      setLoading(false)
    }
  }

  const handleCopyKey = () => {
    navigator.clipboard.writeText(manualEntryKey)
    setCopied(true)
    setTimeout(() => setCopied(false), 2000)
  }

  const handleCodeChange = (e) => {
    const value = e.target.value.replace(/\D/g, '').slice(0, 6)
    setTotpCode(value)
    setError('')

  }

  const handleConfirmEnrollment = async (code = totpCode) => {
    if (!code || code.length !== 6) {
      setError('Please enter a 6-digit code')
      return
    }

    if (loading || submittingCode) return

    setSubmittingCode(true)
    setError('')

    try {
      const response = await authService.confirmTotpEnrollment(code)
      const { recoveryCodes } = response.data
      
      // Pass recovery codes to parent
      onComplete(recoveryCodes)
    } catch (err) {
      const message = err.response?.data?.message
      setError(message || 'Invalid verification code. Please check your authenticator app and try again.')
      setTotpCode('')
      const retryAfterSeconds = Number(err.response?.data?.retryAfterSeconds)
      if (Number.isFinite(retryAfterSeconds) && retryAfterSeconds > 0) {
        setLockCountdown(Math.ceil(retryAfterSeconds))
        setLockActive(true)
      }
      requestAnimationFrame(() => codeInputRef.current?.focus())
    } finally {
      setSubmittingCode(false)
    }
  }

  return (
    <div className="fixed inset-0 bg-black/50 flex items-center justify-center z-50 p-4 overflow-y-auto">
      <div className="bg-white rounded-2xl shadow-2xl max-w-lg w-full p-6 space-y-6 my-8">
        {/* Header */}
        <div className="flex items-start justify-between">
          <div>
            <h2 className="text-2xl font-bold text-slate-900">Enable MFA</h2>
            <p className="mt-1 text-sm text-slate-600">
              Step {step} of 2
            </p>
          </div>
          <button
            onClick={onClose}
            className="text-slate-400 hover:text-slate-600 transition"
            aria-label="Close"
          >
            <svg className="w-6 h-6" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M6 18L18 6M6 6l12 12" />
            </svg>
          </button>
        </div>

        {error && step === 1 && <Alert tone="error">{error}</Alert>}

        {/* Step 1: Scan QR Code */}
        {step === 1 && (
          <div className="space-y-6">
            <div>
              <h3 className="text-lg font-semibold text-slate-900 mb-2">
                Scan QR Code
              </h3>
              <p className="text-sm text-slate-600 mb-4">
                Use an authenticator app like Google Authenticator or Microsoft Authenticator to scan this QR code.
              </p>
              
              {loading ? (
                <div className="flex items-center justify-center h-64 bg-slate-50 rounded-xl">
                  <p className="text-slate-500">Loading QR code...</p>
                </div>
              ) : (
                qrCodeDataUrl && (
                  <div className="flex justify-center p-6 bg-white border-2 border-slate-200 rounded-xl">
                    <img 
                      src={qrCodeDataUrl} 
                      alt="MFA QR Code" 
                      className="w-64 h-64"
                    />
                  </div>
                )
              )}
            </div>

            {manualEntryKey && (
              <div className="border border-slate-200 rounded-xl p-4 bg-slate-50">
                <p className="text-sm font-medium text-slate-700 mb-2">
                  Can't scan? Enter this key manually:
                </p>
                <div className="flex items-center gap-2">
                  <code className="flex-1 px-3 py-2 bg-white border border-slate-200 rounded-lg text-sm font-mono text-slate-900 break-all">
                    {manualEntryKey}
                  </code>
                  <button
                    onClick={handleCopyKey}
                    className="flex-shrink-0 px-3 py-2 text-sm font-medium text-sky-600 hover:text-sky-700 hover:bg-sky-50 rounded-lg transition"
                  >
                    {copied ? 'Copied!' : 'Copy'}
                  </button>
                </div>
              </div>
            )}

            <Button
              onClick={() => setStep(2)}
              disabled={loading || !qrCodeDataUrl}
              fullWidth
              size="lg"
            >
              Next
            </Button>
          </div>
        )}

        {/* Step 2: Verify Code */}
        {step === 2 && (
          <div className="space-y-6">
            <div>
              <h3 className="text-lg font-semibold text-slate-900 mb-2">
                Verify Your Code
              </h3>
              <p className="text-sm text-slate-600 mb-4">
                Enter the 6-digit code from your authenticator app to confirm the setup.
              </p>
              
              <input
                ref={codeInputRef}
                type="text"
                inputMode="numeric"
                pattern="[0-9]*"
                maxLength="6"
                value={totpCode}
                onChange={handleCodeChange}
                placeholder="000000"
                disabled={loading || submittingCode || lockCountdown > 0}
                className="h-16 w-full rounded-2xl border border-slate-200 bg-white px-4 text-center text-2xl font-mono tracking-[0.5em] text-slate-900 shadow-sm outline-none transition placeholder:text-slate-300 placeholder:tracking-normal focus:border-sky-400 focus:ring-4 focus:ring-sky-100 disabled:opacity-60 disabled:cursor-not-allowed"
              />
              {error && <p role="alert" aria-live="polite" className="mt-3 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">{error}</p>}
              {lockCountdown > 0 && <p role="timer" aria-live="off" className="mt-2 text-center text-sm font-semibold tabular-nums text-slate-600">You can enter a new code in {String(Math.floor(lockCountdown / 60)).padStart(2, '0')}:{String(lockCountdown % 60).padStart(2, '0')}</p>}
            </div>

            <div className="flex gap-3">
              <Button
                onClick={() => {
                  setStep(1)
                  setTotpCode('')
                  setError('')
                }}
                variant="secondary"
                fullWidth
              >
                Back
              </Button>
              <Button
                onClick={() => handleConfirmEnrollment()}
                loading={submittingCode}
                disabled={totpCode.length !== 6 || submittingCode || loading || lockCountdown > 0}
                fullWidth
              >
                Confirm & Enable
              </Button>
            </div>
          </div>
        )}
      </div>
    </div>
  )
}

export default MfaEnrollmentModal
