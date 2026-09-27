import { useEffect, useState } from 'react'
import { PageHeader, Button, Alert, EmptyState, Badge, InputField, SelectField } from '../../components/ui'
import adminHostelService from '../../services/adminHostelService'
import './Hostels.css'

const AdminHostels = () => {
  const [hostels, setHostels] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [successMessage, setSuccessMessage] = useState('')
  const [selectedHostel, setSelectedHostel] = useState(null)
  const [showDetailModal, setShowDetailModal] = useState(false)
  const [showApproveModal, setShowApproveModal] = useState(false)
  const [showSuspendModal, setShowSuspendModal] = useState(false)
  const [showReactivateModal, setShowReactivateModal] = useState(false)
  const [suspendReason, setSuspendReason] = useState('')
  const [reactivateReason, setReactivateReason] = useState('')
  const [detailLoading, setDetailLoading] = useState(false)
  const [detailError, setDetailError] = useState('')

  // Filter and search state
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState('ACTIVE')
  const [sortBy, setSortBy] = useState('created_at')
  const [sortDir, setSortDir] = useState('DESC')
  const [currentPage, setCurrentPage] = useState(0)
  const [pageSize, setPageSize] = useState(10)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)

  // Fetch hostels list
  const fetchHostels = async (page = 0) => {
    try {
      setLoading(true)
      setError('')
      
      let response
      if (statusFilter && statusFilter !== '') {
        response = await adminHostelService.getHostelsByStatus(statusFilter, {
          search: search || undefined,
          page,
          pageSize,
          sortBy,
          sortDir,
        })
      } else {
        response = await adminHostelService.listHostels({
          search: search || undefined,
          page,
          pageSize,
          sortBy,
          sortDir,
        })
      }
      
      if (response.data?.data) {
        const data = response.data.data
        setHostels(data.hostels || [])
        setTotalPages(data.totalPages || 0)
        setTotalElements(data.totalElements || 0)
        setCurrentPage(data.currentPage || page)
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load hostels')
      console.error('Hostels list error:', err)
    } finally {
      setLoading(false)
    }
  }

  // Fetch hostel details
  const fetchHostelDetail = async (hostelId) => {
    try {
      setDetailLoading(true)
      setDetailError('')
      const response = await adminHostelService.getHostelDetail(hostelId)
      setSelectedHostel(response.data?.data)
      setShowDetailModal(true)
    } catch (err) {
      setDetailError(err.response?.data?.message || 'Failed to load hostel details')
      console.error('Hostel detail error:', err)
    } finally {
      setDetailLoading(false)
    }
  }

  // Handle approve hostel
  const handleApproveHostel = async () => {
    if (!selectedHostel) return

    try {
      setLoading(true)
      await adminHostelService.approveHostel(selectedHostel.hostelId, '')
      setSuccessMessage(`Hostel "${selectedHostel.hostelName}" has been approved successfully`)
      setShowApproveModal(false)
      fetchHostels(currentPage)
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to approve hostel')
    } finally {
      setLoading(false)
    }
  }

  // Handle suspend hostel
  const handleSuspendHostel = async () => {
    if (!selectedHostel || !suspendReason.trim()) {
      setError('Please provide a reason for suspension')
      return
    }

    try {
      setLoading(true)
      await adminHostelService.suspendHostel(selectedHostel.hostelId, suspendReason)
      setSuccessMessage(`Hostel "${selectedHostel.hostelName}" has been suspended successfully`)
      setShowSuspendModal(false)
      setSuspendReason('')
      fetchHostels(currentPage)
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to suspend hostel')
    } finally {
      setLoading(false)
    }
  }

  // Handle reactivate hostel
  const handleReactivateHostel = async () => {
    if (!selectedHostel || !reactivateReason.trim()) {
      setError('Please provide a reason for reactivation')
      return
    }

    try {
      setLoading(true)
      await adminHostelService.reactivateHostel(selectedHostel.hostelId, reactivateReason)
      setSuccessMessage(`Hostel "${selectedHostel.hostelName}" has been reactivated successfully`)
      setShowReactivateModal(false)
      setReactivateReason('')
      fetchHostels(currentPage)
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to reactivate hostel')
    } finally {
      setLoading(false)
    }
  }

  // Initial load and updates
  useEffect(() => {
    fetchHostels(0)
  }, [search, statusFilter, sortBy, sortDir, pageSize])

  // Clear success message after 5 seconds
  useEffect(() => {
    if (successMessage) {
      const timer = setTimeout(() => setSuccessMessage(''), 5000)
      return () => clearTimeout(timer)
    }
  }, [successMessage])

  const statusOptions = [
    { value: 'ACTIVE', label: 'Active' },
    { value: 'SUSPENDED', label: 'Suspended' },
    { value: 'PENDING_APPROVAL', label: 'Pending Approval' },
  ]

  const sortByOptions = [
    { value: 'created_at', label: 'Date Created' },
    { value: 'name', label: 'Hostel Name' },
    { value: 'occupancy_rate', label: 'Occupancy Rate' },
  ]

  if (loading && hostels.length === 0) {
    return (
      <div className="space-y-6">
        <PageHeader title="Hostels" subtitle="Monitor all hostels across the platform" />
        <div className="space-y-3">
          {[...Array(5)].map((_, i) => (
            <div key={i} className="h-16 bg-slate-200 rounded-lg animate-pulse" />
          ))}
        </div>
      </div>
    )
  }

  const getStatusBadgeVariant = (status) => {
    return status === 'ACTIVE' ? 'success' : status === 'SUSPENDED' ? 'danger' : 'warning'
  }

  const getStatusDisplay = (status) => {
    return status === 'ACTIVE' ? 'ACTIVE' : status === 'SUSPENDED' ? 'SUSPENDED' : 'PENDING APPROVAL'
  }

  return (
    <div className="space-y-6">
      {/* Header */}
      <PageHeader
        title="Hostels"
        subtitle="Monitor all hostels across the platform"
      />

      {/* Messages */}
      {error && <Alert tone="error">{error}</Alert>}
      {successMessage && <Alert tone="success">{successMessage}</Alert>}

      {/* Filters and Search */}
      <div className="bg-white rounded-lg border border-slate-200 p-6 space-y-4">
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-5">
          <InputField
            label="Search"
            placeholder="Hostel name or owner"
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
            Showing {hostels.length} of {totalElements} hostels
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

      {/* Hostels List */}
      {hostels.length === 0 ? (
        <EmptyState
          title="No hostels found"
          description="Try adjusting your filters or search criteria"
        />
      ) : (
        <div className="space-y-4">
          {/* Table View for Desktop */}
          <div className="hidden md:block overflow-x-auto rounded-lg border border-slate-200">
            <table className="w-full">
              <thead className="bg-slate-50 border-b border-slate-200">
                <tr>
                  <th className="px-6 py-3 text-left text-sm font-semibold text-slate-900">Hostel Name</th>
                  <th className="px-6 py-3 text-left text-sm font-semibold text-slate-900">Owner</th>
                  <th className="px-6 py-3 text-left text-sm font-semibold text-slate-900">Rooms/Beds</th>
                  <th className="px-6 py-3 text-left text-sm font-semibold text-slate-900">Occupancy</th>
                  <th className="px-6 py-3 text-left text-sm font-semibold text-slate-900">Tenants</th>
                  <th className="px-6 py-3 text-left text-sm font-semibold text-slate-900">Status</th>
                  <th className="px-6 py-3 text-left text-sm font-semibold text-slate-900">Created</th>
                  <th className="px-6 py-3 text-right text-sm font-semibold text-slate-900">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200">
                {hostels.map((hostel) => (
                  <tr key={hostel.hostelId} className="hover:bg-slate-50">
                    <td className="px-6 py-4 text-sm font-medium text-slate-900">{hostel.hostelName}</td>
                    <td className="px-6 py-4 text-sm text-slate-600">{hostel.ownerName}</td>
                    <td className="px-6 py-4 text-sm text-slate-600">
                      {hostel.occupiedRooms}/{hostel.totalRooms} rooms • {hostel.occupiedBeds}/{hostel.totalBeds} beds
                    </td>
                    <td className="px-6 py-4 text-sm text-slate-600">
                      {hostel.occupancyRate ? hostel.occupancyRate.toFixed(1) : 0}%
                    </td>
                    <td className="px-6 py-4 text-sm text-slate-600">{hostel.activeTenants}</td>
                    <td className="px-6 py-4">
                      <Badge variant={getStatusBadgeVariant(hostel.status)}>
                        {getStatusDisplay(hostel.status)}
                      </Badge>
                    </td>
                    <td className="px-6 py-4 text-sm text-slate-600">
                      {new Date(hostel.createdAt).toLocaleDateString()}
                    </td>
                    <td className="px-6 py-4 text-right">
                      <div className="flex items-center justify-end gap-2">
                        <Button
                          label="View"
                          size="sm"
                          onClick={() => fetchHostelDetail(hostel.hostelId)}
                        />
                        {hostel.status === 'ACTIVE' && (
                          <Button
                            label="Suspend"
                            size="sm"
                            tone="danger"
                            onClick={() => {
                              setSelectedHostel(hostel)
                              setShowSuspendModal(true)
                            }}
                          />
                        )}
                        {hostel.status === 'SUSPENDED' && (
                          <Button
                            label="Reactivate"
                            size="sm"
                            tone="success"
                            onClick={() => {
                              setSelectedHostel(hostel)
                              setShowReactivateModal(true)
                            }}
                          />
                        )}
                        {hostel.status === 'PENDING_APPROVAL' && (
                          <Button
                            label="Approve"
                            size="sm"
                            tone="success"
                            onClick={() => {
                              setSelectedHostel(hostel)
                              setShowApproveModal(true)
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
            {hostels.map((hostel) => (
              <div key={hostel.hostelId} className="rounded-lg border border-slate-200 bg-white p-4 space-y-3">
                <div className="flex items-start justify-between">
                  <div>
                    <h3 className="font-semibold text-slate-900">{hostel.hostelName}</h3>
                    <p className="text-sm text-slate-600">{hostel.ownerName}</p>
                  </div>
                  <Badge variant={getStatusBadgeVariant(hostel.status)}>
                    {getStatusDisplay(hostel.status)}
                  </Badge>
                </div>
                <div className="grid grid-cols-2 gap-2 text-sm">
                  <div>
                    <p className="text-slate-600">Rooms/Beds</p>
                    <p className="font-medium text-slate-900">
                      {hostel.occupiedRooms}/{hostel.totalRooms} • {hostel.occupiedBeds}/{hostel.totalBeds}
                    </p>
                  </div>
                  <div>
                    <p className="text-slate-600">Occupancy</p>
                    <p className="font-medium text-slate-900">{hostel.occupancyRate ? hostel.occupancyRate.toFixed(1) : 0}%</p>
                  </div>
                  <div>
                    <p className="text-slate-600">Tenants</p>
                    <p className="font-medium text-slate-900">{hostel.activeTenants}</p>
                  </div>
                  <div>
                    <p className="text-slate-600">Created</p>
                    <p className="font-medium text-slate-900">
                      {new Date(hostel.createdAt).toLocaleDateString()}
                    </p>
                  </div>
                </div>
                <div className="flex gap-2">
                  <Button
                    label="View"
                    size="sm"
                    onClick={() => fetchHostelDetail(hostel.hostelId)}
                  />
                  {hostel.status === 'ACTIVE' && (
                    <Button
                      label="Suspend"
                      size="sm"
                      tone="danger"
                      onClick={() => {
                        setSelectedHostel(hostel)
                        setShowSuspendModal(true)
                      }}
                    />
                  )}
                  {hostel.status === 'SUSPENDED' && (
                    <Button
                      label="Reactivate"
                      size="sm"
                      tone="success"
                      onClick={() => {
                        setSelectedHostel(hostel)
                        setShowReactivateModal(true)
                      }}
                    />
                  )}
                  {hostel.status === 'PENDING_APPROVAL' && (
                    <Button
                      label="Approve"
                      size="sm"
                      tone="success"
                      onClick={() => {
                        setSelectedHostel(hostel)
                        setShowApproveModal(true)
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
            onClick={() => fetchHostels(currentPage - 1)}
            disabled={currentPage === 0}
          />
          <span className="text-sm text-slate-600">
            Page {currentPage + 1} of {totalPages}
          </span>
          <Button
            label="Next"
            onClick={() => fetchHostels(currentPage + 1)}
            disabled={currentPage >= totalPages - 1}
          />
        </div>
      )}

      {/* Hostel Detail Modal */}
      {showDetailModal && selectedHostel && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black bg-opacity-50">
          <div className="w-full max-w-4xl rounded-lg bg-white p-6 space-y-6 max-h-[90vh] overflow-y-auto">
            <div className="flex items-start justify-between">
              <div>
                <h2 className="text-2xl font-bold text-slate-900">{selectedHostel.hostelName}</h2>
                <p className="text-slate-600">{selectedHostel.hostelAddress}</p>
              </div>
              <button
                onClick={() => {
                  setShowDetailModal(false)
                  setSelectedHostel(null)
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
                      <p className="text-sm text-slate-600">Owner</p>
                      <p className="font-medium text-slate-900">{selectedHostel.ownerName}</p>
                      <p className="text-sm text-slate-600">{selectedHostel.ownerPhoneNumber}</p>
                    </div>
                    <div>
                      <p className="text-sm text-slate-600">Status</p>
                      <Badge variant={getStatusBadgeVariant(selectedHostel.status)}>
                        {getStatusDisplay(selectedHostel.status)}
                      </Badge>
                    </div>
                    <div>
                      <p className="text-sm text-slate-600">Created</p>
                      <p className="font-medium text-slate-900">
                        {new Date(selectedHostel.createdAt).toLocaleString()}
                      </p>
                    </div>
                  </div>
                </section>

                {/* Occupancy Stats */}
                <section className="space-y-4 border-t border-slate-200 pt-6">
                  <h3 className="font-semibold text-slate-900">Occupancy Statistics</h3>
                  <div className="grid gap-4 md:grid-cols-4">
                    <div className="bg-blue-50 rounded-lg p-4">
                      <p className="text-sm text-slate-600">Rooms</p>
                      <p className="text-2xl font-bold text-blue-600">
                        {selectedHostel.occupiedRooms}/{selectedHostel.totalRooms}
                      </p>
                      <p className="text-xs text-slate-600">
                        {selectedHostel.occupancyRate ? selectedHostel.occupancyRate.toFixed(1) : 0}%
                      </p>
                    </div>
                    <div className="bg-green-50 rounded-lg p-4">
                      <p className="text-sm text-slate-600">Beds</p>
                      <p className="text-2xl font-bold text-green-600">
                        {selectedHostel.occupiedBeds}/{selectedHostel.totalBeds}
                      </p>
                    </div>
                    <div className="bg-purple-50 rounded-lg p-4">
                      <p className="text-sm text-slate-600">Active Tenants</p>
                      <p className="text-2xl font-bold text-purple-600">{selectedHostel.activeTenants}</p>
                    </div>
                    <div className="bg-orange-50 rounded-lg p-4">
                      <p className="text-sm text-slate-600">Agreements</p>
                      <p className="text-2xl font-bold text-orange-600">{selectedHostel.activeAgreements}</p>
                    </div>
                  </div>
                </section>

                {/* Rooms List */}
                {selectedHostel.rooms && selectedHostel.rooms.length > 0 && (
                  <section className="space-y-4 border-t border-slate-200 pt-6">
                    <h3 className="font-semibold text-slate-900">Rooms ({selectedHostel.rooms.length})</h3>
                    <div className="grid gap-2 md:grid-cols-2">
                      {selectedHostel.rooms.map((room) => (
                        <div key={room.roomId} className="flex items-center justify-between rounded-lg border border-slate-200 p-3">
                          <div>
                            <p className="font-medium text-slate-900">Room {room.roomNumber}</p>
                            <p className="text-xs text-slate-600">
                              Floor {room.floor} • {room.roomType || 'N/A'}
                            </p>
                          </div>
                          <div className="text-right">
                            <p className="font-medium text-slate-900">{room.occupiedBeds}/{room.totalBeds}</p>
                            <p className="text-xs text-slate-600">beds</p>
                          </div>
                        </div>
                      ))}
                    </div>
                  </section>
                )}

                {/* Tenants List */}
                {selectedHostel.tenants && selectedHostel.tenants.length > 0 && (
                  <section className="space-y-4 border-t border-slate-200 pt-6">
                    <h3 className="font-semibold text-slate-900">Active Tenants ({selectedHostel.tenants.length})</h3>
                    <div className="space-y-2">
                      {selectedHostel.tenants.map((tenant) => (
                        <div key={tenant.tenantId} className="flex items-center justify-between rounded-lg border border-slate-200 p-3">
                          <div>
                            <p className="font-medium text-slate-900">{tenant.tenantName}</p>
                            <p className="text-xs text-slate-600">
                              Room {tenant.roomNumber} • Check-in: {new Date(tenant.checkInDate).toLocaleDateString()}
                            </p>
                          </div>
                          <Badge variant="success">{tenant.status}</Badge>
                        </div>
                      ))}
                    </div>
                  </section>
                )}

                {/* Suspension Info */}
                {selectedHostel.isSuspended && selectedHostel.suspendedAt && (
                  <section className="space-y-4 border-t border-slate-200 pt-6">
                    <h3 className="font-semibold text-slate-900">Suspension Details</h3>
                    <div className="grid gap-4 md:grid-cols-2">
                      <div>
                        <p className="text-sm text-slate-600">Suspended At</p>
                        <p className="font-medium text-slate-900">
                          {new Date(selectedHostel.suspendedAt).toLocaleString()}
                        </p>
                      </div>
                      <div>
                        <p className="text-sm text-slate-600">Reason</p>
                        <p className="font-medium text-slate-900">
                          {selectedHostel.suspensionReason || 'No reason provided'}
                        </p>
                      </div>
                    </div>
                  </section>
                )}

                {/* Actions */}
                <div className="flex gap-3 border-t border-slate-200 pt-6">
                  {selectedHostel.status === 'ACTIVE' && (
                    <Button
                      label="Suspend Hostel"
                      tone="danger"
                      onClick={() => {
                        setShowDetailModal(false)
                        setShowSuspendModal(true)
                      }}
                    />
                  )}
                  {selectedHostel.status === 'SUSPENDED' && (
                    <Button
                      label="Reactivate Hostel"
                      tone="success"
                      onClick={() => {
                        setShowDetailModal(false)
                        setShowReactivateModal(true)
                      }}
                    />
                  )}
                  {selectedHostel.status === 'PENDING_APPROVAL' && (
                    <Button
                      label="Approve Hostel"
                      tone="success"
                      onClick={() => {
                        setShowDetailModal(false)
                        setShowApproveModal(true)
                      }}
                    />
                  )}
                  <Button
                    label="Close"
                    onClick={() => {
                      setShowDetailModal(false)
                      setSelectedHostel(null)
                    }}
                  />
                </div>
              </>
            )}
          </div>
        </div>
      )}

      {/* Approve Modal */}
      {showApproveModal && selectedHostel && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black bg-opacity-50">
          <div className="w-full max-w-md rounded-lg bg-white p-6 space-y-4">
            <h2 className="text-xl font-bold text-slate-900">Approve Hostel</h2>
            <p className="text-slate-600">
              Are you sure you want to approve <strong>{selectedHostel.hostelName}</strong>?
            </p>
            <div className="flex gap-3 border-t border-slate-200 pt-4">
              <Button
                label="Approve"
                tone="success"
                onClick={handleApproveHostel}
              />
              <Button
                label="Cancel"
                onClick={() => {
                  setShowApproveModal(false)
                }}
              />
            </div>
          </div>
        </div>
      )}

      {/* Suspend Modal */}
      {showSuspendModal && selectedHostel && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black bg-opacity-50">
          <div className="w-full max-w-md rounded-lg bg-white p-6 space-y-4">
            <h2 className="text-xl font-bold text-slate-900">Suspend Hostel</h2>
            <p className="text-slate-600">
              Are you sure you want to suspend <strong>{selectedHostel.hostelName}</strong>?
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
                onClick={handleSuspendHostel}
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
      {showReactivateModal && selectedHostel && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black bg-opacity-50">
          <div className="w-full max-w-md rounded-lg bg-white p-6 space-y-4">
            <h2 className="text-xl font-bold text-slate-900">Reactivate Hostel</h2>
            <p className="text-slate-600">
              Are you sure you want to reactivate <strong>{selectedHostel.hostelName}</strong>?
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
                onClick={handleReactivateHostel}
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

export default AdminHostels
