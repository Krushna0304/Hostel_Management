import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { PageHeader, Button, Alert, EmptyState } from '../../components/ui'
import StatCard from '../../components/StatCard'
import adminDashboardService from '../../services/adminDashboardService'
import { AreaChart, Area, XAxis, YAxis, Tooltip, ResponsiveContainer } from 'recharts'
import './Dashboard.css'

const AdminDashboard = () => {
  const navigate = useNavigate()
  const [dashboard, setDashboard] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    fetchDashboardData()
  }, [])

  const fetchDashboardData = async () => {
    try {
      setLoading(true)
      setError('')
      const response = await adminDashboardService.getDashboard()
      setDashboard(response.data)
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load dashboard')
      console.error('Dashboard error:', err)
    } finally {
      setLoading(false)
    }
  }

  if (loading) {
    return (
      <div className="space-y-6">
        <PageHeader title="Admin Dashboard" subtitle="Platform-wide metrics and analytics" />
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-4">
          {[...Array(8)].map((_, i) => (
            <div key={i} className="h-24 bg-slate-200 rounded-lg animate-pulse" />
          ))}
        </div>
      </div>
    )
  }

  if (error) {
    return (
      <div className="space-y-6">
        <PageHeader title="Admin Dashboard" subtitle="Platform-wide metrics and analytics" />
        <Alert tone="error">{error}</Alert>
        <Button label="Try Again" onClick={fetchDashboardData} />
      </div>
    )
  }

  if (!dashboard) {
    return (
      <div className="space-y-6">
        <PageHeader title="Admin Dashboard" subtitle="Platform-wide metrics and analytics" />
        <EmptyState title="No Data" description="Unable to load dashboard data" />
      </div>
    )
  }

  const metrics = dashboard.data?.metrics || {}
  const alerts = dashboard.data?.alerts || {}
  const activity = dashboard.data?.recentActivity || {}
  const charts = dashboard.data?.growthCharts || []
  const revenue = dashboard.data?.revenueChart || {}

  const formatRevenue = (value) => {
    const num = Number(value) || 0
    if (num >= 100000) {
      return `₹${(num / 100000).toFixed(1)}L`
    }
    return `₹${num.toLocaleString('en-IN')}`
  }

  return (
    <div className="space-y-8">
      {/* Header */}
      <PageHeader
        title="Admin Dashboard"
        subtitle="Platform-wide metrics and analytics"
      />

      {/* KPI Cards - First Row */}
      <section className="space-y-4">
        <h2 className="text-lg font-semibold text-slate-900">Key Performance Indicators</h2>
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-4">
          <StatCard
            title="Total Owners"
            value={metrics.totalOwners}
            description={`${metrics.activeOwners} active`}
            icon="👥"
            trend="up"
          />
          <StatCard
            title="Total Hostels"
            value={metrics.totalHostels}
            description={`${metrics.totalRooms} rooms`}
            icon="🏠"
            trend="up"
          />
          <StatCard
            title="Total Tenants"
            value={metrics.totalTenants}
            description={`${metrics.activeTenants} active`}
            icon="👤"
            trend="up"
          />
          <StatCard
            title="Active Subscriptions"
            value={metrics.activeSubscriptions}
            description={`${metrics.expiringSubscriptions} expiring soon`}
            icon="📊"
            trend={metrics.expiringSubscriptions > 0 ? 'down' : 'up'}
          />
        </div>
      </section>

      {/* KPI Cards - Second Row */}
      <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-4">
        <StatCard
          title="Occupancy Rate"
          value={`${metrics.occupancyRate?.toFixed(1)}%`}
          description={`${metrics.occupiedRooms}/${metrics.totalRooms} rooms occupied`}
          icon="📈"
          trend="up"
        />
        <StatCard
          title="Active Users"
          value={metrics.activeUsers}
          description="All roles combined"
          icon="🔐"
          trend="up"
        />
        <StatCard
          title="Monthly Revenue"
          value={formatRevenue(metrics.monthlySubscriptionRevenue)}
          description="This month"
          icon="💰"
          trend="up"
        />
        <StatCard
          title="Support Tickets"
          value={metrics.openSupportTickets}
          description="Open tickets"
          icon="🎫"
          trend={metrics.openSupportTickets > 0 ? 'down' : 'up'}
        />
      </div>

      {/* Operational Alerts */}
      {alerts.recentAlerts && alerts.recentAlerts.length > 0 && (
        <section className="space-y-4">
          <div className="flex items-center justify-between">
            <h2 className="text-lg font-semibold text-slate-900">Operational Alerts</h2>
            <span className="inline-flex items-center rounded-full bg-red-50 px-3 py-1 text-sm font-medium text-red-700">
              {alerts.recentAlerts.length} active
            </span>
          </div>
          <div className="space-y-3">
            {alerts.recentAlerts.map((alert) => (
              <div
                key={alert.id}
                className={`rounded-lg border p-4 ${
                  alert.severity === 'HIGH'
                    ? 'border-red-200 bg-red-50'
                    : alert.severity === 'MEDIUM'
                      ? 'border-yellow-200 bg-yellow-50'
                      : 'border-blue-200 bg-blue-50'
                }`}
              >
                <div className="flex items-start justify-between">
                  <div>
                    <h3 className="font-semibold text-slate-900">{alert.title}</h3>
                    <p className="mt-1 text-sm text-slate-600">{alert.message}</p>
                  </div>
                  {alert.actionUrl && (
                    <Button
                      label="View"
                      size="sm"
                      className="ml-4"
                      onClick={() => navigate(alert.actionUrl)}
                    />
                  )}
                </div>
              </div>
            ))}
          </div>
        </section>
      )}

      {/* Growth Charts */}
      {charts.length > 0 && (
        <section className="space-y-4">
          <h2 className="text-lg font-semibold text-slate-900">Growth Trends</h2>
          <div className="grid gap-6 lg:grid-cols-2">
            {charts.map((chart) => (
              <div key={chart.metric} className="rounded-lg border border-slate-200 bg-white p-6">
                <div className="flex items-start justify-between">
                  <div>
                    <h3 className="font-semibold text-slate-900">{chart.title}</h3>
                    <p className="mt-2 text-2xl font-bold text-slate-900">{chart.currentValue}</p>
                    {chart.growthPercentage !== undefined && (
                      <p className={`mt-1 text-sm ${chart.growthPercentage >= 0 ? 'text-green-600' : 'text-red-600'}`}>
                        {chart.growthPercentage >= 0 ? '↑' : '↓'} {Math.abs(chart.growthPercentage).toFixed(1)}% this month
                      </p>
                    )}
                  </div>
                </div>
                <div className="mt-4 h-24">
                  <ResponsiveContainer width="100%" height="100%">
                    <AreaChart data={chart.data} margin={{top: 4, right: 4, left: -20, bottom: 0}}>
                      <XAxis dataKey="date" hide />
                      <YAxis hide />
                      <Tooltip
                        formatter={(val) => [val, 'Cumulative']}
                        labelFormatter={(label) => label}
                      />
                      <Area
                        type="monotone"
                        dataKey="cumulative"
                        stroke="#6366f1"
                        fill="#eef2ff"
                        strokeWidth={2}
                        dot={false}
                      />
                    </AreaChart>
                  </ResponsiveContainer>
                </div>
              </div>
            ))}
          </div>
        </section>
      )}

      {/* Revenue Chart */}
      {revenue && revenue.data && (
        <section className="space-y-4">
          <h2 className="text-lg font-semibold text-slate-900">Revenue Trends</h2>
          <div className="rounded-lg border border-slate-200 bg-white p-6">
            <div className="grid gap-6 md:grid-cols-3">
              <div>
                <p className="text-sm text-slate-600">Total Revenue (7 days)</p>
                <p className="mt-2 text-3xl font-bold text-slate-900">
                  ₹{(revenue.totalRevenue / 100000)?.toFixed(1)}L
                </p>
              </div>
              <div>
                <p className="text-sm text-slate-600">Transactions</p>
                <p className="mt-2 text-3xl font-bold text-slate-900">{revenue.totalTransactions}</p>
              </div>
              <div>
                <p className="text-sm text-slate-600">Success Rate</p>
                <p className="mt-2 text-3xl font-bold text-green-600">
                  {revenue.successRate?.toFixed(1)}%
                </p>
              </div>
            </div>
            <div className="mt-6">
              <div className="space-y-2">
                {revenue.data?.map((point, idx) => (
                  <div key={idx} className="flex items-center justify-between text-sm">
                    <span className="text-slate-600">{point.period}</span>
                    <div className="flex items-center gap-4">
                      <span className="text-slate-900 font-medium">₹{(point.revenue / 1000)?.toFixed(0)}K</span>
                      <span className="text-slate-500">{point.transactionCount} txns</span>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </section>
      )}

      {/* Recent Activity */}
      {activity.activities && activity.activities.length > 0 && (
        <section className="space-y-4">
          <h2 className="text-lg font-semibold text-slate-900">Recent Activity</h2>
          <div className="rounded-lg border border-slate-200 bg-white divide-y divide-slate-200">
            {activity.activities.map((log) => (
              <div key={log.id} className="p-4">
                <div className="flex items-start justify-between">
                  <div>
                    <p className="font-semibold text-slate-900">{log.title}</p>
                    <p className="mt-1 text-sm text-slate-600">{log.description}</p>
                    <p className="mt-2 text-xs text-slate-500">
                      {new Date(log.timestamp).toLocaleString()}
                    </p>
                  </div>
                  <span className="inline-flex items-center rounded-full bg-slate-100 px-3 py-1 text-xs font-medium text-slate-700">
                    {log.type}
                  </span>
                </div>
              </div>
            ))}
          </div>
        </section>
      )}

      {/* Summary Statistics */}
      <section className="space-y-4">
        <h2 className="text-lg font-semibold text-slate-900">Alert Summary</h2>
        <div className="grid gap-4 md:grid-cols-3">
          <div className="rounded-lg border border-red-200 bg-red-50 p-4">
            <p className="text-sm text-red-600">Pending Owner Verifications</p>
            <p className="mt-2 text-2xl font-bold text-red-700">{alerts.pendingOwnerVerifications}</p>
          </div>
          <div className="rounded-lg border border-yellow-200 bg-yellow-50 p-4">
            <p className="text-sm text-yellow-600">Expiring Subscriptions</p>
            <p className="mt-2 text-2xl font-bold text-yellow-700">{alerts.expiringSubscriptionsCount}</p>
          </div>
          <div className="rounded-lg border border-orange-200 bg-orange-50 p-4">
            <p className="text-sm text-orange-600">Failed Payments (30 days)</p>
            <p className="mt-2 text-2xl font-bold text-orange-700">{alerts.failedPayments}</p>
          </div>
        </div>
      </section>

      {/* Last Updated */}
      <div className="text-xs text-slate-500 text-right">
        Last updated: {new Date(dashboard.data?.generatedAt).toLocaleString()}
      </div>
    </div>
  )
}

export default AdminDashboard
