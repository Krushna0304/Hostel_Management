import { useState, useEffect } from 'react'
import { Alert, Button, Field } from '../ui'
import { FeatureValueType } from '../../types/featureMasterTypes'
import adminFeatureMasterService from '../../services/adminFeatureMasterService'

const INITIAL_FORM = {
  featureCode: '',
  featureName: '',
  featureDescription: '',
  valueType: FeatureValueType.BOOLEAN
}

/**
 * Create/Edit Feature Modal Component
 * Handles both creation and editing of Feature Master records
 */
export default function CreateEditFeatureModal({
  onClose,
  onSuccess,
  editingFeature = null,
  isOpen = true
}) {
  const [form, setForm] = useState(INITIAL_FORM)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [alert, setAlert] = useState(null) // { tone, message }
  const isEditMode = !!editingFeature

  // Initialize form with feature data when editing
  useEffect(() => {
    if (isEditMode && editingFeature) {
      setForm({
        featureCode: editingFeature.featureCode || '',
        featureName: editingFeature.featureName || '',
        featureDescription: editingFeature.featureDescription || '',
        valueType: editingFeature.valueType || FeatureValueType.BOOLEAN
      })
    } else {
      setForm(INITIAL_FORM)
    }
    setError('')
    setAlert(null)
  }, [isEditMode, editingFeature, isOpen])

  const handleInputChange = (field, value) => {
    setForm(prev => ({
      ...prev,
      [field]: value
    }))
    setError('')
  }

  const validateForm = () => {
    // Feature code is required and cannot be changed during edit
    if (!form.featureCode.trim()) {
      setError('Feature code is required.')
      return false
    }

    // Feature name is required
    if (!form.featureName.trim()) {
      setError('Feature name is required.')
      return false
    }

    // Feature code: allow alphanumeric and underscore only
    if (!/^[A-Z0-9_]+$/.test(form.featureCode)) {
      setError('Feature code must contain only uppercase letters, numbers, and underscores (e.g., FEATURE_CODE).')
      return false
    }

    // Feature name: max 100 characters
    if (form.featureName.length > 100) {
      setError('Feature name cannot exceed 100 characters.')
      return false
    }

    // Feature description: max 500 characters
    if (form.featureDescription && form.featureDescription.length > 500) {
      setError('Feature description cannot exceed 500 characters.')
      return false
    }

    return true
  }

  const handleSubmit = async (e) => {
    e.preventDefault()

    // Prevent multiple submissions
    if (loading) return

    if (!validateForm()) return

    try {
      setLoading(true)
      setError('')
      setAlert(null)

      let response

      if (isEditMode) {
        // Update existing feature (only name, description, and valueType can be changed)
        const updatePayload = {
          featureName: form.featureName.trim(),
          featureDescription: form.featureDescription.trim() || null,
          valueType: form.valueType
        }
        response = await adminFeatureMasterService.updateFeature(
          editingFeature.featureMasterId,
          updatePayload
        )
        setAlert({
          tone: 'success',
          message: '✅ Feature Updated Successfully! Your changes have been saved.'
        })
      } else {
        // Create new feature
        const createPayload = {
          featureCode: form.featureCode.trim(),
          featureName: form.featureName.trim(),
          featureDescription: form.featureDescription.trim() || null,
          valueType: form.valueType
        }
        response = await adminFeatureMasterService.createFeature(createPayload)
        setAlert({
          tone: 'success',
          message: '✅ Feature Created Successfully! Your new feature is ready to use.'
        })
      }

      // Auto-hide success message and close modal after 3 seconds
      setTimeout(() => {
        setAlert(null)
        if (onSuccess && typeof onSuccess === 'function') {
          onSuccess(response.data)
        }
        onClose()
      }, 3000)
    } catch (err) {
      // Handle different types of errors
      let errorMessage = `Failed to ${isEditMode ? 'update' : 'create'} feature.`

      if (err.response?.data?.message) {
        errorMessage = err.response.data.message
      } else if (err.message) {
        errorMessage = err.message
      }

      // Handle specific error cases
      if (errorMessage.includes('Feature code already exists')) {
        setError('This feature code already exists. Please use a different code.')
      } else if (errorMessage.includes('CONFLICT')) {
        setError('This feature code is already in use. Please choose a different code.')
      } else {
        setError(errorMessage)
      }
    } finally {
      setLoading(false)
    }
  }

  if (!isOpen) return null

  const inputCls = 'w-full rounded-xl border border-slate-200 px-3 py-2 text-sm focus:border-sky-300 focus:outline-none focus:ring-2 focus:ring-sky-100'
  const selectCls = inputCls

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 px-4"
      onClick={onClose}
    >
      {alert && (
        <div className="fixed top-4 right-4 z-[9999] max-w-md">
          <Alert
            tone={alert.tone}
            onClose={() => setAlert(null)}
            className="shadow-lg border-2"
          >
            {alert.message}
          </Alert>
        </div>
      )}

      <div
        className="relative w-full max-w-md rounded-3xl bg-white shadow-2xl overflow-hidden"
        onClick={e => e.stopPropagation()}
      >
        {/* Header */}
        <div className="flex items-center justify-between bg-white px-6 py-4 border-b border-slate-100">
          <div>
            <p className="text-xs font-semibold uppercase tracking-[0.2em] text-sky-600">
              Admin workspace
            </p>
            <h2 className="text-xl font-bold text-slate-950">
              {isEditMode ? 'Edit feature' : 'Create feature'}
            </h2>
          </div>
          <button
            onClick={onClose}
            className="rounded-full p-2 text-slate-400 hover:bg-slate-100 transition"
            aria-label="Close"
          >
            ✕
          </button>
        </div>

        {/* Form */}
        <form onSubmit={handleSubmit} className="px-6 py-5 space-y-4 max-h-[calc(92vh-120px)] overflow-y-auto">
          {error && <Alert tone="error">{error}</Alert>}

          {/* Feature Code */}
          <Field label="Feature code *" required>
            <input
              className={inputCls}
              type="text"
              value={form.featureCode}
              onChange={e => handleInputChange('featureCode', e.target.value.toUpperCase())}
              placeholder="e.g., WIFI_ACCESS"
              disabled={isEditMode}
              maxLength="50"
              pattern="^[A-Z0-9_]+$"
              title="Use uppercase letters, numbers, and underscores only"
            />
            <p className="mt-1 text-xs text-slate-500">
              {isEditMode
                ? 'Feature code cannot be changed.'
                : 'Use uppercase letters, numbers, and underscores only.'}
            </p>
          </Field>

          {/* Feature Name */}
          <Field label="Feature name *" required>
            <input
              className={inputCls}
              type="text"
              value={form.featureName}
              onChange={e => handleInputChange('featureName', e.target.value)}
              placeholder="e.g., WiFi Access"
              maxLength="100"
            />
            <p className="mt-1 text-xs text-slate-500">
              {form.featureName.length}/100 characters
            </p>
          </Field>

          {/* Feature Description */}
          <Field label="Feature description (optional)">
            <textarea
              className={`${inputCls} resize-none`}
              value={form.featureDescription}
              onChange={e => handleInputChange('featureDescription', e.target.value)}
              placeholder="Describe this feature..."
              rows="3"
              maxLength="500"
            />
            <p className="mt-1 text-xs text-slate-500">
              {form.featureDescription.length}/500 characters
            </p>
          </Field>

          {/* Value Type */}
          <Field label="Value type *" required>
            <select
              className={selectCls}
              value={form.valueType}
              onChange={e => handleInputChange('valueType', e.target.value)}
            >
              <option value={FeatureValueType.BOOLEAN}>Boolean (Yes/No)</option>
              <option value={FeatureValueType.LIMIT}>Limit (Numeric Value)</option>
            </select>
            <p className="mt-1 text-xs text-slate-500">
              {form.valueType === FeatureValueType.BOOLEAN
                ? 'Feature will be enabled/disabled (true/false).'
                : 'Feature will have a numeric limit value.'}
            </p>
          </Field>

          {/* Actions */}
          <div className="flex gap-3 pt-4">
            <Button
              type="submit"
              label={isEditMode ? 'Update feature' : 'Create feature'}
              loading={loading}
              fullWidth
            />
            <Button
              type="button"
              label="Cancel"
              variant="secondary"
              fullWidth
              onClick={onClose}
            />
          </div>
        </form>
      </div>
    </div>
  )
}
