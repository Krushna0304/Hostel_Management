import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { PageHeader, Button, Alert, EmptyState, Badge, InputField, SelectField } from '../../components/ui'
import adminOwnerService from '../../services/adminOwnerService'
import './Owners.css'

const AdminOwners = () => {
  const navigate = useNavigate()
  const [owners, setOwners] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [successMessage, setSuccessMessage] = useState('')
  const [selectedOwner, setSelectedOwner] = useState(null)
  const [showDetailModal, setShowDetailModal] = useState(false)
  const [showSuspendModal, setShowSuspendModal] = useState(false)
  const [showReactivateModal, setShowReactivateModal] = useState(false)
  const [suspendReason, setSuspendReason] = useState('')
  const [reactivateReason, setReactivateReason] = useState('')
  const [detailLoading, setDetailLoading] = useState(false)
  const [detailError, setDetailError] = useState('')

  // Filter and search state
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState('')
  const [subscriptionFilter, setSubscriptionFilter] = useState('')
  const [sortBy, setSortBy] = useState('created_at')
  const [sortDir, setSortDir] = useState('DESC')
  const [currentPage, setCurrentPage] = useState(0)
  const [pageSize, setPageSize] = useState(10)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)

  // Fetch owners list
  const fetchOwners = async (page = 0) => {
    try {
      setLoading(true)
      setError('')
      const response = await adminOwnerService.listOwners({
        search: search || undefined,
        status: statusFilter || undefined,
        subscriptionTier: subscriptionFilter || undefined,
        page,
        pageSize,
        sortBy,
        sortDir,
      })
      
      console.log('API Response:', response)
      console.log('Response data structure:', response.data)
      
      if (response.data?.data) {
        const data = response.data.data
        console.log('Extracted data:', data)
        // Response has: { owners, totalElements, totalPages, currentPage, pageSize }
        setOwners(data.owners || [])
        setTotalPages(data.totalPages || 0)
        setTotalElements(data.totalElements || 0)
        setCurrentPage(data.currentPage || page)
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load owners')
      console.error('Owners list error:', err)
    } finally {
      setLoading(false)
    }
  }

  // Fetch owner details
  const fetchOwnerDetail = async (ownerId) => {
    try {
      setDetailLoading(true)
      setDetailError('')
      const response = await adminOwnerService.getOwnerDetail(ownerId)
      setSelectedOwner(response.data?.data)
      setShowDetailModal(true)
    } catch (err) {
      setDetailError(err.response?.data?.message || 'Failed to load owner details')
      console.error('Owner detail error:', err)
    } finally {
      setDetailLoading(false)
    }
  }

  // Handle suspend owner
  const handleSuspendOwner = async () => {
    if (!selectedOwner || !suspendReason.trim()) {
      setError('Please provide a reason for suspension')
      return
    }

    try {
      setLoading(true)
      await adminOwnerService.suspendOwner(selectedOwner.userId, suspendReason)
      setSuccessMessage(`Owner "${selectedOwner.displayName}" has been suspended successfully`)
      setShowSuspendModal(false)
      setSuspendReason('')
      fetchOwners(currentPage)
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to suspend owner')
    } finally {
      setLoading(false)
    }
  }

  // Handle reactivate owner
  const handleReactivateOwner = async () => {
    if (!selectedOwner || !reactivateReason.trim()) {
      setError('Please provide a reason for reactivation')
      return
    }

    try {
      setLoading(true)
      await adminOwnerService.reactivateOwner(selectedOwner.userId, reactivateReason)
      setSuccessMessage(`Owner "${selectedOwner.displayName}" has been reactivated successfully`)
      setShowReactivateModal(false)
      setReactivateReason('')
      fetchOwners(currentPage)
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to reactivate owner')
    } finally {
      setLoading(false)
    }
  }

  // Initial load
  useEffect(() => {
    fetchOwners(0)
  }, [search, statusFilter, subscriptionFilter, sortBy, sortDir, pageSize])

  // Clear success message after 5 seconds
  useEffect(() => {
    if (successMessage) {
      const timer = setTimeout(() => setSuccessMessage(''), 5000)
      return () => clearTimeout(timer)
    }
  }, [successMessage])

  const statusOptions = [
    { value: '', label: 'All Statuses' },
    { value: 'ACTIVE', label: 'Active' },
    { value: 'SUSPENDED', label: 'Suspended' },
  ]

  const subscriptionOptions = [
    { value: '', label: 'All Tiers' },
    { value: 'FREE', label: 'Free' },
    { value: 'STANDARD', label: 'Standard' },
    { value: 'PREMIUM', label: 'Premium' },
    { value: 'ENTERPRISE', label: 'Enterprise' },
  ]

  const sortByOptions = [
    { value: 'created_at', label: 'Date Created' },
    { value: 'displayName', label: 'Name' },
    { value: 'username', label: 'Username' },
  ]

  if (loading && owners.length === 0) {
    return (
      <div className="space-y-6">
        <PageHeader title="Owners" subtitle="Manage owner accounts and subscriptions" />
        <div className="space-y-3">
          {[...Array(5)].map((_, i) => (
            <div key={i} className="h-16 bg-slate-200 rounded-lg animate-pulse" />
          ))}
        </div>
      </div>
    )
  }

  return (
    <div className="space-y-6">
      {/* Header */}
      <PageHeader
        title="Owners"
        subtitle="Manage owner accounts and subscriptions"
        action={<Button label="Owner subscriptions" onClick={() => navigate('/admin/owner-subscriptions')} />}
      />

      {/* Messages */}
      {error && <Alert tone="error">{error}</Alert>}
      {successMessage && <Alert tone="success">{successMessage}</Alert>}

      {/* Filters and Search */}
      <div className="bg-white rounded-lg border border-slate-200 p-6 space-y-4">
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-5">
          <InputField
            label="Search"
            placeholder="Name or username"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
          <SelectField
            label="Status"
            options={statusOptions}
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
          />
          <SelectField
            label="Sort By"
            options={sortByOptions}
            value={sortBy}
            onChange={(e) => setSortBy(e.target.value)}
          />
          <SelectField
            label="Order"
            options={[
              { value: 'ASC', label: 'Ascending' },
              { value: 'DESC', label: 'Descending' },
            ]}
            value={sortDir}
            onChange={(e) => setSortDir(e.target.value)}
          />
        </div>
        <div className="flex items-center justify-between">
          <p className="text-sm text-slate-600">
            Showing {owners.length} of {totalElements} owners
          </p>
          <SelectField
            label="Page Size"
            options={[
              { value: '5', label: '5' },
              { value: '10', label: '10' },
              { value: '25', label: '25' },
              { value: '50', label: '50' },
            ]}
            value={pageSize.toString()}
            onChange={(e) => setPageSize(parseInt(e.target.value))}
          />
        </div>
      </div>

      {/* Owners List */}
      {owners.length === 0 ? (
        <EmptyState
          title="No owners found"
          description="Try adjusting your filters or search criteria"
        />
      ) : (
        <div className="space-y-4">
          {/* Table View for Desktop */}
          <div className="hidden md:block overflow-x-auto rounded-lg border border-slate-200">
            <table className="w-full">
              <thead className="bg-slate-50 border-b border-slate-200">
                <tr>
                  <th className="px-6 py-3 text-left text-sm font-semibold text-slate-900">Name</th>
                  <th className="px-6 py-3 text-left text-sm font-semibold text-slate-900">Username</th>
                  <th className="px-6 py-3 text-left text-sm font-semibold text-slate-900">Phone</th>
                  <th className="px-6 py-3 text-left text-sm font-semibold text-slate-900">Status</th>
                  <th className="px-6 py-3 text-left text-sm font-semibold text-slate-900">Joined</th>
                  <th className="px-6 py-3 text-right text-sm font-semibold text-slate-900">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200">
                {owners.map((owner) => (
                  <tr key={owner.userId} className="hover:bg-slate-50">
                    <td className="px-6 py-4 text-sm font-medium text-slate-900">{owner.displayName}</td>
                    <td className="px-6 py-4 text-sm text-slate-600">{owner.username}</td>
                    <td className="px-6 py-4 text-sm text-slate-600">{owner.phoneNumber || 'N/A'}</td>
                    <td className="px-6 py-4">
                      <Badge variant={owner.active ? 'success' : 'danger'}>
                        {owner.active ? 'ACTIVE' : 'SUSPENDED'}
                      </Badge>
                    </td>
                    <td className="px-6 py-4 text-sm text-slate-600">
                      {new Date(owner.createdAt).toLocaleDateString()}
                    </td>
                    <td className="px-6 py-4 text-right">
                      <div className="flex items-center justify-end gap-2">
                        <Button
                          label="View"
                          size="sm"
                          onClick={() => fetchOwnerDetail(owner.userId)}
                        />
                        {owner.active && (
                          <Button
                            label="Suspend"
                            size="sm"
                            tone="danger"
                            onClick={() => {
                              setSelectedOwner(owner)
                              setShowSuspendModal(true)
                            }}
                          />
                        )}
                        {!owner.active && (
                          <Button
                            label="Reactivate"
                            size="sm"
                            tone="success"
                            onClick={() => {
                              setSelectedOwner(owner)
                              setShowReactivateModal(true)
                            }}
                          />
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {/* Card View for Mobile */}
          <div className="md:hidden space-y-4">
            {owners.map((owner) => (
              <div key={owner.userId} className="rounded-lg border border-slate-200 bg-white p-4 space-y-3">
                <div className="flex items-start justify-between">
                  <div>
                    <h3 className="font-semibold text-slate-900">{owner.displayName}</h3>
                    <p className="text-sm text-slate-600">{owner.username}</p>
                  </div>
                  <Badge variant={owner.active ? 'success' : 'danger'}>
                    {owner.active ? 'ACTIVE' : 'SUSPENDED'}
                  </Badge>
                </div>
                <div className="grid grid-cols-2 gap-2 text-sm">
                  <div>
                    <p className="text-slate-600">Phone</p>
                    <p className="font-medium text-slate-900">{owner.phoneNumber || 'N/A'}</p>
                  </div>
                  <div>
                    <p className="text-slate-600">Joined</p>
                    <p className="font-medium text-slate-900">
                      {new Date(owner.createdAt).toLocaleDateString()}
                    </p>
                  </div>
                </div>
                <div className="flex gap-2">
                  <Button
                    label="View"
                    size="sm"
                    onClick={() => fetchOwnerDetail(owner.userId)}
                  />
                  {owner.active && (
                    <Button
                      label="Suspend"
                      size="sm"
                      tone="danger"
                      onClick={() => {
                        setSelectedOwner(owner)
                        setShowSuspendModal(true)
                      }}
                    />
                  )}
                  {!owner.active && (
                    <Button
                      label="Reactivate"
                      size="sm"
                      tone="success"
                      onClick={() => {
                        setSelectedOwner(owner)
                        setShowReactivateModal(true)
                      }}
                    />
                  )}
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Pagination */}
      {totalPages > 1 && (
        <div className="flex items-center justify-center gap-2">
          <Button
            label="Previous"
            onClick={() => fetchOwners(currentPage - 1)}
            disabled={currentPage === 0}
          />
          <span className="text-sm text-slate-600">
            Page {currentPage + 1} of {totalPages}
          </span>
          <Button
            label="Next"
            onClick={() => fetchOwners(currentPage + 1)}
            disabled={currentPage >= totalPages - 1}
          />
        </div>
      )}

      {/* Owner Detail Modal */}
      {showDetailModal && selectedOwner && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black bg-opacity-50">
          <div className="w-full max-w-2xl rounded-lg bg-white p-6 space-y-6 max-h-[90vh] overflow-y-auto">
            <div className="flex items-start justify-between">
              <div>
                <h2 className="text-2xl font-bold text-slate-900">{selectedOwner.displayName}</h2>
                <p className="text-slate-600">@{selectedOwner.username}</p>
              </div>
              <button
                onClick={() => {
                  setShowDetailModal(false)
                  setSelectedOwner(null)
                }}
                className="text-2xl text-slate-400 hover:text-slate-600"
              >
                ✕
              </button>
            </div>

            {detailError && <Alert tone="error">{detailError}</Alert>}

            {detailLoading ? (
              <div className="space-y-3">
                {[...Array(5)].map((_, i) => (
                  <div key={i} className="h-12 bg-slate-200 rounded-lg animate-pulse" />
                ))}
              </div>
            ) : (
              <>
                {/* Basic Info */}
                <section className="space-y-4 border-t border-slate-200 pt-6">
                  <h3 className="font-semibold text-slate-900">Basic Information</h3>
                  <div className="grid gap-4 md:grid-cols-2">
                    <div>
                      <p className="text-sm text-slate-600">Username</p>
                      <p className="font-medium text-slate-900">{selectedOwner.username}</p>
                    </div>
                    <div>
                      <p className="text-sm text-slate-600">Phone</p>
                      <p className="font-medium text-slate-900">{selectedOwner.phoneNumber || 'N/A'}</p>
                    </div>
                    <div>
                      <p className="text-sm text-slate-600">Status</p>
                      <Badge variant={selectedOwner.active ? 'success' : 'danger'}>
                        {selectedOwner.active ? 'ACTIVE' : 'SUSPENDED'}
                      </Badge>
                    </div>
                    <div>
                      <p className="text-sm text-slate-600">Joined</p>
                      <p className="font-medium text-slate-900">
                        {new Date(selectedOwner.createdAt).toLocaleDateString()}
                      </p>
                    </div>
                  </div>
                </section>

                {/* Suspension Info */}
                {selectedOwner.suspendedAt && (
                  <section className="space-y-4 border-t border-slate-200 pt-6">
                    <h3 className="font-semibold text-slate-900">Suspension Details</h3>
                    <div className="grid gap-4 md:grid-cols-2">
                      <div>
                        <p className="text-sm text-slate-600">Suspended At</p>
                        <p className="font-medium text-slate-900">
                          {new Date(selectedOwner.suspendedAt).toLocaleString()}
                        </p>
                      </div>
                      <div>
                        <p className="text-sm text-slate-600">Reason</p>
                        <p className="font-medium text-slate-900">
                          {selectedOwner.suspensionReason || 'No reason provided'}
                        </p>
                      </div>
                    </div>
                  </section>
                )}

                {/* Actions */}
                <div className="flex gap-3 border-t border-slate-200 pt-6">
                  <Button
                    label="Subscription history"
                    variant="secondary"
                    onClick={() => navigate(`/admin/subscription-activity?ownerId=${selectedOwner.userId}`)}
                  />
                  {selectedOwner.active && (
                    <Button
                      label="Suspend Owner"
                      tone="danger"
                      onClick={() => {
                        setShowDetailModal(false)
                        setShowSuspendModal(true)
                      }}
                    />
                  )}
                  {!selectedOwner.active && (
                    <Button
                      label="Reactivate Owner"
                      tone="success"
                      onClick={() => {
                        setShowDetailModal(false)
                        setShowReactivateModal(true)
                      }}
                    />
                  )}
                  <Button
                    label="Close"
                    onClick={() => {
                      setShowDetailModal(false)
                      setSelectedOwner(null)
                    }}
                  />
                </div>
              </>
            )}
          </div>
        </div>
      )}

      {/* Suspend Modal */}
      {showSuspendModal && selectedOwner && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black bg-opacity-50">
          <div className="w-full max-w-md rounded-lg bg-white p-6 space-y-4">
            <h2 className="text-xl font-bold text-slate-900">Suspend Owner</h2>
            <p className="text-slate-600">
              Are you sure you want to suspend <strong>{selectedOwner.displayName}</strong>?
            </p>
            <InputField
              label="Reason for Suspension"
              placeholder="Enter reason..."
              value={suspendReason}
              onChange={(e) => setSuspendReason(e.target.value)}
            />
            <div className="flex gap-3 border-t border-slate-200 pt-4">
              <Button
                label="Suspend"
                tone="danger"
                onClick={handleSuspendOwner}
                disabled={!suspendReason.trim()}
              />
              <Button
                label="Cancel"
                onClick={() => {
                  setShowSuspendModal(false)
                  setSuspendReason('')
                }}
              />
            </div>
          </div>
        </div>
      )}

      {/* Reactivate Modal */}
      {showReactivateModal && selectedOwner && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black bg-opacity-50">
          <div className="w-full max-w-md rounded-lg bg-white p-6 space-y-4">
            <h2 className="text-xl font-bold text-slate-900">Reactivate Owner</h2>
            <p className="text-slate-600">
              Are you sure you want to reactivate <strong>{selectedOwner.displayName}</strong>?
            </p>
            <InputField
              label="Reason for Reactivation"
              placeholder="Enter reason..."
              value={reactivateReason}
              onChange={(e) => setReactivateReason(e.target.value)}
            />
            <div className="flex gap-3 border-t border-slate-200 pt-4">
              <Button
                label="Reactivate"
                tone="success"
                onClick={handleReactivateOwner}
                disabled={!reactivateReason.trim()}
              />
              <Button
                label="Cancel"
                onClick={() => {
                  setShowReactivateModal(false)
                  setReactivateReason('')
                }}
              />
            </div>
          </div>
        </div>
      )}
    </div>
  )
}

export default AdminOwners
