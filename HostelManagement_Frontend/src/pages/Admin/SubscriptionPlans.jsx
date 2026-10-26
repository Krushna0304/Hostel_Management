import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import adminSubscriptionPlanService from '../../services/adminSubscriptionPlanService'
import {
  Alert,
  Badge,
  Button,
  CenteredModal,
  EmptyState,
  InputField,
  PageHeader,
  SelectField,
  Skeleton,
  StatCard,
} from '../../components/ui'

// ─── Inline modal components ────────────────────────────────────────────────

function CreatePlanModal({ onClose, onSubmit, loading }) {
  const [formData, setFormData] = useState({
    name: '',
    slug: '',
    description: '',
    isCustom: false,
    isDefaultPlan: false,
  })
  const [errors, setErrors] = useState({})

  const handleNameChange = (e) => {
    const name = e.target.value
    setFormData((prev) => ({
      ...prev,
      name,
      slug: name
        .toLowerCase()
        .replace(/\s+/g, '-')
        .replace(/[^a-z0-9-]/g, ''),
    }))
    if (errors.name) setErrors((prev) => ({ ...prev, name: '' }))
  }

  const handleChange = (e) => {
    const { name, value, type, checked } = e.target
    setFormData((prev) => ({ ...prev, [name]: type === 'checkbox' ? checked : value }))
    if (errors[name]) setErrors((prev) => ({ ...prev, [name]: '' }))
  }

  const validate = () => {
    const next = {}
    if (!formData.name.trim()) next.name = 'Plan name is required'
    if (!formData.slug.trim()) next.slug = 'Plan slug is required'
    setErrors(next)
    return Object.keys(next).length === 0
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (!validate()) return
    await onSubmit({
      name: formData.name,
      slug: formData.slug,
      description: formData.description || '',
      isCustom: formData.isCustom,
      isDefaultPlan: formData.isDefaultPlan,
    })
  }

  return (
    <CenteredModal open onClose={loading ? undefined : onClose} maxWidth="max-w-lg">
      <div className="rounded-3xl bg-white p-6 shadow-2xl">
        <p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">Subscription plans</p>
        <h2 className="mt-1 text-2xl font-bold text-slate-950">Create new plan</h2>
        <p className="mt-2 text-sm leading-6 text-slate-600">
          Create the logical plan first. You will add pricing and features in the next step.
        </p>

        <form onSubmit={handleSubmit} className="mt-5 space-y-4">
          <div>
            <InputField
              label="Plan name"
              name="name"
              value={formData.name}
              onChange={handleNameChange}
              placeholder="e.g. Professional Plan"
              disabled={loading}
            />
            {errors.name && <p className="mt-1 text-xs text-rose-600">{errors.name}</p>}
          </div>

          <div>
            <InputField
              label="Plan slug"
              name="slug"
              value={formData.slug}
              onChange={handleChange}
              placeholder="e.g. professional-plan"
              disabled={loading}
            />
            {errors.slug && <p className="mt-1 text-xs text-rose-600">{errors.slug}</p>}
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Description <span className="text-slate-400">(optional)</span>
            </label>
            <textarea
              name="description"
              value={formData.description}
              onChange={handleChange}
              placeholder="Plan description"
              disabled={loading}
              className="mt-1 min-h-28 w-full rounded-2xl border border-slate-200 p-3 text-sm outline-none transition focus:border-sky-400 focus:ring-4 focus:ring-sky-100"
            />
          </div>

          <label className="flex cursor-pointer items-center gap-3">
            <input
              type="checkbox"
              name="isCustom"
              checked={formData.isCustom}
              onChange={handleChange}
              disabled={loading}
              className="h-4 w-4 rounded border-slate-300 accent-sky-600"
            />
            <span className="text-sm text-slate-700">This is a custom plan</span>
          </label>

          <label className="flex cursor-pointer items-center gap-3">
            <input
              type="checkbox"
              name="isDefaultPlan"
              checked={formData.isDefaultPlan}
              onChange={handleChange}
              disabled={loading}
              className="h-4 w-4 rounded border-slate-300 accent-sky-600"
            />
            <span className="text-sm text-slate-700">Set as default plan</span>
          </label>
        </form>

        <div className="mt-6 flex justify-end gap-3">
          <Button label="Cancel" variant="secondary" onClick={onClose} disabled={loading} />
          <Button label="Create plan" variant="primary" onClick={handleSubmit} loading={loading} />
        </div>
      </div>
    </CenteredModal>
  )
}

