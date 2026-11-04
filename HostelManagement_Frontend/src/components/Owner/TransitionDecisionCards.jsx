import { Button } from '../ui'
import { billingCycleLabel, billingCyclePeriod } from '../../utils/billingCycles'

const money = (value) => `₹${Number(value || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`

/** Shows the server-calculated outcome for replacing or combining a scheduled transition. */
const TransitionDecisionCards = ({ preview, onChoose, onBack }) => {
  const card = (choice, title) => choice && <button type="button" onClick={() => onChoose(choice.resolution)} className="w-full rounded-2xl border border-slate-200 p-4 text-left transition hover:border-sky-400 hover:bg-sky-50">
    <p className="font-semibold text-slate-950">{title}</p>
    <p className="mt-1 text-sm text-slate-600">{choice.description}</p>
    <dl className="mt-3 grid grid-cols-2 gap-y-1 text-sm"><dt className="text-slate-500">Result</dt><dd className="font-medium text-slate-900">{choice.planName}</dd><dt className="text-slate-500">Billing</dt><dd className="font-medium text-slate-900">{billingCycleLabel[choice.billingCycle] || choice.billingCycle} ({billingCyclePeriod[choice.billingCycle]})</dd><dt className="text-slate-500">Effective</dt><dd className="font-medium text-slate-900">{new Date(choice.effectiveDate).toLocaleDateString()}</dd><dt className="text-slate-500">Price</dt><dd className="font-medium text-slate-900">{money(choice.price)}</dd></dl>
  </button>
  return <div className="mt-6 space-y-3"><p className="text-sm text-slate-600">{preview.message}</p>{card(preview.replace, 'Go with current transition')}{card(preview.combine, 'Combine transitions')}<Button label="Back" variant="secondary" onClick={onBack} className="w-full" /></div>
}

export default TransitionDecisionCards
