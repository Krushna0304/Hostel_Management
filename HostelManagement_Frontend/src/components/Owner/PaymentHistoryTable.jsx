import { useState, useEffect } from 'react'
import { Card, CardContent, CardHeader, Skeleton } from '../ui'
import { ownerSubscriptionService } from '../../services/ownerSubscriptionService'

/**
 * Payment History Table Component
 * Displays subscription payment history
 */
const PaymentHistoryTable = () => {
  const [payments, setPayments] = useState([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    fetchPaymentHistory()
  }, [])

  const fetchPaymentHistory = async () => {
    try {
      setLoading(true)
      const response = await ownerSubscriptionService.getPaymentHistory({ page: 0, size: 5 })
      if (response.success) {
        setPayments(response.data?.payments || [])
      }
    } catch (error) {
      console.error('Error fetching payment history:', error)
    } finally {
      setLoading(false)
    }
  }

  const getStatusBadgeClass = (status) => {
    switch (status) {
      case 'COMPLETED':
        return 'bg-green-50 text-green-700'
      case 'PENDING':
        return 'bg-yellow-50 text-yellow-700'
      case 'FAILED':
        return 'bg-red-50 text-red-700'
      case 'REFUNDED':
        return 'bg-blue-50 text-blue-700'
      default:
        return 'bg-slate-50 text-slate-700'
    }
  }

  const formatDate = (date) => {
    return new Date(date).toLocaleDateString('en-US', {
      year: 'numeric',
      month: 'short',
      day: 'numeric',
    })
  }

  return (
    <Card>
      <CardHeader>
        <h3 className="text-lg font-semibold text-slate-950">Payment History</h3>
      </CardHeader>
      <CardContent>
        {loading ? (
          <Skeleton className="h-32" />
        ) : payments.length === 0 ? (
          <p className="text-center text-slate-600">No payments found</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b border-slate-200">
                  <th className="px-4 py-3 text-left font-medium text-slate-600">Date</th>
                  <th className="px-4 py-3 text-left font-medium text-slate-600">Amount</th>
                  <th className="px-4 py-3 text-left font-medium text-slate-600">Status</th>
                  <th className="px-4 py-3 text-left font-medium text-slate-600">Method</th>
                  <th className="px-4 py-3 text-left font-medium text-slate-600">Transaction ID</th>
                </tr>
              </thead>
              <tbody>
                {payments.map((payment) => (
                  <tr key={payment.paymentId} className="border-b border-slate-100">
                    <td className="px-4 py-3 text-slate-950">
                      {payment.paymentDate ? formatDate(payment.paymentDate) : '—'}
                    </td>
                    <td className="px-4 py-3 font-medium text-slate-950">
                      ₹{Number(payment.amount).toLocaleString('en-IN', {
                        minimumFractionDigits: 0,
                        maximumFractionDigits: 2,
                      })}
                    </td>
                    <td className="px-4 py-3">
                      <span className={`inline-block rounded-full px-3 py-1 text-xs font-medium ${getStatusBadgeClass(payment.paymentStatus)}`}>
                        {payment.paymentStatus}
                      </span>
                      {payment.paymentStatus === 'PENDING' && payment.failedAttemptCount > 0 && (
                        <p className="mt-1 text-xs text-rose-600">
                          {payment.failedAttemptCount} failed {payment.failedAttemptCount === 1 ? 'attempt' : 'attempts'}
                        </p>
                      )}
                    </td>
                    <td className="px-4 py-3 text-slate-950">{payment.paymentMethod || '—'}</td>
                    <td className="px-4 py-3 font-mono text-xs text-slate-600">
                      {payment.transactionId || '—'}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </CardContent>
    </Card>
  )
}

export default PaymentHistoryTable
