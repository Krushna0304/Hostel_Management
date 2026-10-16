import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Alert, Badge, Button, CenteredModal, EmptyState, InputField, PageHeader, SelectField, Skeleton } from '../../components/ui'
import adminOwnerService from '../../services/adminOwnerService'

// ─── helpers ────────────────────────────────────────────────────────────────

const accountVariant = (active) => (active ? 'success' : 'danger')

function DetailItem({ label, value }) {
  return (
    <div>
      <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p>
      <div className="mt-1 text-sm font-medium text-slate-900">{value ?? 'Not available'}</div>
    </div>
  )
}

// ─── Owner Detail Modal ───────────────────────────────────────────────────────

function OwnerDetailModal({ owner, loading, error, onClose, onSuspend, onReactivate, onSubscriptionHistory }) {
  return (
    <CenteredModal open onClose={onClose} maxWidth="max-w-2xl">
      <div className="rounded-3xl bg-white shadow-2xl">
        {/* Header */}
        <div className="flex items-start justify-between gap-4 border-b border-slate-100 px-6 py-5">
          <div>
            <p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">Owner account</p>
            <h2 className="mt-1 text-2xl font-bold text-slate-950">
              {owner?.displayName || 'Owner details'}
            </h2>
            {owner?.username && (
              <p className="mt-0.5 text-sm text-slate-500">@{owner.username}</p>
            )}
          </div>
          <Button label="Close" size="sm" variant="ghost" onClick={onClose} />
        </div>

        {loading ? (
          <div className="p-6"><Skeleton className="h-60" /></div>
        ) : error ? (
          <div className="p-6"><Alert type="error">{error}</Alert></div>
        ) : owner ? (
          <div className="max-h-[72vh] space-y-6 overflow-y-auto p-6">
            {/* Basic info */}
            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
              <DetailItem label="Username" value={owner.username} />
              <DetailItem label="Phone" value={owner.phoneNumber} />
              <DetailItem
                label="Joined"
                value={owner.createdAt ? new Date(owner.createdAt).toLocaleDateString() : undefined}
              />
              <DetailItem
                label="Account"
                value={
                  <Badge variant={accountVariant(owner.active)}>
                    {owner.active ? 'ACTIVE' : 'SUSPENDED'}
                  </Badge>
                }
              />
            </div>

            {/* Suspension details */}
            {owner.suspendedAt && (
              <section className="rounded-2xl border border-red-100 bg-red-50 p-4">
                <h3 className="font-semibold text-slate-950">Suspension details</h3>
                <div className="mt-3 grid gap-3 sm:grid-cols-2 text-sm">
                  <DetailItem
                    label="Suspended at"
                    value={new Date(owner.suspendedAt).toLocaleString()}
                  />
                  <DetailItem
                    label="Reason"
                    value={owner.suspensionReason || 'No reason provided'}
                  />
                </div>
              </section>
            )}

            {/* Action row */}
            <div className="flex flex-wrap gap-3 border-t border-slate-100 pt-2">
              <Button
                label="Subscription history"
                variant="secondary"
                onClick={onSubscriptionHistory}
              />
              {owner.active ? (
                <Button label="Suspend owner" variant="danger" onClick={onSuspend} />
              ) : (
                <Button label="Reactivate owner" variant="success" onClick={onReactivate} />
              )}
              <Button label="Close" variant="ghost" onClick={onClose} />
            </div>
          </div>
        ) : null}
      </div>
    </CenteredModal>
  )
}

// ─── Account Action Modal ─────────────────────────────────────────────────────

