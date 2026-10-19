import { useState } from 'react'
import { Alert, Button } from './ui'

const MfaRecoveryCodesDisplay = ({ codes, onClose }) => {
  const [saved, setSaved] = useState(false)
  const [copied, setCopied] = useState(false)

  const handleCopy = () => {
    const text = codes.join('\n')
    navigator.clipboard.writeText(text)
    setCopied(true)
    setTimeout(() => setCopied(false), 2000)
  }

  const handleDownload = () => {
    const text = `GetKrunity MFA Recovery Codes\n\nGenerated: ${new Date().toLocaleString()}\n\nIMPORTANT: Store these codes in a safe place. Each code can only be used once.\n\n${codes.join('\n')}\n\n`
    const blob = new Blob([text], { type: 'text/plain' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `getkrunity-recovery-codes-${Date.now()}.txt`
    document.body.appendChild(a)
    a.click()
    document.body.removeChild(a)
    URL.revokeObjectURL(url)
  }

  const handleClose = () => {
    if (!saved) {
      const confirmed = window.confirm(
        'Have you saved your recovery codes? You won\'t be able to see them again.'
      )
      if (!confirmed) return
    }
    onClose()
  }

  return (
    <div className="fixed inset-0 bg-black/50 flex items-center justify-center z-50 p-4">
      <div className="bg-white rounded-2xl shadow-2xl max-w-2xl w-full p-6 space-y-6">
        {/* Header */}
        <div>
          <h2 className="text-2xl font-bold text-slate-900">Save Your Recovery Codes</h2>
          <p className="mt-2 text-sm text-slate-600">
            These codes can be used to access your account if you lose access to your authenticator app.
          </p>
        </div>

        {/* Warning Alert */}
        <Alert tone="warning">
          <strong>Important:</strong> These codes are shown only once and cannot be retrieved later. Save them in a secure location now.
        </Alert>

        {/* Recovery Codes Grid */}
        <div className="bg-slate-50 border-2 border-slate-200 rounded-xl p-6">
          <div className="grid grid-cols-2 gap-3">
            {codes.map((code, index) => (
              <div
                key={index}
                className="bg-white border border-slate-200 rounded-lg px-4 py-3 font-mono text-sm text-slate-900 text-center"
              >
                {code}
              </div>
            ))}
          </div>
        </div>

        {/* Actions */}
        <div className="space-y-3">
          <div className="flex gap-3">
            <Button
              onClick={handleCopy}
              variant="secondary"
              fullWidth
              icon={
                <svg className="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M8 16H6a2 2 0 01-2-2V6a2 2 0 012-2h8a2 2 0 012 2v2m-6 12h8a2 2 0 002-2v-8a2 2 0 00-2-2h-8a2 2 0 00-2 2v8a2 2 0 002 2z" />
                </svg>
              }
            >
              {copied ? 'Copied!' : 'Copy All'}
            </Button>
            <Button
              onClick={handleDownload}
              variant="secondary"
              fullWidth
              icon={
                <svg className="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M4 16v1a3 3 0 003 3h10a3 3 0 003-3v-1m-4-4l-4 4m0 0l-4-4m4 4V4" />
                </svg>
              }
            >
              Download
            </Button>
          </div>

          {/* Confirmation Checkbox */}
          <label className="flex items-start gap-3 p-4 border border-slate-200 rounded-xl cursor-pointer hover:bg-slate-50 transition">
            <input
              type="checkbox"
              checked={saved}
              onChange={(e) => setSaved(e.target.checked)}
              className="mt-1 w-4 h-4 text-sky-600 border-slate-300 rounded focus:ring-2 focus:ring-sky-500"
            />
            <span className="text-sm text-slate-700">
              I have saved my recovery codes in a secure location and understand they will not be shown again.
            </span>
          </label>

          <Button
            onClick={handleClose}
            disabled={!saved}
            variant="primary"
            fullWidth
            size="lg"
          >
            I've Saved My Codes
          </Button>
        </div>
      </div>
    </div>
  )
}

export default MfaRecoveryCodesDisplay
