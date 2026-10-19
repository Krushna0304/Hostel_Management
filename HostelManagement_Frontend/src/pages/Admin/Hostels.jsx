import { useEffect, useState } from 'react'
import { Alert, Badge, Button, CenteredModal, EmptyState, InputField, PageHeader, SelectField, Skeleton } from '../../components/ui'
import adminHostelService from '../../services/adminHostelService'

// ─── helpers ────────────────────────────────────────────────────────────────

const statusVariant = (status) =>
  status === 'ACTIVE' ? 'success' : status === 'SUSPENDED' ? 'danger' : 'warning'

const statusLabel = (status) =>
  status === 'ACTIVE' ? 'ACTIVE' : status === 'SUSPENDED' ? 'SUSPENDED' : 'PENDING APPROVAL'

function DetailItem({ label, value }) {
  return (
    <div>
      <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p>
      <div className="mt-1 text-sm font-medium text-slate-900">{value ?? 'Not available'}</div>
    </div>
  )
}

// ─── Hostel Detail Modal ─────────────────────────────────────────────────────

function HostelDetailModal({ hostel, loading, error, onClose, onSuspend, onReactivate, onApprove }) {
  return (
    <CenteredModal open onClose={onClose} maxWidth="max-w-3xl">
      <div className="rounded-3xl bg-white shadow-2xl">
        {/* Header */}
        <div className="flex items-start justify-between gap-4 border-b border-slate-100 px-6 py-5">
          <div>
            <p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">Hostel account</p>
            <h2 className="mt-1 text-2xl font-bold text-slate-950">
              {hostel?.hostelName || 'Hostel details'}
            </h2>
            {hostel?.hostelAddress && (
              <p className="mt-0.5 text-sm text-slate-500">{hostel.hostelAddress}</p>
            )}
          </div>
          <Button label="Close" size="sm" variant="ghost" onClick={onClose} />
        </div>

        {loading ? (
          <div className="p-6"><Skeleton className="h-72" /></div>
        ) : error ? (
          <div className="p-6"><Alert type="error">{error}</Alert></div>
        ) : hostel ? (
          <div className="max-h-[72vh] space-y-6 overflow-y-auto p-6">
            {/* Basic info grid */}
            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
              <DetailItem label="Owner" value={hostel.ownerName} />
              <DetailItem label="Phone" value={hostel.ownerPhoneNumber} />
              <DetailItem
                label="Status"
                value={<Badge variant={statusVariant(hostel.status)}>{statusLabel(hostel.status)}</Badge>}
              />
              <DetailItem
                label="Created"
                value={hostel.createdAt ? new Date(hostel.createdAt).toLocaleDateString() : undefined}
              />
            </div>

            {/* Occupancy stats */}
            <section className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
              <h3 className="font-semibold text-slate-950">Occupancy statistics</h3>
              <div className="mt-3 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
                <div className="rounded-xl bg-blue-50 p-3">
                  <p className="text-xs text-slate-600">Rooms</p>
                  <p className="text-2xl font-bold text-blue-600">
                    {hostel.occupiedRooms}/{hostel.totalRooms}
                  </p>
                  <p className="text-xs text-slate-500">
                    {hostel.occupancyRate ? hostel.occupancyRate.toFixed(1) : 0}% occupied
                  </p>
                </div>
                <div className="rounded-xl bg-green-50 p-3">
                  <p className="text-xs text-slate-600">Beds</p>
                  <p className="text-2xl font-bold text-green-600">
                    {hostel.occupiedBeds}/{hostel.totalBeds}
                  </p>
                </div>
                <div className="rounded-xl bg-purple-50 p-3">
                  <p className="text-xs text-slate-600">Active tenants</p>
                  <p className="text-2xl font-bold text-purple-600">{hostel.activeTenants}</p>
                </div>
                <div className="rounded-xl bg-orange-50 p-3">
                  <p className="text-xs text-slate-600">Total agreements</p>
                  <p className="text-2xl font-bold text-orange-600">{hostel.totalAgreements ?? 0}</p>
                </div>
              </div>
            </section>

            {/* Rooms list */}
            {hostel.rooms?.length > 0 && (
              <section>
                <h3 className="font-semibold text-slate-950">Rooms ({hostel.rooms.length})</h3>
                <div className="mt-3 grid gap-2 sm:grid-cols-2">
                  {hostel.rooms.map((room) => (
                    <div
                      key={room.roomId}
                      className="flex items-center justify-between rounded-2xl border border-slate-200 p-3 text-sm"
                    >
                      <div>
                        <p className="font-medium text-slate-900">Room {room.roomNumber}</p>
                        <p className="text-xs text-slate-500">
                          Floor {room.floor} · {room.roomType || 'N/A'}
                        </p>
                      </div>
                      <div className="text-right">
                        <p className="font-medium text-slate-900">{room.occupiedBeds}/{room.totalBeds}</p>
                        <p className="text-xs text-slate-500">beds</p>
                      </div>
                    </div>
                  ))}
                </div>
              </section>
            )}

            {/* Tenants list */}
            {hostel.tenants?.length > 0 && (
              <section>
                <h3 className="font-semibold text-slate-950">Active tenants ({hostel.tenants.length})</h3>
                <div className="mt-3 space-y-2">
                  {hostel.tenants.map((tenant) => (
                    <div
                      key={tenant.tenantId}
                      className="flex items-center justify-between rounded-2xl border border-slate-200 p-3 text-sm"
                    >
                      <div>
                        <p className="font-medium text-slate-900">{tenant.tenantName}</p>
                        <p className="text-xs text-slate-500">
                          Room {tenant.roomNumber} · Check-in:{' '}
                          {new Date(tenant.checkInDate).toLocaleDateString()}
                        </p>
                      </div>
                      <Badge variant="success">{tenant.status}</Badge>
                    </div>
                  ))}
                </div>
              </section>
            )}

            {/* Suspension details */}
            {hostel.isSuspended && hostel.suspendedAt && (
              <section className="rounded-2xl border border-red-100 bg-red-50 p-4">
                <h3 className="font-semibold text-slate-950">Suspension details</h3>
                <div className="mt-3 grid gap-3 sm:grid-cols-2 text-sm">
                  <DetailItem
                    label="Suspended at"
                    value={new Date(hostel.suspendedAt).toLocaleString()}
                  />
                  <DetailItem
                    label="Reason"
                    value={hostel.suspensionReason || 'No reason provided'}
                  />
                </div>
              </section>
            )}

            {/* Action row */}
            <div className="flex flex-wrap gap-3 border-t border-slate-100 pt-2">
              {hostel.status === 'ACTIVE' && (
                <Button label="Suspend hostel" variant="danger" onClick={onSuspend} />
              )}
              {hostel.status === 'SUSPENDED' && (
                <Button label="Reactivate hostel" variant="success" onClick={onReactivate} />
              )}
              {hostel.status === 'PENDING_APPROVAL' && (
                <Button label="Approve hostel" variant="success" onClick={onApprove} />
              )}
              <Button label="Close" variant="secondary" onClick={onClose} />
            </div>
          </div>
        ) : null}
      </div>
    </CenteredModal>
  )
}

