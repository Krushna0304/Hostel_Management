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
    <div className="bg-white border border-slate-200 rounded-2xl p-3 shadow-lg">
      <p className="font-semibold text-slate-900 mb-2">{label}</p>
      {payload.map((entry, idx) => (
        <div key={idx} className="flex items-center gap-2 text-sm">
          <span style={{ color: entry.color }}>●</span>
          <span className="text-slate-600">{entry.name}:</span>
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

  const handleClearFilters = () => {
    const dates = getPresetDates('last30')
    setFilters({
      ...dates,
      groupBy: 'DAILY',
      comparisonType: 'PREVIOUS_PERIOD',
      metric: 'net',
    })
    setActiveRange('last30')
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
    `px-3 py-1.5 rounded-2xl text-sm font-medium transition-colors ${
      activeRange === key
        ? 'bg-sky-600 text-white'
        : 'bg-white border border-slate-200 text-slate-700 hover:bg-slate-50'
    }`

  // ── Render ─────────────────────────────────────────────────────────────────

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Analytics"
        title="Revenue & Payments"
        description="Platform subscription revenue analytics and trend charts."
      />

      {error && (
        <Alert type="error" onClose={() => setError(null)}>
          {error}
        </Alert>
      )}

      {/* Filter card */}
      <div className="rounded-3xl border border-slate-200 bg-white p-4 shadow-sm">
        {/* Preset buttons row */}
        <div className="flex flex-wrap items-center gap-2">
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
        </div>

        {/* Custom date inputs — only shown when custom is active */}
        {activeRange === 'custom' && (
          <div className="mt-3 flex flex-wrap items-center gap-3">
            <div className="flex items-center gap-2">
              <label className="text-sm text-slate-600 whitespace-nowrap">From</label>
              <input
                type="date"
                value={filters.dateFrom}
                onChange={(e) =>
                  setFilters((prev) => ({ ...prev, dateFrom: e.target.value }))
                }
                className="rounded-2xl border border-slate-200 px-3 py-1.5 text-sm text-slate-800 focus:border-sky-400 focus:outline-none focus:ring-4 focus:ring-sky-100"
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
                className="rounded-2xl border border-slate-200 px-3 py-1.5 text-sm text-slate-800 focus:border-sky-400 focus:outline-none focus:ring-4 focus:ring-sky-100"
              />
            </div>
          </div>
        )}

        {/* SelectField grid */}
        <div className="mt-3 grid gap-3 md:grid-cols-2 xl:grid-cols-3">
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

        {/* Footer row */}
        <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3">
          <p className="text-xs text-slate-500">
            Select a date range and grouping to explore revenue trends and period-over-period comparisons.
          </p>
          <Button label="Clear filters" size="sm" variant="ghost" onClick={handleClearFilters} />
        </div>
      </div>

      {/* KPI Cards */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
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
      <div className="rounded-3xl border border-slate-200 bg-white shadow-sm">
        <div className="border-b border-slate-200 px-5 py-4">
          <p className="font-semibold text-slate-950">Revenue Trend</p>
          {data?.currentPeriod?.label && (
            <p className="text-sm text-slate-500">
              {data.currentPeriod.label}
              {data?.comparisonPeriod?.label ? ` vs ${data.comparisonPeriod.label}` : ''}
            </p>
          )}
        </div>
        <div className="p-5">
          {loading ? (
            <Skeleton className="h-80 w-full" />
          ) : error ? (
            <div className="space-y-3">
              <Alert type="error">{error}</Alert>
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
            <div className="mt-4 rounded-2xl border border-slate-200 bg-slate-50 p-4 text-sm text-slate-700">
              <span className="font-semibold">Best performing period:</span>{' '}
              {data.kpi.bestPeriodLabel} with {formatINR(data.kpi.bestPeriodAmount)}
            </div>
          )}
        </div>
      </div>
    </div>
  )
}
