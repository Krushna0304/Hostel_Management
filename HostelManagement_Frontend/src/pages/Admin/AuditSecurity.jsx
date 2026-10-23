import { useCallback, useEffect, useState } from 'react'
import adminAuditService from '../../services/adminAuditService'
import { Alert, Badge, Button, EmptyState, InputField, PageHeader, SelectField, Skeleton } from '../../components/ui'

const display = (value) => value?.replaceAll('_', ' ') || '—'
const formatDate = (value) => value ? new Date(value).toLocaleString() : '—'

export default function AuditSecurity() {
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [query, setQuery] = useState('')
  const [success, setSuccess] = useState('')
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [page, setPage] = useState(0)

  const load = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const params = { page, size: 25 }
      if (query.trim()) params.query = query.trim()
      if (success !== '') params.success = success
      if (from) params.from = from
      if (to) params.to = to
      const response = await adminAuditService.listSecurityEvents(params)
      setData(response.data)
    } catch (requestError) {
      setError(requestError.response?.data?.message || 'Unable to load security events.')
    } finally { setLoading(false) }
  }, [page, query, success, from, to])

  useEffect(() => { load() }, [load])
  const clear = () => { setQuery(''); setSuccess(''); setFrom(''); setTo(''); setPage(0) }
  const events = data?.events || []
  const failedOnPage = events.filter((event) => !event.success).length

  return <div className="space-y-6">
    <PageHeader eyebrow="Platform governance" title="Audit & security" description="Review authentication activity, investigate failed sign-ins, and retain an accountable view of access events." />
    {error && <Alert type="error">{error}</Alert>}
    <div className="grid gap-3 sm:grid-cols-2"><div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm"><p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Matching sign-in events</p><p className="mt-2 text-2xl font-bold text-slate-950">{loading ? '—' : (data?.totalElements || 0).toLocaleString('en-IN')}</p></div><div className="rounded-2xl border border-rose-100 bg-rose-50 p-4 shadow-sm"><p className="text-xs font-semibold uppercase tracking-wide text-rose-700">Failed on this page</p><p className="mt-2 text-2xl font-bold text-rose-800">{loading ? '—' : failedOnPage}</p></div></div>
    <section className="rounded-3xl border border-slate-200 bg-white p-4 shadow-sm">
      <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-4"><InputField label="Account search" value={query} onChange={(event) => { setQuery(event.target.value); setPage(0) }} placeholder="Username" /><SelectField label="Outcome" value={success} onChange={(event) => { setSuccess(event.target.value); setPage(0) }} placeholder="All outcomes" options={[{ value: 'true', label: 'Successful' }, { value: 'false', label: 'Failed' }]} /><InputField type="datetime-local" label="From" value={from} onChange={(event) => { setFrom(event.target.value); setPage(0) }} /><InputField type="datetime-local" label="To" value={to} onChange={(event) => { setTo(event.target.value); setPage(0) }} /></div>
      <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3"><p className="text-xs text-slate-500">Sign-in attempts are recorded without passwords or authentication tokens.</p><Button label="Clear filters" size="sm" variant="ghost" onClick={clear} /></div>
    </section>
    {loading ? <Skeleton className="h-80" /> : events.length === 0 ? <EmptyState title="No security events found" description="No sign-in events match these filters. Events are recorded after the security audit migration is applied." /> : <section className="overflow-x-auto rounded-3xl border border-slate-200 bg-white shadow-sm"><div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 px-5 py-4"><p className="font-semibold text-slate-950">{data.totalElements.toLocaleString('en-IN')} matching events</p><p className="text-sm text-slate-500">Page {data.currentPage + 1} of {Math.max(data.totalPages, 1)}</p></div><table className="w-full min-w-[900px] text-left text-sm"><thead className="border-b border-slate-200 bg-slate-50 text-slate-600"><tr><th className="px-5 py-4 font-semibold">Time</th><th className="px-5 py-4 font-semibold">Account</th><th className="px-5 py-4 font-semibold">Event</th><th className="px-5 py-4 font-semibold">Outcome</th><th className="px-5 py-4 font-semibold">IP address</th><th className="px-5 py-4 font-semibold">Client</th></tr></thead><tbody className="divide-y divide-slate-100">{events.map((event) => <tr key={event.eventId} className="hover:bg-slate-50/70"><td className="whitespace-nowrap px-5 py-4 text-slate-600">{formatDate(event.createdAt)}</td><td className="px-5 py-4"><p className="font-medium text-slate-900">{event.username || 'Unknown account'}</p><p className="mt-1 text-xs text-slate-500">{event.userId || 'Account not resolved'}</p></td><td className="px-5 py-4">{display(event.eventType)}</td><td className="px-5 py-4"><Badge variant={event.success ? 'success' : 'danger'}>{event.success ? 'SUCCESS' : 'FAILED'}</Badge></td><td className="px-5 py-4 font-mono text-xs">{event.ipAddress || '—'}</td><td className="max-w-xs truncate px-5 py-4 text-xs text-slate-500" title={event.userAgent}>{event.userAgent || '—'}</td></tr>)}</tbody></table></section>}
    {data && data.totalPages > 1 && <div className="flex items-center justify-end gap-3"><Button label="Previous" variant="secondary" size="sm" disabled={!data.hasPreviousPage || loading} onClick={() => setPage((value) => value - 1)} /><Button label="Next" variant="secondary" size="sm" disabled={!data.hasNextPage || loading} onClick={() => setPage((value) => value + 1)} /></div>}
  </div>
}
