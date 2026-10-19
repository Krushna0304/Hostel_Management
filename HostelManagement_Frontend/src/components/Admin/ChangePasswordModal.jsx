import { useState } from 'react'
import CenteredModal from '../ui/CenteredModal'
import InputField from '../ui/InputField'
import Button from '../ui/Button'
import apiClient from '../../services/apiClient'

export default function ChangePasswordModal({ open, onClose, profile, onSuccess }) {
  const [formData, setFormData] = useState({
    newPassword: '',
    confirmPassword: '',
  })
  const [errors, setErrors] = useState({})
  const [loading, setLoading] = useState(false)
  const [apiError, setApiError] = useState('')

  const handleChange = (e) => {
    const { name, value } = e.target
    setFormData((prev) => ({ ...prev, [name]: value }))
    // Clear error for this field
    if (errors[name]) {
      setErrors((prev) => ({ ...prev, [name]: '' }))
    }
  }

  const validate = () => {
    const newErrors = {}

    // New password validation
    if (!formData.newPassword) {
      newErrors.newPassword = 'New password is required'
    } else if (formData.newPassword.length < 8 || formData.newPassword.length > 20) {
      newErrors.newPassword = 'Password must be between 8 and 20 characters'
    } else if (!/^(?=.*[A-Z])(?=.*[a-z])(?=.*\d)(?=.*[@#$%^&+=!]).*$/.test(formData.newPassword)) {
      newErrors.newPassword = 'Password must contain uppercase, lowercase, digit, and special character (@#$%^&+=!)'
    }

    // Confirm password validation
    if (!formData.confirmPassword) {
      newErrors.confirmPassword = 'Please confirm your password'
    } else if (formData.newPassword !== formData.confirmPassword) {
      newErrors.confirmPassword = 'Passwords do not match'
    }

    setErrors(newErrors)
    return Object.keys(newErrors).length === 0
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    setApiError('')

    if (!validate()) {
      return
    }

    try {
      setLoading(true)
      // Backend requires displayName and phoneNumber along with newPassword
      await apiClient.patch(`/users/${profile.username}/profile`, {
        displayName: profile.displayName,
        phoneNumber: profile.phoneNumber,
        newPassword: formData.newPassword,
      })
      
      // Clear password fields
      setFormData({ newPassword: '', confirmPassword: '' })
      onSuccess()
    } catch (err) {
      setApiError(err?.response?.data?.message || 'Failed to change password')
    } finally {
      setLoading(false)
    }
  }

  return (
    <CenteredModal open={open} onClose={onClose} maxWidth="max-w-lg">
      <div className="bg-white rounded-2xl shadow-2xl">
        {/* Header */}
        <div className="border-b border-slate-200 px-6 py-4">
          <h2 className="text-xl font-bold text-slate-900">Change Password</h2>
          <p className="text-sm text-slate-500 mt-1">Update your password</p>
        </div>

        {/* Form */}
        <form onSubmit={handleSubmit} className="p-6 space-y-4">
          {apiError && (
            <div className="bg-red-50 border border-red-200 rounded-lg p-3">
              <p className="text-sm text-red-700">{apiError}</p>
            </div>
          )}

          <InputField
            label="New Password"
            name="newPassword"
            type="password"
            value={formData.newPassword}
            onChange={handleChange}
            placeholder="Enter new password"
            required
            error={errors.newPassword}
            disabled={loading}
            hint="8-20 characters with uppercase, lowercase, digit, and special character"
          />

          <InputField
            label="Confirm New Password"
            name="confirmPassword"
            type="password"
            value={formData.confirmPassword}
            onChange={handleChange}
            placeholder="Re-enter new password"
            required
            error={errors.confirmPassword}
            disabled={loading}
          />

          {/* Actions */}
          <div className="flex gap-3 pt-4">
            <Button
              type="button"
              label="Cancel"
              variant="secondary"
              onClick={onClose}
              disabled={loading}
              fullWidth
            />
            <Button
              type="submit"
              label="Change Password"
              variant="primary"
              loading={loading}
              disabled={loading}
              fullWidth
            />
          </div>
        </form>
      </div>
    </CenteredModal>
  )
}
