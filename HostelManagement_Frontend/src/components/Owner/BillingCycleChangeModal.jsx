import { useState } from 'react'
import { CenteredModal, Button, SelectField } from '../ui'
import { ownerSubscriptionService } from '../../services/ownerSubscriptionService'
import subscriptionService from '../../services/subscriptionService'
import { loadRazorpay } from '../../utils/razorpayLoader'
import { availableBillingCycles, billingCycleLabel, billingCyclePeriod, priceForBillingCycle } from '../../utils/billingCycles'
import TransitionDecisionCards from './TransitionDecisionCards'

const errorMessage = (error, fallback) => error.response?.data?.message || error.message || fallback

/** Schedules a billing-cycle change for the next renewal without charging the owner immediately. */
const BillingCycleChangeModal = ({ subscription, initialCycle = '', resumePendingPayment = false, onClose, onSuccess }) => {
  const currentCycle = subscription?.billingCycle || 'MONTHLY'
  const [cycle, setCycle] = useState(initialCycle)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [decisionPreview, setDecisionPreview] = useState(null)
  const choices = availableBillingCycles(subscription?.plan).filter((item) => item !== currentCycle)

  const checkout = async (order) => {
    await loadRazorpay()
    return new Promise((resolve, reject) => {
      let settled = false
      const fail = async (reason, paymentId) => {
        if (settled) return
        settled = true
        try { await subscriptionService.recordPaymentFailure({ orderId: order.orderId, reason, paymentId }) } catch (_) { /* server keeps subscription unchanged */ }
        reject(new Error(reason))
      }
      const dismissCheckout = () => {
        if (settled) return
        settled = true
        reject(new Error('Checkout was closed. You can resume payment when you are ready.'))
      }
      const razorpay = new window.Razorpay({
        key: order.providerKey || import.meta.env.VITE_RAZORPAY_KEY_ID,
        amount: order.amount,
        currency: order.currency || 'INR',
        order_id: order.orderId,
        name: 'Krunity',
        description: `Change billing to ${billingCycleLabel[cycle]}`,
        handler: async (payment) => {
          if (settled) return
          settled = true
          try {
            const result = await subscriptionService.verifyPayment({ orderId: order.orderId, paymentId: payment.razorpay_payment_id, signature: payment.razorpay_signature, versionId: order.versionId, billingCycle: cycle })
            if (!result.data?.data?.verified) throw new Error('Payment verification failed.')
            resolve()
          } catch (requestError) { reject(requestError) }
        },
        modal: { ondismiss: dismissCheckout },
        theme: { color: '#0284c7' },
      })
      razorpay.on('payment.failed', (response) => fail(
        response?.error?.description || 'Payment was not completed.',
        response?.error?.metadata?.payment_id || response?.error?.payment_id,
      ))
      razorpay.open()
    })
  }

  const submit = async (pendingResolution = null) => {
    if (!cycle) return setError('Please select a billing cycle.')
    try {
      setLoading(true); setError('')
      if (!pendingResolution && !resumePendingPayment) {
        const preview = await ownerSubscriptionService.getTransitionPreview({ requestedType: 'BILLING_CYCLE_CHANGE', targetBillingCycle: cycle })
        if (preview.data?.blockedByPendingPayment) throw new Error(preview.data.message)
        if (preview.data?.decisionRequired) { setDecisionPreview(preview.data); return }
      }
      const result = await ownerSubscriptionService.changeBillingCycle({ targetBillingCycle: cycle, pendingResolution })
      if (!result.success) throw new Error(result.message || 'Unable to schedule billing-cycle change.')
      if (result.data?.paymentOrder?.orderId) await checkout({ ...result.data.paymentOrder, versionId: result.data.toVersionId })
      onSuccess(`${billingCycleLabel[cycle]} billing is scheduled for ${new Date(result.data.scheduledDate).toLocaleDateString()}.`)
    } catch (requestError) { setError(errorMessage(requestError, 'Unable to change billing cycle.')) } finally { setLoading(false) }
  }

  return <CenteredModal open onClose={loading ? undefined : onClose}>
    <div className="rounded-3xl bg-white p-6 shadow-2xl sm:p-8">
      <h2 className="text-2xl font-bold text-slate-950">Change billing cycle</h2>
      <p className="mt-2 text-slate-600">{resumePendingPayment ? 'Complete the existing secure checkout. No second payment order will be created.' : `Your ${billingCycleLabel[currentCycle]?.toLowerCase()} plan stays active until its current paid period ends. The new billing cycle will begin on your next renewal date.`}</p>
      {error && <div className="mt-5 rounded-2xl bg-rose-50 p-4 text-sm text-rose-700">{error}</div>}
      {decisionPreview ? <TransitionDecisionCards preview={decisionPreview} onChoose={(resolution) => { setDecisionPreview(null); submit(resolution) }} onBack={() => setDecisionPreview(null)} /> : <div className="mt-6 space-y-4">
        <SelectField label="New billing cycle" value={cycle} onChange={(event) => setCycle(event.target.value)} options={choices.map((item) => ({ value: item, label: `${billingCycleLabel[item]} — ₹${priceForBillingCycle(subscription.plan, item).toLocaleString('en-IN')} per ${billingCyclePeriod[item]}` }))} hint={choices.length ? '' : 'No other billing cycles are available for this plan.'} />
        {cycle && <div className="rounded-2xl border border-sky-100 bg-sky-50 p-4 text-sm text-sky-900">Your {billingCycleLabel[cycle]?.toLowerCase()} billing cycle will begin on your next renewal date. No payment is collected now.</div>}
      </div>}
      <div className="mt-8 flex gap-3"><Button label="Cancel" variant="secondary" onClick={onClose} disabled={loading} className="flex-1" />{!decisionPreview && <Button label={resumePendingPayment ? 'Continue to payment' : 'Schedule billing change'} onClick={() => submit()} loading={loading} disabled={!cycle || !choices.length} className="flex-1" />}</div>
    </div>
  </CenteredModal>
}

export default BillingCycleChangeModal
