export const billingCycleLabel = {
  MONTHLY: 'Monthly',
  QUARTERLY: 'Quarterly',
  ANNUAL: 'Annual',
}

export const billingCyclePeriod = {
  MONTHLY: 'month',
  QUARTERLY: 'quarter',
  ANNUAL: 'year',
}

export const availableBillingCycles = (plan) => {
  if (Array.isArray(plan?.availableBillingCycles) && plan.availableBillingCycles.length) {
    return plan.availableBillingCycles
  }
  return ['MONTHLY', ...(plan?.priceQuarterly != null ? ['QUARTERLY'] : []), ...(plan?.priceAnnually != null ? ['ANNUAL'] : [])]
}

export const priceForBillingCycle = (plan, billingCycle) => {
  if (billingCycle === 'QUARTERLY') return Number(plan?.priceQuarterly ?? 0)
  if (billingCycle === 'ANNUAL') return Number(plan?.priceAnnually ?? plan?.priceAnnual ?? 0)
  return Number(plan?.priceMonthly ?? 0)
}
