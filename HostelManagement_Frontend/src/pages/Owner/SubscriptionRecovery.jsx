import { useEffect, useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { Alert, Button, PageHeader, Skeleton } from '../../components/ui'
import subscriptionService from '../../services/subscriptionService'
import { loadRazorpay } from '../../utils/razorpayLoader'
import { availableBillingCycles, billingCycleLabel, billingCyclePeriod, priceForBillingCycle } from '../../utils/billingCycles'

const normalizePlan = (plan) => ({
  ...plan,
  planId: plan.planId || plan.id,
  planName: plan.planName || plan.name,
  priceAnnually: plan.priceAnnually ?? plan.priceAnnual,
  priceQuarterly: plan.priceQuarterly,
})

const SubscriptionRecovery = () => {
  const navigate = useNavigate()
  const location = useLocation()
  const status = location.state?.subscriptionStatus
    || new URLSearchParams(location.search).get('status')
    || 'PAYMENT_REQUIRED'
  const [plans, setPlans] = useState([])
  const [billingCycle, setBillingCycle] = useState('MONTHLY')
  const [loading, setLoading] = useState(true)
  const [processingPlanId, setProcessingPlanId] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    const loadPlans = async () => {
      try {
        setLoading(true)
        const response = await subscriptionService.getSubscriptionPlans()
        setPlans((response.data?.data || response.data || []).map(normalizePlan))
      } catch (requestError) {
        setError(requestError.response?.data?.message || 'Unable to load subscription plans.')
      } finally {
        setLoading(false)
      }
    }

    if (status !== 'SUSPENDED') loadPlans()
    else setLoading(false)
  }, [status])

  const getPrice = (plan) => priceForBillingCycle(plan, billingCycle)

  const activateFreePlan = async (plan) => {
    await subscriptionService.activateFreePlan({
      versionId: plan.currentVersionId,
      billingCycle,
    })
    navigate('/owner/dashboard', { replace: true })
  }

  const openCheckout = async (plan) => {
    await loadRazorpay()
    const orderResponse = await subscriptionService.createPaymentOrder({
      versionId: plan.currentVersionId,
      billingCycle,
      couponCode: null,
    })
    const order = orderResponse.data?.data
    if (!order?.orderId) throw new Error('Payment provider did not create an order.')

    const checkout = new window.Razorpay({
      key: import.meta.env.VITE_RAZORPAY_KEY_ID || order.providerKey,
      amount: order.amount,
      currency: order.currency || 'INR',
      order_id: order.orderId,
      name: 'HostelHub',
      description: `${plan.planName} subscription`,
      handler: async (payment) => {
        try {
          setProcessingPlanId(plan.planId)
          const verifyResponse = await subscriptionService.verifyPayment({
            orderId: order.orderId,
            paymentId: payment.razorpay_payment_id,
            signature: payment.razorpay_signature,
            versionId: plan.currentVersionId,
            billingCycle,
          })
          if (!verifyResponse.data?.data?.verified) throw new Error('Payment verification failed.')
          navigate('/owner/dashboard', { replace: true })
        } catch (verifyError) {
          setError(verifyError.response?.data?.message || verifyError.message || 'Payment verification failed.')
        } finally {
          setProcessingPlanId(null)
        }
      },
      theme: { color: '#0284c7' },
    })
    checkout.on('payment.failed', async (response) => {
      const reason = response?.error?.description || 'Payment was not completed.'
      try {
        await subscriptionService.recordPaymentFailure({
          orderId: order.orderId,
          reason,
          paymentId: response?.error?.metadata?.payment_id || response?.error?.payment_id,
        })
      } catch (failureError) {
        console.error('Unable to record subscription payment failure:', failureError)
      }
      setError(`${reason} Please try again.`)
    })
    checkout.open()
  }

  const selectPlan = async (plan) => {
    if (!plan.currentVersionId) {
      setError('This plan is not available for purchase.')
      return
    }

    try {
      setError('')
      setProcessingPlanId(plan.planId)
      if (getPrice(plan) === 0) await activateFreePlan(plan)
      else await openCheckout(plan)
    } catch (requestError) {
      setError(requestError.response?.data?.message || requestError.message || 'Unable to start checkout.')
    } finally {
      setProcessingPlanId(null)
    }
  }

  if (status === 'SUSPENDED') {
    return (
      <div className="space-y-5">
        <PageHeader eyebrow="Subscription" title="Account suspended" description="Your account needs a support review before it can be reactivated." />
        <Alert tone="error">Plan purchase is unavailable while the account is suspended. Contact support so our team can review and reactivate your account.</Alert>
        <Button label="Contact support" onClick={() => navigate('/owner/support')} />
      </div>
    )
  }

  return (
    <div className="space-y-5">
      <PageHeader
        eyebrow="Subscription recovery"
        title="Choose a plan to continue"
        description="Your previous subscription is not currently active. Select a plan to restore access to your owner workspace."
      />
      {error && <Alert tone="error">{error}</Alert>}
      <div className="flex flex-wrap items-center gap-3">
        <span className="text-sm font-medium text-slate-700">Billing cycle</span>
        {['MONTHLY', 'QUARTERLY', 'ANNUAL'].map((cycle) => (
          <Button key={cycle} label={billingCycleLabel[cycle]} variant={billingCycle === cycle ? 'primary' : 'secondary'} size="sm" onClick={() => setBillingCycle(cycle)} />
        ))}
      </div>
      {loading ? (
        <div className="grid gap-4 md:grid-cols-3"><Skeleton className="h-72" /><Skeleton className="h-72" /><Skeleton className="h-72" /></div>
      ) : (
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
          {plans.map((plan) => (
            <article key={plan.planId} className="rounded-3xl border border-slate-200 bg-white p-6 shadow-sm">
              <h2 className="text-xl font-semibold text-slate-950">{plan.planName}</h2>
              <p className="mt-2 text-sm text-slate-600">{plan.description || 'Manage your hostel operations with this plan.'}</p>
              <p className="mt-5 text-3xl font-bold text-slate-950">₹{getPrice(plan).toLocaleString('en-IN')}</p>
              {availableBillingCycles(plan).includes(billingCycle) ? <p className="text-sm text-slate-500">per {billingCyclePeriod[billingCycle]}</p> : <p className="text-sm text-rose-600">This billing cycle is unavailable for this plan.</p>}
              {plan.trialDays > 0 && <p className="mt-3 text-sm font-medium text-emerald-700">{plan.trialDays} days free trial</p>}
              <Button
                label={getPrice(plan) === 0 ? 'Activate free plan' : 'Choose and pay'}
                onClick={() => selectPlan(plan)}
                loading={processingPlanId === plan.planId}
                disabled={Boolean(processingPlanId) || !availableBillingCycles(plan).includes(billingCycle)}
                fullWidth
                className="mt-6"
              />
            </article>
          ))}
        </div>
      )}
    </div>
  )
}

export default SubscriptionRecovery
