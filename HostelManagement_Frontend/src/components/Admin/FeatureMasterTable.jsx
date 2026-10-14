import { useState } from 'react'
import { Badge, Button } from '../ui'

/**
 * Feature Master Table Component
 * Displays list of features with action buttons for CRUD operations
 */
const FeatureMasterTable = ({
  features = [],
  loading = false,
  onEdit,
  onDelete,
  onActivate,
  onDeactivate,
  onToggleStatus,
  pagination,
  onPageChange
}) => {
  const [expandedActions, setExpandedActions] = useState(null)

  const handleActionClick = (featureId) => {
    setExpandedActions(expandedActions === featureId ? null : featureId)
  }

  const getStatusBadge = (isActive) => {
    return (
      <Badge variant={isActive ? 'success' : 'danger'}>
        {isActive ? 'Active' : 'Inactive'}
      </Badge>
    )
  }

  const getValueTypeColor = (valueType) => {
    return valueType === 'LIMIT' ? 'bg-blue-100 text-blue-800' : 'bg-purple-100 text-purple-800'
  }

  const formatDate = (dateString) => {
    return new Date(dateString).toLocaleDateString('en-US', {
      year: 'numeric',
      month: 'short',
      day: 'numeric'
    })
  }

  if (loading) {
    return (
      <div className="rounded-lg border border-slate-200 bg-white p-8 text-center">
        <div className="inline-block h-8 w-8 animate-spin rounded-full border-4 border-slate-300 border-t-slate-900"></div>
        <p className="mt-4 text-sm text-slate-600">Loading features...</p>
      </div>
    )
  }

  if (features.length === 0) {
    return (
      <div className="rounded-lg border border-slate-200 bg-white p-8 text-center">
        <p className="text-sm text-slate-600">No features found</p>
      </div>
    )
  }

  return (
    <div className="overflow-hidden rounded-lg border border-slate-200 bg-white">
      {/* Desktop Table View */}
      <div className="hidden lg:block overflow-x-auto">
        <table className="w-full">
          <thead>
            <tr className="border-b border-slate-200 bg-slate-50">
              <th className="px-6 py-3 text-left text-xs font-semibold text-slate-700">Code</th>
              <th className="px-6 py-3 text-left text-xs font-semibold text-slate-700">Name</th>
              <th className="px-6 py-3 text-left text-xs font-semibold text-slate-700">Type</th>
              <th className="px-6 py-3 text-left text-xs font-semibold text-slate-700">Status</th>
              <th className="px-6 py-3 text-left text-xs font-semibold text-slate-700">Created</th>
              <th className="px-6 py-3 text-center text-xs font-semibold text-slate-700">Actions</th>
            </tr>
          </thead>
          <tbody>
            {features.map((feature) => (
              <tr key={feature.featureMasterId} className="border-b border-slate-200 hover:bg-slate-50 transition-colors">
                <td className="px-6 py-4">
                  <code className="rounded bg-slate-100 px-2 py-1 text-xs font-mono text-slate-900">
                    {feature.featureCode}
                  </code>
                </td>
                <td className="px-6 py-4">
                  <div>
                    <p className="text-sm font-medium text-slate-900">{feature.featureName}</p>
                    {feature.featureDescription && (
                      <p className="text-xs text-slate-600 truncate max-w-xs">{feature.featureDescription}</p>
                    )}
                  </div>
                </td>
                <td className="px-6 py-4">
                  <span className={`inline-block rounded px-2 py-1 text-xs font-medium ${getValueTypeColor(feature.valueType)}`}>
                    {feature.valueType}
                  </span>
                </td>
                <td className="px-6 py-4">
                  {getStatusBadge(feature.isActive)}
                </td>
                <td className="px-6 py-4 text-sm text-slate-600">
                  {formatDate(feature.createdAt)}
                </td>
                <td className="px-6 py-4">
                  <div className="flex items-center justify-center gap-2">
                    <button
                      onClick={() => onEdit(feature)}
                      className="p-2 hover:bg-blue-50 text-blue-600 rounded transition text-lg"
                      title="Edit feature"
                    >
                      ✏️
                    </button>
                    <button
                      onClick={() => feature.isActive ? onDeactivate(feature.featureMasterId) : onActivate(feature.featureMasterId)}
                      className={`p-2 rounded transition text-lg ${feature.isActive ? 'hover:bg-red-50 text-red-600' : 'hover:bg-green-50 text-green-600'}`}
                      title={feature.isActive ? 'Deactivate feature' : 'Activate feature'}
                    >
                      {feature.isActive ? '❌' : '✅'}
                    </button>
                    <button
                      onClick={() => onDelete(feature.featureMasterId, feature.featureCode)}
                      className="p-2 hover:bg-red-50 text-red-600 rounded transition text-lg"
                      title="Delete feature"
                    >
                      🗑️
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {/* Mobile Card View */}
      <div className="lg:hidden space-y-4 p-4">
        {features.map((feature) => (
          <div key={feature.featureMasterId} className="rounded-lg border border-slate-200 p-4">
            <div className="mb-3 flex items-start justify-between">
              <div className="flex-1">
                <p className="font-semibold text-slate-900">{feature.featureName}</p>
                <code className="text-xs text-slate-600 font-mono">{feature.featureCode}</code>
              </div>
              {getStatusBadge(feature.isActive)}
            </div>

            {feature.featureDescription && (
              <p className="mb-3 text-sm text-slate-600">{feature.featureDescription}</p>
            )}

            <div className="mb-3 flex items-center gap-2">
              <span className={`inline-block rounded px-2 py-1 text-xs font-medium ${getValueTypeColor(feature.valueType)}`}>
                {feature.valueType}
              </span>
              <span className="text-xs text-slate-500">{formatDate(feature.createdAt)}</span>
            </div>

            <div className="flex gap-2">
              <Button
                variant="secondary"
                size="small"
                label="Edit"
                onClick={() => onEdit(feature)}
                className="flex-1"
              />
              <Button
                variant={feature.isActive ? 'error' : 'success'}
                size="small"
                label={feature.isActive ? 'Deactivate' : 'Activate'}
                onClick={() => feature.isActive ? onDeactivate(feature.featureMasterId) : onActivate(feature.featureMasterId)}
                className="flex-1"
              />
              <Button
                variant="error"
                size="small"
                label="Delete"
                onClick={() => onDelete(feature.featureMasterId, feature.featureCode)}
                className="flex-1"
              />
            </div>
          </div>
        ))}
      </div>

      {/* Pagination */}
      {pagination && pagination.totalPages > 1 && (
        <div className="border-t border-slate-200 bg-slate-50 px-6 py-4">
          <div className="flex flex-col items-center justify-between gap-4 sm:flex-row">
            <p className="text-sm text-slate-600">
              Page {pagination.currentPage + 1} of {pagination.totalPages} ({pagination.totalElements} total)
            </p>
            <div className="flex gap-2">
              <Button
                variant="secondary"
                size="small"
                label="Previous"
                onClick={() => onPageChange(pagination.currentPage - 1)}
                disabled={!pagination.hasPreviousPage}
              />
              <Button
                variant="secondary"
                size="small"
                label="Next"
                onClick={() => onPageChange(pagination.currentPage + 1)}
                disabled={!pagination.hasNextPage}
              />
            </div>
          </div>
        </div>
      )}
    </div>
  )
}

export default FeatureMasterTable
