import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import adminSubscriptionService from '../../services/adminSubscriptionService'
import { Alert, Badge, Button, CenteredModal, EmptyState, InputField, PageHeader, SelectField, Skeleton } from '../../components/ui'
import { useAdminPreferences } from '../../contexts/AdminPreferencesContext'

const statusVariant = (status) => ({ ACTIVE: 'success', TRIAL: 'info', EXPIRING: 'warning', GRACE_PERIOD: 'warning', PENDING_PAYMENT: 'warning', EXPIRED: 'danger', CANCELLED: 'danger', SUSPENDED: 'danger' }[status] || 'neutral')
const formatMoney = (amount) => `₹${Number(amount || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`

function Metric({ label, value, tone = 'slate' }) {
  const tones = { slate: 'text-slate-950', emerald: 'text-emerald-600', amber: 'text-amber-600', rose: 'text-rose-600' }
  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
      <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p>
      <p className={`mt-2 text-2xl font-bold ${tones[tone]}`}>{value}</p>
    </div>
  )
}

export default function OwnerSubscriptions() {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const { preferences, formatDate } = useAdminPreferences()
  const [data, setData] = useState(null)
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState('')
  const [billingCycle, setBillingCycle] = useState('')
  const [page, setPage] = useState(0)
  const [refreshToken, setRefreshToken] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  // Pre-populate status filter from URL query param (e.g. from dashboard alert links)
  useEffect(() => {
    const paramStatus = searchParams.get('status')
    if (!paramStatus) return
    // Map backend URL values to the filter enum values used by this page
    const statusMap = {
      EXPIRING_SOON: 'EXPIRING',
      EXPIRED: 'EXPIRED',
    }
    const mapped = statusMap[paramStatus]
    if (mapped) setStatus(mapped)
  }, []) // intentionally empty — run only once on mount

  useEffect(() => {
    let cancelled = false
    const load = async () => {
      try {
        setLoading(true)
        setError('')
        const response = await adminSubscriptionService.list({ search, status, billingCycle, page, size: preferences.defaultPageSize })
        const payload = response.data?.data
        if (!payload || !Array.isArray(payload.subscriptions)) {
          throw new Error('The subscription list response has an unexpected format.')
        }
        if (!cancelled) setData(payload)
      } catch (requestError) {
        if (!cancelled) setError(requestError.response?.data?.message || requestError.message || 'Unable to load owner subscriptions.')
      } finally {
        if (!cancelled) setLoading(false)
      }
    }
    const timeout = setTimeout(load, 250)
    return () => { cancelled = true; clearTimeout(timeout) }
  }, [search, status, billingCycle, page, preferences.defaultPageSize, refreshToken])

  const updateFilter = (setter) => (event) => { setter(event.target.value); setPage(0) }
  const clearFilters = () => { setSearch(''); setStatus(''); setBillingCycle(''); setPage(0) }

  const subscriptions = data?.subscriptions || []

  const activeCount = subscriptions.filter((s) => s.status === 'ACTIVE').length
  const trialCount = subscriptions.filter((s) => s.status === 'TRIAL').length
  const expiringCount = subscriptions.filter((s) => s.status === 'EXPIRING' || s.status === 'GRACE_PERIOD').length
  const expiredCount = subscriptions.filter((s) => s.status === 'EXPIRED' || s.status === 'CANCELLED').length

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Subscription Operations"
        title="Owner Subscriptions"
        description="View the plan, version, lifecycle state, billing dates, and outstanding change for every owner."
      />

      {error && <Alert type="error" onClose={() => setError('')}>{error}</Alert>}
      {notice && <Alert type="success" onClose={() => setNotice('')}>{notice}</Alert>}

      {data && (
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          <Metric label="Total subscriptions" value={(data.totalElements ?? subscriptions.length).toLocaleString('en-IN')} tone="slate" />
          <Metric label="Active" value={activeCount.toLocaleString('en-IN')} tone="emerald" />
          <Metric label="Expiring / Grace" value={expiringCount.toLocaleString('en-IN')} tone="amber" />
          <Metric label="Expired / Cancelled" value={expiredCount.toLocaleString('en-IN')} tone="rose" />
        </div>
      )}

      <div className="rounded-3xl border border-slate-200 bg-white p-4 shadow-sm">
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
          <InputField label="Search" placeholder="Owner or plan" value={search} onChange={updateFilter(setSearch)} />
          <SelectField
            label="Lifecycle status"
            value={status}
            onChange={updateFilter(setStatus)}
            placeholder="All lifecycle statuses"
            options={['ACTIVE', 'TRIAL', 'EXPIRING', 'GRACE_PERIOD', 'PENDING_PAYMENT', 'EXPIRED', 'CANCELLED', 'SUSPENDED'].map((value) => ({ value, label: value.replaceAll('_', ' ') }))}
          />
          <SelectField
            label="Billing cycle"
            value={billingCycle}
            onChange={updateFilter(setBillingCycle)}
            placeholder="All billing cycles"
            options={[{ value: 'MONTHLY', label: 'Monthly' }, { value: 'ANNUAL', label: 'Annual' }]}
          />
        </div>
        <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3">
          <p className="text-xs text-slate-500">Filter by lifecycle status or billing cycle to narrow the subscription list.</p>
          <Button label="Clear filters" size="sm" variant="ghost" onClick={clearFilters} />
        </div>
      </div>

      {loading ? (
        <Skeleton className="h-96" />
      ) : subscriptions.length === 0 ? (
        <EmptyState title="No subscriptions found" description="Adjust the filters or search for another owner or plan." />
      ) : (
        <div className="overflow-x-auto rounded-3xl border border-slate-200 bg-white shadow-sm">
          <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4">
            <p className="font-semibold text-slate-950">{data.totalElements.toLocaleString('en-IN')} subscription{data.totalElements === 1 ? '' : 's'}</p>
            <p className="text-sm text-slate-500">Page {data.currentPage + 1} of {Math.max(data.totalPages, 1)}</p>
          </div>
          <table className="w-full min-w-[1050px] text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
              <tr>
                <th className="px-5 py-4 font-semibold">Owner</th>
                <th className="px-5 py-4 font-semibold">Plan / version</th>
                <th className="px-5 py-4 font-semibold">Status</th>
                <th className="px-5 py-4 font-semibold">Billing</th>
                <th className="px-5 py-4 font-semibold">Next renewal</th>
                <th className="px-5 py-4 font-semibold">Pending change</th>
                <th className="px-5 py-4 text-right font-semibold">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {subscriptions.map((subscription) => (
                <tr key={subscription.subscriptionId} className="hover:bg-slate-50/70">
                  <td className="px-5 py-4">
                    <p className="font-semibold text-slate-950">{subscription.ownerName}</p>
                    <p className="text-xs text-slate-500">Assigned {formatDate(subscription.startDate)}</p>
                  </td>
                  <td className="px-5 py-4">
                    <p className="font-medium text-slate-900">{subscription.planName}</p>
                    <p className="text-xs text-slate-500">Version {subscription.versionId?.slice(0, 8)}</p>
                  </td>
                  <td className="px-5 py-4">
                    <Badge variant={statusVariant(subscription.status)}>{subscription.status.replaceAll('_', ' ')}</Badge>
                  </td>
                  <td className="px-5 py-4">
                    <p className="font-medium text-slate-900">{formatMoney(subscription.pricePaid)}</p>
                    <p className="text-xs text-slate-500">{subscription.billingCycle || 'Not set'} · Auto-renew {subscription.autoRenew ? 'on' : 'off'}</p>
                  </td>
                  <td className="px-5 py-4 text-slate-700">{formatDate(subscription.nextRenewalDate)}</td>
                  <td className="px-5 py-4">
                    {subscription.pendingTransitionType ? (
                      <>
                        <p className="font-medium text-slate-900">{subscription.pendingTransitionType}</p>
                        <p className="text-xs text-slate-500">to {subscription.pendingTargetPlanName}</p>
                      </>
                    ) : (
                      <span className="text-slate-400">None</span>
                    )}
                  </td>
                  <td className="px-5 py-4 text-right">
                    <Button
                      size="sm"
                      label="History"
                      variant="secondary"
                      onClick={() => navigate(`/admin/subscription-activity?subscriptionId=${subscription.subscriptionId}`)}
                    />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {data && data.totalPages > 1 && (
        <div className="flex items-center justify-end gap-3">
          <span className="text-sm text-slate-500">Page {data.currentPage + 1} of {data.totalPages}</span>
          <Button size="sm" label="Previous" variant="secondary" disabled={!data.hasPreviousPage} onClick={() => setPage((value) => value - 1)} />
          <Button size="sm" label="Next" variant="secondary" disabled={!data.hasNextPage} onClick={() => setPage((value) => value + 1)} />
        </div>
      )}
    </div>
  )
}
