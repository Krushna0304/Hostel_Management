import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Area, AreaChart, Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import ownerDashboardService from '../../services/ownerDashboardService'
import { ActivityIcon, AlertTriangleIcon, BedIcon, ClipboardIcon, CreditCardIcon, UsersIcon, WalletIcon } from '../../components/icons/AppIcons'
import { Alert, Badge, Button, Card, CardContent, CardHeader, EmptyState, PageHeader, Skeleton } from '../../components/ui'

const INR = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 0 })
const todayInIndia = () => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date())
const dateFrom = (value) => new Date(`${value}T12:00:00`)
const toDateInput = (date) => date.toISOString().slice(0, 10)

function rangeForPreset(preset) {
  const today = dateFrom(todayInIndia())
  if (preset === 'THIS_MONTH') return { from: toDateInput(new Date(today.getFullYear(), today.getMonth(), 1)), to: toDateInput(today) }
  if (preset === 'LAST_MONTH') return { from: toDateInput(new Date(today.getFullYear(), today.getMonth() - 1, 1)), to: toDateInput(new Date(today.getFullYear(), today.getMonth(), 0)) }
  const from = new Date(today)
  from.setDate(today.getDate() - (preset === 'LAST_90_DAYS' ? 89 : 29))
  return { from: toDateInput(from), to: toDateInput(today) }
}

const formatDate = (value, options = { day: '2-digit', month: 'short' }) => {
  if (!value) return 'Not recorded'
  const date = typeof value === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(value) ? dateFrom(value) : new Date(value)
  return new Intl.DateTimeFormat('en-IN', { timeZone: 'Asia/Kolkata', ...options }).format(date)
}
const display = (value) => (value || '').replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase())
const amount = (value) => INR.format(value || 0)
const alertVariant = (severity) => severity === 'HIGH' ? 'danger' : 'warning'

function KpiCard({ label, value, meta, icon, tone = 'slate', action }) {
  const tones = { slate: 'bg-slate-100 text-slate-700', emerald: 'bg-emerald-100 text-emerald-700', amber: 'bg-amber-100 text-amber-700', rose: 'bg-rose-100 text-rose-700', sky: 'bg-sky-100 text-sky-700' }
  return <Card className="h-full"><CardContent className="flex h-full flex-col gap-4 p-5"><div className="flex items-start justify-between gap-3"><p className="text-sm font-medium text-slate-500">{label}</p><div className={`rounded-2xl p-2.5 ${tones[tone]}`}>{icon}</div></div><p className="text-2xl font-bold tracking-tight text-slate-950">{value}</p><div className="mt-auto flex min-h-5 items-center justify-between gap-2"><p className="text-xs leading-5 text-slate-500">{meta}</p>{action ? <button className="shrink-0 text-xs font-semibold text-sky-700 hover:text-sky-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-sky-500" onClick={action.onClick}>{action.label}</button> : null}</div></CardContent></Card>
}

function LoadingDashboard() {
  return <><div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">{Array.from({ length: 6 }).map((_, index) => <Skeleton key={index} className="h-40 rounded-3xl" />)}</div><div className="grid gap-5 xl:grid-cols-[1.7fr_0.9fr]"><Skeleton className="h-96 rounded-3xl" /><Skeleton className="h-96 rounded-3xl" /></div></>
}

function PerformanceRow({ label, value, total, tone }) {
  const percent = total > 0 ? Math.min(100, Math.round((value / total) * 100)) : 0
  return <div><div className="mb-2 flex items-center justify-between gap-3 text-sm"><span className="font-medium text-slate-700">{label}</span><span className="font-semibold text-slate-950">{amount(value)}</span></div><div className="h-2 overflow-hidden rounded-full bg-slate-100"><div className={`h-full rounded-full ${tone}`} style={{ width: `${percent}%` }} /></div></div>
}

