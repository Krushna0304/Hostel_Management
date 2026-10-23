import { useEffect, useMemo, useState } from 'react'
import adminAgreementService from '../../services/adminAgreementService'
import { Alert, Badge, Button, CenteredModal, EmptyState, InputField, PageHeader, SelectField, Skeleton } from '../../components/ui'

const states = ['PENDING_TENANT_ACTION', 'ACTIVE', 'SETTLED', 'DRAFT', 'REJECTED', 'EXPIRED']
const label = (value) => value?.replaceAll('_', ' ') || 'Not available'
const statusVariant = (status) => ({ ACTIVE: 'success', SETTLED: 'neutral', REJECTED: 'danger', EXPIRED: 'danger', PENDING_TENANT_ACTION: 'warning', DRAFT: 'info' }[status] || 'neutral')
const date = (value) => value ? new Date(value).toLocaleDateString() : '—'

function Detail({ title, children }) {
  return <div><p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{title}</p><div className="mt-1 text-sm font-medium text-slate-900">{children || 'Not available'}</div></div>
}

export default function AdminAgreements() {
  const [agreements, setAgreements] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState('')
  const [selected, setSelected] = useState(null)

  useEffect(() => {
    let alive = true
    adminAgreementService.listAll()
      .then((response) => { if (alive) setAgreements(Array.isArray(response.data) ? response.data : []) })
      .catch((e) => { if (alive) setError(e.response?.data?.message || 'Could not load agreements. Please try again.') })
      .finally(() => { if (alive) setLoading(false) })
    return () => { alive = false }
  }, [])

  const filtered = useMemo(() => agreements.filter((item) => {
    if (status && item.status !== status) return false
    const query = search.trim().toLowerCase()
    return !query || [item.id, item.tenantName, item.tenantMobileNumber, item.ownerName, item.ownerId, item.hostelName, item.roomNumber]
      .some((value) => String(value || '').toLowerCase().includes(query))
  }), [agreements, search, status])

  const counts = useMemo(() => ({ total: agreements.length, pending: agreements.filter((a) => a.status === 'PENDING_TENANT_ACTION').length, active: agreements.filter((a) => a.status === 'ACTIVE').length, settled: agreements.filter((a) => a.status === 'SETTLED').length }), [agreements])

  return <div className="space-y-6">
    <PageHeader eyebrow="Operations" title="Agreement monitoring" subtitle="Track tenant onboarding, active occupancy, and completed agreements across the platform." />
    {error && <Alert type="error">{error}</Alert>}
    <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
      {[['All agreements', counts.total], ['Awaiting tenant', counts.pending], ['Active', counts.active], ['Settled', counts.settled]].map(([name, value]) => <div key={name} className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm"><p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{name}</p><p className="mt-2 text-2xl font-bold text-slate-950">{loading ? '—' : value}</p></div>)}
    </div>
    <section className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
      <div className="grid gap-3 md:grid-cols-[1fr_220px]">
        <InputField label="Search" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Tenant, hostel, room, or agreement ID" />
        <SelectField label="Workflow status" value={status} onChange={(e) => setStatus(e.target.value)} options={[{ value: '', label: 'All statuses' }, ...states.map((value) => ({ value, label: label(value) }))]} />
      </div>
      <div className="mt-4 overflow-x-auto">
        <table className="w-full min-w-[850px] text-left text-sm">
          <thead><tr className="border-b border-slate-200 text-xs uppercase tracking-wide text-slate-500"><th className="px-3 py-3">Tenant / agreement</th><th className="px-3 py-3">Owner</th><th className="px-3 py-3">Property</th><th className="px-3 py-3">Type</th><th className="px-3 py-3">Term</th><th className="px-3 py-3">Status</th><th className="px-3 py-3">Created</th><th className="px-3 py-3"><span className="sr-only">Details</span></th></tr></thead>
          <tbody className="divide-y divide-slate-100">
            {loading ? <tr><td colSpan="8" className="p-3"><Skeleton className="h-12" /></td></tr> : filtered.map((item) => <tr key={item.id} className="hover:bg-slate-50">
              <td className="px-3 py-3"><p className="font-semibold text-slate-900">{item.tenantName || 'Tenant not activated'}</p><p className="mt-1 text-xs text-slate-500">{item.id}</p></td>
              <td className="px-3 py-3"><p className="font-medium text-slate-800">{item.ownerName || 'Owner unavailable'}</p><p className="mt-1 text-xs text-slate-500">{item.ownerId || '—'}</p></td>
              <td className="px-3 py-3"><p className="font-medium text-slate-800">{item.hostelName || 'Property unavailable'}</p><p className="mt-1 text-xs text-slate-500">{item.roomNumber ? `Room ${item.roomNumber}` : 'No room assigned'}</p></td>
              <td className="px-3 py-3">{label(item.type)}</td><td className="px-3 py-3">{date(item.startDate)} – {date(item.endDate)}</td><td className="px-3 py-3"><Badge variant={statusVariant(item.status)}>{label(item.status)}</Badge></td><td className="px-3 py-3">{date(item.createdAt)}</td>
              <td className="px-3 py-3"><Button label="View" size="sm" variant="secondary" onClick={() => setSelected(item)} /></td>
            </tr>)}
          </tbody>
        </table>
        {!loading && filtered.length === 0 && <EmptyState title="No agreements found" description={agreements.length ? 'Adjust the search or status filter.' : 'Agreements will appear here as owners create them.'} />}
      </div>
      <p className="mt-3 text-xs text-slate-500">Showing {filtered.length} of {agreements.length} agreements</p>
    </section>
    {selected && <CenteredModal open onClose={() => setSelected(null)} maxWidth="max-w-3xl"><div className="rounded-3xl bg-white shadow-2xl"><header className="flex items-start justify-between border-b border-slate-100 px-6 py-5"><div><p className="text-xs font-bold uppercase tracking-widest text-sky-600">Agreement record</p><h2 className="mt-1 text-2xl font-bold">{selected.tenantName || 'Pending tenant'}</h2><p className="mt-1 text-xs text-slate-500">{selected.id}</p></div><Button label="Close" size="sm" variant="ghost" onClick={() => setSelected(null)} /></header><div className="grid gap-5 p-6 sm:grid-cols-2 lg:grid-cols-3"><Detail title="Workflow status"><Badge variant={statusVariant(selected.status)}>{label(selected.status)}</Badge></Detail><Detail title="Agreement type">{label(selected.type)}</Detail><Detail title="Owner">{selected.ownerName}</Detail><Detail title="Owner ID">{selected.ownerId}</Detail><Detail title="Tenant phone">{selected.tenantMobileNumber}</Detail><Detail title="Hostel">{selected.hostelName}</Detail><Detail title="Room">{selected.roomNumber}</Detail><Detail title="Start date">{date(selected.startDate)}</Detail><Detail title="End date">{date(selected.endDate)}</Detail><Detail title="Created">{selected.createdAt ? new Date(selected.createdAt).toLocaleString() : '—'}</Detail><Detail title="Activated">{selected.activatedAt ? new Date(selected.activatedAt).toLocaleString() : '—'}</Detail><Detail title="Monthly rent">{selected.rent != null ? `₹${Number(selected.rent).toLocaleString('en-IN')}` : null}</Detail><Detail title="Deposit">{selected.deposit != null ? `₹${Number(selected.deposit).toLocaleString('en-IN')}` : null}</Detail></div></div></CenteredModal>}
  </div>
}
