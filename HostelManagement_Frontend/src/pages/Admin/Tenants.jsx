import { useEffect, useState } from 'react'
import adminTenantService from '../../services/adminTenantService'
import { Alert, Badge, Button, CenteredModal, EmptyState, InputField, PageHeader, SelectField, Skeleton } from '../../components/ui'
import { useAdminPreferences } from '../../contexts/AdminPreferencesContext'

const accountVariant = (active) => (active ? 'success' : 'danger')
const associationVariant = (association) => (association === 'OWNER_LINKED' ? 'info' : 'neutral')
const displayStatus = (value) => value?.replaceAll('_', ' ') || 'Not set'

function DetailItem({ label, value }) {
  return <div><p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p><div className="mt-1 text-sm font-medium text-slate-900">{value || 'Not available'}</div></div>
}

function TenantDetailsModal({ detail, loading, onClose, formatDate, formatDateTime }) {
  const tenant = detail?.tenant
  return (
    <CenteredModal open onClose={onClose} maxWidth="max-w-3xl">
      <div className="rounded-3xl bg-white shadow-2xl">
        <div className="flex items-start justify-between gap-4 border-b border-slate-100 px-6 py-5">
          <div><p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">Tenant account</p><h2 className="mt-1 text-2xl font-bold text-slate-950">{tenant?.displayName || 'Tenant details'}</h2></div>
          <Button label="Close" size="sm" variant="ghost" onClick={onClose} />
        </div>
        {loading ? <div className="p-6"><Skeleton className="h-72" /></div> : tenant ? (
          <div className="max-h-[72vh] space-y-6 overflow-y-auto p-6">
            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
              <DetailItem label="Username" value={tenant.username} />
              <DetailItem label="Phone" value={tenant.phoneNumber} />
              <DetailItem label="Joined" value={formatDate(tenant.createdAt)} />
              <DetailItem label="Account" value={<Badge variant={accountVariant(tenant.active)}>{tenant.active ? 'ACTIVE' : 'SUSPENDED'}</Badge>} />
              <DetailItem label="Association" value={<Badge variant={associationVariant(tenant.association)}>{displayStatus(tenant.association)}</Badge>} />
              <DetailItem label="Allotment state" value={tenant.allotmentStatus ? <Badge variant="warning">{displayStatus(tenant.allotmentStatus)}</Badge> : 'No live allotment'} />
            </div>
            <section className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
              <h3 className="font-semibold text-slate-950">Current allocation</h3>
              {tenant.association === 'OWNER_LINKED' ? <div className="mt-3 grid gap-3 text-sm sm:grid-cols-2"><DetailItem label="Owner" value={tenant.ownerName} /><DetailItem label="Hostel" value={tenant.hostelName} /><DetailItem label="Room" value={tenant.roomNumber} /><DetailItem label="Stay period" value={`${formatDate(tenant.allotmentStartDate)} to ${formatDate(tenant.allotmentEndDate)}`} /></div> : <p className="mt-2 text-sm text-slate-600">This tenant has no live room allotment under an owner. Historical stays do not change this classification.</p>}
            </section>
            <section>
              <h3 className="font-semibold text-slate-950">Account access history</h3>
              {detail.accountActivity?.length ? <div className="mt-3 space-y-3">{detail.accountActivity.map((activity) => <div key={activity.auditId} className="rounded-2xl border border-slate-200 p-4 text-sm"><div className="flex flex-wrap items-center justify-between gap-2"><Badge variant={activity.currentActive ? 'success' : 'danger'}>{displayStatus(activity.action)}</Badge><span className="text-slate-500">{formatDateTime(activity.createdAt)}</span></div><p className="mt-2 text-slate-700">{activity.reason}</p></div>)}</div> : <p className="mt-2 text-sm text-slate-500">No administrator account access changes have been recorded.</p>}
            </section>
          </div>
        ) : <div className="p-6"><Alert type="error">Unable to load tenant details.</Alert></div>}
      </div>
    </CenteredModal>
  )
}

function AccountActionModal({ action, reason, setReason, submitting, onClose, onConfirm }) {
  if (!action) return null
  const activating = action.tenant.active === false
  const verb = activating ? 'Reactivate' : 'Suspend'
  return (
    <CenteredModal open onClose={submitting ? undefined : onClose} maxWidth="max-w-lg">
      <div className="rounded-3xl bg-white p-6 shadow-2xl">
        <p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">Account access</p>
        <h2 className="mt-1 text-2xl font-bold text-slate-950">{verb} {action.tenant.displayName}?</h2>
        <p className="mt-3 text-sm leading-6 text-slate-600">{activating ? 'This restores the tenant’s login access.' : 'This disables the tenant’s login access. Their allotment, payments, and settlement workflow will not be changed.'}</p>
        <label className="mt-5 block space-y-2"><span className="text-sm font-medium text-slate-700">Reason <span className="text-slate-400">(optional)</span></span><textarea value={reason} maxLength={1000} onChange={(event) => setReason(event.target.value)} placeholder={activating ? 'Why is access being restored?' : 'Why is access being suspended?'} className="min-h-28 w-full rounded-2xl border border-slate-200 p-3 text-sm outline-none transition focus:border-sky-400 focus:ring-4 focus:ring-sky-100" /></label>
        <div className="mt-5 flex justify-end gap-3"><Button label="Cancel" variant="secondary" onClick={onClose} disabled={submitting} /><Button label={verb} variant={activating ? 'success' : 'danger'} onClick={onConfirm} loading={submitting} /></div>
      </div>
    </CenteredModal>
  )
}