// ─── Approve Modal ────────────────────────────────────────────────────────────

function ApproveModal({ hostel, submitting, onClose, onConfirm }) {
  if (!hostel) return null
  return (
    <CenteredModal open onClose={submitting ? undefined : onClose} maxWidth="max-w-lg">
      <div className="rounded-3xl bg-white p-6 shadow-2xl">
        <p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">Hostel approval</p>
        <h2 className="mt-1 text-2xl font-bold text-slate-950">Approve {hostel.hostelName}?</h2>
        <p className="mt-3 text-sm leading-6 text-slate-600">
          This will make the hostel visible and active on the platform.
        </p>
        <div className="mt-5 flex justify-end gap-3">
          <Button label="Cancel" variant="secondary" onClick={onClose} disabled={submitting} />
          <Button label="Approve" variant="success" onClick={onConfirm} loading={submitting} />
        </div>
      </div>
    </CenteredModal>
  )
}

// ─── Suspend / Reactivate Modal ───────────────────────────────────────────────

function ActionModal({ mode, hostel, reason, setReason, submitting, onClose, onConfirm }) {
  if (!hostel || !mode) return null
  const isSuspend = mode === 'suspend'
  const verb = isSuspend ? 'Suspend' : 'Reactivate'
  const variant = isSuspend ? 'danger' : 'success'
  return (
    <CenteredModal open onClose={submitting ? undefined : onClose} maxWidth="max-w-lg">
      <div className="rounded-3xl bg-white p-6 shadow-2xl">
        <p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">Hostel management</p>
        <h2 className="mt-1 text-2xl font-bold text-slate-950">
          {verb} {hostel.hostelName}?
        </h2>
        <p className="mt-3 text-sm leading-6 text-slate-600">
          {isSuspend
            ? 'Suspending this hostel will restrict its visibility. Active tenants will not be removed.'
            : 'Reactivating this hostel will restore its visibility on the platform.'}
        </p>
        <label className="mt-5 block space-y-2">
          <span className="text-sm font-medium text-slate-700">
            Reason <span className="text-slate-400">(required)</span>
          </span>
          <textarea
            value={reason}
            maxLength={1000}
            onChange={(e) => setReason(e.target.value)}
            placeholder={isSuspend ? 'Why is this hostel being suspended?' : 'Why is this hostel being reactivated?'}
            className="min-h-28 w-full rounded-2xl border border-slate-200 p-3 text-sm outline-none transition focus:border-sky-400 focus:ring-4 focus:ring-sky-100"
          />
        </label>
        <div className="mt-5 flex justify-end gap-3">
          <Button label="Cancel" variant="secondary" onClick={onClose} disabled={submitting} />
          <Button
            label={verb}
            variant={variant}
            onClick={onConfirm}
            loading={submitting}
            disabled={!reason.trim()}
          />
        </div>
      </div>
    </CenteredModal>
  )
}

