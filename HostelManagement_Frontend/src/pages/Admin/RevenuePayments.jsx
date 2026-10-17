import { useEffect, useMemo, useState } from 'react'
import {
  LineChart,
  Line,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  Legend,
  ResponsiveContainer,
} from 'recharts'
import {
  Alert,
  Button,
  Card,
  CardContent,
  CardHeader,
  EmptyState,
  PageHeader,
  SelectField,
  Skeleton,
  StatCard,
} from '../../components/ui'
import adminRevenueTrendService from '../../services/adminRevenueTrendService'

// ─── helpers ─────────────────────────────────────────────────────────────────

const toISODate = (d) => d.toISOString().split('T')[0]

const formatINR = (value) =>
  new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 0,
  }).format(value ?? 0)

const yAxisFormatter = (value) =>
  new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    notation: 'compact',
    maximumFractionDigits: 1,
  }).format(value)

// ─── Custom Tooltip ───────────────────────────────────────────────────────────

const CustomTooltip = ({ active, payload, label }) => {
  if (!active || !payload || !payload.length) return null
  return (
    <div className="bg-white border border-gray-200 rounded-lg p-3 shadow-lg">
      <p className="font-semibold text-gray-800 mb-2">{label}</p>
      {payload.map((entry, idx) => (
        <div key={idx} className="flex items-center gap-2 text-sm">
          <span style={{ color: entry.color }}>●</span>
          <span className="text-gray-600">{entry.name}:</span>
          <span className="font-medium">{formatINR(entry.value)}</span>
        </div>
      ))}
    </div>
  )
}

// ─── Preset range helpers ─────────────────────────────────────────────────────

function getPresetDates(preset) {
  const today = new Date()
  today.setHours(0, 0, 0, 0)

  switch (preset) {
    case 'last7': {
      const from = new Date(today)
      from.setDate(today.getDate() - 7)
      return { dateFrom: toISODate(from), dateTo: toISODate(today) }
    }
    case 'last30': {
      const from = new Date(today)
      from.setDate(today.getDate() - 30)
      return { dateFrom: toISODate(from), dateTo: toISODate(today) }
    }
    case 'thisMonth': {
      const from = new Date(today.getFullYear(), today.getMonth(), 1)
      return { dateFrom: toISODate(from), dateTo: toISODate(today) }
    }
    case 'last90': {
      const from = new Date(today)
      from.setDate(today.getDate() - 90)
      return { dateFrom: toISODate(from), dateTo: toISODate(today) }
    }
    case 'thisYear': {
      const from = new Date(today.getFullYear(), 0, 1)
      return { dateFrom: toISODate(from), dateTo: toISODate(today) }
    }
    default:
      return null
  }
}

// ─── Main Page ────────────────────────────────────────────────────────────────

