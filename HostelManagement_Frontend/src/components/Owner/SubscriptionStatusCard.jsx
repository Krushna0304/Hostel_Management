import { Card, CardContent, CardHeader, Badge } from '../ui'

/**
 * Subscription Status Card Component
 * Displays current subscription status and key dates
 */
const SubscriptionStatusCard = ({ subscription, summary }) => {
  const getStatusColor = (status) => {
    switch (status) {
      case 'ACTIVE':
        return 'success'
      case 'TRIAL':
        return 'info'
      case 'GRACE_PERIOD':
        return 'warning'
      case 'SUSPENDED':
      case 'EXPIRED':
        return 'error'
      default:
        return 'default'
    }
  }

  const getStatusLabel = (status) => {
    switch (status) {
      case 'GRACE_PERIOD':
        return 'Grace Period'
      default:
        return status ? status.charAt(0).toUpperCase() + status.slice(1).toLowerCase() : 'Unknown'
    }
  }

  const formatDate = (date) => {
    if (!date) return '—'
    return new Date(date).toLocaleDateString('en-US', {
      year: 'numeric',
      month: 'short',
      day: 'numeric',
    })
  }

  return (
    <Card>
      <CardHeader>
        <div className="flex items-center justify-between">
          <h3 className="text-lg font-semibold text-slate-950">Subscription Status</h3>
          <Badge variant={getStatusColor(summary?.status)}>
            {getStatusLabel(summary?.status)}
          </Badge>
        </div>
      </CardHeader>
      <CardContent>
        <div className="space-y-4">
          {/* Current Plan */}
          <div>
            <p className="text-sm text-slate-600">Current Plan</p>
            <p className="text-lg font-semibold text-slate-950">{summary?.planName}</p>
          </div>

          {/* Monthly Price */}
          {summary?.monthlyPrice!=null && (
            <div>
              <p className="text-sm text-slate-600">Monthly Price</p>
              <p className="text-lg font-semibold text-slate-950">
                ₹{Number(summary.monthlyPrice).toLocaleString('en-IN', {
                  minimumFractionDigits: 0,
                  maximumFractionDigits: 2,
                })}
              </p>
            </div>
          )}

          {/* Billing Cycle */}
          <div>
            <p className="text-sm text-slate-600">Billing Cycle</p>
            <p className="text-slate-950">{summary?.billingCycle || 'Monthly'}</p>
          </div>

          {/* Auto-Renewal Status */}
          <div>
            <p className="text-sm text-slate-600">Auto-Renewal</p>
            <p className="text-slate-950">
              {summary?.autoRenew ? (
                <span className="inline-block rounded-full bg-green-50 px-2 py-1 text-sm text-green-700">
                  Enabled
                </span>
              ) : (
                <span className="inline-block rounded-full bg-yellow-50 px-2 py-1 text-sm text-yellow-700">
                  Disabled
                </span>
              )}
            </p>
          </div>

          {/* Next Renewal Date */}
          {summary?.nextRenewalDate && (
            <div>
              <p className="text-sm text-slate-600">Next Renewal</p>
              <p className="text-slate-950">{formatDate(summary.nextRenewalDate)}</p>
            </div>
          )}

          {/* Trial Information */}
          {subscription?.trialStartedAt && subscription?.trialEndsAt && (
            <div className="border-t pt-4">
              <p className="mb-3 text-sm font-medium text-slate-600">Trial Period</p>
              <div className="space-y-2">
                <div className="flex justify-between">
                  <span className="text-sm text-slate-600">Started</span>
                  <span className="text-sm text-slate-950">{formatDate(subscription.trialStartedAt)}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-sm text-slate-600">Ends</span>
                  <span className="text-sm text-slate-950">{formatDate(subscription.trialEndsAt)}</span>
                </div>
              </div>
            </div>
          )}
        </div>
      </CardContent>
    </Card>
  )
}

export default SubscriptionStatusCard
