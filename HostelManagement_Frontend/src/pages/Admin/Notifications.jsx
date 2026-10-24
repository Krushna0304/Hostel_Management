import { useCallback, useEffect, useState } from 'react'
import adminNotificationService from '../../services/adminNotificationService'
import { Alert, Badge, Button, EmptyState, InputField, PageHeader, SelectField, Skeleton } from '../../components/ui'

const statuses = ['PENDING', 'SENT', 'DELIVERED', 'FAILED', 'CANCELLED']
const types = ['PLAN_EXPIRY_REMINDER', 'SETTLEMENT_WINDOW_OPEN', 'URGENT_ACTION_REQUIRED', 'FINAL_NOTICE', 'SETTLEMENT_TRANSACTION_CREATED', 'SETTLEMENT_APPROVED', 'SETTLEMENT_COMPLETED', 'EARLY_SETTLEMENT_REQUESTED', 'EXTENSION_REQUEST_CREATED', 'EXTENSION_REQUEST_APPROVED', 'EXTENSION_REQUEST_REJECTED', 'EXTENSION_PAYMENT_COMPLETED', 'EXTENSION_PAYMENT_REMINDER', 'EXTENSION_REQUEST_EXPIRED', 'ROOM_ALLOCATION_FAILED', 'ROOM_BECAME_AVAILABLE', 'ROOM_OVERBOOKING_DETECTED', 'SYSTEM_ERROR', 'AUDIT_EVENT']
const display = (value) => value?.replaceAll('_', ' ') || '—'
const badgeVariant = (status) => ({ DELIVERED: 'success', SENT: 'info', PENDING: 'warning', FAILED: 'danger', CANCELLED: 'neutral' }[status] || 'neutral')
const formatDate = (value) => value ? new Date(value).toLocaleString() : '—'

function Metric({ title, value, tone = 'slate' }) {
  return <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm"><p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{title}</p><p className={`mt-2 text-2xl font-bold ${tone === 'rose' ? 'text-rose-700' : tone === 'emerald' ? 'text-emerald-700' : 'text-slate-950'}`}>{Number(value || 0).toLocaleString('en-IN')}</p></div>
}

export default function AdminNotifications() {
  const [summary, setSummary] = useState(null)
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [query, setQuery] = useState('')
  const [status, setStatus] = useState('')
  const [type, setType] = useState('')
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [page, setPage] = useState(0)

  const load = useCallback(async () => {
    setLoading(true); setError('')
    try {
      const params = { page, size: 25 }
      if (query.trim()) params.query = query.trim()
      if (status) params.status = status
      if (type) params.type = type
      if (from) params.from = from
      if (to) params.to = to
      const [listResponse, summaryResponse] = await Promise.all([adminNotificationService.list(params), adminNotificationService.getSummary()])
      setData(listResponse.data); setSummary(summaryResponse.data)
    } catch (requestError) {
      setError(requestError.response?.data?.message || 'Unable to load notification delivery data.')
    } finally { setLoading(false) }
  }, [page, query, status, type, from, to])

  useEffect(() => { load() }, [load])
  const clear = () => { setQuery(''); setStatus(''); setType(''); setFrom(''); setTo(''); setPage(0) }
  const notifications = data?.notifications || []

  return <div className="space-y-6">
    <PageHeader eyebrow="Operations" title="Notifications" description="Monitor scheduled tenant notifications, delivery outcomes, and retry pressure across the platform." />
    {error && <Alert type="error">{error}</Alert>}
    <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-5"><Metric title="All queued" value={summary?.total} /><Metric title="Pending" value={summary?.pending} /><Metric title="Sent" value={summary?.sent} /><Metric title="Delivered" value={summary?.delivered} tone="emerald" /><Metric title="Failed" value={summary?.failed} tone="rose" /></div>
    <section className="rounded-3xl border border-slate-200 bg-white p-4 shadow-sm">
      <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-5"><InputField label="Search" value={query} onChange={(event) => { setQuery(event.target.value); setPage(0) }} placeholder="Tenant or agreement ID" /><SelectField label="Delivery status" value={status} onChange={(event) => { setStatus(event.target.value); setPage(0) }} placeholder="All statuses" options={statuses.map((value) => ({ value, label: display(value) }))} /><SelectField label="Notification type" value={type} onChange={(event) => { setType(event.target.value); setPage(0) }} placeholder="All types" options={types.map((value) => ({ value, label: display(value) }))} /><InputField label="Scheduled from" type="date" value={from} onChange={(event) => { setFrom(event.target.value); setPage(0) }} /><InputField label="Scheduled to" type="date" value={to} onChange={(event) => { setTo(event.target.value); setPage(0) }} /></div>
      <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3"><p className="text-xs text-slate-500">Read-only monitoring. Recipient message contents and delivery credentials are not exposed here.</p><Button label="Clear filters" size="sm" variant="ghost" onClick={clear} /></div>
    </section>
    {loading ? <Skeleton className="h-80" /> : notifications.length === 0 ? <EmptyState title="No notifications found" description="Adjust the filters or wait for scheduled notifications to be created." /> : <section className="overflow-x-auto rounded-3xl border border-slate-200 bg-white shadow-sm"><div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 px-5 py-4"><p className="font-semibold text-slate-950">{data.totalElements.toLocaleString('en-IN')} matching notification{data.totalElements === 1 ? '' : 's'}</p><p className="text-sm text-slate-500">Page {data.currentPage + 1} of {Math.max(data.totalPages, 1)}</p></div><table className="w-full min-w-[1000px] text-left text-sm"><thead className="border-b border-slate-200 bg-slate-50 text-slate-600"><tr><th className="px-5 py-4 font-semibold">Notification</th><th className="px-5 py-4 font-semibold">Tenant</th><th className="px-5 py-4 font-semibold">Scheduled</th><th className="px-5 py-4 font-semibold">Delivery status</th><th className="px-5 py-4 font-semibold">Retries</th><th className="px-5 py-4 font-semibold">Last updated</th></tr></thead><tbody className="divide-y divide-slate-100">{notifications.map((item) => <tr key={item.notificationId} className="hover:bg-slate-50/70"><td className="px-5 py-4"><p className="font-semibold text-slate-900">{display(item.type)}</p><p className="mt-1 text-xs text-slate-500">Agreement {item.agreementId}</p></td><td className="px-5 py-4">{item.tenantName || 'Tenant unavailable'}</td><td className="whitespace-nowrap px-5 py-4">{item.scheduledDate || '—'}</td><td className="px-5 py-4"><Badge variant={badgeVariant(item.status)}>{display(item.status)}</Badge>{item.sentAt && <p className="mt-1 text-xs text-slate-500">Sent {formatDate(item.sentAt)}</p>}</td><td className="px-5 py-4">{item.retryCount} / {item.maxRetries}</td><td className="whitespace-nowrap px-5 py-4 text-slate-500">{formatDate(item.updatedAt || item.createdAt)}</td></tr>)}</tbody></table></section>}
    {data && data.totalPages > 1 && <div className="flex items-center justify-end gap-3"><Button label="Previous" variant="secondary" size="sm" disabled={!data.hasPreviousPage || loading} onClick={() => setPage((value) => value - 1)} /><Button label="Next" variant="secondary" size="sm" disabled={!data.hasNextPage || loading} onClick={() => setPage((value) => value + 1)} /></div>}
  </div>
}