export default function RevenuePayments() {
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const defaultFrom = new Date(today)
  defaultFrom.setDate(today.getDate() - 30)

  const [filters, setFilters] = useState({
    dateFrom: toISODate(defaultFrom),
    dateTo: toISODate(today),
    groupBy: 'DAILY',
    comparisonType: 'PREVIOUS_PERIOD',
    metric: 'net',
  })
  const [activeRange, setActiveRange] = useState('last30')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const [data, setData] = useState(null)
  // Counter to allow retrying after an error without changing filters
  const [retryCount, setRetryCount] = useState(0)

  // ── API fetch ──────────────────────────────────────────────────────────────

  useEffect(() => {
    const fetchData = async () => {
      setLoading(true)
      setError(null)
      try {
        const result = await adminRevenueTrendService.getTrend({
          dateFrom: filters.dateFrom,
          dateTo: filters.dateTo,
          groupBy: filters.groupBy,
          comparisonType: filters.comparisonType,
        })
        if (result.success) {
          setData(result.data)
        } else {
          setError(result.message || 'Failed to load revenue data')
        }
      } catch (err) {
        setError('Failed to load revenue data. Please try again.')
      } finally {
        setLoading(false)
      }
    }
    fetchData()
  }, [filters.dateFrom, filters.dateTo, filters.groupBy, filters.comparisonType, retryCount])

  // ── Derived chart data ─────────────────────────────────────────────────────

  const chartData = useMemo(() => {
    if (!data) return []
    const current = data.currentSeries || []
    const comparison = data.comparisonSeries || []
    return current.map((pt, i) => ({
      ...pt,
      compNet: comparison[i]?.net ?? null,
      compGross: comparison[i]?.gross ?? null,
    }))
  }, [data])

  const hasComparison =
    chartData.some((pt) => pt.compNet != null || pt.compGross != null) &&
    filters.comparisonType !== 'NONE'

  // ── Filter helpers ─────────────────────────────────────────────────────────

  const applyPreset = (preset) => {
    if (preset === 'custom') {
      setActiveRange('custom')
      return
    }
    const dates = getPresetDates(preset)
    if (dates) {
      setFilters((prev) => ({ ...prev, ...dates }))
      setActiveRange(preset)
    }
  }

  const updateFilter = (key) => (e) => {
    setFilters((prev) => ({ ...prev, [key]: e.target.value }))
  }

  // ── Growth color ───────────────────────────────────────────────────────────

  const growthPct = data?.kpi?.growthPct
  const growthValue =
    growthPct != null ? `${growthPct}%` : '--'
  const growthMeta =
    data?.kpi?.absoluteChange != null ? (
      <span
        className={data.kpi.absoluteChange >= 0 ? 'text-green-600' : 'text-red-600'}
      >
        {data.kpi.absoluteChange >= 0 ? '+' : ''}
        {formatINR(data.kpi.absoluteChange)}
      </span>
    ) : null

  // ── Preset button classes ──────────────────────────────────────────────────

  const presetBtnCls = (key) =>
    `px-3 py-1.5 rounded-lg text-sm font-medium transition-colors ${
      activeRange === key
        ? 'bg-blue-600 text-white'
        : 'bg-white border border-slate-200 text-slate-700 hover:bg-slate-50'
    }`

  // ── Render ─────────────────────────────────────────────────────────────────

  return (
    <div className="p-6 space-y-6">
      <PageHeader
        title="Revenue & Payments"
        subtitle="Platform subscription revenue analytics"
      />

      {/* Preset range buttons */}
      <div className="flex flex-wrap items-center gap-2 rounded-2xl border border-slate-200 bg-white p-4">
        <span className="text-sm font-medium text-slate-600 mr-1">Date range:</span>
        {[
          { key: 'last7', label: 'Last 7 Days' },
          { key: 'last30', label: 'Last 30 Days' },
          { key: 'thisMonth', label: 'This Month' },
          { key: 'last90', label: 'Last 90 Days' },
          { key: 'thisYear', label: 'This Year' },
          { key: 'custom', label: 'Custom' },
        ].map(({ key, label }) => (
          <button key={key} className={presetBtnCls(key)} onClick={() => applyPreset(key)}>
            {label}
          </button>
        ))}

        {/* Custom date inputs — only shown when custom is active */}
        {activeRange === 'custom' && (
          <div className="flex flex-wrap items-center gap-3 mt-2 w-full">
            <div className="flex items-center gap-2">
              <label className="text-sm text-slate-600 whitespace-nowrap">From</label>
              <input
                type="date"
                value={filters.dateFrom}
                onChange={(e) =>
                  setFilters((prev) => ({ ...prev, dateFrom: e.target.value }))
                }
                className="rounded-lg border border-slate-200 px-3 py-1.5 text-sm text-slate-800 focus:border-blue-500 focus:outline-none focus:ring-2 focus:ring-blue-100"
              />
            </div>
            <div className="flex items-center gap-2">
              <label className="text-sm text-slate-600 whitespace-nowrap">To</label>
              <input
                type="date"
                value={filters.dateTo}
                onChange={(e) =>
                  setFilters((prev) => ({ ...prev, dateTo: e.target.value }))
                }
                className="rounded-lg border border-slate-200 px-3 py-1.5 text-sm text-slate-800 focus:border-blue-500 focus:outline-none focus:ring-2 focus:ring-blue-100"
              />
            </div>
          </div>
        )}
      </div>

      {/* Selector controls */}
      <div className="grid gap-3 sm:grid-cols-3 rounded-2xl border border-slate-200 bg-white p-4">
        <SelectField
          label="Grouping"
          value={filters.groupBy}
          onChange={updateFilter('groupBy')}
          options={[
            { value: 'DAILY', label: 'Daily' },
            { value: 'WEEKLY', label: 'Weekly' },
            { value: 'MONTHLY', label: 'Monthly' },
          ]}
        />
        <SelectField
          label="Comparison"
          value={filters.comparisonType}
          onChange={updateFilter('comparisonType')}
          options={[
            { value: 'PREVIOUS_PERIOD', label: 'Previous Period' },
            { value: 'SAME_PERIOD_LAST_YEAR', label: 'Same Period Last Year' },
            { value: 'NONE', label: 'No Comparison' },
          ]}
        />
        <SelectField
          label="Chart Metric"
          value={filters.metric}
          onChange={updateFilter('metric')}
          options={[
            { value: 'net', label: 'Net Revenue' },
            { value: 'gross', label: 'Gross Revenue' },
            { value: 'both', label: 'Both' },
          ]}
        />
      </div>

      {/* Top-level error (outside chart) */}
      {error && !loading && (
        <Alert type="error" message={error}>
          <div className="mt-2">
            <Button
              label="Retry"
              size="sm"
              variant="secondary"
              onClick={() => {
                setError(null)
                setRetryCount((c) => c + 1)
              }}
            />
          </div>
        </Alert>
      )}

      {/* KPI Cards */}
      <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-5 gap-4">
        {loading ? (
          Array.from({ length: 5 }).map((_, i) => (
            <Skeleton key={i} className="h-28 rounded-3xl" />
          ))
        ) : (
          <>
            <StatCard
              label="Gross Collections"
              value={formatINR(data?.kpi?.totalGross)}
            />
            <StatCard
              label="Total Refunds"
              value={formatINR(data?.kpi?.totalRefunds)}
            />
            <StatCard
              label="Net Collections"
              value={formatINR(data?.kpi?.totalNet)}
            />
            <StatCard
              label="Growth"
              value={
                <span
                  className={
                    growthPct != null
                      ? growthPct >= 0
                        ? 'text-green-600'
                        : 'text-red-600'
                      : undefined
                  }
                >
                  {growthValue}
                </span>
              }
              meta={growthMeta}
            />
            <StatCard
              label="Transactions"
              value={data?.kpi?.txCount ?? '--'}
            />
          </>
        )}
      </div>

      {/* Revenue Trend Chart */}
      <Card>
        <CardHeader
          title="Revenue Trend"
          description={
            data?.currentPeriod?.label
              ? `${data.currentPeriod.label}${
                  data?.comparisonPeriod?.label
                    ? ` vs ${data.comparisonPeriod.label}`
                    : ''
                }`
              : undefined
          }
        />
        <CardContent>
          {loading ? (
            <Skeleton className="h-80 w-full" />
          ) : error ? (
            <Alert type="error" message={error} />
          ) : !data || !data.currentSeries?.length ? (
            <EmptyState
              title="No revenue data"
              description="No revenue data for the selected period."
            />
          ) : (
            <ResponsiveContainer width="100%" height={320}>
              <LineChart
                data={chartData}
                margin={{ top: 5, right: 20, left: 20, bottom: 5 }}
              >
                <CartesianGrid strokeDasharray="3 3" stroke="#f0f0f0" />
                <XAxis dataKey="label" tick={{ fontSize: 12 }} />
                <YAxis
                  tickFormatter={yAxisFormatter}
                  tick={{ fontSize: 12 }}
                  width={80}
                />
                <Tooltip content={<CustomTooltip />} />
                <Legend />

                {/* Net revenue line */}
                {(filters.metric === 'net' || filters.metric === 'both') && (
                  <Line
                    type="monotone"
                    dataKey="net"
                    stroke="#2563eb"
                    name={`Net — ${data?.currentPeriod?.label || ''}`}
                    dot={false}
                    strokeWidth={2}
                  />
                )}

                {/* Gross revenue line */}
                {(filters.metric === 'gross' || filters.metric === 'both') && (
                  <Line
                    type="monotone"
                    dataKey="gross"
                    stroke="#10b981"
                    name={`Gross — ${data?.currentPeriod?.label || ''}`}
                    dot={false}
                    strokeWidth={2}
                  />
                )}

                {/* Comparison net line (dashed) */}
                {hasComparison && (
                  <Line
                    type="monotone"
                    dataKey="compNet"
                    stroke="#94a3b8"
                    strokeDasharray="5 5"
                    name={`Net — ${data?.comparisonPeriod?.label || 'Comparison'}`}
                    dot={false}
                    strokeWidth={2}
                  />
                )}
              </LineChart>
            </ResponsiveContainer>
          )}

          {/* Best period insight */}
          {data?.kpi?.bestPeriodLabel && !loading && (
            <div className="mt-4 p-3 bg-blue-50 border border-blue-100 rounded-lg text-sm text-blue-800">
              <span className="font-semibold">Best performing period:</span>{' '}
              {data.kpi.bestPeriodLabel} with {formatINR(data.kpi.bestPeriodAmount)}
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  )
}