function EditPlanModal({ plan, onClose, onSubmit, loading, error }) {
  const [formData, setFormData] = useState({
    name: plan.name || '',
    description: plan.description || '',
    isDefaultPlan: Boolean(plan.isDefaultPlan),
  })

  const handleSubmit = (event) => {
    event.preventDefault()
    onSubmit(formData)
  }

  return (
    <CenteredModal open onClose={loading ? undefined : onClose} maxWidth="max-w-lg">
      <div className="rounded-3xl bg-white p-6 shadow-2xl">
        <p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">Subscription plans</p>
        <h2 className="mt-1 text-2xl font-bold text-slate-950">Edit plan</h2>
        <p className="mt-2 text-sm leading-6 text-slate-600">
          Change the plan name, description, or default status. Pricing and features are managed through plan versions.
        </p>
        {error && <Alert type="error" className="mt-4">{error}</Alert>}

        <form onSubmit={handleSubmit} className="mt-5 space-y-4">
          <InputField
            label="Plan name"
            value={formData.name}
            onChange={(event) => setFormData((previous) => ({ ...previous, name: event.target.value }))}
            placeholder="Plan name"
            required
            disabled={loading}
          />

          <div>
            <label className="block text-sm font-medium text-slate-700">Description</label>
            <textarea
              value={formData.description}
              onChange={(event) => setFormData((previous) => ({ ...previous, description: event.target.value }))}
              placeholder="Plan description"
              disabled={loading}
              className="mt-2 min-h-28 w-full rounded-2xl border border-slate-200 p-3 text-sm outline-none transition focus:border-sky-400 focus:ring-4 focus:ring-sky-100 disabled:opacity-60"
            />
          </div>

          <label className="flex cursor-pointer items-center gap-3 text-sm text-slate-700">
            <input
              type="checkbox"
              checked={formData.isDefaultPlan}
              onChange={(event) => setFormData((previous) => ({ ...previous, isDefaultPlan: event.target.checked }))}
              disabled={loading}
              className="h-4 w-4 rounded border-slate-300 accent-sky-600"
            />
            Set as default plan
          </label>

          <div className="flex justify-end gap-3 pt-2">
            <Button label="Cancel" variant="secondary" onClick={onClose} disabled={loading} />
            <Button label="Save changes" type="submit" loading={loading} />
          </div>
        </form>
      </div>
    </CenteredModal>
  )
}

function DetailItem({ label, value }) {
  return (
    <div>
      <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p>
      <div className="mt-1 text-sm font-medium text-slate-900">{value ?? 'Not available'}</div>
    </div>
  )
}

