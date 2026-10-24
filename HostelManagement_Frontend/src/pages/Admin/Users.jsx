import { useEffect, useState } from 'react'
import { Alert, Badge, Button, CenteredModal, EmptyState, InputField, PageHeader, SelectField, Skeleton } from '../../components/ui'
import { useAdminPreferences } from '../../contexts/AdminPreferencesContext'
import adminUserService from '../../services/adminUserService'

const initialForm = {
  displayName: '',
  username: '',
  phoneNumber: '',
  role: '',
  password: '',
  confirmPassword: '',
  active: true,
}

const accountVariant = (active) => (active ? 'success' : 'danger')
const roleVariant = (role) => ({ ADMIN: 'danger', OWNER: 'info', TENANT: 'neutral' }[role] || 'neutral')

function CreateUserModal({ open, roles, onClose, onCreated }) {
  const [form, setForm] = useState(initialForm)
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  useEffect(() => {
    if (open) {
      setForm((current) => ({ ...initialForm, role: roles[0] || '' }))
      setError('')
      setSubmitting(false)
    }
  }, [open, roles])

  if (!open) return null

  const update = (name) => (event) => {
    const value = event.target.type === 'checkbox' ? event.target.checked : event.target.value
    setForm((current) => ({ ...current, [name]: value }))
  }

  const submit = async (event) => {
    event.preventDefault()
    if (form.password !== form.confirmPassword) {
      setError('Password confirmation does not match.')
      return
    }
    try {
      setSubmitting(true)
      setError('')
      const response = await adminUserService.create({
        displayName: form.displayName.trim(),
        username: form.username.trim(),
        phoneNumber: form.phoneNumber.trim(),
        role: form.role,
        password: form.password,
        active: form.active,
      })
      onCreated(response.data?.message || 'User account created successfully.')
    } catch (requestError) {
      setError(requestError.response?.data?.message || requestError.message || 'Unable to create the user account.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <CenteredModal open onClose={submitting ? undefined : onClose} maxWidth="max-w-2xl">
      <form onSubmit={submit} className="rounded-3xl bg-white shadow-2xl">
        <div className="border-b border-slate-100 px-6 py-5">
          <p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">Platform account</p>
          <h2 className="mt-1 text-2xl font-bold text-slate-950">Create user</h2>
          <p className="mt-2 text-sm text-slate-600">Only administrators can provision accounts from this workspace. Owner accounts receive their standard payment and subscription defaults.</p>
        </div>
        <div className="max-h-[70vh] space-y-5 overflow-y-auto p-6">
          {error && <Alert type="error" onClose={() => setError('')}>{error}</Alert>}
          <div className="grid gap-4 sm:grid-cols-2">
            <InputField label="Display name" value={form.displayName} onChange={update('displayName')} placeholder="Full name" required maxLength={100} />
            <InputField label="Username" value={form.username} onChange={update('username')} placeholder="e.g. anita.shah" required minLength={4} maxLength={50} hint="Letters, numbers, dot, underscore, and hyphen only." />
            <InputField label="Phone number" type="tel" value={form.phoneNumber} onChange={update('phoneNumber')} placeholder="10-digit Indian mobile number" required inputMode="numeric" maxLength={10} />
            <SelectField label="Role" value={form.role} onChange={update('role')} options={roles.map((role) => ({ value: role, label: role }))} placeholder="Select a role" required />
            <InputField label="Password" type="password" value={form.password} onChange={update('password')} placeholder="Create a strong password" required minLength={8} maxLength={20} hint="8-20 characters with uppercase, lowercase, number, and special character." />
            <InputField label="Confirm password" type="password" value={form.confirmPassword} onChange={update('confirmPassword')} placeholder="Repeat the password" required minLength={8} maxLength={20} />
          </div>
          <label className="flex items-start gap-3 rounded-2xl border border-slate-200 bg-slate-50 p-4 text-sm text-slate-700">
            <input type="checkbox" checked={form.active} onChange={update('active')} className="mt-0.5 h-4 w-4 rounded border-slate-300 text-sky-600 focus:ring-sky-500" />
            <span><span className="block font-semibold text-slate-900">Allow sign-in immediately</span>Create the account in an active state. Turn this off only when access must remain disabled until a later administrator action.</span>
          </label>
        </div>
        <div className="flex justify-end gap-3 border-t border-slate-100 px-6 py-5">
          <Button label="Cancel" variant="secondary" onClick={onClose} disabled={submitting} />
          <Button type="submit" label="Create user" loading={submitting} disabled={!form.role} />
        </div>
      </form>
    </CenteredModal>
  )
}

function AccountStatusModal({ action, submitting, onClose, onConfirm }) {
  if (!action) return null
  const activating = !action.active
  const verb = activating ? 'Activate' : 'Deactivate'
  return (
    <CenteredModal open onClose={submitting ? undefined : onClose} maxWidth="max-w-lg">
      <div className="rounded-3xl bg-white p-6 shadow-2xl">
        <p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">Account access</p>
        <h2 className="mt-1 text-2xl font-bold text-slate-950">{verb} {action.displayName}?</h2>
        <p className="mt-3 text-sm leading-6 text-slate-600">{activating ? 'This restores the user’s ability to sign in.' : 'This stops the user from signing in. Their platform records, hostels, agreements, payments, and subscriptions will remain unchanged.'}</p>
        <div className="mt-6 flex justify-end gap-3"><Button label="Cancel" variant="secondary" onClick={onClose} disabled={submitting} /><Button label={verb} variant={activating ? 'success' : 'danger'} onClick={onConfirm} loading={submitting} /></div>
      </div>
    </CenteredModal>
  )
}

export default function AdminUsers() {
  const { preferences, formatDate } = useAdminPreferences()
  const [data, setData] = useState(null)
  const [roles, setRoles] = useState([])
  const [search, setSearch] = useState('')
  const [role, setRole] = useState('')
  const [accountStatus, setAccountStatus] = useState('')
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [createOpen, setCreateOpen] = useState(false)
  const [statusAction, setStatusAction] = useState(null)
  const [statusSubmitting, setStatusSubmitting] = useState(false)
  const [refreshToken, setRefreshToken] = useState(0)

  useEffect(() => {
    let cancelled = false
    adminUserService.listCreatableRoles()
      .then((response) => {
        const result = response.data?.data
        if (!cancelled) setRoles(Array.isArray(result) ? result : [])
      })
      .catch(() => {
        if (!cancelled) setRoles([])
      })
    return () => { cancelled = true }
  }, [])

  useEffect(() => {
    let cancelled = false
    const load = async () => {
      try {
        setLoading(true)
        setError('')
        const response = await adminUserService.list({ search, role, accountStatus, page, size: preferences.defaultPageSize })
        const payload = response.data?.data
        if (!payload || !Array.isArray(payload.users)) throw new Error('The user list response has an unexpected format.')
        if (!cancelled) setData(payload)
      } catch (requestError) {
        if (!cancelled) setError(requestError.response?.data?.message || requestError.message || 'Unable to load users.')
      } finally {
        if (!cancelled) setLoading(false)
      }
    }
    const timeout = setTimeout(load, 250)
    return () => { cancelled = true; clearTimeout(timeout) }
  }, [search, role, accountStatus, page, preferences.defaultPageSize, refreshToken])

  const changeFilter = (setter) => (event) => { setter(event.target.value); setPage(0) }
  const clearFilters = () => { setSearch(''); setRole(''); setAccountStatus(''); setPage(0) }
  const handleCreated = (message) => {
    setCreateOpen(false)
    setNotice(message)
    setPage(0)
    setRefreshToken((value) => value + 1)
  }
  const applyAccountStatus = async () => {
    if (!statusAction) return
    try {
      setStatusSubmitting(true)
      setError('')
      const response = await (statusAction.active ? adminUserService.deactivate(statusAction.userId) : adminUserService.activate(statusAction.userId))
      setStatusAction(null)
      setNotice(response.data?.message || `User account ${statusAction.active ? 'deactivated' : 'activated'}.`)
      setRefreshToken((value) => value + 1)
    } catch (requestError) {
      setError(requestError.response?.data?.message || requestError.message || 'Unable to update the user account.')
    } finally {
      setStatusSubmitting(false)
    }
  }

  const users = data?.users || []
  return (
    <div className="space-y-6">
      <PageHeader eyebrow="Core management" title="Users" description="Create and monitor every platform account, including administrator, owner, and tenant access." action={<Button label="Create user" onClick={() => setCreateOpen(true)} />} />
      {error && <Alert type="error" onClose={() => setError('')}>{error}</Alert>}
      {notice && <Alert type="success" onClose={() => setNotice('')}>{notice}</Alert>}
      <div className="rounded-3xl border border-slate-200 bg-white p-4 shadow-sm">
        <div className="grid gap-3 md:grid-cols-3">
          <InputField label="Search" value={search} onChange={changeFilter(setSearch)} placeholder="Name, username, or phone" />
          <SelectField label="Role" value={role} onChange={changeFilter(setRole)} placeholder="All roles" options={roles.map((item) => ({ value: item, label: item }))} />
          <SelectField label="Account status" value={accountStatus} onChange={changeFilter(setAccountStatus)} placeholder="All account statuses" options={[{ value: 'ACTIVE', label: 'Active' }, { value: 'SUSPENDED', label: 'Suspended' }]} />
        </div>
        <div className="mt-3 flex justify-end border-t border-slate-100 pt-3"><Button label="Clear filters" size="sm" variant="ghost" onClick={clearFilters} /></div>
      </div>
      {loading ? <Skeleton className="h-96" /> : users.length === 0 ? <EmptyState title="No users found" description="Adjust the filters or create a new platform account." /> : (
        <div className="overflow-x-auto rounded-3xl border border-slate-200 bg-white shadow-sm">
          <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4"><p className="font-semibold text-slate-950">{data.totalElements.toLocaleString('en-IN')} user{data.totalElements === 1 ? '' : 's'}</p><p className="text-sm text-slate-500">Page {data.currentPage + 1} of {Math.max(data.totalPages, 1)}</p></div>
          <table className="w-full min-w-[1000px] text-left text-sm"><thead className="border-b border-slate-200 bg-slate-50 text-slate-600"><tr><th className="px-5 py-4 font-semibold">User</th><th className="px-5 py-4 font-semibold">Role</th><th className="px-5 py-4 font-semibold">Phone</th><th className="px-5 py-4 font-semibold">Status</th><th className="px-5 py-4 font-semibold">Created</th><th className="px-5 py-4 text-right font-semibold">Actions</th></tr></thead>
            <tbody className="divide-y divide-slate-100">{users.map((user) => <tr key={user.userId} className="hover:bg-slate-50/70"><td className="px-5 py-4"><p className="font-semibold text-slate-950">{user.displayName}</p><p className="text-xs text-slate-500">@{user.username}</p></td><td className="px-5 py-4"><Badge variant={roleVariant(user.role)}>{user.role}{user.admin ? ' · ADMIN ACCESS' : ''}</Badge></td><td className="px-5 py-4 text-slate-700">{user.phoneNumber}</td><td className="px-5 py-4"><Badge variant={accountVariant(user.active)}>{user.active ? 'ACTIVE' : 'SUSPENDED'}</Badge></td><td className="px-5 py-4 text-slate-700">{formatDate(user.createdAt)}</td><td className="px-5 py-4 text-right"><Button label={user.active ? 'Deactivate' : 'Activate'} size="sm" variant={user.active ? 'danger' : 'success'} onClick={() => setStatusAction(user)} /></td></tr>)}</tbody>
          </table>
        </div>
      )}
      {data && data.totalPages > 1 && <div className="flex items-center justify-end gap-3"><span className="text-sm text-slate-500">Page {data.currentPage + 1} of {data.totalPages}</span><Button label="Previous" size="sm" variant="secondary" disabled={!data.hasPreviousPage} onClick={() => setPage((value) => value - 1)} /><Button label="Next" size="sm" variant="secondary" disabled={!data.hasNextPage} onClick={() => setPage((value) => value + 1)} /></div>}
      <CreateUserModal open={createOpen} roles={roles} onClose={() => setCreateOpen(false)} onCreated={handleCreated} />
      <AccountStatusModal action={statusAction} submitting={statusSubmitting} onClose={() => setStatusAction(null)} onConfirm={applyAccountStatus} />
    </div>
  )
}
