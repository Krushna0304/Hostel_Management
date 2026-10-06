import React, { useState } from 'react';
import './FeatureEditor.css';

/**
 * Feature Editor Component - handles dynamic feature management
 * Supports BOOLEAN and LIMIT value types
 */
const FeatureEditor = ({ features, onChange, disabled = false, errors = [] }) => {
  const [newFeature, setNewFeature] = useState({
    featureCode: '',
    featureName: '',
    description: '',
    valueType: 'BOOLEAN',
    isIncluded: false,
    limitValue: '',
  });

  /**
   * Handle feature input change
   */
  const handleFeatureChange = (index, field, value) => {
    const updated = [...features];
    updated[index] = { ...updated[index], [field]: value };
    onChange(updated);
  };

  /**
   * Handle new feature input change
   */
  const handleNewFeatureChange = (field, value) => {
    setNewFeature({ ...newFeature, [field]: value });
  };

  /**
   * Add new feature
   */
  const handleAddFeature = () => {
    // Validate required fields
    if (!newFeature.featureCode.trim()) {
      alert('Feature code is required');
      return;
    }
    if (!newFeature.featureName.trim()) {
      alert('Feature name is required');
      return;
    }

    // Check for duplicates
    if (features.some(f => f.featureCode === newFeature.featureCode)) {
      alert('Feature code must be unique');
      return;
    }

    // Validate limit value if LIMIT type
    if (newFeature.valueType === 'LIMIT' && newFeature.limitValue !== '' && parseInt(newFeature.limitValue) < 0) {
      alert('Limit value cannot be negative');
      return;
    }

    const featureToAdd = {
      featureCode: newFeature.featureCode,
      featureName: newFeature.featureName,
      description: newFeature.description || '',
      valueType: newFeature.valueType,
      isIncluded: newFeature.isIncluded,
    };

    // Only add limitValue for LIMIT type
    if (newFeature.valueType === 'LIMIT' && newFeature.limitValue) {
      featureToAdd.limitValue = parseInt(newFeature.limitValue);
    }

    onChange([...features, featureToAdd]);

    // Reset form
    setNewFeature({
      featureCode: '',
      featureName: '',
      description: '',
      valueType: 'BOOLEAN',
      isIncluded: false,
      limitValue: '',
    });
  };

  /**
   * Remove feature
   */
  const handleRemoveFeature = (index) => {
    onChange(features.filter((_, i) => i !== index));
  };

  /**
   * Get error for a feature
   */
  const getFeatureError = (index) => {
    return errors.find(e => e.featureIndex === index);
  };

  return (
    <div className="feature-editor">
      <div className="features-list">
        {features.length === 0 ? (
          <div className="empty-features">
            <p>No features added yet. Add your first feature below.</p>
          </div>
        ) : (
          <table className="features-table">
            <thead>
              <tr>
                <th>Code</th>
                <th>Name</th>
                <th>Description</th>
                <th>Type</th>
                <th>Included</th>
                <th>Limit</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {features.map((feature, index) => {
                const error = getFeatureError(index);
                return (
                  <tr key={index} className={error ? 'error' : ''}>
                    <td>
                      <code>{feature.featureCode}</code>
                    </td>
                    <td>{feature.featureName}</td>
                    <td className="description-cell">
                      {feature.description || '-'}
                    </td>
                    <td>
                      <select
                        value={feature.valueType}
                        onChange={(e) =>
                          handleFeatureChange(index, 'valueType', e.target.value)
                        }
                        disabled={disabled}
                      >
                        <option value="BOOLEAN">Boolean</option>
                        <option value="LIMIT">Limit</option>
                      </select>
                    </td>
                    <td>
                      <label className="checkbox-cell">
                        <input
                          type="checkbox"
                          checked={feature.isIncluded}
                          onChange={(e) =>
                            handleFeatureChange(index, 'isIncluded', e.target.checked)
                          }
                          disabled={disabled}
                        />
                        <span>{feature.isIncluded ? '✓' : '✗'}</span>
                      </label>
                    </td>
                    <td>
                      {feature.valueType === 'LIMIT' ? (
                        <input
                          type="number"
                          value={feature.limitValue || ''}
                          onChange={(e) =>
                            handleFeatureChange(index, 'limitValue', 
                              e.target.value === '' ? undefined : parseInt(e.target.value))
                          }
                          min="0"
                          disabled={disabled}
                          placeholder="No limit"
                        />
                      ) : (
                        '-'
                      )}
                    </td>
                    <td>
                      <button
                        type="button"
                        className="btn-remove-feature"
                        onClick={() => handleRemoveFeature(index)}
                        disabled={disabled}
                        title="Remove feature"
                      >
                        Remove
                      </button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        )}
      </div>

      {/* Add Feature Form */}
      <div className="add-feature-section">
        <h4>Add New Feature</h4>
        <div className="feature-form">
          <div className="form-row">
            <div className="form-group">
              <label>Feature Code *</label>
              <input
                type="text"
                placeholder="e.g., HOSTEL_LIMIT"
                value={newFeature.featureCode}
                onChange={(e) => handleNewFeatureChange('featureCode', e.target.value)}
                disabled={disabled}
                pattern="^[A-Z0-9_]+$"
              />
            </div>

            <div className="form-group">
              <label>Feature Name *</label>
              <input
                type="text"
                placeholder="e.g., Maximum Hostels"
                value={newFeature.featureName}
                onChange={(e) => handleNewFeatureChange('featureName', e.target.value)}
                disabled={disabled}
              />
            </div>

            <div className="form-group">
              <label>Description</label>
              <input
                type="text"
                placeholder="Optional description"
                value={newFeature.description}
                onChange={(e) => handleNewFeatureChange('description', e.target.value)}
                disabled={disabled}
              />
            </div>
          </div>

          <div className="form-row">
            <div className="form-group">
              <label>Value Type *</label>
              <select
                value={newFeature.valueType}
                onChange={(e) => handleNewFeatureChange('valueType', e.target.value)}
                disabled={disabled}
              >
                <option value="BOOLEAN">Boolean (Yes/No)</option>
                <option value="LIMIT">Limit (Numeric)</option>
              </select>
            </div>

            {newFeature.valueType === 'LIMIT' && (
              <div className="form-group">
                <label>Limit Value</label>
                <input
                  type="number"
                  placeholder="e.g., 5"
                  value={newFeature.limitValue}
                  onChange={(e) => handleNewFeatureChange('limitValue', e.target.value)}
                  min="0"
                  disabled={disabled}
                />
              </div>
            )}

            <div className="form-group checkbox">
              <label>
                <input
                  type="checkbox"
                  checked={newFeature.isIncluded}
                  onChange={(e) => handleNewFeatureChange('isIncluded', e.target.checked)}
                  disabled={disabled}
                />
                <span>Include in this version</span>
              </label>
            </div>
          </div>

          <button
            type="button"
            className="btn-add-feature"
            onClick={handleAddFeature}
            disabled={disabled}
          >
            + Add Feature
          </button>
        </div>
      </div>
    </div>
  );
};

export default FeatureEditor;