export default function AdminTenants() {
  const { preferences, formatDate, formatDateTime } = useAdminPreferences()
  const [data, setData] = useState(null)
  const [owners, setOwners] = useState([])
  const [search, setSearch] = useState('')
  const [accountStatus, setAccountStatus] = useState('')
  const [association, setAssociation] = useState('')
  const [ownerId, setOwnerId] = useState('')
  const [page, setPage] = useState(0)
  const [refreshToken, setRefreshToken] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [detail, setDetail] = useState(null)
  const [detailLoading, setDetailLoading] = useState(false)
  const [action, setAction] = useState(null)
  const [reason, setReason] = useState('')
  const [submitting, setSubmitting] = useState(false)

  useEffect(() => {
    let cancelled = false
    adminTenantService.listOwnerOptions().then((response) => {
      if (!cancelled) setOwners(Array.isArray(response.data?.data) ? response.data.data : [])
    }).catch(() => {
      if (!cancelled) setOwners([])
    })
    return () => { cancelled = true }
  }, [])

  useEffect(() => {
    let cancelled = false
    const load = async () => {
      try {
        setLoading(true)
        setError('')
        const response = await adminTenantService.list({ search, accountStatus, association, ownerId, page, size: preferences.defaultPageSize })
        const payload = response.data?.data
        if (!payload || !Array.isArray(payload.tenants)) throw new Error('The tenant list response has an unexpected format.')
        if (!cancelled) setData(payload)
      } catch (requestError) {
        if (!cancelled) setError(requestError.response?.data?.message || requestError.message || 'Unable to load tenants.')
      } finally {
        if (!cancelled) setLoading(false)
      }
    }
    const timeout = setTimeout(load, 250)
    return () => { cancelled = true; clearTimeout(timeout) }
  }, [search, accountStatus, association, ownerId, page, preferences.defaultPageSize, refreshToken])

  const updateFilter = (setter) => (event) => { setter(event.target.value); setPage(0) }
  const changeAssociation = (event) => {
    const nextAssociation = event.target.value
    setAssociation(nextAssociation)
    if (nextAssociation === 'INDEPENDENT') setOwnerId('')
    setPage(0)
  }
  const clearFilters = () => { setSearch(''); setAccountStatus(''); setAssociation(''); setOwnerId(''); setPage(0) }
  const openDetail = async (tenantId) => {
    setDetail(null)
    setDetailLoading(true)
    try {
      const response = await adminTenantService.getDetail(tenantId)
      const payload = response.data?.data
      if (!payload?.tenant) throw new Error('The tenant detail response has an unexpected format.')
      setDetail(payload)
    } catch (requestError) {
      setError(requestError.response?.data?.message || requestError.message || 'Unable to load tenant details.')
    } finally {
      setDetailLoading(false)
    }
  }
  const startAction = (tenant) => { setReason(''); setAction({ tenant }) }
  const applyAction = async () => {
    if (!action) return
    try {
      setSubmitting(true)
      await (action.tenant.active ? adminTenantService.suspend(action.tenant.userId, reason) : adminTenantService.reactivate(action.tenant.userId, reason))
      setAction(null)
      setDetail(null)
      setError('')
      setNotice(action.tenant.active ? 'Tenant account suspended. Their existing allotment was not changed.' : 'Tenant account reactivated.')
      setRefreshToken((value) => value + 1)
    } catch (requestError) {
      setError(requestError.response?.data?.message || requestError.message || 'Unable to update the tenant account.')
    } finally {
      setSubmitting(false)
    }
  }

  const tenants = data?.tenants || []
  const ownerOptions = owners.map((owner) => ({ value: owner.ownerId, label: `${owner.ownerName} (${owner.username})` }))
  return (
    <div className="space-y-6">
      <PageHeader eyebrow="Management" title="Tenants" description="Monitor tenant accounts, their current owner allocation, and administrator access actions." />
      {error && <Alert type="error" onClose={() => setError('')}>{error}</Alert>}
      {notice && <Alert type="success" onClose={() => setNotice('')}>{notice}</Alert>}
      <div className="rounded-3xl border border-slate-200 bg-white p-4 shadow-sm">
        <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-4">
          <InputField label="Search" value={search} onChange={updateFilter(setSearch)} placeholder="Name, username, or phone" />
          <SelectField label="Account status" value={accountStatus} onChange={updateFilter(setAccountStatus)} placeholder="All account statuses" options={[{ value: 'ACTIVE', label: 'Active' }, { value: 'SUSPENDED', label: 'Suspended' }]} />
          <SelectField label="Association" value={association} onChange={changeAssociation} placeholder="All tenants" options={[{ value: 'OWNER_LINKED', label: 'Owner-linked' }, { value: 'INDEPENDENT', label: 'Independent' }]} />
          <SelectField label="Owner" value={ownerId} onChange={updateFilter(setOwnerId)} placeholder="All current owners" disabled={association === 'INDEPENDENT'} options={ownerOptions} />
        </div>
        <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3"><p className="text-xs text-slate-500">Owner-linked means the tenant currently has a live allotment in that owner’s hostel. Independent tenants have no live owner-backed allotment.</p><Button label="Clear filters" size="sm" variant="ghost" onClick={clearFilters} /></div>
      </div>
      {loading ? <Skeleton className="h-96" /> : tenants.length === 0 ? <EmptyState title="No tenants found" description="Adjust the filters or search for another tenant." /> : (
        <div className="overflow-x-auto rounded-3xl border border-slate-200 bg-white shadow-sm">
          <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4"><p className="font-semibold text-slate-950">{data.totalElements.toLocaleString('en-IN')} matching tenant{data.totalElements === 1 ? '' : 's'}</p><p className="text-sm text-slate-500">Page {data.currentPage + 1} of {Math.max(data.totalPages, 1)}</p></div>
          <table className="w-full min-w-[1040px] text-left text-sm"><thead className="border-b border-slate-200 bg-slate-50 text-slate-600"><tr><th className="px-5 py-4 font-semibold">Tenant</th><th className="px-5 py-4 font-semibold">Account</th><th className="px-5 py-4 font-semibold">Association</th><th className="px-5 py-4 font-semibold">Current stay</th><th className="px-5 py-4 font-semibold">Joined</th><th className="px-5 py-4 text-right font-semibold">Actions</th></tr></thead>
            <tbody className="divide-y divide-slate-100">{tenants.map((tenant) => <tr key={tenant.userId} className="hover:bg-slate-50/70"><td className="px-5 py-4"><p className="font-semibold text-slate-950">{tenant.displayName}</p><p className="text-xs text-slate-500">{tenant.username} · {tenant.phoneNumber}</p></td><td className="px-5 py-4"><Badge variant={accountVariant(tenant.active)}>{tenant.active ? 'ACTIVE' : 'SUSPENDED'}</Badge></td><td className="px-5 py-4"><Badge variant={associationVariant(tenant.association)}>{displayStatus(tenant.association)}</Badge><p className="mt-1 text-xs text-slate-500">{tenant.ownerName || 'No current owner'}</p></td><td className="px-5 py-4">{tenant.hostelName ? <><p className="font-medium text-slate-900">{tenant.hostelName}</p><p className="text-xs text-slate-500">Room {tenant.roomNumber} · {displayStatus(tenant.allotmentStatus)}</p></> : <span className="text-slate-400">No live allotment</span>}</td><td className="px-5 py-4 text-slate-700">{formatDate(tenant.createdAt)}</td><td className="px-5 py-4"><div className="flex justify-end gap-2"><Button label="View" size="sm" variant="secondary" onClick={() => openDetail(tenant.userId)} /><Button label={tenant.active ? 'Suspend' : 'Reactivate'} size="sm" variant={tenant.active ? 'danger' : 'success'} onClick={() => startAction(tenant)} /></div></td></tr>)}</tbody>
          </table>
        </div>
      )}
      {data && data.totalPages > 1 && <div className="flex items-center justify-end gap-3"><span className="text-sm text-slate-500">Page {data.currentPage + 1} of {data.totalPages}</span><Button label="Previous" size="sm" variant="secondary" disabled={!data.hasPreviousPage} onClick={() => setPage((value) => value - 1)} /><Button label="Next" size="sm" variant="secondary" disabled={!data.hasNextPage} onClick={() => setPage((value) => value + 1)} /></div>}
      {(detailLoading || detail) && <TenantDetailsModal detail={detail} loading={detailLoading} onClose={() => { setDetail(null); setDetailLoading(false) }} formatDate={formatDate} formatDateTime={formatDateTime} />}
      <AccountActionModal action={action} reason={reason} setReason={setReason} submitting={submitting} onClose={() => setAction(null)} onConfirm={applyAction} />
    </div>
  )
}
