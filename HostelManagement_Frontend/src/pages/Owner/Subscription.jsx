import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { ownerSubscriptionService } from '../../services/ownerSubscriptionService'
import subscriptionService from '../../services/subscriptionService'
import {
  Alert,
  Badge,
  Button,
  Card,
  CardContent,
  CardHeader,
  EmptyState,
  PageHeader,
  Skeleton,
  StatCard,
} from '../../components/ui'
import SubscriptionStatusCard from '../../components/Owner/SubscriptionStatusCard'
import UsageCard from '../../components/Owner/UsageCard'
import PlanDetailsCard from '../../components/Owner/PlanDetailsCard'
import UpgradeDowngradeModal from '../../components/Owner/UpgradeDowngradeModal'
import BillingCycleChangeModal from '../../components/Owner/BillingCycleChangeModal'
import PaymentHistoryTable from '../../components/Owner/PaymentHistoryTable'
import InvoicesTable from '../../components/Owner/InvoicesTable'
import { loadRazorpay } from '../../utils/razorpayLoader'
import './Subscription.css'

/**
 * Owner Subscription Management Page
 * Displays current subscription, usage, plan details, billing info, and renewal options
 */
const Subscription = () => {
  const navigate = useNavigate()
  const [subscription, setSubscription] = useState(null)
  const [summary, setSummary] = useState(null)
  const [usage, setUsage] = useState(null)
  const [pendingTransitions, setPendingTransitions] = useState([])
  const [changeAvailability, setChangeAvailability] = useState({ upgrade: false, downgrade: false })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [success, setSuccess] = useState(null)
  const [autoRenewProcessing, setAutoRenewProcessing] = useState(false)

  // Modal states
  const [showUpgradeModal, setShowUpgradeModal] = useState(false)
  const [showDowngradeModal, setShowDowngradeModal] = useState(false)
  const [showBillingCycleModal, setShowBillingCycleModal] = useState(false)
  const [billingCycleToResume, setBillingCycleToResume] = useState('')
  const [upgradeVersionToResume, setUpgradeVersionToResume] = useState('')
  const [upgradePlanNameToResume, setUpgradePlanNameToResume] = useState('')

  // Refresh trigger
  const [refreshTrigger, setRefreshTrigger] = useState(0)

  const hasPendingUpgrade = pendingTransitions.some(
    (transition) => transition.transitionType === 'UPGRADE' && ['PENDING', 'PENDING_PAYMENT'].includes(transition.status),
  )

  // Load subscription data on mount and when refresh triggered
  useEffect(() => {
    fetchSubscriptionData()
  }, [refreshTrigger])

  /**
   * Fetch all subscription data
   */
  const fetchSubscriptionData = async () => {
    try {
      setLoading(true)
      setError(null)

      const [subscriptionRes, summaryRes, usageRes, pendingRes] = await Promise.all([
        ownerSubscriptionService.getCurrentSubscription(),
        ownerSubscriptionService.getSubscriptionSummary(),
        ownerSubscriptionService.getUsageInfo(),
        ownerSubscriptionService.getPendingTransitions(),
      ])

      if (subscriptionRes.success) {
        setSubscription(subscriptionRes.data)
      }
      if (summaryRes.success) {
        setSummary(summaryRes.data)
      }
      if (usageRes.success) {
        setUsage(usageRes.data)
      }
      if (pendingRes.success) {
        setPendingTransitions(pendingRes.data || [])
      }
      if (subscriptionRes.success && summaryRes.data?.status === 'ACTIVE') {
        try {
          const [upgradeOptions, downgradeOptions] = await Promise.all([
            ownerSubscriptionService.getChangeOptions('UPGRADE'),
            ownerSubscriptionService.getChangeOptions('DOWNGRADE'),
          ])
          setChangeAvailability({
            upgrade: (upgradeOptions.data || []).length > 0,
            downgrade: (downgradeOptions.data || []).length > 0
              && !(pendingRes.data || []).some((transition) => transition.transitionType === 'DOWNGRADE' && transition.status === 'PENDING'),
          })
        } catch (optionError) {
          console.error('Error loading subscription change options:', optionError)
          setChangeAvailability({ upgrade: false, downgrade: false })
        }
      } else {
        setChangeAvailability({ upgrade: false, downgrade: false })
      }
    } catch (err) {
      console.error('Error fetching subscription data:', err)
      setError(err.response?.data?.message || 'Failed to load subscription information')
    } finally {
      setLoading(false)
    }
  }

  /**
   * Handle successful upgrade
   */
  const handleUpgradeSuccess = (message) => {
    setSuccess(message)
    setShowUpgradeModal(false)
    setUpgradeVersionToResume('')
    setUpgradePlanNameToResume('')
    setRefreshTrigger((prev) => prev + 1)
    setTimeout(() => setSuccess(null), 3000)
  }

  /**
   * Handle successful downgrade
   */
  const handleDowngradeSuccess = (message) => {
    setSuccess(message)
    setShowDowngradeModal(false)
    setRefreshTrigger((prev) => prev + 1)
    setTimeout(() => setSuccess(null), 3000)
  }

  const handleCancelPendingTransition = async (transitionId) => {
    try {
      setError(null)
      const response = await ownerSubscriptionService.cancelPendingDowngrade(transitionId, 'Cancelled by owner')
      if (!response.success) throw new Error(response.message || 'Unable to cancel the pending subscription change.')
      setSuccess('Pending subscription change cancelled. Your current subscription will continue.')
      setRefreshTrigger((prev) => prev + 1)
    } catch (requestError) {
      setError(requestError.response?.data?.message || requestError.message || 'Unable to cancel the pending subscription change.')
    }
  }

  const handleConfirmPendingTransition = async (transition) => {
    try {
      setError(null)
      const response = await ownerSubscriptionService.confirmPendingTransition(transition.transitionId)
      const checkoutOrder = response.data?.paymentOrder
      if (!response.success || !checkoutOrder?.orderId) throw new Error(response.message || 'Unable to start secure checkout.')
      await loadRazorpay()
      await new Promise((resolve, reject) => {
        let settled = false
        const checkout = new window.Razorpay({
          key: checkoutOrder.providerKey || import.meta.env.VITE_RAZORPAY_KEY_ID,
          amount: checkoutOrder.amount,
          currency: checkoutOrder.currency || 'INR',
          order_id: checkoutOrder.orderId,
          name: 'Krunity',
          description: 'Prepay scheduled subscription change',
          handler: async (payment) => {
            if (settled) return
            settled = true
            try {
              const verification = await subscriptionService.verifyPayment({
                orderId: checkoutOrder.orderId,
                paymentId: payment.razorpay_payment_id,
                signature: payment.razorpay_signature,
                versionId: response.data.toVersionId,
                billingCycle: response.data.billingCycle,
              })
              if (!verification.data?.data?.verified) throw new Error('Payment verification failed.')
              resolve()
            } catch (verificationError) { reject(verificationError) }
          },
          modal: { ondismiss: () => !settled && reject(new Error('Checkout was closed. You can resume payment when ready.')) },
          theme: { color: '#0284c7' },
        })
        checkout.on('payment.failed', async (failure) => {
          if (settled) return
          settled = true
          const reason = failure?.error?.description || 'Payment was not completed.'
          try { await subscriptionService.recordPaymentFailure({ orderId: checkoutOrder.orderId, reason }) } catch (_) { /* order stays resumable */ }
          reject(new Error(reason))
        })
        checkout.open()
      })
      setSuccess('Payment verified. Your change is locked and will take effect at the next renewal.')
      setRefreshTrigger((prev) => prev + 1)
    } catch (requestError) {
      setError(requestError.response?.data?.message || requestError.message || 'Unable to confirm the pending subscription change.')
      setRefreshTrigger((prev) => prev + 1)
    }
  }

  const handleAutoRenewal = async () => {
    try {
      setAutoRenewProcessing(true)
      setError(null)
      if (subscription.autoRenew) {
        const response = await ownerSubscriptionService.disableAutoRenewal()
        if (!response.success || !response.data?.mandateCancelled) {
          throw new Error(response.message || 'Razorpay did not confirm cancellation of the auto-renewal mandate.')
        }
        setSuccess(`Auto-renewal mandate cancelled in Razorpay (${response.data.providerStatus}). Your subscription remains active until the current period ends.`)
        setRefreshTrigger((value) => value + 1)
        return
      }

      const response = await ownerSubscriptionService.beginAutoRenewal()
      if (!response.success || !response.data?.subscriptionId || !response.data?.providerKey) {
        throw new Error(response.message || 'Unable to start auto-renewal authorisation.')
      }
      await loadRazorpay()
      const checkout = new window.Razorpay({
        key: response.data.providerKey,
        subscription_id: response.data.subscriptionId,
        name: 'Krunity',
        description: `${response.data.planName} ${response.data.billingCycle} auto-renewal`,
        handler: async (payment) => {
          try {
            await ownerSubscriptionService.authorizeAutoRenewal({
              razorpaySubscriptionId: payment.razorpay_subscription_id,
              razorpayPaymentId: payment.razorpay_payment_id,
              razorpaySignature: payment.razorpay_signature,
            })
            setSuccess('Auto-renewal is enabled. Future renewals will be charged through your approved mandate.')
            setRefreshTrigger((value) => value + 1)
          } catch (authorisationError) {
            setError(authorisationError.response?.data?.message || 'The mandate could not be verified.')
          } finally {
            setAutoRenewProcessing(false)
          }
        },
        modal: { ondismiss: () => setAutoRenewProcessing(false) },
      })
      checkout.open()
    } catch (requestError) {
      setError(requestError.response?.data?.message || requestError.message || 'Unable to update auto-renewal.')
      setAutoRenewProcessing(false)
    }
  }

  /**
   * Handle renewal button click
   */
  const handleRenewalClick = () => {
    if (summary?.status === 'EXPIRED' || summary?.status === 'GRACE_PERIOD') {
      navigate(`/owner/subscription/recover?status=${summary.status}`)
    }
  }

  /**
   * Handle upgrade button click
   */
  const handleUpgradeClick = () => {
    if (summary?.canUpgrade && changeAvailability.upgrade) {
      setUpgradeVersionToResume('')
      setUpgradePlanNameToResume('')
      setShowUpgradeModal(true)
    }
  }

  const handleResumeUpgrade = (transition) => {
    setUpgradeVersionToResume(transition.toVersionId)
    setUpgradePlanNameToResume(transition.toPlanName || '')
    setShowUpgradeModal(true)
  }

  const handleResumeBillingCycleChange = (billingCycle) => {
    setBillingCycleToResume(billingCycle)
    setShowBillingCycleModal(true)
  }

  /**
   * Handle downgrade button click
   */
  const handleDowngradeClick = () => {
    if (summary?.canDowngrade && changeAvailability.downgrade) {
      setShowDowngradeModal(true)
    }
  }

  if (loading) {
    return (
      <div className="space-y-5">
        <PageHeader
          eyebrow="Account"
          title="Subscription"
          description="Manage your subscription, view usage, and billing information"
        />
        <Skeleton className="h-40" />
        <Skeleton className="h-40" />
      </div>
    )
  }

  return (
    <div className="space-y-5">
      {/* Page Header */}
      <PageHeader
        eyebrow="Account"
        title="Subscription"
        description="Manage your subscription, view usage, and billing information"
        action={
          !subscription ? (
            <Button label="Choose a plan" onClick={() => navigate('/owner/subscription/recover')} />
          ) : summary?.status === 'EXPIRED' || summary?.status === 'GRACE_PERIOD' ? (
            <Button label="Renew Subscription" onClick={handleRenewalClick} />
          ) : summary?.canUpgrade && changeAvailability.upgrade ? (
            <Button label="Upgrade Plan" onClick={handleUpgradeClick} />
          ) : null
        }
      />

      {/* Alerts */}
      {error && <Alert type="error">{error}</Alert>}
      {success && <Alert type="success">{success}</Alert>}
      {summary?.message && (
        <Alert
          type={
            summary?.status === 'ACTIVE'
              ? 'success'
              : summary?.status === 'TRIAL'
              ? 'info'
              : summary?.status === 'GRACE_PERIOD' || summary?.status === 'EXPIRED'
              ? 'warning'
              : 'error'
          }
        >
          {summary.message}
        </Alert>
      )}

      {/* Main Content Grid */}
      {subscription ? (
        <div className="space-y-5">
          {/* Row 1: Status and Plan Info */}
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            <SubscriptionStatusCard subscription={subscription} summary={summary} />
            <PlanDetailsCard plan={subscription.plan} subscription={subscription} />
          </div>

          {/* Row 2: Usage and Limits */}
          {usage && <UsageCard usage={usage} />}

          {/* Row 3: Quick Stats */}
          <div className="grid grid-cols-2 gap-4 md:grid-cols-4">
            <StatCard
              label="Billing Cycle"
              value={subscription.billingCycle || 'Monthly'}
              meta="Current billing period"
            />
            <StatCard
              label="Auto-Renewal"
              value={subscription.autoRenew ? 'Enabled' : 'Disabled'}
              meta="Automatic renewal setting"
            />
            {subscription.nextRenewalDate && (
              <StatCard
                label="Renewal Date"
                value={new Date(subscription.nextRenewalDate).toLocaleDateString()}
                meta="Next billing date"
              />
            )}
            {subscription.trialEndsAt && (
              <StatCard
                label="Trial Ends"
                value={new Date(subscription.trialEndsAt).toLocaleDateString()}
                meta="Trial period expiry"
              />
            )}
          </div>

          {/* Row 4: Action Buttons */}
          <Card>
            <CardHeader>
              <h3 className="text-lg font-semibold text-slate-950">Subscription Actions</h3>
            </CardHeader>
            <CardContent>
              <div className="flex flex-wrap gap-3">
                {(summary?.status === 'EXPIRED' || summary?.status === 'GRACE_PERIOD') && (
                  <Button
                    label="Renew Subscription"
                    onClick={handleRenewalClick}
                    variant="primary"
                  />
                )}
                {subscription.endDate && summary?.status === 'ACTIVE' && (
                  <Button
                    label={subscription.autoRenew ? 'Turn off auto-renewal' : 'Turn on auto-renewal'}
                    onClick={handleAutoRenewal}
                    variant={subscription.autoRenew ? 'secondary' : 'primary'}
                    loading={autoRenewProcessing}
                  />
                )}
                {summary?.canUpgrade && changeAvailability.upgrade && (
                  <Button
                    label="Upgrade Plan"
                    onClick={handleUpgradeClick}
                    variant="primary"
                  />
                )}
                {summary?.canDowngrade && changeAvailability.downgrade && (
                  <Button
                    label="Downgrade Plan"
                    onClick={handleDowngradeClick}
                    variant="secondary"
                  />
                )}
                {summary?.status === 'ACTIVE' && !hasPendingUpgrade && (
                  <Button label="Change billing cycle" onClick={() => setShowBillingCycleModal(true)} variant="secondary" />
                )}
                {!changeAvailability.upgrade && !changeAvailability.downgrade && summary?.status !== 'EXPIRED' && (
                  <span className="text-sm text-slate-600">
                    No actions available for your current subscription status
                  </span>
                )}
              </div>
            </CardContent>
          </Card>

          {pendingTransitions.filter((transition) => transition.transitionType === 'DOWNGRADE' && ['PENDING', 'PENDING_PAYMENT'].includes(transition.status)).map((transition) => (
            <Card key={transition.transitionId}>
              <CardContent className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
                <div>
                  <p className="font-semibold text-slate-950">Downgrade to {transition.toPlanName} ({transition.toBillingCycle}) is {transition.status === 'PENDING' ? 'scheduled' : 'awaiting payment'}</p>
                  <p className="mt-1 text-sm text-slate-600">
                    {transition.status === 'PENDING'
                      ? `Your current plan stays active until ${new Date(transition.scheduledDate).toLocaleDateString()}.`
                      : 'Complete or cancel this checkout before requesting another subscription change.'}
                  </p>
                </div>
                <div className="flex flex-wrap gap-3">
                  {!transition.isConfirmed && <Button label={transition.status === 'PENDING_PAYMENT' ? 'Resume payment' : 'Confirm & pay'} variant="primary" onClick={() => handleConfirmPendingTransition(transition)} />}
                  {!transition.isConfirmed && <Button label="Cancel downgrade" variant="secondary" onClick={() => handleCancelPendingTransition(transition.transitionId)} />}
                </div>
              </CardContent>
            </Card>
          ))}

          {pendingTransitions.filter((transition) => transition.transitionType === 'UPGRADE' && ['PENDING', 'PENDING_PAYMENT'].includes(transition.status)).map((transition) => (
            <Card key={transition.transitionId}>
              <CardContent className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
                <div>
                  <p className="font-semibold text-slate-950">Upgrade to {transition.toPlanName} {transition.toBillingCycle} is {transition.status === 'PENDING' ? 'scheduled' : 'awaiting payment'}</p>
                  <p className="mt-1 text-sm text-slate-600">
                    {transition.status === 'PENDING'
                      ? `Your current plan stays active until ${new Date(transition.scheduledDate).toLocaleDateString()}.`
                      : 'Your current plan remains active. Resume the existing checkout to complete the upgrade without creating another payment order.'}
                  </p>
                </div>
                <div className="flex flex-wrap gap-3">
                  {transition.status === 'PENDING_PAYMENT' && <Button label="Resume checkout" variant="primary" onClick={() => handleResumeUpgrade(transition)} />}
                  <Button label="Cancel upgrade" variant="secondary" onClick={() => handleCancelPendingTransition(transition.transitionId)} />
                </div>
              </CardContent>
            </Card>
          ))}

          {pendingTransitions.filter((transition) => transition.transitionType === 'BILLING_CYCLE_CHANGE' && ['PENDING', 'PENDING_PAYMENT'].includes(transition.status)).map((transition) => (
            <Card key={transition.transitionId}>
            <CardContent className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
            <div>
              <p className="font-semibold text-slate-950">{transition.toPlanName?.toLowerCase()} ({transition.toBillingCycle?.toLowerCase()}) billing is the {transition.status === 'PENDING' ? 'scheduled' : 'awaiting payment'}</p>
              <p className="mt-1 text-sm text-slate-600">{transition.isConfirmed ? `Payment received. This change is locked and will apply on ${new Date(transition.scheduledDate).toLocaleDateString()}.` : transition.status === 'PENDING' ? `Your current billing cycle stays in place until ${new Date(transition.scheduledDate).toLocaleDateString()}.` : 'Complete or cancel this checkout before requesting another subscription change.'}</p></div><div className="flex flex-wrap gap-3">{!transition.isConfirmed && <Button label={transition.status === 'PENDING_PAYMENT' ? 'Resume payment' : 'Confirm & pay'} variant="primary" onClick={() => handleConfirmPendingTransition(transition)} />}{!transition.isConfirmed && <Button label="Cancel change" variant="secondary" onClick={() => handleCancelPendingTransition(transition.transitionId)} />}</div></CardContent></Card>
          ))}

          {/* Row 5: Payment History */}
          <PaymentHistoryTable />

          {/* Row 6: Invoices */}
          <InvoicesTable />
        </div>
      ) : (
        <EmptyState
          title="No Subscription Found"
          description="Choose a plan to restore access to your owner workspace."
          actionLabel="Choose a plan"
          onAction={() => navigate('/owner/subscription/recover')}
        />
      )}

      {/* Modals */}
      {showUpgradeModal && (
        <UpgradeDowngradeModal
          type="upgrade"
          currentPlan={subscription?.plan}
          billingCycle={subscription?.billingCycle}
          initialVersionId={upgradeVersionToResume}
          initialVersionName={upgradePlanNameToResume}
          onClose={() => { setShowUpgradeModal(false); setUpgradeVersionToResume(''); setUpgradePlanNameToResume('') }}
          onSuccess={handleUpgradeSuccess}
        />
      )}
      {showDowngradeModal && (
        <UpgradeDowngradeModal
          type="downgrade"
          currentPlan={subscription?.plan}
          billingCycle={subscription?.billingCycle}
          onClose={() => setShowDowngradeModal(false)}
          onSuccess={handleDowngradeSuccess}
        />
      )}
      {showBillingCycleModal && <BillingCycleChangeModal subscription={subscription} initialCycle={billingCycleToResume} resumePendingPayment={Boolean(billingCycleToResume)} onClose={() => { setShowBillingCycleModal(false); setBillingCycleToResume('') }} onSuccess={(message) => { setShowBillingCycleModal(false); setBillingCycleToResume(''); setSuccess(message); setRefreshTrigger((value) => value + 1) }} />}
    </div>
  )
}

export default Subscription
