import { useEffect, useState } from 'react'
import adminPaymentService from '../../services/adminPaymentService'
import { Alert, Badge, Button, CenteredModal, EmptyState, InputField, PageHeader, SelectField, Skeleton } from '../../components/ui'
import { useAdminPreferences } from '../../contexts/AdminPreferencesContext'

const scopes = ['PLATFORM_BILLING', 'OWNER_COLLECTION']
const types = ['SUBSCRIPTION', 'UPGRADE', 'AGREEMENT_ACTIVATION', 'INSTALLMENT', 'ELECTRICITY', 'OTHER_CHARGE', 'SETTLEMENT', 'TENANT_PAYMENT']
const paymentStatuses = ['PENDING', 'COMPLETED', 'FAILED', 'OVERDUE', 'PARTIALLY_PAID', 'SCHEDULED', 'CANCELLED', 'PAYMENT_IN_PROGRESS', 'PENDING_TENANT_PAYMENT', 'PENDING_OWNER_PAYMENT']
const reviewStatuses = ['NOT_REVIEWED', 'OPEN', 'RECONCILED', 'EXCEPTION', 'IGNORED']
const display = (value) => value?.replaceAll('_', ' ') || 'Not set'
const money = (value) => new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2 }).format(Number(value || 0))
const statusVariant = (status) => ({ COMPLETED: 'success', RECONCILED: 'success', FAILED: 'danger', OVERDUE: 'danger', EXCEPTION: 'danger', PENDING: 'warning', OPEN: 'warning', PARTIALLY_PAID: 'warning', PAYMENT_IN_PROGRESS: 'warning', CANCELLED: 'neutral', IGNORED: 'neutral', SCHEDULED: 'neutral' }[status] || 'info')

