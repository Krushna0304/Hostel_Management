import { useState } from 'react'
import { PageHeader, Button, Alert, EmptyState, SelectField, InputField } from '../../components/ui'
import adminReportService from '../../services/adminReportService'
import './Reports.css'

const AdminReports = () => {
  const [reportType, setReportType] = useState('revenue')
  const [dateFrom, setDateFrom] = useState('')
  const [dateTo, setDateTo] = useState('')
  const [filters, setFilters] = useState({
    ownerId: '',
    status: '',
    mode: '',
    groupBy: 'MONTHLY'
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
            ownerId: filters.ownerId || undefined
          })
          break
        case 'payment':
          response = await adminReportService.getPaymentReport({
            ...params,
            status: filters.status || undefined,
            mode: filters.mode || undefined
          })
          break
        case 'collection':
          response = await adminReportService.getCollectionReport({
            ...params,
            ownerId: filters.ownerId || undefined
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
        includeCharts: false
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

  const formatCurrency = (value) => {
    if (!value) return '₹0.00'
    return new Intl.NumberFormat('en-IN', {
      style: 'currency',
      currency: 'INR',
      minimumFractionDigits: 2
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
        <div className="reports-summary-cards">
          <div className="report-summary-card">
            <div className="card-value">{formatCurrency(reportData.summary?.totalRevenue)}</div>
            <div className="card-label">Total Revenue</div>
          </div>
          <div className="report-summary-card">
            <div className="card-value">{formatCurrency(reportData.summary?.totalCollected)}</div>
            <div className="card-label">Collected</div>
          </div>
          <div className="report-summary-card">
            <div className="card-value">{formatCurrency(reportData.summary?.totalPending)}</div>
            <div className="card-label">Pending</div>
          </div>
          <div className="report-summary-card">
            <div className="card-value">{formatRate(reportData.summary?.collectionRate)}</div>
            <div className="card-label">Collection Rate</div>
          </div>
        </div>

        {reportData.data && reportData.data.length > 0 && (
          <table className="reports-table">
            <thead>
              <tr>
                <th>Period</th>
                <th>Total Revenue</th>
                <th>Collected</th>
                <th>Pending</th>
                <th>Transactions</th>
                <th>Avg Value</th>
              </tr>
            </thead>
            <tbody>
              {reportData.data.map((row, idx) => (
                <tr key={idx}>
                  <td>{row.period}</td>
                  <td>{formatCurrency(row.totalRevenue)}</td>
                  <td>{formatCurrency(row.collectedRevenue)}</td>
                  <td>{formatCurrency(row.pendingRevenue)}</td>
                  <td>{row.transactionCount}</td>
                  <td>{formatCurrency(row.avgTransactionValue)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </>
    )
  }

  const renderPaymentReport = () => {
    if (!reportData) return null

    return (
      <>
        <div className="reports-summary-cards">
          <div className="report-summary-card">
            <div className="card-value">{reportData.summary?.totalPayments}</div>
            <div className="card-label">Total Payments</div>
          </div>
          <div className="report-summary-card">
            <div className="card-value">{reportData.summary?.completedPayments}</div>
            <div className="card-label">Completed</div>
          </div>
          <div className="report-summary-card">
            <div className="card-value">{reportData.summary?.failedPayments}</div>
            <div className="card-label">Failed</div>
          </div>
          <div className="report-summary-card">
            <div className="card-value">{formatRate(reportData.summary?.successRate)}</div>
            <div className="card-label">Success Rate</div>
          </div>
        </div>

        {reportData.modeBreakdown && (
          <table className="reports-table">
            <thead>
              <tr>
                <th>Payment Mode</th>
                <th>Count</th>
                <th>Amount</th>
                <th>Success Rate</th>
              </tr>
            </thead>
            <tbody>
              {Object.entries(reportData.modeBreakdown).map(([mode, data]) => (
                <tr key={mode}>
                  <td>{mode}</td>
                  <td>{data.count}</td>
                  <td>{formatCurrency(data.amount)}</td>
                  <td>{formatRate(data.successRate)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </>
    )
  }

  const renderCollectionReport = () => {
    if (!reportData) return null

    return (
      <>
        <div className="reports-summary-cards">
          <div className="report-summary-card">
            <div className="card-value">{formatCurrency(reportData.summary?.totalDue)}</div>
            <div className="card-label">Total Due</div>
          </div>
          <div className="report-summary-card">
            <div className="card-value">{formatCurrency(reportData.summary?.collected)}</div>
            <div className="card-label">Collected</div>
          </div>
          <div className="report-summary-card">
            <div className="card-value">{formatCurrency(reportData.summary?.pending)}</div>
            <div className="card-label">Pending</div>
          </div>
          <div className="report-summary-card">
            <div className="card-value">{formatRate(reportData.summary?.collectionRate)}</div>
            <div className="card-label">Collection Rate</div>
          </div>
        </div>

        {reportData.byOwner && reportData.byOwner.length > 0 && (
          <table className="reports-table">
            <thead>
              <tr>
                <th>Owner</th>
                <th>Total Due</th>
                <th>Collected</th>
                <th>Pending</th>
                <th>Collection Rate</th>
              </tr>
            </thead>
            <tbody>
              {reportData.byOwner.map((row, idx) => (
                <tr key={idx}>
                  <td>{row.ownerName}</td>
                  <td>{formatCurrency(row.totalDue)}</td>
                  <td>{formatCurrency(row.collected)}</td>
                  <td>{formatCurrency(row.pending)}</td>
                  <td>{formatRate(row.collectionRate)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </>
    )
  }

  const renderUserReport = () => {
    if (!reportData) return null

    return (
      <>
        <div className="reports-summary-cards">
          <div className="report-summary-card">
            <div className="card-value">{reportData.summary?.totalUsers}</div>
            <div className="card-label">Total Users</div>
          </div>
          <div className="report-summary-card">
            <div className="card-value">{reportData.summary?.owners}</div>
            <div className="card-label">Owners</div>
          </div>
          <div className="report-summary-card">
            <div className="card-value">{reportData.summary?.tenants}</div>
            <div className="card-label">Tenants</div>
          </div>
          <div className="report-summary-card">
            <div className="card-value">{formatRate(reportData.summary?.activeRate)}</div>
            <div className="card-label">Active Rate</div>
          </div>
        </div>

        {reportData.monthlyGrowth && reportData.monthlyGrowth.length > 0 && (
          <table className="reports-table">
            <thead>
              <tr>
                <th>Month</th>
                <th>Owners</th>
                <th>Tenants</th>
                <th>Admins</th>
              </tr>
            </thead>
            <tbody>
              {reportData.monthlyGrowth.map((row, idx) => (
                <tr key={idx}>
                  <td>{row.month}</td>
                  <td>{row.owners}</td>
                  <td>{row.tenants}</td>
                  <td>{row.admins}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </>
    )
  }

  const renderSettlementReport = () => {
    if (!reportData) return null

    return (
      <div className="reports-summary-cards">
        <div className="report-summary-card">
          <div className="card-value">{reportData.summary?.totalSettlements}</div>
          <div className="card-label">Total</div>
        </div>
        <div className="report-summary-card">
          <div className="card-value">{reportData.summary?.pendingSettlements}</div>
          <div className="card-label">Pending</div>
        </div>
        <div className="report-summary-card">
          <div className="card-value">{reportData.summary?.completedSettlements}</div>
          <div className="card-label">Completed</div>
        </div>
        <div className="report-summary-card">
          <div className="card-value">{reportData.summary?.avgResolutionDays?.toFixed(1)}</div>
          <div className="card-label">Avg Days to Resolve</div>
        </div>
      </div>
    )
  }

  const renderAgreementReport = () => {
    if (!reportData) return null

    return (
      <div className="reports-summary-cards">
        <div className="report-summary-card">
          <div className="card-value">{reportData.summary?.totalAgreements}</div>
          <div className="card-label">Total</div>
        </div>
        <div className="report-summary-card">
          <div className="card-value">{reportData.summary?.activeAgreements}</div>
          <div className="card-label">Active</div>
        </div>
        <div className="report-summary-card">
          <div className="card-value">{reportData.summary?.settledAgreements}</div>
          <div className="card-label">Settled</div>
        </div>
        <div className="report-summary-card">
          <div className="card-value">{formatCurrency(reportData.summary?.avgAgreementValue)}</div>
          <div className="card-label">Avg Value</div>
        </div>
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
        title="Reports"
        subtitle="Generate and export platform reports"
      />

      <div className="reports-filter-panel">
        <div className="reports-filter-row">
          <div className="filter-group">
            <SelectField
              label="Report Type"
              value={reportType}
              onChange={(e) => {
                setReportType(e.target.value)
                setReportData(null)
              }}
              options={reportTypeOptions}
            />
          </div>
          <div className="filter-group">
            <InputField
              label="Date From"
              type="date"
              value={dateFrom}
              onChange={(e) => setDateFrom(e.target.value)}
            />
          </div>
          <div className="filter-group">
            <InputField
              label="Date To"
              type="date"
              value={dateTo}
              onChange={(e) => setDateTo(e.target.value)}
            />
          </div>
        </div>

        <div className="reports-filter-row">
          {(reportType === 'revenue' || reportType === 'collection') && (
            <div className="filter-group">
              <InputField
                label="Owner ID (Optional)"
                type="text"
                value={filters.ownerId}
                onChange={(e) => setFilters({ ...filters, ownerId: e.target.value })}
                placeholder="UUID"
              />
            </div>
          )}

          {reportType === 'revenue' && (
            <div className="filter-group">
              <SelectField
                label="Group By"
                value={filters.groupBy}
                onChange={(e) => setFilters({ ...filters, groupBy: e.target.value })}
                options={groupByOptions}
              />
            </div>
          )}

          {reportType === 'payment' && (
            <>
              <div className="filter-group">
                <SelectField
                  label="Status"
                  value={filters.status}
                  onChange={(e) => setFilters({ ...filters, status: e.target.value })}
                  options={statusOptions}
                />
              </div>
              <div className="filter-group">
                <SelectField
                  label="Mode"
                  value={filters.mode}
                  onChange={(e) => setFilters({ ...filters, mode: e.target.value })}
                  options={modeOptions}
                />
              </div>
            </>
          )}
        </div>

        <div className="reports-buttons">
          <Button
            label={loading ? 'Generating...' : 'Generate Report'}
            onClick={handleGenerateReport}
            disabled={loading || !dateFrom || !dateTo}
          />
          <Button
            label={exportLoading ? 'Exporting...' : 'Export'}
            onClick={handleExport}
            disabled={exportLoading || !dateFrom || !dateTo}
            variant="secondary"
          />
        </div>
      </div>

      {error && <Alert tone="error">{error}</Alert>}

      {loading && (
        <div className="reports-results">
          <div className="text-center text-slate-500">Loading report data...</div>
        </div>
      )}

      {!loading && !reportData && !error && (
        <EmptyState
          title="No Report Generated"
          description="Select a report type and date range, then click Generate Report"
        />
      )}

      {!loading && reportData && (
        <div className="reports-results">
          {renderReportData()}
        </div>
      )}
    </div>
  )
}

export default AdminReports
