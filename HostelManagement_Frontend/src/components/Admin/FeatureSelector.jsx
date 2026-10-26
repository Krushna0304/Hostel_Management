import { useState, useEffect } from 'react'
import { Alert } from '../ui'
import adminFeatureMasterService from '../../services/adminFeatureMasterService'

/**
 * Feature Selector Component
 * Allows selecting and configuring features from Feature Master
 * for subscription plan versions
 */
export default function FeatureSelector({
  selectedFeatures = [],
  onFeaturesChange = () => {},
  disabled = false
}) {
  const [allFeatures, setAllFeatures] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [searchTerm, setSearchTerm] = useState('')

  // Fetch all active features on mount
  useEffect(() => {
    fetchFeatures()
  }, [])

  /**
   * Fetch all active features from Feature Master
   */
  const fetchFeatures = async () => {
    try {
      setLoading(true)
      setError('')
      console.log('Fetching active features...')
      
      // Fetch with pagination - large page size to get all features
      const response = await adminFeatureMasterService.getActiveFeatures(0, 1000)
      
      console.log('Features response:', response)
      
      if (response.success) {
        const features = response.data || []
        console.log('Loaded features:', features)
        setAllFeatures(features)
      } else {
        setError(response.message || 'Failed to load features')
      }
    } catch (err) {
      console.error('Error fetching features:', err)
      const errorMsg =
        err.response?.data?.message || err.message || 'Failed to load features'
      setError(errorMsg)
    } finally {
      setLoading(false)
    }
  }

  /**
   * Check if a feature is already selected
   */
  const isFeatureSelected = (featureMasterId) => {
    return selectedFeatures.some(f => f.featureMasterId === featureMasterId)
  }

  /**
   * Get selected feature by ID
   */
  const getSelectedFeature = (featureMasterId) => {
    return selectedFeatures.find(f => f.featureMasterId === featureMasterId)
  }

  /**
   * Handle feature checkbox toggle
   */
  const handleFeatureToggle = (feature) => {
    const isSelected = isFeatureSelected(feature.featureMasterId)

    if (isSelected) {
      // Remove feature
      const updated = selectedFeatures.filter(
        f => f.featureMasterId !== feature.featureMasterId
      )
      onFeaturesChange(updated)
    } else {
      // Add feature with default configuration
      const newFeature = {
        featureMasterId: feature.featureMasterId,
        featureCode: feature.featureCode,
        featureName: feature.featureName,
        valueType: feature.valueType,
        isIncluded: true,
        limitValue: feature.valueType === 'LIMIT' ? 0 : null
      }
      onFeaturesChange([...selectedFeatures, newFeature])
    }
  }

  /**
   * Update feature configuration
   */
  const handleFeatureUpdate = (featureMasterId, field, value) => {
    const updated = selectedFeatures.map(f => {
      if (f.featureMasterId === featureMasterId) {
        return { ...f, [field]: value }
      }
      return f
    })
    onFeaturesChange(updated)
  }

  /**
   * Remove feature from selected list
   */
  const handleRemoveFeature = (featureMasterId) => {
    const updated = selectedFeatures.filter(
      f => f.featureMasterId !== featureMasterId
    )
    onFeaturesChange(updated)
  }

  /**
   * Filter features based on search term
   */
  const filteredFeatures = allFeatures.filter(f =>
    f.featureCode.toLowerCase().includes(searchTerm.toLowerCase()) ||
    f.featureName.toLowerCase().includes(searchTerm.toLowerCase())
  )

  if (loading) {
    return (
      <div className="rounded-lg border border-slate-200 bg-white p-8 text-center">
        <div className="inline-block h-8 w-8 animate-spin rounded-full border-4 border-slate-300 border-t-slate-900"></div>
        <p className="mt-4 text-sm text-slate-600">Loading features...</p>
      </div>
    )
  }

  if (allFeatures.length === 0 && !error) {
    return (
      <div className="rounded-lg border border-slate-200 bg-white p-8 text-center">
        <p className="text-sm text-slate-600">No active features available. Please create features in Feature Master first.</p>
      </div>
    )
  }

  return (
    <div className="space-y-6">
      {error && (
        <Alert tone="error" onClose={() => setError('')}>
          {error}
        </Alert>
      )}

      {/* Selected Features Table */}
      {selectedFeatures.length > 0 && (
        <div className="rounded-lg border border-slate-200 bg-white overflow-hidden">
          <div className="bg-slate-50 px-6 py-4 border-b border-slate-200">
            <h3 className="text-sm font-semibold text-slate-900">
              Selected Features ({selectedFeatures.length})
            </h3>
            <p className="mt-1 text-xs text-slate-600">
              Configure each feature for this subscription version
            </p>
          </div>

          {/* Desktop Table View */}
          <div className="hidden md:block overflow-x-auto">
            <table className="w-full">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50">
                  <th className="px-6 py-3 text-left text-xs font-semibold text-slate-700">Code</th>
                  <th className="px-6 py-3 text-left text-xs font-semibold text-slate-700">Name</th>
                  <th className="px-6 py-3 text-left text-xs font-semibold text-slate-700">Type</th>
                  <th className="px-6 py-3 text-center text-xs font-semibold text-slate-700">Included</th>
                  <th className="px-6 py-3 text-left text-xs font-semibold text-slate-700">Limit</th>
                  <th className="px-6 py-3 text-center text-xs font-semibold text-slate-700">Actions</th>
                </tr>
              </thead>
              <tbody>
                {selectedFeatures.map(feature => (
                  <tr key={feature.featureMasterId} className="border-b border-slate-200 hover:bg-slate-50">
                    <td className="px-6 py-4">
                      <code className="rounded bg-slate-100 px-2 py-1 text-xs font-mono text-slate-900">
                        {feature.featureCode}
                      </code>
                    </td>
                    <td className="px-6 py-4">
                      <p className="text-sm font-medium text-slate-900">{feature.featureName}</p>
                    </td>
                    <td className="px-6 py-4">
                      <span className={`inline-block rounded px-2 py-1 text-xs font-medium ${
                        feature.valueType === 'LIMIT'
                          ? 'bg-blue-100 text-blue-800'
                          : 'bg-purple-100 text-purple-800'
                      }`}>
                        {feature.valueType}
                      </span>
                    </td>
                    <td className="px-6 py-4 text-center">
                      <input
                        type="checkbox"
                        checked={feature.isIncluded}
                        onChange={e =>
                          handleFeatureUpdate(
                            feature.featureMasterId,
                            'isIncluded',
                            e.target.checked
                          )
                        }
                        disabled={disabled}
                        className="h-5 w-5 rounded border-slate-300 cursor-pointer"
                      />
                    </td>
                    <td className="px-6 py-4">
                      {feature.valueType === 'LIMIT' ? (
                        <input
                          type="number"
                          value={feature.limitValue || ''}
                          onChange={e =>
                            handleFeatureUpdate(
                              feature.featureMasterId,
                              'limitValue',
                              e.target.value ? Number(e.target.value) : 0
                            )
                          }
                          disabled={disabled}
                          placeholder="Enter limit"
                          className="w-full rounded border border-slate-200 px-3 py-2 text-sm focus:border-sky-300 focus:outline-none focus:ring-2 focus:ring-sky-100 disabled:bg-slate-50"
                          min="0"
                        />
                      ) : (
                        <span className="text-slate-400 text-sm">—</span>
                      )}
                    </td>
                    <td className="px-6 py-4">
                      <button
                        type="button"
                        onClick={() => handleRemoveFeature(feature.featureMasterId)}
                        disabled={disabled}
                        className="inline-block px-3 py-1 text-sm font-medium text-white bg-red-600 rounded hover:bg-red-700 transition disabled:opacity-50 disabled:cursor-not-allowed"
                      >
                        Remove
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {/* Mobile Card View */}
          <div className="md:hidden space-y-4 p-4">
            {selectedFeatures.map(feature => (
              <div key={feature.featureMasterId} className="rounded-lg border border-slate-200 p-4">
                <div className="mb-3 flex items-start justify-between">
                  <div>
                    <p className="font-semibold text-slate-900">{feature.featureName}</p>
                    <code className="text-xs text-slate-600 font-mono">{feature.featureCode}</code>
                  </div>
                  <span className={`inline-block rounded px-2 py-1 text-xs font-medium ${
                    feature.valueType === 'LIMIT'
                      ? 'bg-blue-100 text-blue-800'
                      : 'bg-purple-100 text-purple-800'
                  }`}>
                    {feature.valueType}
                  </span>
                </div>

                <div className="mb-3 space-y-3">
                  <div className="flex items-center justify-between">
                    <label className="text-sm font-medium text-slate-700">Include in version</label>
                    <input
                      type="checkbox"
                      checked={feature.isIncluded}
                      onChange={e =>
                        handleFeatureUpdate(
                          feature.featureMasterId,
                          'isIncluded',
                          e.target.checked
                        )
                      }
                      disabled={disabled}
                      className="h-5 w-5 rounded border-slate-300 cursor-pointer"
                    />
                  </div>

                  {feature.valueType === 'LIMIT' && (
                    <div>
                      <label className="text-sm font-medium text-slate-700">Limit value</label>
                      <input
                        type="number"
                        value={feature.limitValue || ''}
                        onChange={e =>
                          handleFeatureUpdate(
                            feature.featureMasterId,
                            'limitValue',
                            e.target.value ? Number(e.target.value) : 0
                          )
                        }
                        disabled={disabled}
                        placeholder="Enter limit"
                        className="mt-1 w-full rounded border border-slate-200 px-3 py-2 text-sm focus:border-sky-300 focus:outline-none focus:ring-2 focus:ring-sky-100 disabled:bg-slate-50"
                        min="0"
                      />
                    </div>
                  )}
                </div>

                <button
                  type="button"
                  onClick={() => handleRemoveFeature(feature.featureMasterId)}
                  disabled={disabled}
                  className="w-full px-3 py-2 text-sm font-medium text-white bg-red-600 rounded hover:bg-red-700 transition disabled:opacity-50 disabled:cursor-not-allowed"
                >
                  Remove
                </button>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Feature Selection Section */}
      <div className="rounded-lg border border-slate-200 bg-white overflow-hidden">
        <div className="bg-slate-50 px-6 py-4 border-b border-slate-200">
          <h3 className="text-sm font-semibold text-slate-900">
            Add Features
          </h3>
          <p className="mt-1 text-xs text-slate-600">
            Select features to add them to this subscription version
          </p>
        </div>

        {/* Search Bar */}
        <div className="px-6 py-4 border-b border-slate-200">
          <input
            type="text"
            placeholder="Search features by code or name..."
            value={searchTerm}
            onChange={e => setSearchTerm(e.target.value)}
            disabled={disabled}
            className="w-full rounded-lg border border-slate-200 px-4 py-2 text-sm focus:border-sky-300 focus:outline-none focus:ring-2 focus:ring-sky-100 disabled:bg-slate-50"
          />
        </div>

        {/* Feature Checkboxes */}
        <div className="divide-y divide-slate-200">
          {filteredFeatures.length === 0 ? (
            <div className="px-6 py-4 text-center">
              <p className="text-sm text-slate-600">
                {searchTerm ? 'No features found matching your search' : 'No features available'}
              </p>
            </div>
          ) : (
            filteredFeatures.map(feature => (
              <div
                key={feature.featureMasterId}
                className="px-6 py-4 hover:bg-slate-50 transition"
              >
                <div className="flex items-start gap-3">
                  <input
                    type="checkbox"
                    id={`feature-${feature.featureMasterId}`}
                    checked={isFeatureSelected(feature.featureMasterId)}
                    onChange={() => handleFeatureToggle(feature)}
                    disabled={disabled}
                    className="h-5 w-5 rounded border-slate-300 cursor-pointer mt-0.5"
                  />
                  <div className="flex-1 min-w-0">
                    <label
                      htmlFor={`feature-${feature.featureMasterId}`}
                      className="block cursor-pointer"
                    >
                      <p className="font-medium text-slate-900">{feature.featureName}</p>
                      <code className="text-xs text-slate-600 font-mono">{feature.featureCode}</code>
                      {feature.featureDescription && (
                        <p className="mt-1 text-xs text-slate-600">{feature.featureDescription}</p>
                      )}
                    </label>
                  </div>
                  <span className={`inline-block rounded px-2 py-1 text-xs font-medium whitespace-nowrap flex-shrink-0 ${
                    feature.valueType === 'LIMIT'
                      ? 'bg-blue-100 text-blue-800'
                      : 'bg-purple-100 text-purple-800'
                  }`}>
                    {feature.valueType}
                  </span>
                </div>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  )
}