function AccountActionModal({ action, reason, setReason, submitting, onClose, onConfirm }) {
  if (!action) return null
  const activating = !action.owner.active
  const verb = activating ? 'Reactivate' : 'Suspend'
  return (
    <CenteredModal open onClose={submitting ? undefined : onClose} maxWidth="max-w-lg">
      <div className="rounded-3xl bg-white p-6 shadow-2xl">
        <p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">Account access</p>
        <h2 className="mt-1 text-2xl font-bold text-slate-950">
          {verb} {action.owner.displayName}?
        </h2>
        <p className="mt-3 text-sm leading-6 text-slate-600">
          {activating
            ? "This restores the owner's login access and makes their hostels visible again."
            : "This disables the owner's login access. Their hostels and tenant allotments will not be deleted."}
        </p>
        <label className="mt-5 block space-y-2">
          <span className="text-sm font-medium text-slate-700">
            Reason <span className="text-slate-400">(required)</span>
          </span>
          <textarea
            value={reason}
            maxLength={1000}
            onChange={(e) => setReason(e.target.value)}
            placeholder={activating ? 'Why is access being restored?' : 'Why is access being suspended?'}
            className="min-h-28 w-full rounded-2xl border border-slate-200 p-3 text-sm outline-none transition focus:border-sky-400 focus:ring-4 focus:ring-sky-100"
          />
        </label>
        <div className="mt-5 flex justify-end gap-3">
          <Button label="Cancel" variant="secondary" onClick={onClose} disabled={submitting} />
          <Button
            label={verb}
            variant={activating ? 'success' : 'danger'}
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

export default function AdminOwners() {
  const navigate = useNavigate()

  const [owners, setOwners] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  // filters
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState('')
  const [sortBy, setSortBy] = useState('created_at')
  const [sortDir, setSortDir] = useState('DESC')
  const [currentPage, setCurrentPage] = useState(0)
  const [pageSize] = useState(10)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)

  // detail modal
  const [detailOwner, setDetailOwner] = useState(null)
  const [detailLoading, setDetailLoading] = useState(false)
  const [detailError, setDetailError] = useState('')

  // action modal
  const [action, setAction] = useState(null)   // { owner }
  const [actionReason, setActionReason] = useState('')
  const [submitting, setSubmitting] = useState(false)

  // ── data fetching ──────────────────────────────────────────────────────────

  const fetchOwners = async (page = 0) => {
    try {
      setLoading(true)
      setError('')
      const response = await adminOwnerService.listOwners({
        search: search || undefined,
        status: statusFilter || undefined,
        page,
        pageSize,
        sortBy,
        sortDir,
      })
      const payload = response.data?.data
      if (payload) {
        setOwners(payload.owners || [])
        setTotalPages(payload.totalPages || 0)
        setTotalElements(payload.totalElements || 0)
        setCurrentPage(payload.currentPage ?? page)
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load owners.')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { fetchOwners(0) }, [search, statusFilter, sortBy, sortDir, pageSize])

  useEffect(() => {
    if (!notice) return
    const t = setTimeout(() => setNotice(''), 5000)
    return () => clearTimeout(t)
  }, [notice])

  const openDetail = async (ownerId) => {
    setDetailOwner(null)
    setDetailError('')
    setDetailLoading(true)
    try {
      const response = await adminOwnerService.getOwnerDetail(ownerId)
      setDetailOwner(response.data?.data)
    } catch (err) {
      setDetailError(err.response?.data?.message || 'Failed to load owner details.')
    } finally {
      setDetailLoading(false)
    }
  }

  // ── action handlers ────────────────────────────────────────────────────────

  const startAction = (owner) => {
    setAction({ owner })
    setActionReason('')
    setDetailOwner(null)   // close detail modal
  }

  const applyAction = async () => {
    if (!action || !actionReason.trim()) return
    const { owner } = action
    try {
      setSubmitting(true)
      if (owner.active) {
        await adminOwnerService.suspendOwner(owner.userId, actionReason)
        setNotice(`Owner "${owner.displayName}" suspended.`)
      } else {
        await adminOwnerService.reactivateOwner(owner.userId, actionReason)
        setNotice(`Owner "${owner.displayName}" reactivated.`)
      }
      setAction(null)
      fetchOwners(currentPage)
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to update owner account.')
    } finally {
      setSubmitting(false)
    }
  }

  const clearFilters = () => {
    setSearch('')
    setStatusFilter('')
    setSortBy('created_at')
    setSortDir('DESC')
    setCurrentPage(0)
  }

  // ── render ─────────────────────────────────────────────────────────────────

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Management"
        title="Owners"
        description="Monitor owner accounts, manage access, and review subscription history."
      />

      {error  && <Alert type="error"   onClose={() => setError('')}>{error}</Alert>}
      {notice && <Alert type="success" onClose={() => setNotice('')}>{notice}</Alert>}

      {/* Filters */}
      <div className="rounded-3xl border border-slate-200 bg-white p-4 shadow-sm">
        <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-4">
          <InputField
            label="Search"
            value={search}
            onChange={(e) => { setSearch(e.target.value); setCurrentPage(0) }}
            placeholder="Name or username"
          />
          <SelectField
            label="Account status"
            value={statusFilter}
            onChange={(e) => { setStatusFilter(e.target.value); setCurrentPage(0) }}
            placeholder="All account statuses"
            options={[
              { value: 'ACTIVE',    label: 'Active' },
              { value: 'SUSPENDED', label: 'Suspended' },
            ]}
          />
          <SelectField
            label="Sort by"
            value={sortBy}
            onChange={(e) => setSortBy(e.target.value)}
            options={[
              { value: 'created_at',   label: 'Date created' },
              { value: 'displayName',  label: 'Name' },
              { value: 'username',     label: 'Username' },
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
            Use the status filter to narrow results to active or suspended owner accounts.
          </p>
          <Button label="Clear filters" size="sm" variant="ghost" onClick={clearFilters} />
        </div>
      </div>

      {/* Content */}
      {loading ? (
        <Skeleton className="h-96" />
      ) : owners.length === 0 ? (
        <EmptyState
          title="No owners found"
          description="Adjust the filters or search for another owner."
        />
      ) : (
        <div className="overflow-x-auto rounded-3xl border border-slate-200 bg-white shadow-sm">
          <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4">
            <p className="font-semibold text-slate-950">
              {totalElements.toLocaleString('en-IN')} matching owner{totalElements === 1 ? '' : 's'}
            </p>
            <p className="text-sm text-slate-500">
              Page {currentPage + 1} of {Math.max(totalPages, 1)}
            </p>
          </div>

          <table className="w-full min-w-[700px] text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
              <tr>
                <th className="px-5 py-4 font-semibold">Owner</th>
                <th className="px-5 py-4 font-semibold">Phone</th>
                <th className="px-5 py-4 font-semibold">Account</th>
                <th className="px-5 py-4 font-semibold">Joined</th>
                <th className="px-5 py-4 text-right font-semibold">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {owners.map((owner) => (
                <tr key={owner.userId} className="hover:bg-slate-50/70">
                  <td className="px-5 py-4">
                    <p className="font-semibold text-slate-950">{owner.displayName}</p>
                    <p className="text-xs text-slate-500">{owner.username}</p>
                  </td>
                  <td className="px-5 py-4 text-slate-700">
                    {owner.phoneNumber || <span className="text-slate-400">Not set</span>}
                  </td>
                  <td className="px-5 py-4">
                    <Badge variant={accountVariant(owner.active)}>
                      {owner.active ? 'ACTIVE' : 'SUSPENDED'}
                    </Badge>
                  </td>
                  <td className="px-5 py-4 text-slate-700">
                    {owner.createdAt ? new Date(owner.createdAt).toLocaleDateString() : '—'}
                  </td>
                  <td className="px-5 py-4">
                    <div className="flex items-center justify-end gap-2">
                      <Button
                        label="View"
                        size="sm"
                        variant="secondary"
                        onClick={() => openDetail(owner.userId)}
                      />
                      {owner.active ? (
                        <Button
                          label="Suspend"
                          size="sm"
                          variant="danger"
                          onClick={() => startAction(owner)}
                        />
                      ) : (
                        <Button
                          label="Reactivate"
                          size="sm"
                          variant="success"
                          onClick={() => startAction(owner)}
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
            onClick={() => fetchOwners(currentPage - 1)}
          />
          <Button
            label="Next"
            size="sm"
            variant="secondary"
            disabled={currentPage >= totalPages - 1}
            onClick={() => fetchOwners(currentPage + 1)}
          />
        </div>
      )}

      {/* Detail modal */}
      {(detailLoading || detailOwner || detailError) && (
        <OwnerDetailModal
          owner={detailOwner}
          loading={detailLoading}
          error={detailError}
          onClose={() => { setDetailOwner(null); setDetailLoading(false); setDetailError('') }}
          onSuspend={() => startAction(detailOwner)}
          onReactivate={() => startAction(detailOwner)}
          onSubscriptionHistory={() => {
            setDetailOwner(null)
            navigate(`/admin/subscription-activity?ownerId=${detailOwner?.userId}`)
          }}
        />
      )}

      {/* Suspend / Reactivate modal */}
      <AccountActionModal
        action={action}
        reason={actionReason}
        setReason={setActionReason}
        submitting={submitting}
        onClose={() => setAction(null)}
        onConfirm={applyAction}
      />
    </div>
  )
}
