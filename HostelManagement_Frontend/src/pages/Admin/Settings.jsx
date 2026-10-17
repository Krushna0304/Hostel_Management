import { useEffect, useState } from 'react'
import { Alert, Button, PageHeader, SelectField, Skeleton } from '../../components/ui'
import { useAdminPreferences } from '../../contexts/AdminPreferencesContext'

const timeZones = [
  { value: 'Asia/Kolkata', label: 'India Standard Time (UTC+5:30)' },
  { value: 'UTC', label: 'Coordinated Universal Time (UTC)' },
  { value: 'Asia/Dubai', label: 'Gulf Standard Time (UTC+4)' },
  { value: 'Asia/Singapore', label: 'Singapore Standard Time (UTC+8)' },
  { value: 'Europe/London', label: 'United Kingdom Time' },
]

const dateFormats = [
  { value: 'LOCAL', label: 'Readable local date (14 Oct 2026)' },
  { value: 'ISO', label: 'ISO date (2026-10-14)' },
]

const pageSizes = [10, 20, 50, 100].map((value) => ({ value: String(value), label: `${value} records per page` }))
const refreshIntervals = [
  { value: '0', label: 'Manual refresh only' },
  { value: '60', label: 'Every minute' },
  { value: '300', label: 'Every 5 minutes' },
  { value: '600', label: 'Every 10 minutes' },
]

export default function Settings() {
  const { preferences, loading, updatePreferences, formatDateTime } = useAdminPreferences()
  const [draft, setDraft] = useState(preferences)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  useEffect(() => { setDraft(preferences) }, [preferences])

  const updateDraft = (field) => (event) => {
    const numericFields = new Set(['defaultPageSize', 'systemRefreshSeconds'])
    setDraft((current) => ({ ...current, [field]: numericFields.has(field) ? Number(event.target.value) : event.target.value }))
  }

  const save = async () => {
    try {
      setSaving(true)
      setError('')
      setNotice('')
      await updatePreferences({
        timeZone: draft.timeZone,
        dateFormat: draft.dateFormat,
        defaultPageSize: draft.defaultPageSize,
        systemRefreshSeconds: draft.systemRefreshSeconds,
      })
      setNotice('Workspace preferences saved. Open admin pages now use these values.')
    } catch (requestError) {
      setError(requestError.response?.data?.message || requestError.message || 'Unable to save workspace preferences.')
    } finally {
      setSaving(false)
    }
  }

  if (loading) return <Skeleton className="h-[580px]" />

  return (
    <div className="space-y-6">
      <PageHeader eyebrow="Admin Workspace" title="Settings" description="Personalize how platform data is displayed and refreshed for your administrator account." />

      {error && <Alert type="error" title="Settings were not saved" onClose={() => setError('')}>{error}</Alert>}
      {notice && <Alert type="success" title="Preferences saved" onClose={() => setNotice('')}>{notice}</Alert>}

      <div className="grid gap-6 xl:grid-cols-[1.35fr_0.65fr]">
        <div className="rounded-3xl border border-slate-200 bg-white shadow-sm">
          <div className="border-b border-slate-100 px-6 py-5">
            <p className="text-xs font-bold uppercase tracking-[0.2em] text-sky-600">Display preferences</p>
            <h2 className="mt-1 text-xl font-bold text-slate-950">Your operational workspace</h2>
            <p className="mt-2 text-sm leading-6 text-slate-600">These preferences affect your admin session only. They do not alter platform policy, subscriptions, or other administrators.</p>
          </div>
          <div className="space-y-6 p-6">
            <div className="grid gap-5 md:grid-cols-2">
              <SelectField label="Time zone" value={draft.timeZone} onChange={updateDraft('timeZone')} options={timeZones} />
              <SelectField label="Date presentation" value={draft.dateFormat} onChange={updateDraft('dateFormat')} options={dateFormats} />
              <SelectField label="Inventory page size" value={String(draft.defaultPageSize)} onChange={updateDraft('defaultPageSize')} options={pageSizes} />
              <SelectField label="System diagnostics refresh" value={String(draft.systemRefreshSeconds)} onChange={updateDraft('systemRefreshSeconds')} options={refreshIntervals} />
            </div>
            <div className="flex flex-wrap justify-end gap-3 border-t border-slate-100 pt-5">
              <Button label="Reset unsaved changes" variant="secondary" disabled={saving} onClick={() => setDraft(preferences)} />
              <Button label="Save workspace settings" loading={saving} onClick={save} />
            </div>
          </div>
        </div>

        <aside className="rounded-3xl border border-sky-100 bg-gradient-to-b from-sky-50 to-white p-6">
          <p className="text-xs font-bold uppercase tracking-[0.2em] text-sky-700">What changes now</p>
          <div className="mt-5 space-y-5 text-sm text-slate-700">
            <div>
              <p className="font-semibold text-slate-950">Subscription inventories</p>
              <p className="mt-1 leading-6">Use your chosen page size and date style.</p>
            </div>
            <div>
              <p className="font-semibold text-slate-950">System Management</p>
              <p className="mt-1 leading-6">Uses your date display and selected diagnostic refresh interval.</p>
            </div>
            <div>
              <p className="font-semibold text-slate-950">Platform controls remain separate</p>
              <p className="mt-1 leading-6">Maintenance mode stays in System Management. Identity and password controls stay in My Profile.</p>
            </div>
          </div>
          <p className="mt-8 border-t border-sky-100 pt-4 text-xs text-slate-500">
            Last saved: {preferences.updatedAt ? formatDateTime(preferences.updatedAt) : 'Not saved yet'}
          </p>
        </aside>
      </div>
    </div>
  )
}
