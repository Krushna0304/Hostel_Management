import { useEffect, useState } from 'react'
import systemManagementService from '../../services/systemManagementService'
import { Alert, Badge, Button, EmptyState, PageHeader, Skeleton, StatCard, useConfirm } from '../../components/ui'
import { useAdminPreferences } from '../../contexts/AdminPreferencesContext'

const formatUptime = (seconds = 0) => {
  const days = Math.floor(seconds / 86400)
  const hours = Math.floor((seconds % 86400) / 3600)
  const minutes = Math.floor((seconds % 3600) / 60)
  return days > 0 ? `${days}d ${hours}h` : `${hours}h ${minutes}m`
}

const statusVariant = (status) => status === 'UP' ? 'success' : 'danger'

export default function SystemManagement() {
  const { confirm } = useConfirm()
  const { preferences, formatDateTime } = useAdminPreferences()
  const [overview, setOverview] = useState(null)
  const [history, setHistory] = useState([])
  const [message, setMessage] = useState('')
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const load = async () => {
    try {
      setLoading(true)
      setError('')
      const [overviewResponse, historyResponse] = await Promise.all([
        systemManagementService.getOverview(),
        systemManagementService.getMaintenanceHistory(),
      ])
      const nextOverview = overviewResponse.data?.data
      if (!nextOverview?.maintenance || !nextOverview?.metrics) {
        throw new Error('The system management response has an unexpected format.')
      }
      setOverview(nextOverview)
      setMessage(nextOverview.maintenance.message || '')
      setHistory(historyResponse.data?.data?.entries || [])
    } catch (requestError) {
      setError(requestError.response?.data?.message || requestError.message || 'Unable to load system management data.')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { load() }, [])

  useEffect(() => {
    if (!preferences.systemRefreshSeconds) return undefined
    const timer = window.setInterval(load, preferences.systemRefreshSeconds * 1000)
    return () => window.clearInterval(timer)
  }, [preferences.systemRefreshSeconds])

  const saveMaintenance = async (enabled) => {
    const trimmedMessage = message.trim()
    if (enabled && !trimmedMessage) {
      setError('Enter a message that users will see during maintenance.')
      return
    }

    const confirmed = await confirm(
      enabled
        ? 'Non-admin users will be unable to use platform operations until maintenance mode is ended. Admin access and payment webhooks will remain available.'
        : 'Non-admin platform access will be restored immediately.',
      { title: `${enabled ? 'Enable' : 'End'} maintenance mode?`, confirmText: enabled ? 'Enable maintenance' : 'End maintenance', variant: enabled ? 'danger' : 'default' },
    )
    if (!confirmed) return

    try {
      setSaving(true)
      setError('')
      setNotice('')
      const response = await systemManagementService.updateMaintenance({ enabled, message: trimmedMessage || null })
      const maintenance = response.data?.data
      if (!maintenance) throw new Error('The maintenance update response has an unexpected format.')
      setOverview((current) => ({ ...current, maintenance }))
      setMessage(maintenance.message || '')
      setNotice(enabled ? 'Maintenance mode is now active.' : 'Maintenance mode has ended and platform access is restored.')
      const historyResponse = await systemManagementService.getMaintenanceHistory()
      setHistory(historyResponse.data?.data?.entries || [])
    } catch (requestError) {
      setError(requestError.response?.data?.message || requestError.message || 'Unable to update maintenance mode.')
    } finally {
      setSaving(false)
    }
  }

  if (loading) return <Skeleton className="h-[680px]" />
  const maintenance = overview?.maintenance
  const metrics = overview?.metrics

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Platform Operations"
        title="System Management"
        description="Monitor platform readiness and control a safe, auditable maintenance window."
        action={<Button label="Refresh diagnostics" variant="secondary" onClick={load} />}
      />

      {error && <Alert type="error" title="System management unavailable">{error}</Alert>}
      {notice && <Alert type="success" title="Maintenance policy updated" onClose={() => setNotice('')}>{notice}</Alert>}

      {/* Platform readiness hero */}
      <div className="overflow-hidden rounded-3xl border border-slate-200 bg-white shadow-sm">
        <div className="flex flex-col lg:grid lg:grid-cols-[1.3fr_1fr]">
          <div className="bg-gradient-to-br from-slate-950 via-slate-900 to-sky-950 p-6 text-white sm:p-8">
            <p className="text-xs font-bold uppercase tracking-[0.24em] text-sky-300">Platform readiness</p>
            <div className="mt-6 flex flex-wrap items-end gap-4">
              <div>
                <p className="text-4xl font-bold tracking-tight">{overview?.applicationStatus === 'UP' ? 'Operational' : 'Degraded'}</p>
                <p className="mt-2 max-w-lg text-sm text-slate-300">{overview?.applicationName} has been running for {formatUptime(overview?.uptimeSeconds)}.</p>
              </div>
              <Badge variant={overview?.applicationStatus === 'UP' ? 'success' : 'danger'}>{overview?.applicationStatus}</Badge>
            </div>
            <div className="mt-8 grid gap-3 sm:grid-cols-2">
              <div className="rounded-2xl border border-white/10 bg-white/10 p-4">
                <p className="text-xs text-slate-300">Application</p>
                <p className="mt-1 font-semibold">Healthy request path</p>
              </div>
              <div className="rounded-2xl border border-white/10 bg-white/10 p-4">
                <p className="text-xs text-slate-300">Database</p>
                <p className="mt-1 font-semibold">{overview?.database?.productName || 'Connection unavailable'}</p>
              </div>
            </div>
          </div>
          <div className="p-6 sm:p-8">
            <p className="text-xs font-bold uppercase tracking-[0.2em] text-slate-400">Live checks</p>
            <div className="mt-5 space-y-4">
              <div className="flex items-center justify-between border-b border-slate-100 pb-4">
                <span className="text-sm text-slate-600">Application API</span>
                <Badge variant={statusVariant(overview?.applicationStatus)}>{overview?.applicationStatus}</Badge>
              </div>
              <div className="flex items-center justify-between border-b border-slate-100 pb-4">
                <span className="text-sm text-slate-600">PostgreSQL connection</span>
                <Badge variant={statusVariant(overview?.database?.status)}>{overview?.database?.status}</Badge>
              </div>
              <div>
                <p className="text-sm text-slate-600">Database engine</p>
                <p className="mt-1 text-sm font-semibold text-slate-900">
                  {overview?.database?.productName || 'Not available'}{overview?.database?.productVersion ? ` (${overview.database.productVersion})` : ''}
                </p>
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* Metrics stat cards */}
      <section className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard label="Owners" value={metrics?.owners ?? 0} meta="Registered platform owners" />
        <StatCard label="Tenants" value={metrics?.tenants ?? 0} meta="Registered tenant accounts" />
        <StatCard label="Hostels" value={metrics?.hostels ?? 0} meta="Hostels across the platform" />
        <StatCard label="Active subscriptions" value={metrics?.activeSubscriptions ?? 0} meta="Subscriptions currently enabled" />
      </section>

      {/* Maintenance mode */}
      <section className={`rounded-3xl border p-6 sm:p-8 ${maintenance?.enabled ? 'border-rose-200 bg-rose-50/70' : 'border-slate-200 bg-white'}`}>
        <div className="flex flex-col justify-between gap-5 md:flex-row md:items-start">
          <div>
            <p className="text-xs font-bold uppercase tracking-[0.2em] text-slate-500">Access control</p>
            <div className="mt-2 flex flex-wrap items-center gap-3">
              <h2 className="text-2xl font-bold tracking-tight text-slate-950">Maintenance mode</h2>
              <Badge variant={maintenance?.enabled ? 'danger' : 'success'}>{maintenance?.enabled ? 'ACTIVE' : 'INACTIVE'}</Badge>
            </div>
            <p className="mt-2 max-w-2xl text-sm leading-6 text-slate-600">
              When active, non-admin business requests receive a maintenance response. Administrators can continue to operate this module and signed subscription payment webhooks remain available.
            </p>
          </div>
          <p className="text-sm text-slate-500">
            Last changed: {formatDateTime(maintenance?.updatedAt)}{maintenance?.updatedBy ? ` by ${maintenance.updatedBy}` : ''}
          </p>
        </div>

        <div className="mt-6 grid gap-5 lg:grid-cols-[1fr_auto] lg:items-end">
          <label className="block">
            <span className="text-sm font-semibold text-slate-800">User-facing maintenance message</span>
            <textarea
              value={message}
              onChange={(event) => setMessage(event.target.value)}
              maxLength={500}
              rows={4}
              placeholder="Example: Scheduled maintenance is in progress. Please try again after 2:00 PM."
              className="mt-2 w-full rounded-2xl border border-slate-200 bg-white px-4 py-3 text-sm text-slate-900 outline-none transition placeholder:text-slate-400 focus:border-sky-400 focus:ring-4 focus:ring-sky-100"
            />
            <span className="mt-1 block text-xs text-slate-500">Required to enable maintenance. {message.length}/500</span>
          </label>
          <div className="flex flex-wrap gap-3 lg:justify-end">
            <Button label={maintenance?.enabled ? 'Update message' : 'Enable maintenance'} variant={maintenance?.enabled ? 'secondary' : 'danger'} loading={saving} onClick={() => saveMaintenance(true)} />
            <Button label="End maintenance" variant="success" loading={saving} disabled={!maintenance?.enabled} onClick={() => saveMaintenance(false)} />
          </div>
        </div>
      </section>

      {/* Maintenance history table */}
      <div className="overflow-x-auto rounded-3xl border border-slate-200 bg-white shadow-sm">
        <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4">
          <div>
            <p className="text-xs font-bold uppercase tracking-[0.2em] text-slate-400">Change record</p>
            <h2 className="mt-1 text-xl font-bold text-slate-950">Maintenance history</h2>
          </div>
          <span className="text-sm text-slate-500">Latest 10 changes</span>
        </div>
        {history.length === 0 ? (
          <EmptyState title="No maintenance history" description="No maintenance policy changes have been recorded." />
        ) : (
          <table className="w-full min-w-[640px] text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
              <tr>
                <th className="px-5 py-4 font-semibold">Status</th>
                <th className="px-5 py-4 font-semibold">Changed by</th>
                <th className="px-5 py-4 font-semibold">Message</th>
                <th className="px-5 py-4 font-semibold">Date / time</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {history.map((entry, index) => (
                <tr key={`${entry.createdAt}-${index}`} className="hover:bg-slate-50/70">
                  <td className="px-5 py-4">
                    <Badge variant={entry.enabled ? 'danger' : 'success'}>{entry.enabled ? 'ENABLED' : 'DISABLED'}</Badge>
                  </td>
                  <td className="px-5 py-4 font-medium text-slate-900">{entry.changedBy || 'Unknown administrator'}</td>
                  <td className="px-5 py-4 text-slate-600">{entry.message || 'No message recorded'}</td>
                  <td className="px-5 py-4 text-slate-600">{formatDateTime(entry.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  )
}
