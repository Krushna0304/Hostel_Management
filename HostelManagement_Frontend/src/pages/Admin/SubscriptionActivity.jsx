import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import adminSubscriptionService from '../../services/adminSubscriptionService'
import { Alert, Badge, Button, EmptyState, InputField, PageHeader, SelectField, Skeleton } from '../../components/ui'
import { useAdminPreferences } from '../../contexts/AdminPreferencesContext'

const eventVariant = (event) => event.includes('FAILED') || event.includes('CANCELLED') || event === 'SUSPENDED' ? 'danger' : event.includes('PENDING') || event.includes('SCHEDULED') || event.includes('EXPIRING') || event.includes('GRACE') ? 'warning' : 'success'
const amount = (value) => value == null ? '—' : `₹${Number(value).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`

export default function SubscriptionActivity() {
  const [searchParams] = useSearchParams()
  const { preferences, formatDateTime } = useAdminPreferences()
  const [data, setData] = useState(null)
  const [search, setSearch] = useState('')
  const [transitionType, setTransitionType] = useState('')
  const [actor, setActor] = useState('')
  const [fromDate, setFromDate] = useState('')
  const [toDate, setToDate] = useState('')
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const subscriptionId = searchParams.get('subscriptionId') || ''
  const ownerId = searchParams.get('ownerId') || ''

  useEffect(() => {
    let cancelled = false
    const load = async () => {
      try {
        setLoading(true)
        setError('')
        const response = await adminSubscriptionService.getActivity({ search, transitionType, actor, fromDate, toDate, ownerId, subscriptionId, page, size: preferences.defaultPageSize })
        const payload = response.data?.data
        if (!payload || !Array.isArray(payload.events)) {
          throw new Error('The subscription activity response has an unexpected format.')
        }
        if (!cancelled) setData(payload)
      } catch (requestError) {
        if (!cancelled) setError(requestError.response?.data?.message || requestError.message || 'Unable to load subscription activity.')
      } finally {
        if (!cancelled) setLoading(false)
      }
    }
    const timeout = setTimeout(load, 250)
    return () => { cancelled = true; clearTimeout(timeout) }
  }, [search, transitionType, actor, fromDate, toDate, ownerId, subscriptionId, page, preferences.defaultPageSize])

  const update = (setter) => (event) => { setter(event.target.value); setPage(0) }
  const events = data?.events || []
  return <div className="space-y-6">
    <PageHeader eyebrow="Subscription Operations" title="Subscription Activity" description={subscriptionId ? 'Lifecycle history for the selected subscription.' : ownerId ? 'Lifecycle history for the selected owner.' : 'Immutable lifecycle events across all owner subscriptions.'} />
    {error && <Alert type="error">{error}</Alert>}
    <div className="grid gap-3 rounded-3xl border border-slate-200 bg-white p-4 md:grid-cols-2 xl:grid-cols-5">
      <InputField label="Search" placeholder="Owner or plan" value={search} onChange={update(setSearch)} />
      <SelectField label="Event" value={transitionType} onChange={update(setTransitionType)} options={['CREATED', 'ACTIVATED_AFTER_PAYMENT', 'PAYMENT_FAILED', 'UPGRADE_PAYMENT_PENDING', 'UPGRADE_PAYMENT_FAILED', 'UPGRADED', 'DOWNGRADE_SCHEDULED', 'DOWNGRADED', 'DOWNGRADE_CANCELLED', 'CANCELLED', 'SUSPENDED', 'REACTIVATED', 'TRIAL_EXPIRED', 'GRACE_PERIOD_STARTED', 'SUBSCRIPTION_EXPIRED', 'SUBSCRIPTION_EXPIRING', 'CUSTOMIZED'].map((value) => ({ value, label: value.replaceAll('_', ' ') }))} />
      <SelectField label="Actor" value={actor} onChange={update(setActor)} options={['ADMIN', 'OWNER', 'SYSTEM', 'PAYMENT_GATEWAY', 'REGISTRATION'].map((value) => ({ value, label: value.replaceAll('_', ' ') }))} />
      <InputField label="From" type="date" value={fromDate} onChange={update(setFromDate)} />
      <InputField label="To" type="date" value={toDate} onChange={update(setToDate)} />
    </div>
    {loading ? <Skeleton className="h-96" /> : events.length === 0 ? <EmptyState title="No activity found" description="There are no lifecycle events matching the current filters." /> : <div className="space-y-3">{events.map((event) => <article key={event.auditId} className="rounded-3xl border border-slate-200 bg-white p-5"><div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between"><div className="space-y-2"><div className="flex flex-wrap items-center gap-2"><Badge variant={eventVariant(event.transitionType)}>{event.transitionType.replaceAll('_', ' ')}</Badge><span className="text-xs font-medium uppercase tracking-wide text-slate-500">{event.actor.replaceAll('_', ' ')}</span></div><p className="font-semibold text-slate-950">{event.ownerName}: {event.fromPlanName ? `${event.fromPlanName} → ` : ''}{event.toPlanName}</p><p className="text-sm text-slate-600">{event.reason || 'No reason recorded'}</p></div><div className="text-left sm:text-right"><p className="font-semibold text-slate-900">{amount(event.proratedAmount ?? event.toPrice)}</p><p className="mt-1 text-xs text-slate-500">{formatDateTime(event.timestamp)}</p></div></div></article>)}</div>}
    {data && data.totalPages > 1 && <div className="flex items-center justify-end gap-3"><span className="text-sm text-slate-500">Page {data.currentPage + 1} of {data.totalPages}</span><Button size="sm" label="Previous" variant="secondary" disabled={!data.hasPreviousPage} onClick={() => setPage((value) => value - 1)} /><Button size="sm" label="Next" variant="secondary" disabled={!data.hasNextPage} onClick={() => setPage((value) => value + 1)} /></div>}
  </div>
}
