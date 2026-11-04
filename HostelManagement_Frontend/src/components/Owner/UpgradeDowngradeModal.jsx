import { useEffect, useState } from 'react'
import { CenteredModal, Button, SelectField } from '../ui'
import { ownerSubscriptionService } from '../../services/ownerSubscriptionService'
import subscriptionService from '../../services/subscriptionService'
import { loadRazorpay } from '../../utils/razorpayLoader'
import { billingCyclePeriod, priceForBillingCycle } from '../../utils/billingCycles'
import TransitionDecisionCards from './TransitionDecisionCards'

const getError = (error, fallback) => error.response?.data?.message || error.message || fallback

/** Lets an owner choose an eligible version and, for upgrades, finish verified checkout. */
const UpgradeDowngradeModal = ({ type, currentPlan, billingCycle = 'MONTHLY', initialVersionId = '', initialVersionName = '', onClose, onSuccess }) => {
  const [selectedVersionId, setSelectedVersionId] = useState(initialVersionId)
  const [availablePlans, setAvailablePlans] = useState([])
  const [quote, setQuote] = useState(null)
  const [loadingQuote, setLoadingQuote] = useState(false)
  const [loading, setLoading] = useState(true)
  const [loadingAction, setLoadingAction] = useState(false)
  const [error, setError] = useState('')
  const [availabilityMessage, setAvailabilityMessage] = useState('')
  const [decisionPreview, setDecisionPreview] = useState(null)
  const resumingPendingUpgrade = type === 'upgrade' && Boolean(initialVersionId)

  useEffect(() => {
    const loadOptions = async () => {
      try {
        setLoading(true)
        const response = await ownerSubscriptionService.getChangeOptions(type.toUpperCase())
        const options = response.data || []
        const hasSelectedPlan = options.some((plan) => plan.versionId === initialVersionId)
        setAvailablePlans(resumingPendingUpgrade && !hasSelectedPlan
          ? [...options, { versionId: initialVersionId, planName: initialVersionName || 'Selected plan', pendingCheckout: true }]
          : options)
        setAvailabilityMessage(!resumingPendingUpgrade && response.actionAvailable === false
          ? response.message || 'Complete the pending checkout before choosing another plan.'
          : '')
      } catch (requestError) {
        setError(getError(requestError, 'Unable to load eligible plans.'))
      } finally {
        setLoading(false)
      }
    }
    loadOptions()
  }, [type, initialVersionId, initialVersionName, resumingPendingUpgrade])

  useEffect(() => {
    if (type !== 'upgrade' || !selectedVersionId) {
      setQuote(null)
      return undefined
    }
    let cancelled = false
    const loadQuote = async () => {
      try {
        setLoadingQuote(true)
        const response = await ownerSubscriptionService.getUpgradeQuote(selectedVersionId)
        if (!cancelled) setQuote(response.data)
      } catch (requestError) {
        if (!cancelled) {
          setQuote(null)
          setError(getError(requestError, 'Unable to calculate the upgrade amount.'))
        }
      } finally {
        if (!cancelled) setLoadingQuote(false)
      }
    }
    loadQuote()
    return () => { cancelled = true }
  }, [selectedVersionId, type])

  const planPrice = (plan) => priceForBillingCycle(plan, billingCycle)

  const verifyUpgradePayment = async (order, versionId) => {
    await loadRazorpay()
    return new Promise((resolve, reject) => {
      let settled = false
      const recordCheckoutFailure = async (reason, paymentId) => {
        if (settled) return
        settled = true
        try {
          await subscriptionService.recordPaymentFailure({
            orderId: order.orderId,
            reason,
            paymentId,
          })
        } catch (failureError) {
          console.error('Unable to record failed upgrade payment:', failureError)
        }
        reject(new Error(reason))
      }
      const dismissCheckout = () => {
        if (settled) return
        settled = true
        reject(new Error('Checkout was closed. You can resume payment when you are ready.'))
      }
      const checkout = new window.Razorpay({
        key: order.providerKey || import.meta.env.VITE_RAZORPAY_KEY_ID,
        amount: order.amount,
        currency: order.currency || 'INR',
        order_id: order.orderId,
        name: 'HostelHub',
        description: 'Subscription upgrade',
        handler: async (payment) => {
          if (settled) return
          settled = true
          try {
            const verification = await subscriptionService.verifyPayment({
              orderId: order.orderId,
              paymentId: payment.razorpay_payment_id,
              signature: payment.razorpay_signature,
              versionId,
              billingCycle,
            })
            if (!verification.data?.data?.verified) throw new Error('Payment verification failed.')
            resolve()
          } catch (verificationError) {
            reject(verificationError)
          }
        },
        modal: { ondismiss: dismissCheckout },
        theme: { color: '#0284c7' },
      })
      checkout.on('payment.failed', async (response) => {
        const reason = response?.error?.description || 'Payment was not completed.'
        await recordCheckoutFailure(
          reason,
          response?.error?.metadata?.payment_id || response?.error?.payment_id,
        )
      })
      checkout.open()
    })
  }

  const handleChangePlan = async (pendingResolution = null) => {
    if (!selectedVersionId) return setError('Please select a plan.')
    try {
      setLoadingAction(true)
      setError('')
      if (type === 'downgrade') {
        if (!pendingResolution) {
          const preview = await ownerSubscriptionService.getTransitionPreview({ requestedType: 'DOWNGRADE', targetVersionId: selectedVersionId })
          if (preview.data?.blockedByPendingPayment) throw new Error(preview.data.message)
          if (preview.data?.decisionRequired) { setDecisionPreview(preview.data); return }
        }
        const response = await ownerSubscriptionService.downgradeSubscription({ targetVersionId: selectedVersionId, pendingResolution })
        if (!response.success) throw new Error(response.message || 'Unable to schedule downgrade.')
        onSuccess(`Downgrade scheduled for ${new Date(response.data.scheduledDate).toLocaleDateString()}.`)
        return
      }

      const response = await ownerSubscriptionService.upgradeSubscription({ targetVersionId: selectedVersionId })
      const upgrade = response.data
      if (!response.success || !upgrade?.paymentOrder?.orderId) throw new Error(response.message || 'Unable to start secure checkout.')
      await verifyUpgradePayment(upgrade.paymentOrder, selectedVersionId)
      onSuccess('Payment verified. Your subscription has been upgraded.')
    } catch (requestError) {
      setError(getError(requestError, `Unable to ${type} subscription.`))
    } finally {
      setLoadingAction(false)
    }
  }

  const actionLabel = type === 'upgrade' ? 'Continue to payment' : 'Schedule downgrade'
  const formatAmount = (amount) => `₹${Number(amount || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`
  return (
    <CenteredModal open onClose={loadingAction ? undefined : onClose}>
      <div className="rounded-3xl bg-white p-6 shadow-2xl sm:p-8">
        <div className="space-y-2">
          <h2 className="text-2xl font-bold text-slate-950">{type === 'upgrade' ? 'Upgrade' : 'Downgrade'} your plan</h2>
          <p className="text-slate-600">
            {type === 'upgrade'
              ? 'Your current plan remains active until the upgrade payment is verified. You can safely resume this checkout if it is interrupted.'
              : 'Your current plan remains active until your next billing cycle.'}
          </p>
        </div>
        {error && <div className="mt-5 rounded-2xl bg-rose-50 p-4 text-sm text-rose-700">{error}</div>}
        {availabilityMessage && <div className="mt-5 rounded-2xl bg-amber-50 p-4 text-sm text-amber-800">{availabilityMessage}</div>}
        {loading ? <div className="py-10 text-center text-slate-600">Loading eligible plans...</div> : (
          decisionPreview ? <TransitionDecisionCards preview={decisionPreview} onChoose={(resolution) => { setDecisionPreview(null); handleChangePlan(resolution) }} onBack={() => setDecisionPreview(null)} /> : <div className="mt-6 space-y-4">
            {currentPlan && <div className="rounded-2xl bg-sky-50 p-4 text-sm text-sky-800">Current plan: <strong>{currentPlan.planName}</strong></div>}
            <SelectField
              label="Select plan"
              value={selectedVersionId}
              onChange={(event) => setSelectedVersionId(event.target.value)}
              options={availablePlans.map((plan) => ({
                value: plan.versionId,
                label: plan.pendingCheckout
                  ? `${plan.planName} (pending checkout)`
                  : `${plan.planName} - ₹${planPrice(plan).toLocaleString('en-IN')} per ${billingCyclePeriod[billingCycle] || 'period'}`,
              }))}
              hint={availablePlans.length === 0 ? `No ${type} options are available for your current plan.` : ''}
            />
            {type === 'upgrade' && selectedVersionId && (
              <div className="rounded-2xl border border-sky-100 bg-sky-50 p-4 text-sm text-sky-950">
                {loadingQuote ? <p>Calculating your prorated amount...</p> : quote ? (
                  <div className="space-y-2">
                    <div className="flex justify-between"><span>Unused {quote.fromPlanName} credit</span><strong>-{formatAmount(quote.currentPlanCredit)}</strong></div>
                    <div className="flex justify-between"><span>{quote.toPlanName} for remaining {quote.remainingDays} day{quote.remainingDays === 1 ? '' : 's'}</span><strong>{formatAmount(quote.newPlanCharge)}</strong></div>
                    <div className="flex justify-between border-t border-sky-200 pt-2 text-base"><span>Due now</span><strong>{formatAmount(quote.amountDueNow)}</strong></div>
                    <p className="pt-1 text-xs text-sky-700">Your next renewal on {new Date(quote.nextRenewalDate).toLocaleDateString()} will be {formatAmount(quote.nextRenewalAmount)}.</p>
                  </div>
                ) : <p>Unable to calculate the upgrade amount. Please choose the plan again.</p>}
              </div>
            )}
          </div>)}
        <div className="mt-8 flex gap-3">
          <Button label="Cancel" variant="secondary" onClick={onClose} disabled={loadingAction} className="flex-1" />
          {!decisionPreview && <Button label={actionLabel} onClick={() => handleChangePlan()} loading={loadingAction} disabled={loading || Boolean(availabilityMessage) || !selectedVersionId || loadingQuote || (type === 'upgrade' && !quote)} className="flex-1" />}
        </div>
      </div>
    </CenteredModal>
  )
}

export default UpgradeDowngradeModal
