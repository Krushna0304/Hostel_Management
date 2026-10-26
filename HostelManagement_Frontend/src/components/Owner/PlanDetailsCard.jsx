import { Card, CardContent, CardHeader, Badge } from '../ui'

/**
 * Plan Details Card Component
 * Displays plan name, description, pricing, and features
 */
const PlanDetailsCard = ({ plan, subscription }) => {
  if (!plan) {
    return (
      <Card>
        <CardHeader>
          <h3 className="text-lg font-semibold text-slate-950">Plan Details</h3>
        </CardHeader>
        <CardContent>
          <p className="text-slate-600">No plan information available</p>
        </CardContent>
      </Card>
    )
  }

  return (
    <Card>
      <CardHeader>
        <h3 className="text-lg font-semibold text-slate-950">{plan.planName}</h3>
      </CardHeader>
      <CardContent>
        <div className="space-y-4">
          {/* Description */}
          {plan.description && (
            <div>
              <p className="text-sm text-slate-600">{plan.description}</p>
            </div>
          )}

          {/* Pricing */}
          <div className="border-t pt-4">
            <p className="mb-3 text-sm font-medium text-slate-600">Pricing</p>
            <div className="space-y-2">
              {plan.priceMonthly !=null && (
                <div className="flex justify-between">
                  <span className="text-sm text-slate-600">Monthly</span>
                  <span className="text-sm font-medium text-slate-950">
                    ₹{Number(plan.priceMonthly).toLocaleString('en-IN', {
                      minimumFractionDigits: 0,
                      maximumFractionDigits: 2,
                    })}
                  </span>
                </div>
              )}
              {plan.priceQuarterly !=null && (
                <div className="flex justify-between">
                  <span className="text-sm text-slate-600">Quarterly</span>
                  <span className="text-sm font-medium text-slate-950">
                    ₹{Number(plan.priceQuarterly).toLocaleString('en-IN', {
                      minimumFractionDigits: 0,
                      maximumFractionDigits: 2,
                    })}
                  </span>
                </div>
              )}
              {plan.priceAnnually !=null && (
                <div className="flex justify-between">
                  <span className="text-sm text-slate-600">Annually</span>
                  <span className="text-sm font-medium text-slate-950">
                    ₹{Number(plan.priceAnnually).toLocaleString('en-IN', {
                      minimumFractionDigits: 0,
                      maximumFractionDigits: 2,
                    })}
                  </span>
                </div>
              )}
            </div>
          </div>

          {/* Trial & Grace Period */}
          <div className="border-t pt-4">
            <p className="mb-3 text-sm font-medium text-slate-600">Plan Terms</p>
            <div className="space-y-2">
              <div className="flex justify-between">
                <span className="text-sm text-slate-600">Trial Period</span>
                <span className="text-sm text-slate-950">{plan.trialDays || 0} days</span>
              </div>
              <div className="flex justify-between">
                <span className="text-sm text-slate-600">Grace Period</span>
                <span className="text-sm text-slate-950">{plan.gracePeriodDays || 0} days</span>
              </div>
            </div>
          </div>

          {/* Features */}
          {plan.features && plan.features.length > 0 && (
            <div className="border-t pt-4">
              <p className="mb-3 text-sm font-medium text-slate-600">Included Features</p>
              <div className="space-y-2">
                {plan.features
                  .filter((f) => f.isIncluded)
                  .map((feature) => (
                    <div key={feature.featureId} className="flex items-start gap-2">
                      <span className="mt-0.5 inline-block h-4 w-4 rounded-full bg-green-100 text-center text-xs font-bold text-green-700">
                        ✓
                      </span>
                      <div>
                        <p className="text-sm font-medium text-slate-950">{feature.featureName}</p>
                        {feature.description && (
                          <p className="text-xs text-slate-600">{feature.description}</p>
                        )}
                        {feature.limitValue && (
                          <p className="text-xs text-slate-500">
                            Limit: {feature.limitValue}
                          </p>
                        )}
                      </div>
                    </div>
                  ))}
              </div>
            </div>
          )}
        </div>
      </CardContent>
    </Card>
  )
}

export default PlanDetailsCard
