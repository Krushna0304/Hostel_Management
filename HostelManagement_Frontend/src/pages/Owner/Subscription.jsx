import { useEffect, useState } from 'react'
import { ownerSubscriptionService } from '../../services/ownerSubscriptionService'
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
import RenewalModal from '../../components/Owner/RenewalModal'
import UpgradeDowngradeModal from '../../components/Owner/UpgradeDowngradeModal'
import PaymentHistoryTable from '../../components/Owner/PaymentHistoryTable'
import InvoicesTable from '../../components/Owner/InvoicesTable'
import './Subscription.css'

/**
 * Owner Subscription Management Page
 * Displays current subscription, usage, plan details, billing info, and renewal options
 */
const Subscription = () => {
  const [subscription, setSubscription] = useState(null)
  const [summary, setSummary] = useState(null)
  const [usage, setUsage] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [success, setSuccess] = useState(null)

  // Modal states
  const [showRenewalModal, setShowRenewalModal] = useState(false)
  const [showUpgradeModal, setShowUpgradeModal] = useState(false)
  const [showDowngradeModal, setShowDowngradeModal] = useState(false)

  // Refresh trigger
  const [refreshTrigger, setRefreshTrigger] = useState(0)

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

      const [subscriptionRes, summaryRes, usageRes] = await Promise.all([
        ownerSubscriptionService.getCurrentSubscription(),
        ownerSubscriptionService.getSubscriptionSummary(),
        ownerSubscriptionService.getUsageInfo(),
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
    } catch (err) {
      console.error('Error fetching subscription data:', err)
      setError(err.response?.data?.message || 'Failed to load subscription information')
    } finally {
      setLoading(false)
    }
  }

  /**
   * Handle successful renewal
   */
  const handleRenewalSuccess = (message) => {
    setSuccess(message)
    setShowRenewalModal(false)
    setRefreshTrigger((prev) => prev + 1)
    setTimeout(() => setSuccess(null), 3000)
  }

  /**
   * Handle successful upgrade
   */
  const handleUpgradeSuccess = (message) => {
    setSuccess(message)
    setShowUpgradeModal(false)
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

  /**
   * Handle renewal button click
   */
  const handleRenewalClick = () => {
    if (summary?.status === 'EXPIRED' || summary?.status === 'GRACE_PERIOD') {
      setShowRenewalModal(true)
    }
  }

  /**
   * Handle upgrade button click
   */
  const handleUpgradeClick = () => {
    if (summary?.canUpgrade) {
      setShowUpgradeModal(true)
    }
  }

  /**
   * Handle downgrade button click
   */
  const handleDowngradeClick = () => {
    if (summary?.canDowngrade) {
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
          summary?.status === 'EXPIRED' || summary?.status === 'GRACE_PERIOD' ? (
            <Button label="Renew Subscription" onClick={handleRenewalClick} />
          ) : summary?.canUpgrade ? (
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
                {summary?.canUpgrade && (
                  <Button
                    label="Upgrade Plan"
                    onClick={handleUpgradeClick}
                    variant="primary"
                  />
                )}
                {summary?.canDowngrade && (
                  <Button
                    label="Downgrade Plan"
                    onClick={handleDowngradeClick}
                    variant="secondary"
                  />
                )}
                {!summary?.canUpgrade && !summary?.canDowngrade && summary?.status !== 'EXPIRED' && (
                  <span className="text-sm text-slate-600">
                    No actions available for your current subscription status
                  </span>
                )}
              </div>
            </CardContent>
          </Card>

          {/* Row 5: Payment History */}
          <PaymentHistoryTable />

          {/* Row 6: Invoices */}
          <InvoicesTable />
        </div>
      ) : (
        <EmptyState
          title="No Subscription Found"
          description="You don't have an active subscription. Please contact support to set up a subscription."
          action={<Button label="Contact Support" variant="secondary" />}
        />
      )}

      {/* Modals */}
      {showRenewalModal && (
        <RenewalModal
          subscription={subscription}
          onClose={() => setShowRenewalModal(false)}
          onSuccess={handleRenewalSuccess}
        />
      )}
      {showUpgradeModal && (
        <UpgradeDowngradeModal
          type="upgrade"
          currentPlan={subscription?.plan}
          onClose={() => setShowUpgradeModal(false)}
          onSuccess={handleUpgradeSuccess}
        />
      )}
      {showDowngradeModal && (
        <UpgradeDowngradeModal
          type="downgrade"
          currentPlan={subscription?.plan}
          onClose={() => setShowDowngradeModal(false)}
          onSuccess={handleDowngradeSuccess}
        />
      )}
    </div>
  )
}

export default Subscription
