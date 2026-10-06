import { useState } from 'react'
import { CenteredModal, Button, SelectField } from '../ui'
import { ownerSubscriptionService } from '../../services/ownerSubscriptionService'

/**
 * Upgrade/Downgrade Modal Component
 * Allows owner to change their subscription plan
 */
const UpgradeDowngradeModal = ({ type, currentPlan, onClose, onSuccess }) => {
  const [selectedPlanId, setSelectedPlanId] = useState('')
  const [effectiveFrom, setEffectiveFrom] = useState('IMMEDIATE')
  const [loading, setLoading] = useState(true)
  const [loadingAction, setLoadingAction] = useState(false)
  const [availablePlans, setAvailablePlans] = useState([])
  const [error, setError] = useState('')

  // Load available plans on mount
  React.useEffect(() => {
    fetchAvailablePlans()
  }, [])

  const fetchAvailablePlans = async () => {
    try {
      setLoading(true)
      // This would call a service to fetch available plans
      // For now, we'll show a placeholder message
      setLoading(false)
    } catch (err) {
      console.error('Error fetching plans:', err)
      setLoading(false)
    }
  }

  const handleChangePlan = async () => {
    if (!selectedPlanId) {
      setError('Please select a plan')
      return
    }

    try {
      setLoadingAction(true)
      setError('')

      const changeData = {
        newPlanId: selectedPlanId,
        effectiveFrom,
      }

      let response
      if (type === 'upgrade') {
        response = await ownerSubscriptionService.upgradeSubscription(changeData)
      } else {
        response = await ownerSubscriptionService.downgradeSubscription(changeData)
      }

      if (response.success) {
        onSuccess(
          `Subscription ${type === 'upgrade' ? 'upgraded' : 'downgraded'} successfully!`
        )
      } else {
        setError(response.message || `Failed to ${type} subscription`)
      }
    } catch (err) {
      console.error(`Error ${type}ing subscription:`, err)
      setError(err.response?.data?.message || `Failed to ${type} subscription`)
    } finally {
      setLoadingAction(false)
    }
  }

  return (
    <CenteredModal isOpen onClose={onClose}>
      <div className="space-y-6">
        <div>
          <h2 className="text-2xl font-bold text-slate-950">
            {type === 'upgrade' ? 'Upgrade' : 'Downgrade'} Your Plan
          </h2>
          <p className="mt-2 text-slate-600">
            {type === 'upgrade'
              ? 'Choose a higher tier plan to unlock more features'
              : 'Choose a lower tier plan to reduce your costs'}
          </p>
        </div>

        {error && <div className="rounded-lg bg-red-50 p-4 text-red-700">{error}</div>}

        {loading ? (
          <div className="text-center text-slate-600">Loading available plans...</div>
        ) : (
          <div className="space-y-4">
            <SelectField
              label="Select New Plan"
              value={selectedPlanId}
              onChange={(e) => setSelectedPlanId(e.target.value)}
              options={
                availablePlans.length > 0
                  ? availablePlans.map((plan) => ({
                      value: plan.planId,
                      label: `${plan.planName} - ₹${Number(plan.priceMonthly).toLocaleString('en-IN')}`,
                    }))
                  : [{ value: '', label: 'No plans available' }]
              }
            />

            <div className="space-y-3">
              <label className="text-sm font-medium text-slate-700">Effective From</label>
              <div className="space-y-2">
                <label className="flex items-center gap-2">
                  <input
                    type="radio"
                    name="effective"
                    value="IMMEDIATE"
                    checked={effectiveFrom === 'IMMEDIATE'}
                    onChange={(e) => setEffectiveFrom(e.target.value)}
                  />
                  <span className="text-sm text-slate-700">Immediate</span>
                </label>
                <label className="flex items-center gap-2">
                  <input
                    type="radio"
                    name="effective"
                    value="NEXT_BILLING_CYCLE"
                    checked={effectiveFrom === 'NEXT_BILLING_CYCLE'}
                    onChange={(e) => setEffectiveFrom(e.target.value)}
                  />
                  <span className="text-sm text-slate-700">Next Billing Cycle</span>
                </label>
              </div>
            </div>

            {currentPlan && (
              <div className="rounded-lg bg-blue-50 p-4">
                <p className="text-sm text-blue-700">
                  Current Plan: <strong>{currentPlan.planName}</strong>
                </p>
              </div>
            )}
          </div>
        )}

        <div className="flex gap-3">
          <Button
            label="Cancel"
            variant="secondary"
            onClick={onClose}
            disabled={loadingAction}
            className="flex-1"
          />
          <Button
            label={type === 'upgrade' ? 'Upgrade Now' : 'Downgrade Now'}
            onClick={handleChangePlan}
            loading={loadingAction}
            disabled={!selectedPlanId || loading}
            className="flex-1"
          />
        </div>
      </div>
    </CenteredModal>
  )
}

export default UpgradeDowngradeModal
