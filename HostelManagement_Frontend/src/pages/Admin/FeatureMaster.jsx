import { useState, useEffect } from 'react'
import { Alert, Badge, Button, CenteredModal, EmptyState, Field, InputField, PageHeader, SelectField, Skeleton } from '../../components/ui'
import adminFeatureMasterService from '../../services/adminFeatureMasterService'
import { FeatureValueType } from '../../types/featureMasterTypes'

const INITIAL_FORM = {
  featureCode: '',
  featureName: '',
  featureDescription: '',
  valueType: FeatureValueType.BOOLEAN,
}

function FeatureFormModal({ editingFeature, onClose, onSuccess }) {
  const isEditMode = !!editingFeature
  const [form, setForm] = useState(INITIAL_FORM)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    if (isEditMode && editingFeature) {
      setForm({
        featureCode: editingFeature.featureCode || '',
        featureName: editingFeature.featureName || '',
        featureDescription: editingFeature.featureDescription || '',
        valueType: editingFeature.valueType || FeatureValueType.BOOLEAN,
      })
    } else {
      setForm(INITIAL_FORM)
    }
    setError('')
  }, [isEditMode, editingFeature])

  const handleInputChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }))
    setError('')
  }

  const validateForm = () => {
    if (!form.featureCode.trim()) {
      setError('Feature code is required.')
      return false
    }
    if (!form.featureName.trim()) {
      setError('Feature name is required.')
      return false
    }
    if (!/^[A-Z0-9_]+$/.test(form.featureCode)) {
      setError('Feature code must contain only uppercase letters, numbers, and underscores (e.g., FEATURE_CODE).')
      return false
    }
    if (form.featureName.length > 100) {
      setError('Feature name cannot exceed 100 characters.')
      return false
    }
    if (form.featureDescription && form.featureDescription.length > 500) {
      setError('Feature description cannot exceed 500 characters.')
      return false
    }
    return true
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (loading) return
    if (!validateForm()) return

    try {
      setLoading(true)
      setError('')

      if (isEditMode) {
        const updatePayload = {
          featureName: form.featureName.trim(),
          featureDescription: form.featureDescription.trim() || null,
          valueType: form.valueType,
        }
        await adminFeatureMasterService.updateFeature(editingFeature.featureMasterId, updatePayload)
      } else {
        const createPayload = {
          featureCode: form.featureCode.trim(),
          featureName: form.featureName.trim(),
          featureDescription: form.featureDescription.trim() || null,
          valueType: form.valueType,
        }
        await adminFeatureMasterService.createFeature(createPayload)
      }

      onSuccess()
      onClose()
    } catch (err) {
      let errorMessage = `Failed to ${isEditMode ? 'update' : 'create'} feature.`
      if (err.response?.data?.message) {
        errorMessage = err.response.data.message
      } else if (err.message) {
        errorMessage = err.message
      }
      if (errorMessage.includes('Feature code already exists') || errorMessage.includes('CONFLICT')) {
        setError('This feature code already exists. Please use a different code.')
      } else {
        setError(errorMessage)
      }
    } finally {
      setLoading(false)
    }
  }

  const inputCls =
    'w-full rounded-xl border border-slate-200 px-3 py-2 text-sm focus:border-sky-300 focus:outline-none focus:ring-2 focus:ring-sky-100'

  return (
    <CenteredModal open onClose={onClose} maxWidth="max-w-md">
      <div className="rounded-3xl bg-white shadow-2xl overflow-hidden">
        <div className="flex items-start justify-between gap-4 border-b border-slate-100 px-6 py-5">
          <div>
            <p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">Admin workspace</p>
            <h2 className="mt-1 text-2xl font-bold text-slate-950">
              {isEditMode ? 'Edit feature' : 'Create feature'}
            </h2>
          </div>
          <Button label="Close" size="sm" variant="ghost" onClick={onClose} />
        </div>

        <form onSubmit={handleSubmit} className="px-6 py-5 space-y-4 max-h-[calc(90vh-120px)] overflow-y-auto">
          {error && <Alert type="error">{error}</Alert>}

          <Field label="Feature code *" required>
            <input
              className={inputCls}
              type="text"
              value={form.featureCode}
              onChange={(e) => handleInputChange('featureCode', e.target.value.toUpperCase())}
              placeholder="e.g., WIFI_ACCESS"
              disabled={isEditMode}
              maxLength="50"
              pattern="^[A-Z0-9_]+$"
              title="Use uppercase letters, numbers, and underscores only"
            />
            <p className="mt-1 text-xs text-slate-500">
              {isEditMode ? 'Feature code cannot be changed.' : 'Use uppercase letters, numbers, and underscores only.'}
            </p>
          </Field>

          <Field label="Feature name *" required>
            <input
              className={inputCls}
              type="text"
              value={form.featureName}
              onChange={(e) => handleInputChange('featureName', e.target.value)}
              placeholder="e.g., WiFi Access"
              maxLength="100"
            />
            <p className="mt-1 text-xs text-slate-500">{form.featureName.length}/100 characters</p>
          </Field>

          <Field label="Feature description (optional)">
            <textarea
              className={`${inputCls} resize-none`}
              value={form.featureDescription}
              onChange={(e) => handleInputChange('featureDescription', e.target.value)}
              placeholder="Describe this feature..."
              rows="3"
              maxLength="500"
            />
            <p className="mt-1 text-xs text-slate-500">{form.featureDescription.length}/500 characters</p>
          </Field>

          <Field label="Value type *" required>
            <select
              className={inputCls}
              value={form.valueType}
              onChange={(e) => handleInputChange('valueType', e.target.value)}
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

          <div className="flex gap-3 pt-4">
            <Button
              type="submit"
              label={isEditMode ? 'Update feature' : 'Create feature'}
              loading={loading}
              fullWidth
            />
            <Button type="button" label="Cancel" variant="secondary" fullWidth onClick={onClose} />
          </div>
        </form>
      </div>
    </CenteredModal>
  )
}

