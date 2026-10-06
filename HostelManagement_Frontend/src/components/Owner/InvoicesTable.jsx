import React, { useState } from 'react'
import { Card, CardContent, CardHeader, Skeleton, Button } from '../ui'
import { ownerSubscriptionService } from '../../services/ownerSubscriptionService'

/**
 * Invoices Table Component
 * Displays subscription invoices with download option
 */
const InvoicesTable = () => {
  const [invoices, setInvoices] = useState([])
  const [loading, setLoading] = useState(true)
  const [downloading, setDownloading] = useState(null)

  React.useEffect(() => {
    fetchInvoices()
  }, [])

  const fetchInvoices = async () => {
    try {
      setLoading(true)
      const response = await ownerSubscriptionService.getInvoices({ page: 0, size: 5 })
      if (response.success) {
        setInvoices(response.data?.invoices || [])
      }
    } catch (error) {
      console.error('Error fetching invoices:', error)
    } finally {
      setLoading(false)
    }
  }

  const handleDownloadInvoice = async (invoiceId, invoiceNumber) => {
    try {
      setDownloading(invoiceId)
      const blob = await ownerSubscriptionService.downloadInvoice(invoiceId)
      const url = window.URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = `invoice-${invoiceNumber}.pdf`
      document.body.appendChild(link)
      link.click()
      window.URL.revokeObjectURL(url)
      document.body.removeChild(link)
    } catch (error) {
      console.error('Error downloading invoice:', error)
    } finally {
      setDownloading(null)
    }
  }

  const getStatusBadgeClass = (status) => {
    switch (status) {
      case 'PAID':
        return 'bg-green-50 text-green-700'
      case 'PENDING':
        return 'bg-yellow-50 text-yellow-700'
      case 'OVERDUE':
        return 'bg-red-50 text-red-700'
      case 'GENERATED':
        return 'bg-blue-50 text-blue-700'
      case 'CANCELLED':
        return 'bg-slate-50 text-slate-700'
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
        <h3 className="text-lg font-semibold text-slate-950">Invoices</h3>
      </CardHeader>
      <CardContent>
        {loading ? (
          <Skeleton className="h-32" />
        ) : invoices.length === 0 ? (
          <p className="text-center text-slate-600">No invoices found</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b border-slate-200">
                  <th className="px-4 py-3 text-left font-medium text-slate-600">Invoice #</th>
                  <th className="px-4 py-3 text-left font-medium text-slate-600">Period</th>
                  <th className="px-4 py-3 text-left font-medium text-slate-600">Amount</th>
                  <th className="px-4 py-3 text-left font-medium text-slate-600">Status</th>
                  <th className="px-4 py-3 text-left font-medium text-slate-600">Due Date</th>
                  <th className="px-4 py-3 text-left font-medium text-slate-600">Action</th>
                </tr>
              </thead>
              <tbody>
                {invoices.map((invoice) => (
                  <tr key={invoice.invoiceId} className="border-b border-slate-100">
                    <td className="px-4 py-3 font-mono text-slate-950">{invoice.invoiceNumber}</td>
                    <td className="px-4 py-3 text-slate-950">
                      {formatDate(invoice.billingPeriodStart)} -{' '}
                      {formatDate(invoice.billingPeriodEnd)}
                    </td>
                    <td className="px-4 py-3 font-medium text-slate-950">
                      ₹{Number(invoice.totalAmount).toLocaleString('en-IN', {
                        minimumFractionDigits: 0,
                        maximumFractionDigits: 2,
                      })}
                    </td>
                    <td className="px-4 py-3">
                      <span className={`inline-block rounded-full px-3 py-1 text-xs font-medium ${getStatusBadgeClass(invoice.invoiceStatus)}`}>
                        {invoice.invoiceStatus}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-slate-950">{formatDate(invoice.dueDate)}</td>
                    <td className="px-4 py-3">
                      <Button
                        label="Download"
                        variant="secondary"
                        size="sm"
                        onClick={() => handleDownloadInvoice(invoice.invoiceId, invoice.invoiceNumber)}
                        disabled={downloading === invoice.invoiceId}
                      />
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

export default InvoicesTable