// ─── Main Page ────────────────────────────────────────────────────────────────

export default function AdminHostels() {
  const [hostels, setHostels] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  // filters
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState('ACTIVE')
  const [sortBy, setSortBy] = useState('created_at')
  const [sortDir, setSortDir] = useState('DESC')
  const [currentPage, setCurrentPage] = useState(0)
  const [pageSize] = useState(10)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)

  // detail modal
  const [detailHostel, setDetailHostel] = useState(null)
  const [detailLoading, setDetailLoading] = useState(false)
  const [detailError, setDetailError] = useState('')

  // action modals
  const [actionMode, setActionMode] = useState(null)   // 'suspend' | 'reactivate' | 'approve'
  const [actionHostel, setActionHostel] = useState(null)
  const [actionReason, setActionReason] = useState('')
  const [submitting, setSubmitting] = useState(false)

  // ── data fetching ──────────────────────────────────────────────────────────

  const fetchHostels = async (page = 0) => {
    try {
      setLoading(true)
      setError('')
      const params = { search: search || undefined, page, pageSize, sortBy, sortDir }
      const response = statusFilter
        ? await adminHostelService.getHostelsByStatus(statusFilter, params)
        : await adminHostelService.listHostels(params)

      const payload = response.data?.data
      if (payload) {
        setHostels(payload.hostels || [])
        setTotalPages(payload.totalPages || 0)
        setTotalElements(payload.totalElements || 0)
        setCurrentPage(payload.currentPage ?? page)
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load hostels.')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { fetchHostels(0) }, [search, statusFilter, sortBy, sortDir, pageSize])

  useEffect(() => {
    if (!notice) return
    const t = setTimeout(() => setNotice(''), 5000)
    return () => clearTimeout(t)
  }, [notice])

  const openDetail = async (hostelId) => {
    setDetailHostel(null)
    setDetailError('')
    setDetailLoading(true)
    try {
      const response = await adminHostelService.getHostelDetail(hostelId)
      setDetailHostel(response.data?.data)
    } catch (err) {
      setDetailError(err.response?.data?.message || 'Failed to load hostel details.')
    } finally {
      setDetailLoading(false)
    }
  }

  // ── action handlers ────────────────────────────────────────────────────────

  const startAction = (mode, hostel) => {
    setActionMode(mode)
    setActionHostel(hostel)
    setActionReason('')
    setDetailHostel(null)   // close detail modal if open
  }

  const handleApprove = async () => {
    if (!actionHostel) return
    try {
      setSubmitting(true)
      await adminHostelService.approveHostel(actionHostel.hostelId, '')
      setNotice(`Hostel "${actionHostel.hostelName}" approved successfully.`)
      setActionMode(null)
      fetchHostels(currentPage)
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to approve hostel.')
    } finally {
      setSubmitting(false)
    }
  }

  const handleAction = async () => {
    if (!actionHostel || !actionReason.trim()) return
    try {
      setSubmitting(true)
      if (actionMode === 'suspend') {
        await adminHostelService.suspendHostel(actionHostel.hostelId, actionReason)
        setNotice(`Hostel "${actionHostel.hostelName}" suspended.`)
      } else {
        await adminHostelService.reactivateHostel(actionHostel.hostelId, actionReason)
        setNotice(`Hostel "${actionHostel.hostelName}" reactivated.`)
      }
      setActionMode(null)
      fetchHostels(currentPage)
    } catch (err) {
      setError(err.response?.data?.message || `Failed to ${actionMode} hostel.`)
    } finally {
      setSubmitting(false)
    }
  }

  const clearFilters = () => { setSearch(''); setStatusFilter('ACTIVE'); setSortBy('created_at'); setSortDir('DESC'); setCurrentPage(0) }

  // ── render ─────────────────────────────────────────────────────────────────

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Management"
        title="Hostels"
        description="Monitor all hostels across the platform, manage approvals, and take administrative action."
      />

      {error  && <Alert type="error"   onClose={() => setError('')}>{error}</Alert>}
      {notice && <Alert type="success" onClose={() => setNotice('')}>{notice}</Alert>}

      {/* Filters */}
      <div className="rounded-3xl border border-slate-200 bg-white p-4 shadow-sm">
        <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-4">
          <InputField
            label="Search"
            placeholder="Hostel name or owner"
            value={search}
            onChange={(e) => { setSearch(e.target.value); setCurrentPage(0) }}
          />
          <SelectField
            label="Status"
            value={statusFilter}
            onChange={(e) => { setStatusFilter(e.target.value); setCurrentPage(0) }}
            placeholder="All statuses"
            options={[
              { value: 'ACTIVE',           label: 'Active' },
              { value: 'SUSPENDED',        label: 'Suspended' },
              { value: 'PENDING_APPROVAL', label: 'Pending approval' },
            ]}
          />
          <SelectField
            label="Sort by"
            value={sortBy}
            onChange={(e) => setSortBy(e.target.value)}
            options={[
              { value: 'created_at',    label: 'Date created' },
              { value: 'name',          label: 'Hostel name' },
              { value: 'occupancy_rate',label: 'Occupancy rate' },
            ]}
          />
          <SelectField
            label="Order"
            value={sortDir}
            onChange={(e) => setSortDir(e.target.value)}
            options={[
              { value: 'DESC', label: 'Newest first' },
              { value: 'ASC',  label: 'Oldest first' },
            ]}
          />
        </div>
        <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3">
          <p className="text-xs text-slate-500">
            Showing results filtered by status. Use "All statuses" to see every hostel regardless of state.
          </p>
          <Button label="Clear filters" size="sm" variant="ghost" onClick={clearFilters} />
        </div>
      </div>

      {/* Content */}
      {loading ? (
        <Skeleton className="h-96" />
      ) : hostels.length === 0 ? (
        <EmptyState
          title="No hostels found"
          description="Adjust the filters or search for another hostel."
        />
      ) : (
        <div className="overflow-x-auto rounded-3xl border border-slate-200 bg-white shadow-sm">
          {/* Table header row */}
          <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4">
            <p className="font-semibold text-slate-950">
              {totalElements.toLocaleString('en-IN')} matching hostel{totalElements === 1 ? '' : 's'}
            </p>
            <p className="text-sm text-slate-500">
              Page {currentPage + 1} of {Math.max(totalPages, 1)}
            </p>
          </div>

          {/* Desktop table */}
          <table className="w-full min-w-[900px] text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
              <tr>
                <th className="px-5 py-4 font-semibold">Hostel</th>
                <th className="px-5 py-4 font-semibold">Owner</th>
                <th className="px-5 py-4 font-semibold">Rooms / Beds</th>
                <th className="px-5 py-4 font-semibold">Occupancy</th>
                <th className="px-5 py-4 font-semibold">Tenants</th>
                <th className="px-5 py-4 font-semibold">Status</th>
                <th className="px-5 py-4 font-semibold">Created</th>
                <th className="px-5 py-4 text-right font-semibold">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {hostels.map((hostel) => (
                <tr key={hostel.hostelId} className="hover:bg-slate-50/70">
                  <td className="px-5 py-4">
                    <p className="font-semibold text-slate-950">{hostel.hostelName}</p>
                  </td>
                  <td className="px-5 py-4 text-slate-700">{hostel.ownerName}</td>
                  <td className="px-5 py-4 text-slate-700">
                    {hostel.occupiedRooms}/{hostel.totalRooms} rooms
                    <span className="mx-1 text-slate-400">·</span>
                    {hostel.occupiedBeds}/{hostel.totalBeds} beds
                  </td>
                  <td className="px-5 py-4 text-slate-700">
                    {hostel.occupancyRate ? hostel.occupancyRate.toFixed(1) : 0}%
                  </td>
                  <td className="px-5 py-4 text-slate-700">{hostel.activeTenants}</td>
                  <td className="px-5 py-4">
                    <Badge variant={statusVariant(hostel.status)}>
                      {statusLabel(hostel.status)}
                    </Badge>
                  </td>
                  <td className="px-5 py-4 text-slate-700">
                    {hostel.createdAt ? new Date(hostel.createdAt).toLocaleDateString() : '—'}
                  </td>
                  <td className="px-5 py-4">
                    <div className="flex items-center justify-end gap-2">
                      <Button
                        label="View"
                        size="sm"
                        variant="secondary"
                        onClick={() => openDetail(hostel.hostelId)}
                      />
                      {hostel.status === 'ACTIVE' && (
                        <Button
                          label="Suspend"
                          size="sm"
                          variant="danger"
                          onClick={() => startAction('suspend', hostel)}
                        />
                      )}
                      {hostel.status === 'SUSPENDED' && (
                        <Button
                          label="Reactivate"
                          size="sm"
                          variant="success"
                          onClick={() => startAction('reactivate', hostel)}
                        />
                      )}
                      {hostel.status === 'PENDING_APPROVAL' && (
                        <Button
                          label="Approve"
                          size="sm"
                          variant="success"
                          onClick={() => startAction('approve', hostel)}
                        />
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {/* Pagination */}
      {totalPages > 1 && (
        <div className="flex items-center justify-end gap-3">
          <span className="text-sm text-slate-500">
            Page {currentPage + 1} of {totalPages}
          </span>
          <Button
            label="Previous"
            size="sm"
            variant="secondary"
            disabled={currentPage === 0}
            onClick={() => { fetchHostels(currentPage - 1) }}
          />
          <Button
            label="Next"
            size="sm"
            variant="secondary"
            disabled={currentPage >= totalPages - 1}
            onClick={() => { fetchHostels(currentPage + 1) }}
          />
        </div>
      )}

      {/* Detail modal */}
      {(detailLoading || detailHostel || detailError) && (
        <HostelDetailModal
          hostel={detailHostel}
          loading={detailLoading}
          error={detailError}
          onClose={() => { setDetailHostel(null); setDetailLoading(false); setDetailError('') }}
          onSuspend={() => startAction('suspend', detailHostel)}
          onReactivate={() => startAction('reactivate', detailHostel)}
          onApprove={() => startAction('approve', detailHostel)}
        />
      )}

      {/* Approve modal */}
      {actionMode === 'approve' && (
        <ApproveModal
          hostel={actionHostel}
          submitting={submitting}
          onClose={() => setActionMode(null)}
          onConfirm={handleApprove}
        />
      )}

      {/* Suspend / Reactivate modal */}
      {(actionMode === 'suspend' || actionMode === 'reactivate') && (
        <ActionModal
          mode={actionMode}
          hostel={actionHostel}
          reason={actionReason}
          setReason={setActionReason}
          submitting={submitting}
          onClose={() => setActionMode(null)}
          onConfirm={handleAction}
        />
      )}
    </div>
  )
}