export default function OwnerDashboard() {
  const navigate = useNavigate()
  const [preset, setPreset] = useState('THIS_MONTH')
  const [range, setRange] = useState(() => rangeForPreset('THIS_MONTH'))
  const [draftRange, setDraftRange] = useState(() => rangeForPreset('THIS_MONTH'))
  const [hostelId, setHostelId] = useState('')
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const load = async () => {
    setLoading(true)
    setError('')
    try {
      const response = await ownerDashboardService.getSummary({ hostelId, ...range })
      setData(response.data?.data || null)
    } catch (requestError) {
      setError(requestError?.response?.data?.message || requestError?.message || 'Unable to load dashboard data.')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    const controller = new AbortController()
    const fetchSummary = async () => {
      setLoading(true)
      setError('')
      try {
        const response = await ownerDashboardService.getSummary({ hostelId, ...range }, controller.signal)
        setData(response.data?.data || null)
      } catch (requestError) {
        if (requestError?.code !== 'ERR_CANCELED') setError(requestError?.response?.data?.message || requestError?.message || 'Unable to load dashboard data.')
      } finally {
        if (!controller.signal.aborted) setLoading(false)
      }
    }
    fetchSummary()
    return () => controller.abort()
  }, [hostelId, range.from, range.to])

  const selectPreset = (nextPreset) => {
    setPreset(nextPreset)
    if (nextPreset !== 'CUSTOM') {
      const nextRange = rangeForPreset(nextPreset)
      setRange(nextRange)
      setDraftRange(nextRange)
    }
  }
  const applyCustomRange = () => {
    if (!draftRange.from || !draftRange.to) return setError('Choose both a start and end date.')
    if (draftRange.from > draftRange.to) return setError('Start date must be on or before end date.')
    if (draftRange.to > todayInIndia()) return setError('Future dashboard ranges are not available.')
    setError('')
    setRange(draftRange)
  }

  const summary = data?.summary
  const total = summary?.totalCollected
  const performance = data?.collectionPerformance
  const hostels = data?.hostels || []
  const currentHostel = hostels.find((hostel) => hostel.hostelId === hostelId)
  const hour = new Date().getHours()
  const greeting = hour < 12 ? 'Good morning' : hour < 17 ? 'Good afternoon' : 'Good evening'

  return <div className="space-y-5 pb-4">
    <PageHeader eyebrow="Owner workspace" title={`${greeting}${data?.ownerName ? `, ${data.ownerName}` : ''}`} description="Track collections, occupancy and the operational items that need attention across your properties." action={<Button label="Create agreement" icon={<ClipboardIcon className="h-4 w-4" />} onClick={() => navigate('/owner/agreements/create')} />} secondaryAction={<Button label="Money Collection" variant="secondary" icon={<WalletIcon className="h-4 w-4" />} onClick={() => navigate('/owner/collections')} />} />
    <Card><CardContent className="grid gap-3 p-4 lg:grid-cols-[minmax(180px,1fr)_minmax(180px,1fr)_auto]"><label className="space-y-1"><span className="text-xs font-semibold text-slate-600">Property</span><select value={hostelId} onChange={(event) => setHostelId(event.target.value)} className="h-11 w-full rounded-xl border border-slate-200 bg-white px-3 text-sm text-slate-800 outline-none focus:border-sky-400 focus:ring-4 focus:ring-sky-100"><option value="">All properties</option>{hostels.map((hostel) => <option key={hostel.hostelId} value={hostel.hostelId}>{hostel.hostelName}</option>)}</select></label><label className="space-y-1"><span className="text-xs font-semibold text-slate-600">Period</span><select value={preset} onChange={(event) => selectPreset(event.target.value)} className="h-11 w-full rounded-xl border border-slate-200 bg-white px-3 text-sm text-slate-800 outline-none focus:border-sky-400 focus:ring-4 focus:ring-sky-100"><option value="THIS_MONTH">This month</option><option value="LAST_MONTH">Last month</option><option value="LAST_30_DAYS">Last 30 days</option><option value="LAST_90_DAYS">Last 90 days</option><option value="CUSTOM">Custom range</option></select></label><div className="flex items-end"><Button label="Refresh" variant="secondary" icon={<ActivityIcon className="h-4 w-4" />} onClick={load} loading={loading} /></div>{preset === 'CUSTOM' ? <div className="col-span-full grid gap-3 border-t border-slate-100 pt-3 sm:grid-cols-[1fr_1fr_auto]"><label className="space-y-1"><span className="text-xs font-semibold text-slate-600">From</span><input type="date" value={draftRange.from} max={todayInIndia()} onChange={(event) => setDraftRange({ ...draftRange, from: event.target.value })} className="h-11 w-full rounded-xl border border-slate-200 px-3 text-sm outline-none focus:border-sky-400 focus:ring-4 focus:ring-sky-100" /></label><label className="space-y-1"><span className="text-xs font-semibold text-slate-600">To</span><input type="date" value={draftRange.to} max={todayInIndia()} onChange={(event) => setDraftRange({ ...draftRange, to: event.target.value })} className="h-11 w-full rounded-xl border border-slate-200 px-3 text-sm outline-none focus:border-sky-400 focus:ring-4 focus:ring-sky-100" /></label><div className="flex items-end"><Button label="Apply range" onClick={applyCustomRange} /></div></div> : null}</CardContent></Card>
    {error ? <Alert tone="error" title="Dashboard data is unavailable."><div className="flex flex-wrap items-center justify-between gap-3"><span>{error}</span><Button label="Try again" variant="secondary" size="sm" onClick={load} /></div></Alert> : null}
    {loading ? <LoadingDashboard /> : null}
    {!loading && data ? <>
      <div className="flex flex-wrap items-center justify-between gap-3 text-xs text-slate-500"><p>{currentHostel ? currentHostel.hostelName : 'All properties'} · {formatDate(data.period?.from, { day: '2-digit', month: 'short', year: 'numeric' })} to {formatDate(data.period?.to, { day: '2-digit', month: 'short', year: 'numeric' })}</p><p>Updated {formatDate(data.generatedAt, { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' })}</p></div>
      <section className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
        <KpiCard label="Total collected" value={amount(total?.amount)} tone="emerald" icon={<WalletIcon className="h-5 w-5" />} meta={total?.percentageChange === null ? 'No comparison baseline for the previous period' : `${total?.absoluteChange >= 0 ? '+' : ''}${amount(total?.absoluteChange)} (${total?.percentageChange >= 0 ? '+' : ''}${total?.percentageChange}%) vs previous period`} action={{ label: 'View collections', onClick: () => navigate('/owner/collections') }} />
        <KpiCard label="Outstanding dues" value={amount(summary.outstandingDues)} tone="amber" icon={<CreditCardIcon className="h-5 w-5" />} meta="Unpaid obligations due through today" action={{ label: 'Review dues', onClick: () => navigate('/owner/collections') }} />
        <KpiCard label="Overdue payments" value={amount(summary.overdueAmount)} tone="rose" icon={<AlertTriangleIcon className="h-5 w-5" />} meta={`${summary.overdueTenantCount} tenant${summary.overdueTenantCount === 1 ? '' : 's'} with a past-due balance`} action={{ label: 'Follow up', onClick: () => navigate('/owner/collections') }} />
        <KpiCard label="Occupancy rate" value={`${summary.occupancy.rate}%`} tone="sky" icon={<BedIcon className="h-5 w-5" />} meta={`${summary.occupancy.occupiedBeds} occupied of ${summary.occupancy.usableBeds} usable beds`} action={{ label: 'Manage rooms', onClick: () => navigate('/owner/hostels') }} />
        <KpiCard label="Active tenants" value={summary.activeTenants} tone="slate" icon={<UsersIcon className="h-5 w-5" />} meta="Current tenants occupying a bed today" action={{ label: 'View agreements', onClick: () => navigate('/owner/agreements') }} />
        <KpiCard label="Expected next 7 days" value={amount(summary.expectedCollectionsNextSevenDays)} tone="sky" icon={<ActivityIcon className="h-5 w-5" />} meta="Open obligations due from tomorrow through the next seven days" action={{ label: 'Open collection', onClick: () => navigate('/owner/collections') }} />
      </section>
      <section className="grid gap-5 xl:grid-cols-[1.7fr_0.9fr]">
        <Card><CardHeader title="Collection trend" description="Completed tenant collections in the selected period." action={<Badge variant="success">{amount(total?.amount)}</Badge>} /><CardContent className="h-80 px-3 pb-5 sm:px-5">{data.collectionTrend.some((point) => point.amount > 0) ? <ResponsiveContainer width="100%" height="100%"><AreaChart data={data.collectionTrend} margin={{ top: 16, right: 12, left: 4, bottom: 0 }}><defs><linearGradient id="collectionFill" x1="0" x2="0" y1="0" y2="1"><stop offset="0%" stopColor="#0ea5e9" stopOpacity={0.32} /><stop offset="100%" stopColor="#0ea5e9" stopOpacity={0.01} /></linearGradient></defs><CartesianGrid vertical={false} stroke="#e2e8f0" /><XAxis dataKey="date" tickFormatter={(value) => formatDate(value)} tickLine={false} axisLine={false} minTickGap={28} fontSize={12} /><YAxis tickFormatter={(value) => `₹${Number(value) / 1000}k`} tickLine={false} axisLine={false} width={52} fontSize={12} /><Tooltip formatter={(value) => amount(value)} labelFormatter={(value) => formatDate(value, { day: '2-digit', month: 'short', year: 'numeric' })} contentStyle={{ borderRadius: 16, border: '1px solid #e2e8f0' }} /><Area type="monotone" dataKey="amount" name="Collected" stroke="#0284c7" strokeWidth={2.5} fill="url(#collectionFill)" /></AreaChart></ResponsiveContainer> : <EmptyState icon={<WalletIcon className="h-5 w-5" />} title="No collections in this period" description="Completed tenant payments will appear here once they are recorded." actionLabel="Open Money Collection" onAction={() => navigate('/owner/collections')} />}</CardContent></Card>
        <Card><CardHeader title="Items needing attention" description="Only live operational follow-ups are shown." /><CardContent className="space-y-3">{data.alerts.length ? data.alerts.map((alert) => <button key={`${alert.type}-${alert.title}`} onClick={() => navigate(alert.href)} className="w-full rounded-2xl border border-slate-200 p-4 text-left transition hover:border-sky-200 hover:bg-sky-50/50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-sky-500"><div className="flex items-start gap-3"><div className="rounded-xl bg-slate-100 p-2 text-slate-700"><AlertTriangleIcon className="h-4 w-4" /></div><div className="min-w-0 flex-1"><div className="flex items-center justify-between gap-2"><p className="font-semibold text-slate-900">{alert.title}</p><Badge variant={alertVariant(alert.severity)}>{display(alert.severity)}</Badge></div><p className="mt-1 text-sm leading-5 text-slate-500">{alert.description}</p></div></div></button>) : <EmptyState icon={<ActivityIcon className="h-5 w-5" />} title="Everything is up to date" description="There are no overdue payments, upcoming dues, or agreement expirations requiring action." />}</CardContent></Card>
      </section>
      <section className="grid gap-5 xl:grid-cols-2">
        <Card><CardHeader title="Collection by payment method" description="Completed installment collections with a recorded payment method." /><CardContent className="h-72 px-3 pb-5 sm:px-5">{data.collectionByPaymentMethod.length ? <ResponsiveContainer width="100%" height="100%"><BarChart data={data.collectionByPaymentMethod} margin={{ top: 14, right: 12, left: 4, bottom: 0 }}><CartesianGrid vertical={false} stroke="#e2e8f0" /><XAxis dataKey="method" tickFormatter={display} tickLine={false} axisLine={false} fontSize={12} /><YAxis tickFormatter={(value) => `₹${Number(value) / 1000}k`} tickLine={false} axisLine={false} width={52} fontSize={12} /><Tooltip formatter={(value) => amount(value)} labelFormatter={display} contentStyle={{ borderRadius: 16, border: '1px solid #e2e8f0' }} /><Bar dataKey="amount" name="Collected" fill="#14b8a6" radius={[8, 8, 0, 0]} /></BarChart></ResponsiveContainer> : <EmptyState icon={<CreditCardIcon className="h-5 w-5" />} title="No payment-method data" description="This appears after completed installment payments are recorded." />}</CardContent></Card>
        <Card><CardHeader title="Payment collection performance" description="How obligations due in this period are currently allocated." /><CardContent className="space-y-5"><PerformanceRow label="Obligations due" value={performance.obligationsDueInPeriod} total={performance.obligationsDueInPeriod} tone="bg-slate-700" /><PerformanceRow label="Applied to those obligations" value={performance.paidTowardPeriodObligations} total={performance.obligationsDueInPeriod} tone="bg-emerald-500" /><PerformanceRow label="Still remaining" value={performance.remainingForPeriodObligations} total={performance.obligationsDueInPeriod} tone="bg-amber-500" /><div className="rounded-2xl bg-sky-50 px-4 py-3"><p className="text-xs font-semibold uppercase tracking-wide text-sky-700">Collections received in selected period</p><p className="mt-1 text-xl font-bold text-sky-950">{amount(performance.collectionsReceivedInPeriod)}</p><p className="mt-1 text-xs leading-5 text-sky-800">This may include payments applied to obligations due before the selected period.</p></div></CardContent></Card>
      </section>
      <Card><CardHeader title="Recent completed collections" description="A compact operational view. Use Money Collection for full history, receipts, and tenant-wise follow-up." action={<Button label="View all" size="sm" variant="secondary" onClick={() => navigate('/owner/collections')} />} /><CardContent className="p-0">{data.recentPayments.length ? <div className="overflow-x-auto"><table className="w-full min-w-[700px] text-left text-sm"><thead className="border-y border-slate-100 bg-slate-50 text-xs uppercase tracking-wide text-slate-500"><tr><th className="px-6 py-3 font-semibold">Tenant</th><th className="px-6 py-3 font-semibold">Property</th><th className="px-6 py-3 font-semibold">Method</th><th className="px-6 py-3 font-semibold">Collected on</th><th className="px-6 py-3 text-right font-semibold">Amount</th></tr></thead><tbody className="divide-y divide-slate-100">{data.recentPayments.map((payment) => <tr key={payment.scheduleId} className="hover:bg-slate-50/70"><td className="px-6 py-4 font-semibold text-slate-900">{payment.tenantName}</td><td className="px-6 py-4 text-slate-600">{payment.hostelName}<span className="text-slate-400"> · Room {payment.roomNumber}</span></td><td className="px-6 py-4"><Badge variant="neutral">{display(payment.paymentMethod)}</Badge></td><td className="px-6 py-4 text-slate-600">{formatDate(payment.paidAt, { day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' })}</td><td className="px-6 py-4 text-right font-semibold text-emerald-700">{amount(payment.amount)}</td></tr>)}</tbody></table></div> : <div className="p-6"><EmptyState icon={<WalletIcon className="h-5 w-5" />} title="No completed collections in this period" description="Your latest successful tenant payments will appear here." actionLabel="Open Money Collection" onAction={() => navigate('/owner/collections')} /></div>}</CardContent></Card>
    </> : null}
  </div>
}
