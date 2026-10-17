import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import adminSubscriptionService from '../../services/adminSubscriptionService'
import { Alert, Badge, Button, CenteredModal, EmptyState, InputField, PageHeader, SelectField, Skeleton } from '../../components/ui'
import { useAdminPreferences } from '../../contexts/AdminPreferencesContext'

const eventVariant = (event) =>
  event.includes('FAILED') || event.includes('CANCELLED') || event === 'SUSPENDED'
    ? 'danger'
    : event.includes('PENDING') || event.includes('SCHEDULED') || event.includes('EXPIRING') || event.includes('GRACE')
    ? 'warning'
    : 'success'

const amount = (value) =>
  value == null
    ? '—'
    : `₹${Number(value).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`

function Metric({ label, value, tone = 'slate' }) {
  const tones = { slate: 'text-slate-950', emerald: 'text-emerald-600', amber: 'text-amber-600', rose: 'text-rose-600' }
  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
      <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p>
      <p className={`mt-2 text-2xl font-bold ${tones[tone]}`}>{value}</p>
    </div>
  )
}

function Field({ label, children }) {
  return (
    <div>
      <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p>
      <div className="mt-1 break-all text-sm font-medium text-slate-900">{children || 'Not available'}</div>
    </div>
  )
}

function EventDetailModal({ event, onClose, formatDateTime }) {
  if (!event) return null
  return (
    <CenteredModal open onClose={onClose} maxWidth="max-w-2xl">
      <div className="rounded-3xl bg-white shadow-2xl">
        <div className="flex items-start justify-between gap-4 border-b border-slate-100 px-6 py-5">
          <div>
            <p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">Subscription event</p>
            <h2 className="mt-1 text-2xl font-bold text-slate-950">{event.ownerName}</h2>
          </div>
          <Button label="Close" size="sm" variant="ghost" onClick={onClose} />
        </div>
        <div className="max-h-[72vh] space-y-4 overflow-y-auto p-6">
          <div className="grid gap-4 sm:grid-cols-2">
            <Field label="Event type">
              <Badge variant={eventVariant(event.transitionType)}>{event.transitionType.replaceAll('_', ' ')}</Badge>
            </Field>
            <Field label="Actor">{event.actor.replaceAll('_', ' ')}</Field>
            <Field label="Owner">{event.ownerName}</Field>
            <Field label="Plan transition">
              {event.fromPlanName ? `${event.fromPlanName} → ${event.toPlanName}` : event.toPlanName || 'Not available'}
            </Field>
            <Field label="Amount">{amount(event.proratedAmount ?? event.toPrice)}</Field>
            <Field label="Timestamp">{formatDateTime(event.timestamp)}</Field>
          </div>
          {event.reason && (
            <div className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
              <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Reason</p>
              <p className="mt-1 text-sm text-slate-700">{event.reason}</p>
            </div>
          )}
        </div>
      </div>
    </CenteredModal>
  )
}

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
  const [selected, setSelected] = useState(null)
  const subscriptionId = searchParams.get('subscriptionId') || ''
  const ownerId = searchParams.get('ownerId') || ''

  useEffect(() => {
    let cancelled = false
    const load = async () => {
      try {
        setLoading(true)
        setError('')
        const response = await adminSubscriptionService.getActivity({
          search,
          transitionType,
          actor,
          fromDate,
          toDate,
          ownerId,
          subscriptionId,
          page,
          size: preferences.defaultPageSize,
        })
        const payload = response.data?.data
        if (!payload || !Array.isArray(payload.events)) {
          throw new Error('The subscription activity response has an unexpected format.')
        }
        if (!cancelled) setData(payload)
      } catch (requestError) {
        if (!cancelled)
          setError(requestError.response?.data?.message || requestError.message || 'Unable to load subscription activity.')
      } finally {
        if (!cancelled) setLoading(false)
      }
    }
    const timeout = setTimeout(load, 250)
    return () => {
      cancelled = true
      clearTimeout(timeout)
    }
  }, [search, transitionType, actor, fromDate, toDate, ownerId, subscriptionId, page, preferences.defaultPageSize])

  const update = (setter) => (event) => {
    setter(event.target.value)
    setPage(0)
  }

  const clearFilters = () => {
    setSearch('')
    setTransitionType('')
    setActor('')
    setFromDate('')
    setToDate('')
    setPage(0)
  }

  const events = data?.events || []

  const positiveCount = events.filter((e) =>
    ['ACTIVATED_AFTER_PAYMENT', 'UPGRADED', 'REACTIVATED'].includes(e.transitionType)
  ).length

  const warningCount = events.filter((e) =>
    ['PAYMENT_FAILED', 'UPGRADE_PAYMENT_FAILED', 'SUSPENDED', 'TRIAL_EXPIRED', 'GRACE_PERIOD_STARTED'].includes(e.transitionType)
  ).length

  const cancellationCount = events.filter((e) =>
    ['CANCELLED', 'SUBSCRIPTION_EXPIRED'].includes(e.transitionType)
  ).length

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Subscription Operations"
        title="Subscription Activity"
        description={
          subscriptionId
            ? 'Lifecycle history for the selected subscription.'
            : ownerId
            ? 'Lifecycle history for the selected owner.'
            : 'Immutable lifecycle events across all owner subscriptions.'
        }
      />

      {error && <Alert type="error" onClose={() => setError('')}>{error}</Alert>}

      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
        <Metric
          label="Total events"
          value={(data?.totalElements ?? events.length).toLocaleString('en-IN')}
          tone="slate"
        />
        <Metric label="Active / positive" value={positiveCount.toLocaleString('en-IN')} tone="emerald" />
        <Metric label="Warnings" value={warningCount.toLocaleString('en-IN')} tone="amber" />
        <Metric label="Cancellations" value={cancellationCount.toLocaleString('en-IN')} tone="rose" />
      </div>

      <div className="rounded-3xl border border-slate-200 bg-white p-4 shadow-sm">
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
          <InputField label="Search" placeholder="Owner or plan" value={search} onChange={update(setSearch)} />
          <SelectField
            label="Event type"
            value={transitionType}
            onChange={update(setTransitionType)}
            placeholder="All event types"
            options={[
              'CREATED',
              'ACTIVATED_AFTER_PAYMENT',
              'PAYMENT_FAILED',
              'UPGRADE_PAYMENT_PENDING',
              'UPGRADE_PAYMENT_FAILED',
              'UPGRADED',
              'DOWNGRADE_SCHEDULED',
              'DOWNGRADED',
              'DOWNGRADE_CANCELLED',
              'CANCELLED',
              'SUSPENDED',
              'REACTIVATED',
              'TRIAL_EXPIRED',
              'GRACE_PERIOD_STARTED',
              'SUBSCRIPTION_EXPIRED',
              'SUBSCRIPTION_EXPIRING',
              'CUSTOMIZED',
            ].map((value) => ({ value, label: value.replaceAll('_', ' ') }))}
          />
          <SelectField
            label="Actor"
            value={actor}
            onChange={update(setActor)}
            placeholder="All actors"
            options={['ADMIN', 'OWNER', 'SYSTEM', 'PAYMENT_GATEWAY', 'REGISTRATION'].map((value) => ({
              value,
              label: value.replaceAll('_', ' '),
            }))}
          />
          <InputField label="From" type="date" value={fromDate} onChange={update(setFromDate)} />
          <InputField label="To" type="date" value={toDate} onChange={update(setToDate)} />
        </div>
        <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3">
          <p className="text-xs text-slate-500">
            Filter by event type, actor, owner, plan, or date range to narrow lifecycle history.
          </p>
          <Button label="Clear filters" size="sm" variant="ghost" onClick={clearFilters} />
        </div>
      </div>

      {loading ? (
        <Skeleton className="h-96" />
      ) : events.length === 0 ? (
        <EmptyState title="No activity found" description="There are no lifecycle events matching the current filters." />
      ) : (
        <div className="overflow-x-auto rounded-3xl border border-slate-200 bg-white shadow-sm">
          <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4">
            <p className="font-semibold text-slate-950">
              {(data?.totalElements ?? events.length).toLocaleString('en-IN')} lifecycle event
              {(data?.totalElements ?? events.length) === 1 ? '' : 's'}
            </p>
            <p className="text-sm text-slate-500">
              Page {(data?.currentPage ?? 0) + 1} of {Math.max(data?.totalPages ?? 1, 1)}
            </p>
          </div>
          <table className="w-full min-w-[860px] text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
              <tr>
                <th className="px-5 py-4 font-semibold">Event type</th>
                <th className="px-5 py-4 font-semibold">Actor</th>
                <th className="px-5 py-4 font-semibold">Owner / Plan</th>
                <th className="px-5 py-4 font-semibold">Amount</th>
                <th className="px-5 py-4 font-semibold">Timestamp</th>
                <th className="px-5 py-4 font-semibold text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {events.map((event) => (
                <tr key={event.auditId} className="hover:bg-slate-50/70">
                  <td className="px-5 py-4">
                    <Badge variant={eventVariant(event.transitionType)}>
                      {event.transitionType.replaceAll('_', ' ')}
                    </Badge>
                  </td>
                  <td className="px-5 py-4 text-slate-600">{event.actor.replaceAll('_', ' ')}</td>
                  <td className="px-5 py-4">
                    <p className="font-medium text-slate-900">{event.ownerName}</p>
                    <p className="text-xs text-slate-500">
                      {event.fromPlanName ? `${event.fromPlanName} → ${event.toPlanName}` : event.toPlanName || '—'}
                    </p>
                  </td>
                  <td className="px-5 py-4 font-semibold text-slate-950">
                    {amount(event.proratedAmount ?? event.toPrice)}
                  </td>
                  <td className="px-5 py-4 text-slate-600">{formatDateTime(event.timestamp)}</td>
                  <td className="px-5 py-4 text-right">
                    <Button label="View" variant="secondary" size="sm" onClick={() => setSelected(event)} />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {data && data.totalPages > 1 && (
        <div className="flex items-center justify-end gap-3">
          <span className="text-sm text-slate-500">
            Page {data.currentPage + 1} of {data.totalPages}
          </span>
          <Button
            label="Previous"
            size="sm"
            variant="secondary"
            disabled={!data.hasPreviousPage}
            onClick={() => setPage((value) => value - 1)}
          />
          <Button
            label="Next"
            size="sm"
            variant="secondary"
            disabled={!data.hasNextPage}
            onClick={() => setPage((value) => value + 1)}
          />
        </div>
      )}

      {selected && (
        <EventDetailModal event={selected} onClose={() => setSelected(null)} formatDateTime={formatDateTime} />
      )}
    </div>
  )
}
