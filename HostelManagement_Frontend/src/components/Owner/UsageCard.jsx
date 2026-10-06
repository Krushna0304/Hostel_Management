import { Card, CardContent, CardHeader, Badge } from '../ui'

/**
 * Usage Card Component
 * Displays current usage vs limits with progress bars
 * Uses real feature usage data from the subscription usage API
 */
const UsageCard = ({ usage }) => {
  // Filter out features to exclude
  // Note: We exclude features only if they shouldn't be displayed based on business logic
  // Don't exclude features just because they're "structural" - if backend sends them, display them
  const excludedFeatureCodes = []

  const getFeatureDisplayName = (featureCode) => {
    const nameMap = {
      'CASH_PAYMENT_LIMIT': 'Cash Payment Limit',
      'SMS_LIMIT': 'SMS Messages',
      'EMAIL_LIMIT': 'Email Messages',
      'API_CALLS': 'API Calls',
      'STORAGE_GB': 'Storage',
      'USERS_LIMIT': 'Team Members',
      'CUSTOM_DOMAIN': 'Custom Domain',
      'PRIORITY_SUPPORT': 'Priority Support',
      'WEBHOOK_INTEGRATION': 'Webhook Integration',
      'WHITE_LABEL': 'White Label',
      'ADVANCED_ANALYTICS': 'Advanced Analytics',
      'BULK_OPERATIONS': 'Bulk Operations',
    }
    return nameMap[featureCode] || featureCode
  }

  const UsageItem = ({ feature }) => {
    const { featureName, currentUsage, limitValue, percentageUsed, usageStatus } = feature

    const getStatusColor = () => {
      switch (usageStatus) {
        case 'LIMIT_EXCEEDED':
          return 'bg-red-500'
        case 'APPROACHING_LIMIT':
          return 'bg-yellow-500'
        case 'AVAILABLE':
        default:
          return 'bg-green-500'
      }
    }

    const getStatusBadgeColor = () => {
      switch (usageStatus) {
        case 'LIMIT_EXCEEDED':
          return 'error'
        case 'APPROACHING_LIMIT':
          return 'warning'
        case 'AVAILABLE':
        default:
          return 'success'
      }
    }

    const formatNumber = (num) => {
      if (num === null || num === undefined) return '—'
      if (num >= 1000000) return (num / 1000000).toFixed(1) + 'M'
      if (num >= 1000) return (num / 1000).toFixed(1) + 'K'
      return num.toString()
    }

    const getStatusLabel = () => {
      switch (usageStatus) {
        case 'LIMIT_EXCEEDED':
          return 'Limit Exceeded'
        case 'APPROACHING_LIMIT':
          return 'Approaching Limit'
        case 'AVAILABLE':
        default:
          return 'Available'
      }
    }

    return (
      <div className="space-y-2">
        <div className="flex items-center justify-between">
          <span className="text-sm font-medium text-slate-700">{featureName}</span>
          <Badge variant={getStatusBadgeColor()} label={getStatusLabel()} />
        </div>
        <div className="flex items-center justify-between text-sm">
          <span className="text-slate-600">
            {formatNumber(currentUsage)} / {limitValue === null || limitValue === undefined ? '∞' : formatNumber(limitValue)}
          </span>
          <span className="font-medium text-slate-900">{percentageUsed.toFixed(1)}%</span>
        </div>
        <div className="h-2 overflow-hidden rounded-full bg-slate-200">
          <div
            className={`h-full transition-all duration-300 ${getStatusColor()}`}
            style={{ width: `${Math.min(percentageUsed, 100)}%` }}
          />
        </div>
      </div>
    )
  }

  // Get features that should be displayed
  const displayFeatures = usage?.features?.filter(
    (feature) =>
      !excludedFeatureCodes.includes(feature.featureCode) && feature.isIncluded
  ) || []

  // If no features to display, show empty state
  if (!usage?.features || displayFeatures.length === 0) {
    return (
      <Card>
        <CardHeader>
          <h3 className="text-lg font-semibold text-slate-950">Usage & Limits</h3>
        </CardHeader>
        <CardContent>
          <div className="rounded-lg bg-slate-50 p-4 text-center">
            <p className="text-sm text-slate-600">No usage metrics available for your current plan</p>
          </div>
        </CardContent>
      </Card>
    )
  }

  return (
    <Card>
      <CardHeader>
        <div className="flex items-center justify-between">
          <h3 className="text-lg font-semibold text-slate-950">Usage & Limits</h3>
          {usage?.planName && (
            <span className="text-sm text-slate-600">Plan: {usage.planName}</span>
          )}
        </div>
      </CardHeader>
      <CardContent>
        <div className="grid grid-cols-1 gap-6 md:grid-cols-2">
          {displayFeatures.map((feature) => (
            <UsageItem key={feature.featureCode} feature={feature} />
          ))}
        </div>
        {usage?.lastUpdated && (
          <div className="mt-4 border-t border-slate-200 pt-3 text-xs text-slate-500">
            Last updated: {new Date(usage.lastUpdated).toLocaleString()}
          </div>
        )}
      </CardContent>
    </Card>
  )
}

export default UsageCard