export default function FeatureMaster() {
  const [features, setFeatures] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')

  const [currentPage, setCurrentPage] = useState(0)
  const [pageSize] = useState(10)
  const [pagination, setPagination] = useState({
    totalElements: 0,
    totalPages: 0,
    currentPage: 0,
    pageSize: 10,
    hasNextPage: false,
    hasPreviousPage: false,
  })

  const [searchTerm, setSearchTerm] = useState('')
  const [isSearching, setIsSearching] = useState(false)

  const [statusFilter, setStatusFilter] = useState('')
  const [typeFilter, setTypeFilter] = useState('')

  const [showModal, setShowModal] = useState(false)
  const [editingFeature, setEditingFeature] = useState(null)

  const [confirmDelete, setConfirmDelete] = useState(null)

  useEffect(() => {
    fetchFeatures(0)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  const fetchFeatures = async (page = 0) => {
    try {
      setLoading(true)
      setError('')
      setSearchTerm('')
      setIsSearching(false)

      const response = await adminFeatureMasterService.getAllFeatures(page, pageSize, 'createdAt,desc')

      if (response.success) {
        setFeatures(response.data || [])
        if (response.pagination) setPagination(response.pagination)
        setCurrentPage(page)
      } else {
        setError(response.message || 'Failed to fetch features.')
      }
    } catch (err) {
      setError(err.response?.data?.message || err.message || 'Failed to fetch features.')
      setFeatures([])
    } finally {
      setLoading(false)
    }
  }

  const handleSearch = async (term) => {
    setSearchTerm(term)
    setCurrentPage(0)

    if (!term.trim()) {
      setIsSearching(false)
      fetchFeatures(0)
      return
    }

    try {
      setLoading(true)
      setError('')
      setIsSearching(true)

      const response = await adminFeatureMasterService.searchFeatures(term.trim(), 0, pageSize)

      if (response.success) {
        setFeatures(response.data || [])
        if (response.pagination) setPagination(response.pagination)
      } else {
        setError(response.message || 'Search failed.')
      }
    } catch (err) {
      setError(err.response?.data?.message || err.message || 'Search failed.')
      setFeatures([])
    } finally {
      setLoading(false)
    }
  }

  const handlePageChange = (newPage) => {
    if (isSearching) {
      handleSearch(searchTerm)
    } else {
      fetchFeatures(newPage)
    }
  }

  const clearFilters = () => {
    setStatusFilter('')
    setTypeFilter('')
    setSearchTerm('')
    setCurrentPage(0)
    fetchFeatures(0)
  }

  const handleCreateClick = () => {
    setEditingFeature(null)
    setShowModal(true)
  }

  const handleEditClick = (feature) => {
    setEditingFeature(feature)
    setShowModal(true)
  }

  const handleModalClose = () => {
    setShowModal(false)
    setEditingFeature(null)
  }

  const handleModalSuccess = () => {
    setSuccess(editingFeature ? 'Feature updated successfully!' : 'Feature created successfully!')
    if (isSearching) {
      handleSearch(searchTerm)
    } else {
      fetchFeatures(currentPage)
    }
  }

  const handleActivate = async (featureMasterId) => {
    try {
      setError('')
      setSuccess('')
      const response = await adminFeatureMasterService.activateFeature(featureMasterId)
      if (response.success) {
        setSuccess('Feature activated successfully!')
        if (isSearching) handleSearch(searchTerm)
        else fetchFeatures(currentPage)
      } else {
        setError(response.message || 'Failed to activate feature.')
      }
    } catch (err) {
      setError(err.response?.data?.message || err.message || 'Failed to activate feature.')
    }
  }

  const handleDeactivate = async (featureMasterId) => {
    try {
      setError('')
      setSuccess('')
      const response = await adminFeatureMasterService.deactivateFeature(featureMasterId)
      if (response.success) {
        setSuccess('Feature deactivated successfully!')
        if (isSearching) handleSearch(searchTerm)
        else fetchFeatures(currentPage)
      } else {
        setError(response.message || 'Failed to deactivate feature.')
      }
    } catch (err) {
      setError(err.response?.data?.message || err.message || 'Failed to deactivate feature.')
    }
  }

  const handleDeleteClick = (featureMasterId, featureCode) => {
    setConfirmDelete({ id: featureMasterId, code: featureCode })
  }

  const handleConfirmDelete = async () => {
    if (!confirmDelete) return
    try {
      setError('')
      setSuccess('')
      const response = await adminFeatureMasterService.deleteFeature(confirmDelete.id)
      if (response.success) {
        setSuccess('Feature deleted successfully!')
        setConfirmDelete(null)
        if (isSearching) handleSearch(searchTerm)
        else fetchFeatures(currentPage)
      } else {
        setError(response.message || 'Failed to delete feature.')
      }
    } catch (err) {
      setError(err.response?.data?.message || err.message || 'Failed to delete feature.')
    }
  }

  const filteredFeatures = features.filter((f) => {
    if (statusFilter === 'active' && !f.isActive) return false
    if (statusFilter === 'inactive' && f.isActive) return false
    if (typeFilter && f.valueType !== typeFilter) return false
    return true
  })

  return (
    <div className="space-y-6">
      <PageHeader eyebrow="Management" title="Feature Master" description="Manage features available in subscription plans." />

      {error && <Alert type="error" onClose={() => setError('')}>{error}</Alert>}
      {success && <Alert type="success" onClose={() => setSuccess('')}>{success}</Alert>}

      <div className="rounded-3xl border border-slate-200 bg-white p-4 shadow-sm">
        <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
          <InputField
            label="Search"
            value={searchTerm}
            onChange={(e) => handleSearch(e.target.value)}
            placeholder="Name or code"
          />
          <SelectField
            label="Status"
            value={statusFilter}
            onChange={(e) => { setStatusFilter(e.target.value); setCurrentPage(0) }}
            placeholder="All statuses"
            options={[
              { value: 'active', label: 'Active' },
              { value: 'inactive', label: 'Inactive' },
            ]}
          />
          <SelectField
            label="Type"
            value={typeFilter}
            onChange={(e) => { setTypeFilter(e.target.value); setCurrentPage(0) }}
            placeholder="All types"
            options={[
              { value: 'BOOLEAN', label: 'Boolean' },
              { value: 'LIMIT', label: 'Limit' },
            ]}
          />
        </div>
        <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3">
          <p className="text-xs text-slate-500">Manage features available for subscription plan configuration.</p>
          <div className="flex gap-2">
            <Button label="Clear filters" size="sm" variant="ghost" onClick={clearFilters} />
            <Button label="Create feature" size="sm" onClick={handleCreateClick} />
          </div>
        </div>
      </div>

      {loading ? (
        <Skeleton className="h-96" />
      ) : filteredFeatures.length === 0 ? (
        <EmptyState title="No features found" description="Adjust the filters or create a new feature." />
      ) : (
        <div className="overflow-x-auto rounded-3xl border border-slate-200 bg-white shadow-sm">
          <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4">
            <p className="font-semibold text-slate-950">
              {pagination.totalElements.toLocaleString('en-IN')} feature{pagination.totalElements === 1 ? '' : 's'}
            </p>
            <p className="text-sm text-slate-500">
              Page {pagination.currentPage + 1} of {Math.max(pagination.totalPages, 1)}
            </p>
          </div>
          <table className="w-full min-w-[700px] text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
              <tr>
                <th className="px-5 py-4 font-semibold">Code</th>
                <th className="px-5 py-4 font-semibold">Name</th>
                <th className="px-5 py-4 font-semibold">Type</th>
                <th className="px-5 py-4 font-semibold">Status</th>
                <th className="px-5 py-4 font-semibold">Created</th>
                <th className="px-5 py-4 text-right font-semibold">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {filteredFeatures.map((feature) => (
                <tr key={feature.featureMasterId} className="hover:bg-slate-50/70">
                  <td className="px-5 py-4">
                    <code className="rounded bg-slate-100 px-2 py-1 text-xs font-mono text-slate-900">
                      {feature.featureCode}
                    </code>
                  </td>
                  <td className="px-5 py-4">
                    <p className="font-semibold text-slate-950">{feature.featureName}</p>
                    {feature.featureDescription && (
                      <p className="text-xs text-slate-500 max-w-xs truncate">{feature.featureDescription}</p>
                    )}
                  </td>
                  <td className="px-5 py-4">
                    <Badge variant={feature.valueType === 'LIMIT' ? 'info' : 'neutral'}>
                      {feature.valueType}
                    </Badge>
                  </td>
                  <td className="px-5 py-4">
                    <Badge variant={feature.isActive ? 'success' : 'danger'}>
                      {feature.isActive ? 'ACTIVE' : 'INACTIVE'}
                    </Badge>
                  </td>
                  <td className="px-5 py-4 text-slate-700">
                    {new Date(feature.createdAt).toLocaleDateString('en-IN')}
                  </td>
                  <td className="px-5 py-4">
                    <div className="flex justify-end gap-2">
                      <Button label="Edit" size="sm" variant="secondary" onClick={() => handleEditClick(feature)} />
                      <Button
                        label={feature.isActive ? 'Deactivate' : 'Activate'}
                        size="sm"
                        variant={feature.isActive ? 'danger' : 'success'}
                        onClick={() =>
                          feature.isActive
                            ? handleDeactivate(feature.featureMasterId)
                            : handleActivate(feature.featureMasterId)
                        }
                      />
                      <Button
                        label="Delete"
                        size="sm"
                        variant="danger"
                        onClick={() => handleDeleteClick(feature.featureMasterId, feature.featureCode)}
                      />
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {pagination.totalPages > 1 && (
        <div className="flex items-center justify-end gap-3">
          <span className="text-sm text-slate-500">
            Page {pagination.currentPage + 1} of {pagination.totalPages}
          </span>
          <Button
            label="Previous"
            size="sm"
            variant="secondary"
            disabled={!pagination.hasPreviousPage}
            onClick={() => handlePageChange(pagination.currentPage - 1)}
          />
          <Button
            label="Next"
            size="sm"
            variant="secondary"
            disabled={!pagination.hasNextPage}
            onClick={() => handlePageChange(pagination.currentPage + 1)}
          />
        </div>
      )}

      {confirmDelete && (
        <CenteredModal open onClose={() => setConfirmDelete(null)} maxWidth="max-w-lg">
          <div className="rounded-3xl bg-white p-6 shadow-2xl">
            <p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">Feature management</p>
            <h2 className="mt-1 text-2xl font-bold text-slate-950">Delete feature?</h2>
            <p className="mt-3 text-sm leading-6 text-slate-600">
              You are about to permanently delete{' '}
              <code className="font-mono text-slate-900">{confirmDelete.code}</code>.
              This action cannot be undone. Make sure this feature is not used by any active subscription plans.
            </p>
            <div className="mt-5 flex justify-end gap-3">
              <Button label="Cancel" variant="secondary" onClick={() => setConfirmDelete(null)} />
              <Button label="Delete" variant="danger" onClick={handleConfirmDelete} />
            </div>
          </div>
        </CenteredModal>
      )}

      {showModal && (
        <FeatureFormModal
          editingFeature={editingFeature}
          onClose={handleModalClose}
          onSuccess={handleModalSuccess}
        />
      )}
    </div>
  )
}
