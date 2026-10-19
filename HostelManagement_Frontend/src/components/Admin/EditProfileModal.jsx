import { useState } from 'react'
import CenteredModal from '../ui/CenteredModal'
import InputField from '../ui/InputField'
import Button from '../ui/Button'
import apiClient from '../../services/apiClient'

export default function EditProfileModal({ open, onClose, profile, onSuccess }) {
  const [formData, setFormData] = useState({
    displayName: profile?.displayName || '',
    phoneNumber: profile?.phoneNumber || '',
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

    // Display name validation
    if (!formData.displayName.trim()) {
      newErrors.displayName = 'Display name is required'
    } else if (formData.displayName.length > 100) {
      newErrors.displayName = 'Display name must not exceed 100 characters'
    }

    // Phone number validation
    if (!formData.phoneNumber.trim()) {
      newErrors.phoneNumber = 'Phone number is required'
    } else if (!/^[6-9]\d{9}$/.test(formData.phoneNumber)) {
      newErrors.phoneNumber = 'Phone number must be a valid 10-digit Indian mobile number'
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
      await apiClient.patch(`/users/${profile.username}/profile`, formData)
      onSuccess()
    } catch (err) {
      setApiError(err?.response?.data?.message || 'Failed to update profile')
    } finally {
      setLoading(false)
    }
  }

  return (
    <CenteredModal open={open} onClose={onClose} maxWidth="max-w-lg">
      <div className="bg-white rounded-2xl shadow-2xl">
        {/* Header */}
        <div className="border-b border-slate-200 px-6 py-4">
          <h2 className="text-xl font-bold text-slate-900">Edit Profile</h2>
          <p className="text-sm text-slate-500 mt-1">Update your profile information</p>
        </div>

        {/* Form */}
        <form onSubmit={handleSubmit} className="p-6 space-y-4">
          {apiError && (
            <div className="bg-red-50 border border-red-200 rounded-lg p-3">
              <p className="text-sm text-red-700">{apiError}</p>
            </div>
          )}

          <InputField
            label="Display Name"
            name="displayName"
            type="text"
            value={formData.displayName}
            onChange={handleChange}
            placeholder="Admin's full name"
            required
            error={errors.displayName}
            disabled={loading}
          />

          <InputField
            label="Phone Number"
            name="phoneNumber"
            type="tel"
            value={formData.phoneNumber}
            onChange={handleChange}
            placeholder="10-digit mobile number"
            required
            error={errors.phoneNumber}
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
              label="Save Changes"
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
