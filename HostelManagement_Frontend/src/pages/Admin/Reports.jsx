import { useState } from 'react'
import { Alert, Button, EmptyState, InputField, PageHeader, SelectField, Skeleton } from '../../components/ui'
import adminReportService from '../../services/adminReportService'

function StatCard({ label, value, tone = 'slate' }) {
  const tones = { slate: 'text-slate-950', emerald: 'text-emerald-600', amber: 'text-amber-600', rose: 'text-rose-600', sky: 'text-sky-600' }
  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
      <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p>
      <p className={`mt-2 text-2xl font-bold ${tones[tone] || tones.slate}`}>{value}</p>
    </div>
  )
}

const AdminReports = () => {
  const [reportType, setReportType] = useState('revenue')
  const [dateFrom, setDateFrom] = useState('')
  const [dateTo, setDateTo] = useState('')
  const [filters, setFilters] = useState({
    ownerId: '',
    status: '',
    mode: '',
    groupBy: 'MONTHLY',
  })
  const [reportData, setReportData] = useState(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [exportLoading, setExportLoading] = useState(false)

  const reportTypeOptions = [
    { value: 'revenue', label: 'Revenue Report' },
    { value: 'payment', label: 'Payment Report' },
    { value: 'collection', label: 'Collection Report' },
    { value: 'user', label: 'User Report' },
    { value: 'settlement', label: 'Settlement Report' },
    { value: 'agreement', label: 'Agreement Report' },
  ]

  const statusOptions = [
    { value: '', label: 'All' },
    { value: 'COMPLETED', label: 'Completed' },
    { value: 'FAILED', label: 'Failed' },
    { value: 'PENDING', label: 'Pending' },
  ]

  const modeOptions = [
    { value: '', label: 'All' },
    { value: 'CASH', label: 'Cash' },
    { value: 'ONLINE', label: 'Online' },
  ]

  const groupByOptions = [
    { value: 'DAILY', label: 'Daily' },
    { value: 'WEEKLY', label: 'Weekly' },
    { value: 'MONTHLY', label: 'Monthly' },
  ]

  const handleGenerateReport = async () => {
    if (!dateFrom || !dateTo) {
      setError('Please select date range')
      return
    }

    try {
      setLoading(true)
      setError('')
      let response

      const params = { dateFrom, dateTo }

      switch (reportType) {
        case 'revenue':
          response = await adminReportService.getRevenueReport({
            ...params,
            groupBy: filters.groupBy,
            ownerId: filters.ownerId || undefined,
          })
          break
        case 'payment':
          response = await adminReportService.getPaymentReport({
            ...params,
            status: filters.status || undefined,
            mode: filters.mode || undefined,
          })
          break
        case 'collection':
          response = await adminReportService.getCollectionReport({
            ...params,
            ownerId: filters.ownerId || undefined,
          })
          break
        case 'user':
          response = await adminReportService.getUserReport(params)
          break
        case 'settlement':
          response = await adminReportService.getSettlementReport(params)
          break
        case 'agreement':
          response = await adminReportService.getAgreementReport(params)
          break
        default:
          throw new Error('Invalid report type')
      }

      setReportData(response.data?.data)
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to generate report')
      console.error('Report generation error:', err)
    } finally {
      setLoading(false)
    }
  }

  const handleExport = async () => {
    if (!dateFrom || !dateTo) {
      setError('Please select date range')
      return
    }

    try {
      setExportLoading(true)
      const response = await adminReportService.exportReport({
        reportType: reportType.toUpperCase(),
        dateFrom,
        dateTo,
        format: 'CSV',
        includeCharts: false,
      })

      if (response.data?.success) {
        alert(`Report exported successfully: ${response.data.data.fileName}`)
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to export report')
      console.error('Export error:', err)
    } finally {
      setExportLoading(false)
    }
  }

  const clearFilters = () => {
    setDateFrom('')
    setDateTo('')
    setFilters({ ownerId: '', status: '', mode: '', groupBy: 'MONTHLY' })
    setReportData(null)
  }

  const formatCurrency = (value) => {
    if (!value) return '₹0.00'
    return new Intl.NumberFormat('en-IN', {
      style: 'currency',
      currency: 'INR',
      minimumFractionDigits: 2,
    }).format(value)
  }

  const formatRate = (value) => {
    if (!value) return '0.0%'
    return `${value.toFixed(1)}%`
  }

  const renderRevenueReport = () => {
    if (!reportData) return null

    return (
      <>
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          <StatCard label="Total Revenue" value={formatCurrency(reportData.summary?.totalRevenue)} tone="slate" />
          <StatCard label="Collected" value={formatCurrency(reportData.summary?.totalCollected)} tone="emerald" />
          <StatCard label="Pending" value={formatCurrency(reportData.summary?.totalPending)} tone="amber" />
          <StatCard label="Collection Rate" value={formatRate(reportData.summary?.collectionRate)} tone="slate" />
        </div>

        {reportData.data && reportData.data.length > 0 && (
          <div className="overflow-x-auto rounded-3xl border border-slate-200 bg-white shadow-sm">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
                <tr>
                  <th className="px-5 py-4 font-semibold">Period</th>
                  <th className="px-5 py-4 font-semibold">Total Revenue</th>
                  <th className="px-5 py-4 font-semibold">Collected</th>
                  <th className="px-5 py-4 font-semibold">Pending</th>
                  <th className="px-5 py-4 font-semibold">Transactions</th>
                  <th className="px-5 py-4 font-semibold">Avg Value</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {reportData.data.map((row, idx) => (
                  <tr key={idx} className="hover:bg-slate-50/70">
                    <td className="px-5 py-4">{row.period}</td>
                    <td className="px-5 py-4">{formatCurrency(row.totalRevenue)}</td>
                    <td className="px-5 py-4">{formatCurrency(row.collectedRevenue)}</td>
                    <td className="px-5 py-4">{formatCurrency(row.pendingRevenue)}</td>
                    <td className="px-5 py-4">{row.transactionCount}</td>
                    <td className="px-5 py-4">{formatCurrency(row.avgTransactionValue)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </>
    )
  }

  const renderPaymentReport = () => {
    if (!reportData) return null

    return (
      <>
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          <StatCard label="Total Payments" value={reportData.summary?.totalPayments} tone="slate" />
          <StatCard label="Completed" value={reportData.summary?.completedPayments} tone="emerald" />
          <StatCard label="Failed" value={reportData.summary?.failedPayments} tone="rose" />
          <StatCard label="Success Rate" value={formatRate(reportData.summary?.successRate)} tone="slate" />
        </div>

        {reportData.modeBreakdown && (
          <div className="overflow-x-auto rounded-3xl border border-slate-200 bg-white shadow-sm">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
                <tr>
                  <th className="px-5 py-4 font-semibold">Payment Mode</th>
                  <th className="px-5 py-4 font-semibold">Count</th>
                  <th className="px-5 py-4 font-semibold">Amount</th>
                  <th className="px-5 py-4 font-semibold">Success Rate</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {Object.entries(reportData.modeBreakdown).map(([mode, data]) => (
                  <tr key={mode} className="hover:bg-slate-50/70">
                    <td className="px-5 py-4">{mode}</td>
                    <td className="px-5 py-4">{data.count}</td>
                    <td className="px-5 py-4">{formatCurrency(data.amount)}</td>
                    <td className="px-5 py-4">{formatRate(data.successRate)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </>
    )
  }

  const renderCollectionReport = () => {
    if (!reportData) return null

    return (
      <>
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          <StatCard label="Total Due" value={formatCurrency(reportData.summary?.totalDue)} tone="slate" />
          <StatCard label="Collected" value={formatCurrency(reportData.summary?.collected)} tone="emerald" />
          <StatCard label="Pending" value={formatCurrency(reportData.summary?.pending)} tone="amber" />
          <StatCard label="Collection Rate" value={formatRate(reportData.summary?.collectionRate)} tone="slate" />
        </div>

        {reportData.byOwner && reportData.byOwner.length > 0 && (
          <div className="overflow-x-auto rounded-3xl border border-slate-200 bg-white shadow-sm">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
                <tr>
                  <th className="px-5 py-4 font-semibold">Owner</th>
                  <th className="px-5 py-4 font-semibold">Total Due</th>
                  <th className="px-5 py-4 font-semibold">Collected</th>
                  <th className="px-5 py-4 font-semibold">Pending</th>
                  <th className="px-5 py-4 font-semibold">Collection Rate</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {reportData.byOwner.map((row, idx) => (
                  <tr key={idx} className="hover:bg-slate-50/70">
                    <td className="px-5 py-4">{row.ownerName}</td>
                    <td className="px-5 py-4">{formatCurrency(row.totalDue)}</td>
                    <td className="px-5 py-4">{formatCurrency(row.collected)}</td>
                    <td className="px-5 py-4">{formatCurrency(row.pending)}</td>
                    <td className="px-5 py-4">{formatRate(row.collectionRate)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </>
    )
  }

  const renderUserReport = () => {
    if (!reportData) return null

    return (
      <>
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          <StatCard label="Total Users" value={reportData.summary?.totalUsers} tone="slate" />
          <StatCard label="Owners" value={reportData.summary?.owners} tone="sky" />
          <StatCard label="Tenants" value={reportData.summary?.tenants} tone="emerald" />
          <StatCard label="Active Rate" value={formatRate(reportData.summary?.activeRate)} tone="slate" />
        </div>

        {reportData.monthlyGrowth && reportData.monthlyGrowth.length > 0 && (
          <div className="overflow-x-auto rounded-3xl border border-slate-200 bg-white shadow-sm">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50 text-slate-600">
                <tr>
                  <th className="px-5 py-4 font-semibold">Month</th>
                  <th className="px-5 py-4 font-semibold">Owners</th>
                  <th className="px-5 py-4 font-semibold">Tenants</th>
                  <th className="px-5 py-4 font-semibold">Admins</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {reportData.monthlyGrowth.map((row, idx) => (
                  <tr key={idx} className="hover:bg-slate-50/70">
                    <td className="px-5 py-4">{row.month}</td>
                    <td className="px-5 py-4">{row.owners}</td>
                    <td className="px-5 py-4">{row.tenants}</td>
                    <td className="px-5 py-4">{row.admins}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </>
    )
  }

  const renderSettlementReport = () => {
    if (!reportData) return null

    return (
      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard label="Total" value={reportData.summary?.totalSettlements} tone="slate" />
        <StatCard label="Pending" value={reportData.summary?.pendingSettlements} tone="amber" />
        <StatCard label="Completed" value={reportData.summary?.completedSettlements} tone="emerald" />
        <StatCard label="Avg Days to Resolve" value={reportData.summary?.avgResolutionDays?.toFixed(1)} tone="slate" />
      </div>
    )
  }

  const renderAgreementReport = () => {
    if (!reportData) return null

    return (
      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard label="Total" value={reportData.summary?.totalAgreements} tone="slate" />
        <StatCard label="Active" value={reportData.summary?.activeAgreements} tone="emerald" />
        <StatCard label="Settled" value={reportData.summary?.settledAgreements} tone="sky" />
        <StatCard label="Avg Value" value={formatCurrency(reportData.summary?.avgAgreementValue)} tone="slate" />
      </div>
    )
  }

  const renderReportData = () => {
    switch (reportType) {
      case 'revenue':
        return renderRevenueReport()
      case 'payment':
        return renderPaymentReport()
      case 'collection':
        return renderCollectionReport()
      case 'user':
        return renderUserReport()
      case 'settlement':
        return renderSettlementReport()
      case 'agreement':
        return renderAgreementReport()
      default:
        return null
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Analytics"
        title="Reports"
        description="Generate and export platform analytics reports by date range and category."
      />

      {error && <Alert type="error" onClose={() => setError('')}>{error}</Alert>}

      <div className="rounded-3xl border border-slate-200 bg-white p-4 shadow-sm">
        <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
          <SelectField
            label="Report type"
            value={reportType}
            onChange={(e) => { setReportType(e.target.value); setReportData(null) }}
            options={reportTypeOptions}
          />
          <InputField
            label="Date from"
            type="date"
            value={dateFrom}
            onChange={(e) => setDateFrom(e.target.value)}
          />
          <InputField
            label="Date to"
            type="date"
            value={dateTo}
            onChange={(e) => setDateTo(e.target.value)}
          />
          {(reportType === 'revenue' || reportType === 'collection') && (
            <InputField
              label="Owner ID (Optional)"
              type="text"
              value={filters.ownerId}
              onChange={(e) => setFilters({ ...filters, ownerId: e.target.value })}
              placeholder="UUID"
            />
          )}
          {reportType === 'revenue' && (
            <SelectField
              label="Group by"
              value={filters.groupBy}
              onChange={(e) => setFilters({ ...filters, groupBy: e.target.value })}
              options={groupByOptions}
            />
          )}
          {reportType === 'payment' && (
            <>
              <SelectField
                label="Status"
                value={filters.status}
                onChange={(e) => setFilters({ ...filters, status: e.target.value })}
                options={statusOptions}
              />
              <SelectField
                label="Mode"
                value={filters.mode}
                onChange={(e) => setFilters({ ...filters, mode: e.target.value })}
                options={modeOptions}
              />
            </>
          )}
        </div>
        <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3">
          <p className="text-xs text-slate-500">Select a report type and date range, then click Generate Report.</p>
          <div className="flex gap-2">
            <Button label="Clear" size="sm" variant="ghost" onClick={clearFilters} />
            <Button
              label={exportLoading ? 'Exporting…' : 'Export CSV'}
              size="sm"
              variant="secondary"
              onClick={handleExport}
              loading={exportLoading}
              disabled={exportLoading || !dateFrom || !dateTo}
            />
            <Button
              label={loading ? 'Generating…' : 'Generate Report'}
              size="sm"
              onClick={handleGenerateReport}
              loading={loading}
              disabled={loading || !dateFrom || !dateTo}
            />
          </div>
        </div>
      </div>

      {loading ? (
        <Skeleton className="h-64" />
      ) : reportData ? (
        <div className="space-y-4">
          {renderReportData()}
        </div>
      ) : !error ? (
        <EmptyState
          title="No report generated"
          description="Select a report type and date range, then click Generate Report."
        />
      ) : null}
    </div>
  )
}

export default AdminReports
