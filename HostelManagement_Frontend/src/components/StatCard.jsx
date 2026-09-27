import React from 'react'

const StatCard = ({ title, value, description, icon, trend }) => {
  const trendIcon = trend === 'up' ? '↑' : trend === 'down' ? '↓' : '→'
  const trendColor = trend === 'up' ? 'text-green-600' : trend === 'down' ? 'text-red-600' : 'text-slate-600'

  return (
    <div className="rounded-lg border border-slate-200 bg-white p-6 shadow-sm hover:shadow-md transition-shadow">
      <div className="flex items-start justify-between">
        <div className="flex-1">
          <p className="text-sm font-medium text-slate-600 uppercase tracking-wider">{title}</p>
          <p className="mt-2 text-3xl font-bold text-slate-900">{value}</p>
          {description && (
            <p className="mt-1 text-sm text-slate-500">{description}</p>
          )}
          {trend && (
            <p className={`mt-2 inline-flex items-center gap-1 text-xs font-medium ${trendColor}`}>
              <span>{trendIcon}</span>
              <span>{trend}</span>
            </p>
          )}
        </div>
        {icon && (
          <div className="text-3xl ml-4">
            {icon}
          </div>
        )}
      </div>
    </div>
  )
}

export default StatCard
