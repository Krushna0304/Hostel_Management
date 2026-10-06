import { useState } from 'react'
import { CenteredModal, Button, Field, SelectField } from '../ui'
import { ownerSubscriptionService } from '../../services/ownerSubscriptionService'

/**
 * Renewal Modal Component
 * Allows owner to renew their subscription
 */
const RenewalModal = ({ subscription, onClose, onSuccess }) => {
  const [billingCycle, setBillingCycle] = useState('MONTHLY')
  const [autoRenew, setAutoRenew] = useState(true)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  const handleRenew = async () => {
    try {
      setLoading(true)
      setError('')

      const renewalData = {
        subscriptionId: subscription.subscriptionId,
        billingCycle,
        autoRenew,
      }

      const response = await ownerSubscriptionService.renewSubscription(renewalData)

      if (response.success) {
        onSuccess('Subscription renewed successfully!')
      } else {
        setError(response.message || 'Failed to renew subscription')
      }
    } catch (err) {
      console.error('Error renewing subscription:', err)
      setError(err.response?.data?.message || 'Failed to renew subscription')
    } finally {
      setLoading(false)
    }
  }

  return (
    <CenteredModal isOpen onClose={onClose}>
      <div className="space-y-6">
        <div>
          <h2 className="text-2xl font-bold text-slate-950">Renew Subscription</h2>
          <p className="mt-2 text-slate-600">
            Renew your {subscription?.plan?.planName} plan to continue using the platform
          </p>
        </div>

        {error && <div className="rounded-lg bg-red-50 p-4 text-red-700">{error}</div>}

        <div className="space-y-4">
          <SelectField
            label="Billing Cycle"
            value={billingCycle}
            onChange={(e) => setBillingCycle(e.target.value)}
            options={[
              { value: 'MONTHLY', label: 'Monthly' },
              { value: 'ANNUAL', label: 'Annual' },
            ]}
          />

          <div>
            <label className="flex items-center gap-2">
              <input
                type="checkbox"
                checked={autoRenew}
                onChange={(e) => setAutoRenew(e.target.checked)}
                className="rounded"
              />
              <span className="text-sm text-slate-700">Enable auto-renewal</span>
            </label>
            <p className="mt-1 text-xs text-slate-500">
              Automatically renew your subscription at the end of each billing period
            </p>
          </div>
        </div>

        {subscription?.monthlyPrice && (
          <div className="rounded-lg bg-slate-50 p-4">
            <p className="text-sm text-slate-600">Total Price:</p>
            <p className="text-2xl font-bold text-slate-950">
              ₹
              {Number(
                billingCycle === 'ANNUAL'
                  ? subscription.annualPrice || subscription.monthlyPrice * 12
                  : subscription.monthlyPrice
              ).toLocaleString('en-IN', {
                minimumFractionDigits: 0,
                maximumFractionDigits: 2,
              })}
            </p>
          </div>
        )}

        <div className="flex gap-3">
          <Button
            label="Cancel"
            variant="secondary"
            onClick={onClose}
            disabled={loading}
            className="flex-1"
          />
          <Button
            label="Renew Now"
            onClick={handleRenew}
            loading={loading}
            className="flex-1"
          />
        </div>
      </div>
    </CenteredModal>
  )
}

export default RenewalModal
