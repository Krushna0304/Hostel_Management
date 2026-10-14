import { useState, useEffect } from 'react'
import { Alert, Button } from '../../components/ui'
import FeatureMasterTable from '../../components/Admin/FeatureMasterTable'
import CreateEditFeatureModal from '../../components/Admin/CreateEditFeatureModal'
import adminFeatureMasterService from '../../services/adminFeatureMasterService'

/**
 * Feature Master Admin Page
 * Main dashboard for managing features with list, search, create, edit, activate, deactivate, and delete operations
 */
export default function FeatureMaster() {
  // State management
  const [features, setFeatures] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')

  // Pagination state
  const [currentPage, setCurrentPage] = useState(0)
  const [pageSize, setPageSize] = useState(10)
  const [pagination, setPagination] = useState({
    totalElements: 0,
    totalPages: 0,
    currentPage: 0,
    pageSize: 10,
    hasNextPage: false,
    hasPreviousPage: false
  })

  // Search state
  const [searchTerm, setSearchTerm] = useState('')
  const [isSearching, setIsSearching] = useState(false)

  // Modal state
  const [showModal, setShowModal] = useState(false)
  const [editingFeature, setEditingFeature] = useState(null)

  // Confirmation state
  const [confirmDelete, setConfirmDelete] = useState(null)

  // Initial load - fetch all features
  useEffect(() => {
    fetchFeatures(0)
  }, [])

  /**
   * Fetch all features with pagination
   */
  const fetchFeatures = async (page = 0) => {
    try {
      setLoading(true)
      setError('')
      setSuccess('')
      setSearchTerm('')
      setIsSearching(false)

      const response = await adminFeatureMasterService.getAllFeatures(
        page,
        pageSize,
        'createdAt,desc'
      )

      if (response.success) {
        setFeatures(response.data || [])
        if (response.pagination) {
          setPagination(response.pagination)
        }
        setCurrentPage(page)
      } else {
        setError(response.message || 'Failed to fetch features.')
      }
    } catch (err) {
      const errorMessage =
        err.response?.data?.message || err.message || 'Failed to fetch features.'
      setError(errorMessage)
      setFeatures([])
    } finally {
      setLoading(false)
    }
  }

  /**
   * Search features by name or code
   */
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
      setSuccess('')
      setIsSearching(true)

      const response = await adminFeatureMasterService.searchFeatures(
        term.trim(),
        0,
        pageSize
      )

      if (response.success) {
        setFeatures(response.data || [])
        if (response.pagination) {
          setPagination(response.pagination)
        }
      } else {
        setError(response.message || 'Search failed.')
      }
    } catch (err) {
      const errorMessage =
        err.response?.data?.message || err.message || 'Search failed.'
      setError(errorMessage)
      setFeatures([])
    } finally {
      setLoading(false)
    }
  }

  /**
   * Handle page change in pagination
   */
  const handlePageChange = (newPage) => {
    if (isSearching) {
      handleSearch(searchTerm)
    } else {
      fetchFeatures(newPage)
    }
  }

  /**
   * Open create feature modal
   */
  const handleCreateClick = () => {
    setEditingFeature(null)
    setShowModal(true)
  }

  /**
   * Open edit feature modal
   */
  const handleEditClick = (feature) => {
    setEditingFeature(feature)
    setShowModal(true)
  }

  /**
   * Close modal and refresh if needed
   */
  const handleModalClose = () => {
    setShowModal(false)
    setEditingFeature(null)
  }

  /**
   * Handle successful feature creation/update
   */
  const handleModalSuccess = () => {
    setSuccess(
      editingFeature
        ? 'Feature updated successfully!'
        : 'Feature created successfully!'
    )
    // Refresh features list
    if (isSearching) {
      handleSearch(searchTerm)
    } else {
      fetchFeatures(currentPage)
    }
  }

  /**
   * Activate a feature
   */
  const handleActivate = async (featureMasterId) => {
    try {
      setError('')
      setSuccess('')

      const response = await adminFeatureMasterService.activateFeature(featureMasterId)

      if (response.success) {
        setSuccess('Feature activated successfully!')
        // Refresh features list
        if (isSearching) {
          handleSearch(searchTerm)
        } else {
          fetchFeatures(currentPage)
        }
      } else {
        setError(response.message || 'Failed to activate feature.')
      }
    } catch (err) {
      const errorMessage =
        err.response?.data?.message || err.message || 'Failed to activate feature.'
      setError(errorMessage)
    }
  }

  /**
   * Deactivate a feature
   */
  const handleDeactivate = async (featureMasterId) => {
    try {
      setError('')
      setSuccess('')

      const response = await adminFeatureMasterService.deactivateFeature(featureMasterId)

      if (response.success) {
        setSuccess('Feature deactivated successfully!')
        // Refresh features list
        if (isSearching) {
          handleSearch(searchTerm)
        } else {
          fetchFeatures(currentPage)
        }
      } else {
        setError(response.message || 'Failed to deactivate feature.')
      }
    } catch (err) {
      const errorMessage =
        err.response?.data?.message || err.message || 'Failed to deactivate feature.'
      setError(errorMessage)
    }
  }

  /**
   * Delete a feature (with confirmation)
   */
  const handleDeleteClick = (featureMasterId, featureCode) => {
    setConfirmDelete({
      id: featureMasterId,
      code: featureCode
    })
  }

  /**
   * Confirm and execute deletion
   */
  const handleConfirmDelete = async () => {
    if (!confirmDelete) return

    try {
      setError('')
      setSuccess('')

      const response = await adminFeatureMasterService.deleteFeature(confirmDelete.id)

      if (response.success) {
        setSuccess('Feature deleted successfully!')
        setConfirmDelete(null)
        // Refresh features list
        if (isSearching) {
          handleSearch(searchTerm)
        } else {
          fetchFeatures(currentPage)
        }
      } else {
        setError(response.message || 'Failed to delete feature.')
      }
    } catch (err) {
      const errorMessage =
        err.response?.data?.message || err.message || 'Failed to delete feature.'
      setError(errorMessage)
    }
  }

  return (
    <div className="min-h-screen bg-slate-50">
      {/* Header */}
      <div className="border-b border-slate-200 bg-white">
        <div className="px-6 py-8">
          <div className="mb-4">
            <p className="text-xs font-semibold uppercase tracking-[0.2em] text-sky-600">
              Management
            </p>
            <h1 className="text-3xl font-bold text-slate-950">Feature Master</h1>
            <p className="mt-1 text-sm text-slate-600">
              Manage features available in subscription plans
            </p>
          </div>
        </div>
      </div>

      {/* Content */}
      <div className="px-6 py-8">
        {/* Alerts */}
        {error && (
          <div className="mb-6">
            <Alert
              tone="error"
              onClose={() => setError('')}
            >
              {error}
            </Alert>
          </div>
        )}

        {success && (
          <div className="mb-6">
            <Alert
              tone="success"
              onClose={() => setSuccess('')}
            >
              {success}
            </Alert>
          </div>
        )}

        {/* Search and Create Bar */}
        <div className="mb-6 flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex-1">
            <div className="relative">
              <span className="absolute left-3 top-1/2 -translate-y-1/2 text-slate-400">🔍</span>
              <input
                type="text"
                placeholder="Search features by name or code..."
                value={searchTerm}
                onChange={e => handleSearch(e.target.value)}
                className="w-full rounded-xl border border-slate-200 bg-white py-2 pl-10 pr-4 text-sm focus:border-sky-300 focus:outline-none focus:ring-2 focus:ring-sky-100"
              />
            </div>
          </div>
          <Button
            label="Create Feature"
            onClick={handleCreateClick}
            className="whitespace-nowrap"
          />
        </div>

        {/* Table */}
        <div className="mb-6">
          <FeatureMasterTable
            features={features}
            loading={loading}
            pagination={pagination}
            onEdit={handleEditClick}
            onDelete={handleDeleteClick}
            onActivate={handleActivate}
            onDeactivate={handleDeactivate}
            onPageChange={handlePageChange}
          />
        </div>

        {/* Delete Confirmation Modal */}
        {confirmDelete && (
          <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 px-4">
            <div className="rounded-3xl bg-white p-6 shadow-2xl max-w-sm w-full">
              <div className="mb-4">
                <h3 className="text-lg font-bold text-slate-950">Delete feature?</h3>
                <p className="mt-1 text-sm text-slate-600">
                  You are about to delete the feature <code className="font-mono text-slate-900">{confirmDelete.code}</code>.
                </p>
                <p className="mt-2 text-sm text-slate-600">
                  This action cannot be undone. Make sure this feature is not in use by any active subscriptions.
                </p>
              </div>
              <div className="flex gap-3">
                <Button
                  label="Delete"
                  variant="error"
                  onClick={handleConfirmDelete}
                  fullWidth
                />
                <Button
                  label="Cancel"
                  variant="secondary"
                  onClick={() => setConfirmDelete(null)}
                  fullWidth
                />
              </div>
            </div>
          </div>
        )}
      </div>

      {/* Create/Edit Modal */}
      <CreateEditFeatureModal
        isOpen={showModal}
        editingFeature={editingFeature}
        onClose={handleModalClose}
        onSuccess={handleModalSuccess}
      />
    </div>
  )
}