function PlanDetailModal({ plan, onClose, onEdit, onManageVersions, onToggleStatus }) {
  const [detail, setDetail] = useState(null)
  const [detailLoading, setDetailLoading] = useState(true)
  const [detailError, setDetailError] = useState('')

  useEffect(() => {
    let cancelled = false
    const load = async () => {
      try {
        const response = await adminSubscriptionPlanService.getSubscriptionPlanDetail(plan.id)
        if (!cancelled) {
          if (response.success) {
            setDetail(response.data)
          } else {
            setDetailError(response.message || 'Failed to load plan details')
          }
        }
      } catch (err) {
        if (!cancelled) setDetailError(err.response?.data?.message || 'Error loading plan details')
      } finally {
        if (!cancelled) setDetailLoading(false)
      }
    }
    load()
    return () => { cancelled = true }
  }, [plan.id])

  const formatDate = (value) =>
    value ? new Date(value).toLocaleDateString('en-IN', { year: 'numeric', month: 'short', day: 'numeric' }) : 'N/A'

  return (
    <CenteredModal open onClose={onClose} maxWidth="max-w-3xl">
      <div className="rounded-3xl bg-white shadow-2xl">
        <div className="flex items-start justify-between gap-4 border-b border-slate-100 px-6 py-5">
          <div>
            <p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">Subscription plan</p>
            <h2 className="mt-1 text-2xl font-bold text-slate-950">{plan.name}</h2>
          </div>
          <Button label="Close" size="sm" variant="ghost" onClick={onClose} />
        </div>

        {detailLoading ? (
          <div className="p-6"><Skeleton className="h-72" /></div>
        ) : detailError ? (
          <div className="p-6"><Alert type="error">{detailError}</Alert></div>
        ) : detail ? (
          <div className="max-h-[72vh] space-y-6 overflow-y-auto p-6">
            {/* Plan information */}
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              <DetailItem label="Slug" value={<code className="rounded bg-slate-100 px-1.5 py-0.5 text-xs">{detail.slug}</code>} />
              <DetailItem
                label="Status"
                value={<Badge variant={detail.isActive ? 'success' : 'danger'}>{detail.isActive ? 'ACTIVE' : 'INACTIVE'}</Badge>}
              />
              <DetailItem
                label="Type"
                value={<Badge variant={detail.isCustom ? 'warning' : 'info'}>{detail.isCustom ? 'CUSTOM' : 'STANDARD'}</Badge>}
              />
              {detail.isDefaultPlan && (
                <DetailItem label="Default plan" value={<Badge variant="success">YES</Badge>} />
              )}
              {detail.description && (
                <div className="sm:col-span-2 lg:col-span-3">
                  <DetailItem label="Description" value={detail.description} />
                </div>
              )}
            </div>

            {/* Audit */}
            <section className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
              <h3 className="font-semibold text-slate-950">Audit information</h3>
              <div className="mt-3 grid gap-3 sm:grid-cols-2">
                <DetailItem label="Created" value={`${formatDate(detail.createdAt)} by ${detail.createdByName || 'N/A'}`} />
                <DetailItem label="Updated" value={`${formatDate(detail.updatedAt)} by ${detail.updatedByName || 'N/A'}`} />
              </div>
            </section>

            {/* Current version */}
            <section className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
              <h3 className="font-semibold text-slate-950">Current version</h3>
              {detail.currentVersionNumber ? (
                <div className="mt-3 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
                  <DetailItem label="Version" value={`v${detail.currentVersionNumber}`} />
                  <DetailItem label="Available billing" value={detail.availableBillingCycles?.join(', ') || 'MONTHLY'} />
                  <DetailItem label="Trial days" value={`${detail.trialDays ?? 0} days`} />
                  <DetailItem label="Monthly price" value={`₹${detail.priceMonthly ? detail.priceMonthly.toFixed(2) : '0.00'}`} />
                  {detail.priceQuarterly != null && <DetailItem label="Quarterly price" value={`₹${detail.priceQuarterly.toFixed(2)}`} />}
                  {detail.priceAnnual != null && (
                    <DetailItem label="Annual price" value={`₹${detail.priceAnnual.toFixed(2)}`} />
                  )}
                  <DetailItem label="Grace period" value={`${detail.gracePeriodDays ?? 0} days`} />
                  {detail.versionLocked && (
                    <div className="sm:col-span-2 lg:col-span-3">
                      <Badge variant="warning">Version locked — currently in use</Badge>
                    </div>
                  )}
                </div>
              ) : (
                <p className="mt-2 text-sm text-slate-600">
                  No version created yet. Create one to activate this plan.
                </p>
              )}
            </section>

            {/* Features table */}
            {detail.features && detail.features.length > 0 && (
              <section>
                <h3 className="font-semibold text-slate-950">Features</h3>
                <div className="mt-3 overflow-x-auto rounded-2xl border border-slate-200">
                  <table className="w-full min-w-[640px] text-left text-sm">
                    <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
                      <tr>
                        <th className="px-4 py-3 font-semibold">Code</th>
                        <th className="px-4 py-3 font-semibold">Name</th>
                        <th className="px-4 py-3 font-semibold">Description</th>
                        <th className="px-4 py-3 font-semibold">Type</th>
                        <th className="px-4 py-3 font-semibold">Included</th>
                        <th className="px-4 py-3 font-semibold">Limit</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {detail.features.map((feature, idx) => (
                        <tr key={idx} className="hover:bg-slate-50/70">
                          <td className="px-4 py-3">
                            <code className="rounded bg-slate-100 px-1.5 py-0.5 text-xs">{feature.featureCode}</code>
                          </td>
                          <td className="px-4 py-3 font-medium text-slate-900">{feature.featureName}</td>
                          <td className="px-4 py-3 text-slate-600">{feature.description || '—'}</td>
                          <td className="px-4 py-3">
                            <Badge variant="neutral">{feature.valueType}</Badge>
                          </td>
                          <td className="px-4 py-3">
                            <Badge variant={feature.isIncluded ? 'success' : 'danger'}>
                              {feature.isIncluded ? 'Yes' : 'No'}
                            </Badge>
                          </td>
                          <td className="px-4 py-3 text-slate-700">
                            {feature.valueType === 'LIMIT' && feature.limitValue != null ? feature.limitValue : '—'}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </section>
            )}
          </div>
        ) : null}

        <div className="flex items-center justify-end gap-3 border-t border-slate-100 px-6 py-4">
          <Button label="Close" variant="secondary" onClick={onClose} />
          <Button label="Edit plan" variant="secondary" onClick={onEdit} />
          <Button label="Manage versions" variant="secondary" onClick={onManageVersions} />
          {detail && (
            <Button
              label={detail.isActive ? 'Deactivate' : 'Activate'}
              variant={detail.isActive ? 'danger' : 'success'}
              onClick={onToggleStatus}
            />
          )}
        </div>
      </div>
    </CenteredModal>
  )
}

// ─── Main page ───────────────────────────────────────────────────────────────

export default function SubscriptionPlans() {
  const navigate = useNavigate()

  const [plans, setPlans] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const [success, setSuccess] = useState(null)
  const [editError, setEditError] = useState('')

  const [filters, setFilters] = useState({
    search: '',
    isActive: null,
    isCustom: null,
    page: 0,
    size: 10,
    sortBy: 'createdAt',
    sortDir: 'DESC',
  })

  const [pagination, setPagination] = useState({
    totalElements: 0,
    totalPages: 0,
    currentPage: 0,
    pageSize: 10,
    hasNextPage: false,
    hasPreviousPage: false,
  })

  const [showCreateModal, setShowCreateModal] = useState(false)
  const [showEditModal, setShowEditModal] = useState(false)
  const [showDetailModal, setShowDetailModal] = useState(false)
  const [showConfirmModal, setShowConfirmModal] = useState(false)

  const [selectedPlan, setSelectedPlan] = useState(null)
  const [confirmAction, setConfirmAction] = useState(null)
  const [confirmMessage, setConfirmMessage] = useState('')

  const [statistics, setStatistics] = useState(null)

  // ── Data fetching ───────────────────────────────────────────────────────────

  const fetchPlans = async () => {
    try {
      setLoading(true)
      setError(null)
      const response = await adminSubscriptionPlanService.listSubscriptionPlans({
        search: filters.search || undefined,
        isActive: filters.isActive,
        isCustom: filters.isCustom,
        page: filters.page,
        size: filters.size,
        sortBy: filters.sortBy,
        sortDir: filters.sortDir,
      })
      if (response.success) {
        const data = response.data
        setPlans(data.plans || [])
        setPagination({
          totalElements: data.totalElements,
          totalPages: data.totalPages,
          currentPage: data.currentPage,
          pageSize: data.pageSize,
          hasNextPage: data.hasNextPage,
          hasPreviousPage: data.hasPreviousPage,
        })
      } else {
        setError(response.message || 'Failed to load subscription plans')
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Error loading subscription plans')
    } finally {
      setLoading(false)
    }
  }

  const fetchStatistics = async () => {
    try {
      const response = await adminSubscriptionPlanService.getSubscriptionPlanStatistics()
      if (response.success) setStatistics(response.data)
    } catch {
      // non-critical — silently ignore
    }
  }

  useEffect(() => {
    fetchPlans()
    fetchStatistics()
  }, [filters]) // eslint-disable-line react-hooks/exhaustive-deps

  // ── Filter helpers ──────────────────────────────────────────────────────────

  const setFilter = (key, value) => setFilters((prev) => ({ ...prev, [key]: value, page: 0 }))

  const handleSearchChange = (e) => setFilter('search', e.target.value)

  const handleStatusChange = (e) => {
    const v = e.target.value
    setFilter('isActive', v === '' ? null : v === 'true')
  }

  const handleTypeChange = (e) => {
    const v = e.target.value
    setFilter('isCustom', v === '' ? null : v === 'true')
  }

  const handleClearFilters = () =>
    setFilters({ search: '', isActive: null, isCustom: null, page: 0, size: 10, sortBy: 'createdAt', sortDir: 'DESC' })

  // ── Action handlers ─────────────────────────────────────────────────────────

  const handleCreatePlan = async (planData) => {
    try {
      setLoading(true)
      const response = await adminSubscriptionPlanService.createSubscriptionPlan(planData)
      if (response.success) {
        setSuccess('Subscription plan created successfully!')
        setShowCreateModal(false)
        await fetchPlans()
        await fetchStatistics()
        const newPlanId = response.data?.planId
        if (newPlanId) {
          setTimeout(() => {
            navigate(`/admin/subscription-plans/${newPlanId}/versions/create`)
          }, 1500)
        }
        setTimeout(() => setSuccess(null), 3000)
      } else {
        setError(response.message || 'Failed to create subscription plan')
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Error creating subscription plan')
    } finally {
      setLoading(false)
    }
  }

  const handleViewDetails = (plan) => {
    setSelectedPlan(plan)
    setShowDetailModal(true)
  }

  const handleEditPlan = (plan) => {
    setSelectedPlan(plan)
    setEditError('')
    setShowDetailModal(false)
    setShowEditModal(true)
  }

  const handleUpdatePlan = async (planData) => {
    try {
      setLoading(true)
      setEditError('')
      const response = await adminSubscriptionPlanService.updateSubscriptionPlan(selectedPlan.id, planData)
      if (!response.success) {
        setEditError(response.message || 'Failed to update subscription plan')
        return
      }

      setShowEditModal(false)
      setSuccess(response.message || 'Subscription plan updated successfully')
      await fetchPlans()
      await fetchStatistics()
      setTimeout(() => setSuccess(null), 3000)
    } catch (err) {
      setEditError(err.response?.data?.message || 'Error updating subscription plan')
    } finally {
      setLoading(false)
    }
  }

  const handleManageVersions = (plan) => {
    navigate(`/admin/subscription-plans/${plan.id}/versions`)
  }

  const handleToggleStatus = (plan) => {
    setSelectedPlan(plan)
    setConfirmAction(plan.isActive ? 'deactivate' : 'activate')
    setConfirmMessage(
      plan.isActive
        ? `Are you sure you want to deactivate the plan "${plan.name}"?`
        : `Are you sure you want to activate the plan "${plan.name}"?`
    )
    setShowConfirmModal(true)
  }

  const handleDeletePlan = (plan) => {
    setSelectedPlan(plan)
    setConfirmAction('delete')
    setConfirmMessage(`Are you sure you want to delete the plan "${plan.name}"? This action cannot be undone.`)
    setShowConfirmModal(true)
  }

  const handleConfirmAction = async () => {
    try {
      setLoading(true)
      let response
      if (confirmAction === 'activate') {
        response = await adminSubscriptionPlanService.activateSubscriptionPlan(selectedPlan.id)
      } else if (confirmAction === 'deactivate') {
        response = await adminSubscriptionPlanService.deactivateSubscriptionPlan(selectedPlan.id)
      } else if (confirmAction === 'delete') {
        response = await adminSubscriptionPlanService.deleteSubscriptionPlan(selectedPlan.id)
      }
      if (response.success) {
        setSuccess(response.message || 'Action completed successfully!')
        setShowConfirmModal(false)
        await fetchPlans()
        await fetchStatistics()
        setTimeout(() => setSuccess(null), 3000)
      } else {
        setError(response.message || 'Failed to complete action')
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Error completing action')
    } finally {
      setLoading(false)
    }
  }

  // ── Confirm modal variant ───────────────────────────────────────────────────

  const confirmVariant =
    confirmAction === 'delete' ? 'danger' : confirmAction === 'deactivate' ? 'warning' : 'success'

  // ── Render ──────────────────────────────────────────────────────────────────

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Management"
        title="Subscription Plans"
        description="Manage subscription plans, features, and pricing for hostel owners."
        action={
          <Button
            label="Create plan"
            variant="primary"
            onClick={() => setShowCreateModal(true)}
            disabled={loading}
          />
        }
      />

      {error && <Alert type="error" onClose={() => setError(null)}>{error}</Alert>}
      {success && <Alert type="success" onClose={() => setSuccess(null)}>{success}</Alert>}

      {/* Statistics */}
      {statistics && (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
          <StatCard label="Total Plans" value={statistics.totalPlans} />
          <StatCard label="Active Plans" value={statistics.activePlans} />
          <StatCard label="Inactive Plans" value={statistics.inactivePlans} />
          <StatCard label="Total Versions" value={statistics.totalVersions} />
          <StatCard label="In-Use Versions" value={statistics.inUseVersions} />
        </div>
      )}

      {/* Filters */}
      <div className="rounded-3xl border border-slate-200 bg-white p-4 shadow-sm">
        <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-4">
          <InputField
            label="Search"
            value={filters.search}
            onChange={handleSearchChange}
            placeholder="Name or slug"
          />
          <SelectField
            label="Status"
            value={filters.isActive === null ? '' : String(filters.isActive)}
            onChange={handleStatusChange}
            placeholder="All statuses"
            options={[
              { value: 'true', label: 'Active' },
              { value: 'false', label: 'Inactive' },
            ]}
          />
          <SelectField
            label="Type"
            value={filters.isCustom === null ? '' : String(filters.isCustom)}
            onChange={handleTypeChange}
            placeholder="All types"
            options={[
              { value: 'false', label: 'Standard' },
              { value: 'true', label: 'Custom' },
            ]}
          />
        </div>
        <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3">
          <p className="text-xs text-slate-500">
            Standard plans are available to all owners. Custom plans are tailored for specific accounts.
          </p>
          <Button label="Clear filters" size="sm" variant="ghost" onClick={handleClearFilters} />
        </div>
      </div>

      {/* Table */}
      {loading ? (
        <Skeleton className="h-96" />
      ) : plans.length === 0 ? (
        <EmptyState title="No subscription plans found" description="Adjust the filters or create a new plan." />
      ) : (
        <div className="overflow-x-auto rounded-3xl border border-slate-200 bg-white shadow-sm">
          <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4">
            <p className="font-semibold text-slate-950">
              {pagination.totalElements.toLocaleString('en-IN')} plan{pagination.totalElements === 1 ? '' : 's'}
            </p>
            <p className="text-sm text-slate-500">
              Page {pagination.currentPage + 1} of {Math.max(pagination.totalPages, 1)}
            </p>
          </div>

          <table className="w-full min-w-[1040px] text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
              <tr>
                <th className="px-5 py-4 font-semibold">Name</th>
                <th className="px-5 py-4 font-semibold">Slug</th>
                <th className="px-5 py-4 font-semibold">Version</th>
                <th className="px-5 py-4 font-semibold">Monthly price</th>
                <th className="px-5 py-4 font-semibold">Features</th>
                <th className="px-5 py-4 font-semibold">Status</th>
                <th className="px-5 py-4 font-semibold">Type</th>
                <th className="px-5 py-4 text-right font-semibold">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {plans.map((plan) => (
                <tr key={plan.id} className="hover:bg-slate-50/70">
                  <td className="px-5 py-4">
                    <p className="font-semibold text-slate-950">{plan.name}</p>
                    {plan.isDefaultPlan && (
                      <Badge variant="info" className="mt-1">Default</Badge>
                    )}
                  </td>
                  <td className="px-5 py-4 text-slate-700">
                    <code className="rounded bg-slate-100 px-1.5 py-0.5 text-xs">{plan.slug}</code>
                  </td>
                  <td className="px-5 py-4 text-slate-700">
                    {plan.currentVersionNumber ? `v${plan.currentVersionNumber}` : (
                      <span className="text-slate-400">No version</span>
                    )}
                  </td>
                  <td className="px-5 py-4 text-slate-700">
                    {plan.priceMonthly != null ? `₹${plan.priceMonthly.toFixed(2)}/mo` : (
                      <span className="text-slate-400">—</span>
                    )}
                  </td>
                  <td className="px-5 py-4">
                    {plan.totalFeatures != null ? (
                      <Badge variant="neutral">{plan.includedFeatures}/{plan.totalFeatures}</Badge>
                    ) : (
                      <span className="text-slate-400">—</span>
                    )}
                  </td>
                  <td className="px-5 py-4">
                    <Badge variant={plan.isActive ? 'success' : 'danger'}>
                      {plan.isActive ? 'ACTIVE' : 'INACTIVE'}
                    </Badge>
                  </td>
                  <td className="px-5 py-4">
                    <Badge variant={plan.isCustom ? 'warning' : 'info'}>
                      {plan.isCustom ? 'CUSTOM' : 'STANDARD'}
                    </Badge>
                  </td>
                  <td className="px-5 py-4">
                    <div className="flex justify-end gap-2">
                      <Button label="View" size="sm" variant="secondary" onClick={() => handleViewDetails(plan)} />
                      <Button label="Edit" size="sm" variant="secondary" onClick={() => handleEditPlan(plan)} />
                      <Button label="Versions" size="sm" variant="secondary" onClick={() => handleManageVersions(plan)} />
                      <Button
                        label={plan.isActive ? 'Deactivate' : 'Activate'}
                        size="sm"
                        variant={plan.isActive ? 'danger' : 'success'}
                        onClick={() => handleToggleStatus(plan)}
                      />
                      {plan.isCustom && (
                        <Button label="Delete" size="sm" variant="danger" onClick={() => handleDeletePlan(plan)} />
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {/* Pagination */}
      {pagination.totalPages > 1 && (
        <div className="flex items-center justify-end gap-3">
          <span className="text-sm text-slate-500">
            Page {pagination.currentPage + 1} of {pagination.totalPages}
          </span>
          <Button
            label="Previous"
            size="sm"
            variant="secondary"
            disabled={!pagination.hasPreviousPage}
            onClick={() => setFilters((prev) => ({ ...prev, page: prev.page - 1 }))}
          />
          <Button
            label="Next"
            size="sm"
            variant="secondary"
            disabled={!pagination.hasNextPage}
            onClick={() => setFilters((prev) => ({ ...prev, page: prev.page + 1 }))}
          />
        </div>
      )}

      {/* Create modal */}
      {showCreateModal && (
        <CreatePlanModal
          onClose={() => setShowCreateModal(false)}
          onSubmit={handleCreatePlan}
          loading={loading}
        />
      )}

      {showEditModal && selectedPlan && (
        <EditPlanModal
          plan={selectedPlan}
          onClose={() => setShowEditModal(false)}
          onSubmit={handleUpdatePlan}
          loading={loading}
          error={editError}
        />
      )}

      {/* Detail modal */}
      {showDetailModal && selectedPlan && (
        <PlanDetailModal
          plan={selectedPlan}
          onClose={() => setShowDetailModal(false)}
          onEdit={() => handleEditPlan(selectedPlan)}
          onManageVersions={() => {
            setShowDetailModal(false)
            handleManageVersions(selectedPlan)
          }}
          onToggleStatus={() => {
            setShowDetailModal(false)
            handleToggleStatus(selectedPlan)
          }}
        />
      )}

      {/* Confirm action modal */}
      {showConfirmModal && (
        <CenteredModal open onClose={loading ? undefined : () => setShowConfirmModal(false)} maxWidth="max-w-lg">
          <div className="rounded-3xl bg-white p-6 shadow-2xl">
            <p className="text-xs font-bold uppercase tracking-[0.22em] text-sky-600">Confirm action</p>
            <h2 className="mt-1 text-2xl font-bold text-slate-950">
              {confirmAction === 'delete' ? 'Delete plan' : confirmAction === 'deactivate' ? 'Deactivate plan' : 'Activate plan'}
            </h2>
            <p className="mt-3 text-sm leading-6 text-slate-600">{confirmMessage}</p>
            <div className="mt-6 flex justify-end gap-3">
              <Button
                label="Cancel"
                variant="secondary"
                onClick={() => setShowConfirmModal(false)}
                disabled={loading}
              />
              <Button
                label={confirmAction === 'delete' ? 'Delete' : confirmAction === 'deactivate' ? 'Deactivate' : 'Activate'}
                variant={confirmVariant}
                onClick={handleConfirmAction}
                loading={loading}
              />
            </div>
          </div>
        </CenteredModal>
      )}
    </div>
  )
}
