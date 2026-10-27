import { useState } from 'react'
import { CenteredModal, Button, SelectField } from '../ui'
import { ownerSubscriptionService } from '../../services/ownerSubscriptionService'
import subscriptionService from '../../services/subscriptionService'
import { loadRazorpay } from '../../utils/razorpayLoader'
import { availableBillingCycles, billingCycleLabel, billingCyclePeriod, priceForBillingCycle } from '../../utils/billingCycles'

const errorMessage = (error, fallback) => error.response?.data?.message || error.message || fallback

/** Collects payment before scheduling a cycle change; the current subscription is never altered by checkout failure. */
const BillingCycleChangeModal = ({ subscription, onClose, onSuccess }) => {
  const currentCycle = subscription?.billingCycle || 'MONTHLY'
  const [cycle, setCycle] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const choices = availableBillingCycles(subscription?.plan).filter((item) => item !== currentCycle)

  const checkout = async (order) => {
    await loadRazorpay()
    return new Promise((resolve, reject) => {
      let settled = false
      const fail = async (reason) => {
        if (settled) return
        settled = true
        try { await subscriptionService.recordPaymentFailure({ orderId: order.orderId, reason }) } catch (_) { /* server keeps subscription unchanged */ }
        reject(new Error(reason))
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
            const result = await subscriptionService.verifyPayment({ orderId: order.orderId, paymentId: payment.razorpay_payment_id, signature: payment.razorpay_signature, versionId: subscription.plan.versionId, billingCycle: cycle })
            if (!result.data?.data?.verified) throw new Error('Payment verification failed.')
            resolve()
          } catch (requestError) { reject(requestError) }
        },
        modal: { ondismiss: () => fail('Payment was cancelled. Your current subscription has not changed.') },
        theme: { color: '#0284c7' },
      })
      razorpay.on('payment.failed', (response) => fail(response?.error?.description || 'Payment was not completed.'))
      razorpay.open()
    })
  }

  const submit = async () => {
    if (!cycle) return setError('Please select a billing cycle.')
    try {
      setLoading(true); setError('')
      const result = await ownerSubscriptionService.changeBillingCycle(cycle)
      if (!result.success || !result.data?.paymentOrder?.orderId) throw new Error(result.message || 'Unable to start checkout.')
      await checkout(result.data.paymentOrder)
      onSuccess(`${billingCycleLabel[cycle]} billing is scheduled for ${new Date(result.data.scheduledDate).toLocaleDateString()}.`)
    } catch (requestError) { setError(errorMessage(requestError, 'Unable to change billing cycle.')) } finally { setLoading(false) }
  }

  return <CenteredModal open onClose={loading ? undefined : onClose}>
    <div className="rounded-3xl bg-white p-6 shadow-2xl sm:p-8">
      <h2 className="text-2xl font-bold text-slate-950">Change billing cycle</h2>
      <p className="mt-2 text-slate-600">Your {billingCycleLabel[currentCycle]?.toLowerCase()} plan stays active until its current paid period ends. We only schedule the new cycle after payment is verified.</p>
      {error && <div className="mt-5 rounded-2xl bg-rose-50 p-4 text-sm text-rose-700">{error}</div>}
      <div className="mt-6 space-y-4">
        <SelectField label="New billing cycle" value={cycle} onChange={(event) => setCycle(event.target.value)} options={choices.map((item) => ({ value: item, label: `${billingCycleLabel[item]} — ₹${priceForBillingCycle(subscription.plan, item).toLocaleString('en-IN')} per ${billingCyclePeriod[item]}` }))} hint={choices.length ? '' : 'No other billing cycles are available for this plan.'} />
        {cycle && <div className="rounded-2xl border border-sky-100 bg-sky-50 p-4 text-sm text-sky-900">You will pay ₹{priceForBillingCycle(subscription.plan, cycle).toLocaleString('en-IN')} now for the {billingCycleLabel[cycle]?.toLowerCase()} period that begins on your next renewal date.</div>}
      </div>
      <div className="mt-8 flex gap-3"><Button label="Cancel" variant="secondary" onClick={onClose} disabled={loading} className="flex-1" /><Button label="Continue to payment" onClick={submit} loading={loading} disabled={!cycle || !choices.length} className="flex-1" /></div>
    </div>
  </CenteredModal>
}

export default BillingCycleChangeModal