function Metric({ label, value, tone = 'slate', hint }) {
  const tones = { slate: 'text-slate-950', emerald: 'text-emerald-600', amber: 'text-amber-600', rose: 'text-rose-600' }
  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
      <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p>
      <p className={`mt-2 text-2xl font-bold ${tones[tone]}`}>{value}</p>
      {hint && <p className="mt-1 text-xs text-slate-500">{hint}</p>}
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

function PaymentDetailModal({ record, onClose, onReview, saving, formatDateTime }) {
  const [reviewStatus, setReviewStatus] = useState(record?.reviewStatus || 'OPEN')
  const [note, setNote] = useState(record?.reviewNote || '')
  useEffect(() => {
    setReviewStatus(record?.reviewStatus || 'OPEN')
    setNote(record?.reviewNote || '')
  }, [record])
  if (!record) return null
  return (
    <CenteredModal open onClose={saving ? undefined : onClose} maxWidth="max-w-3xl">
      <div className="rounded-3xl bg-white shadow-2xl">
        <div className="flex items-start justify-between gap-4 border-b border-slate-100 px-6 py-5">
          <div>
            <p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">{display(record.scope)}</p>
            <h2 className="mt-1 text-2xl font-bold text-slate-950">{display(record.paymentType)}</h2>
            <p className="mt-1 text-sm text-slate-500">{record.description || record.sourceId}</p>
          </div>
          <Button label="Close" size="sm" variant="ghost" onClick={onClose} />
        </div>
        <div className="max-h-[76vh] space-y-6 overflow-y-auto p-6">
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            <Field label="Amount">{money(record.amount)}</Field>
            <Field label="Payment status"><Badge variant={statusVariant(record.paymentStatus)}>{display(record.paymentStatus)}</Badge></Field>
            <Field label="Occurred">{formatDateTime(record.occurredAt)}</Field>
            <Field label="Owner">{record.ownerName}</Field>
            <Field label="Payer">{record.payerName}</Field>
            <Field label="Mode">{record.mode}</Field>
            <Field label="Provider">{record.provider}</Field>
            <Field label="Provider order">{record.providerOrderId}</Field>
            <Field label="Payment reference">{record.paymentReference}</Field>
            <Field label="Source">{`${record.sourceType} \u00b7 ${record.sourceId}`}</Field>
          </div>
          <section className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h3 className="font-semibold text-slate-950">Reconciliation review</h3>
                <p className="mt-1 text-sm text-slate-600">This documents an operations decision. It does not change the original payment, invoice, or gateway transaction.</p>
              </div>
              {record.actionRequired && <Badge variant="danger">Action required</Badge>}
            </div>
            <div className="mt-4 grid gap-3 sm:grid-cols-2">
              <SelectField
                label="Review outcome"
                value={reviewStatus}
                onChange={(event) => setReviewStatus(event.target.value)}
                options={reviewStatuses.slice(1).map((value) => ({ value, label: display(value) }))}
              />
              <div className="rounded-xl border border-slate-200 bg-white p-3 text-sm">
                <p className="font-medium text-slate-700">Last reviewer</p>
                <p className="mt-1 text-slate-500">
                  {record.reviewedBy ? `${record.reviewedBy} \u00b7 ${formatDateTime(record.reviewedAt)}` : 'Not yet reviewed'}
                </p>
              </div>
            </div>
            <label className="mt-3 block">
              <span className="text-sm font-medium text-slate-700">
                Review note {reviewStatus === 'EXCEPTION' && <span className="text-rose-600">required</span>}
              </span>
              <textarea
                value={note}
                onChange={(event) => setNote(event.target.value)}
                maxLength={2000}
                placeholder="Document evidence or follow-up needed."
                className="mt-2 min-h-28 w-full rounded-xl border border-slate-200 p-3 text-sm outline-none focus:border-sky-400 focus:ring-4 focus:ring-sky-100"
              />
            </label>
            <div className="mt-4 flex justify-end">
              <Button label="Save review" loading={saving} onClick={() => onReview({ reviewStatus, note })} />
            </div>
          </section>
        </div>
      </div>
    </CenteredModal>
  )
}

function GatewayHealth({ items, formatDateTime }) {
  const [open, setOpen] = useState(false)
  if (!items?.length) return null
  const issues = items.filter((item) => item.overrideDisabled || item.verificationStatus !== 'VERIFIED' || !item.active).length
  return (
    <section className="rounded-3xl border border-slate-200 bg-white p-5 shadow-sm">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-lg font-semibold text-slate-950">Owner gateway health</h2>
          <p className="mt-1 text-sm text-slate-600">Configuration visibility only. Credentials and owner money remain inaccessible here.</p>
        </div>
        <Button
          label={open ? 'Hide gateway health' : `View gateway health${issues ? ` (${issues} need attention)` : ''}`}
          variant="secondary"
          size="sm"
          onClick={() => setOpen((value) => !value)}
        />
      </div>
      {open && (
        <div className="mt-4 overflow-x-auto">
          <table className="w-full min-w-[760px] text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
              <tr>
                <th className="px-3 py-3 font-semibold">Owner</th>
                <th className="px-3 py-3 font-semibold">Key</th>
                <th className="px-3 py-3 font-semibold">Verification</th>
                <th className="px-3 py-3 font-semibold">Availability</th>
                <th className="px-3 py-3 font-semibold">Last verified</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {items.map((item) => (
                <tr key={item.ownerId} className="hover:bg-slate-50/70">
                  <td className="px-3 py-3 font-medium text-slate-900">
                    {item.ownerName}
                    <span className="ml-2 text-xs font-normal text-slate-500">{item.ownerUsername}</span>
                  </td>
                  <td className="px-3 py-3 text-slate-600">{item.maskedKeyId}</td>
                  <td className="px-3 py-3">
                    <Badge variant={item.verificationStatus === 'VERIFIED' ? 'success' : 'warning'}>{display(item.verificationStatus)}</Badge>
                  </td>
                  <td className="px-3 py-3">
                    <Badge variant={item.overrideDisabled ? 'danger' : item.active ? 'success' : 'warning'}>
                      {item.overrideDisabled ? 'OVERRIDE DISABLED' : item.active ? 'ACTIVE' : 'INACTIVE'}
                    </Badge>
                    {item.overrideReason && <p className="mt-1 max-w-xs text-xs text-slate-500">{item.overrideReason}</p>}
                  </td>
                  <td className="px-3 py-3 text-slate-600">{formatDateTime(item.lastVerifiedAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}

export default function AdminPayments() {
  const { preferences, formatDateTime } = useAdminPreferences()
  const [data, setData] = useState(null)
  const [summary, setSummary] = useState(null)
  const [owners, setOwners] = useState([])
  const [gatewayHealth, setGatewayHealth] = useState([])
  const [search, setSearch] = useState('')
  const [scope, setScope] = useState('')
  const [paymentType, setPaymentType] = useState('')
  const [paymentStatus, setPaymentStatus] = useState('')
  const [reviewStatus, setReviewStatus] = useState('')
  const [ownerId, setOwnerId] = useState('')
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [selected, setSelected] = useState(null)
  const [saving, setSaving] = useState(false)

  const params = { search, scope, paymentType, paymentStatus, reviewStatus, ownerId, page, size: preferences.defaultPageSize }

  const load = async () => {
    const [paymentsResponse, summaryResponse, ownersResponse, healthResponse] = await Promise.all([
      adminPaymentService.list(params),
      adminPaymentService.summary(params),
      adminPaymentService.owners(),
      adminPaymentService.gatewayHealth(),
    ])
    const payload = paymentsResponse.data?.data
    if (!payload || !Array.isArray(payload.payments)) throw new Error('The payment response has an unexpected format.')
    setData(payload)
    setSummary(summaryResponse.data?.data || null)
    setOwners(Array.isArray(ownersResponse.data?.data) ? ownersResponse.data.data : [])
    setGatewayHealth(Array.isArray(healthResponse.data?.data) ? healthResponse.data.data : [])
  }

  useEffect(() => {
    let cancelled = false
    const timeout = setTimeout(async () => {
      try {
        setLoading(true)
        setError('')
        await load()
      } catch (requestError) {
        if (!cancelled) setError(requestError.response?.data?.message || requestError.message || 'Unable to load payment operations.')
      } finally {
        if (!cancelled) setLoading(false)
      }
    }, 220)
    return () => { cancelled = true; clearTimeout(timeout) }
  }, [search, scope, paymentType, paymentStatus, reviewStatus, ownerId, page, preferences.defaultPageSize])

  const update = (setter) => (event) => { setter(event.target.value); setPage(0) }

  const openDetail = async (record) => {
    try {
      const response = await adminPaymentService.get(record.sourceType, record.sourceId)
      setSelected(response.data?.data || record)
    } catch (requestError) {
      setError(requestError.response?.data?.message || 'Unable to load payment details.')
    }
  }

  const review = async (payload) => {
    if (!selected) return
    try {
      setSaving(true)
      const response = await adminPaymentService.review(selected.sourceType, selected.sourceId, payload)
      setSelected(response.data?.data || null)
      await load()
    } catch (requestError) {
      setError(requestError.response?.data?.message || 'Unable to save payment review.')
    } finally {
      setSaving(false)
    }
  }

  const clearFilters = () => { setSearch(''); setScope(''); setPaymentType(''); setPaymentStatus(''); setReviewStatus(''); setOwnerId(''); setPage(0) }

  const payments = data?.payments || []

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Financial operations"
        title="Payments"
        description="Monitor platform billing and owner-collected payments separately, investigate exceptions, and document reconciliation without changing source transactions."
      />

      {error && <Alert type="error" onClose={() => setError('')}>{error}</Alert>}

      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
        <Metric label="Completed volume" value={money(summary?.completedVolume)} tone="emerald" />
        <Metric label="Pending volume" value={money(summary?.pendingVolume)} tone="amber" />
        <Metric label="Failed / overdue" value={money(summary?.failedVolume)} tone="rose" />
        <Metric
          label="Action required"
          value={Number(summary?.actionRequiredCount || 0).toLocaleString('en-IN')}
          tone={summary?.actionRequiredCount ? 'rose' : 'slate'}
          hint={`${Number(summary?.openReviewCount || 0)} open reviews`}
        />
      </div>

      <div className="rounded-3xl border border-slate-200 bg-white p-4 shadow-sm">
        <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
          <InputField label="Search" value={search} onChange={update(setSearch)} placeholder="Reference, owner, payer, order ID" />
          <SelectField label="Money scope" value={scope} onChange={update(setScope)} placeholder="All money scopes" options={scopes.map((value) => ({ value, label: display(value) }))} />
          <SelectField label="Owner" value={ownerId} onChange={update(setOwnerId)} placeholder="All owners" options={owners.map((owner) => ({ value: owner.ownerId, label: owner.ownerName }))} />
          <SelectField label="Payment type" value={paymentType} onChange={update(setPaymentType)} placeholder="All payment types" options={types.map((value) => ({ value, label: display(value) }))} />
          <SelectField label="Payment status" value={paymentStatus} onChange={update(setPaymentStatus)} placeholder="All payment statuses" options={paymentStatuses.map((value) => ({ value, label: display(value) }))} />
          <SelectField label="Review status" value={reviewStatus} onChange={update(setReviewStatus)} placeholder="All review states" options={reviewStatuses.map((value) => ({ value, label: display(value) }))} />
        </div>
        <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3">
          <p className="text-xs text-slate-500">Filter by scope, type, payment status, review state, or owner. Open a record to review or reconcile it.</p>
          <Button label="Clear filters" size="sm" variant="ghost" onClick={clearFilters} />
        </div>
      </div>

      {loading ? (
        <Skeleton className="h-96" />
      ) : payments.length === 0 ? (
        <EmptyState title="No payment records found" description="Adjust the filters or broaden the time period." />
      ) : (
        <div className="overflow-x-auto rounded-3xl border border-slate-200 bg-white shadow-sm">
          <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4">
            <p className="font-semibold text-slate-950">{data.totalElements.toLocaleString('en-IN')} matching payment{data.totalElements === 1 ? '' : 's'}</p>
            <p className="text-sm text-slate-500">Page {data.currentPage + 1} of {Math.max(data.totalPages, 1)}</p>
          </div>
          <table className="w-full min-w-[1180px] text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
              <tr>
                <th className="px-5 py-4 font-semibold">Payment</th>
                <th className="px-5 py-4 font-semibold">Scope</th>
                <th className="px-5 py-4 font-semibold">Owner / payer</th>
                <th className="px-5 py-4 font-semibold">Amount</th>
                <th className="px-5 py-4 font-semibold">Payment status</th>
                <th className="px-5 py-4 font-semibold">Review</th>
                <th className="px-5 py-4 font-semibold">Occurred</th>
                <th className="px-5 py-4 font-semibold text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {payments.map((record) => (
                <tr key={`${record.sourceType}-${record.sourceId}`} className="hover:bg-slate-50/70">
                  <td className="px-5 py-4">
                    <p className="font-semibold text-slate-950">{display(record.paymentType)}</p>
                    <p className="max-w-xs truncate text-xs text-slate-500">{record.description || record.paymentReference || record.sourceId}</p>
                  </td>
                  <td className="px-5 py-4">
                    <Badge variant={record.scope === 'PLATFORM_BILLING' ? 'info' : 'neutral'}>{display(record.scope)}</Badge>
                  </td>
                  <td className="px-5 py-4">
                    <p className="font-medium text-slate-900">{record.ownerName || 'Not available'}</p>
                    <p className="text-xs text-slate-500">Payer: {record.payerName || 'Not available'}</p>
                  </td>
                  <td className="px-5 py-4 font-semibold text-slate-950">{money(record.amount)}</td>
                  <td className="px-5 py-4">
                    <Badge variant={statusVariant(record.paymentStatus)}>{display(record.paymentStatus)}</Badge>
                  </td>
                  <td className="px-5 py-4">
                    {record.reviewStatus
                      ? <Badge variant={statusVariant(record.reviewStatus)}>{display(record.reviewStatus)}</Badge>
                      : <span className="text-xs text-slate-500">Not reviewed</span>}
                    {record.actionRequired && <p className="mt-1 text-xs font-semibold text-rose-700">Action required</p>}
                  </td>
                  <td className="px-5 py-4 text-slate-600">{formatDateTime(record.occurredAt)}</td>
                  <td className="px-5 py-4 text-right">
                    <Button label="Review" variant="secondary" size="sm" onClick={() => openDetail(record)} />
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
          <Button label="Previous" size="sm" variant="secondary" disabled={!data.hasPreviousPage} onClick={() => setPage((value) => value - 1)} />
          <Button label="Next" size="sm" variant="secondary" disabled={!data.hasNextPage} onClick={() => setPage((value) => value + 1)} />
        </div>
      )}

      <GatewayHealth items={gatewayHealth} formatDateTime={formatDateTime} />

      {selected && (
        <PaymentDetailModal
          record={selected}
          onClose={() => setSelected(null)}
          onReview={review}
          saving={saving}
          formatDateTime={formatDateTime}
        />
      )}
    </div>
  )
}
