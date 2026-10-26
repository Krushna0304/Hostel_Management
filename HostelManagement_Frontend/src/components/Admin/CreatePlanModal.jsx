import React, { useState } from 'react';
import './Modal.css';

/**
 * Create Subscription Plan Modal
 */
const CreatePlanModal = ({ onClose, onSubmit, loading }) => {
  const [formData, setFormData] = useState({
    name: '',
    slug: '',
    description: '',
    priceMonthly: '',
    priceQuarterly: '',
    priceAnnual: '',
    trialDays: '0',
    gracePeriodDays: '0',
    maxHostels: '',
    maxUsers: '',
    maxBookingsPerMonth: '',
    maxRooms: '',
    maxTenants: '',
    maxStaff: '',
    storageGb: '',
    apiRateLimitPerHour: '',
    isCustom: false,
    isDefaultPlan: false,
  });

  const [features, setFeatures] = useState([]);
  const [newFeature, setNewFeature] = useState({
    featureCode: '',
    featureName: '',
    isIncluded: false,
  });

  const [errors, setErrors] = useState({});

  /**
   * Handle input change
   */
  const handleInputChange = (e) => {
    const { name, value, type, checked } = e.target;
    setFormData({
      ...formData,
      [name]: type === 'checkbox' ? checked : value,
    });
    if (errors[name]) {
      setErrors({ ...errors, [name]: '' });
    }
  };

  /**
   * Auto-generate slug from name
   */
  const handleNameChange = (e) => {
    const name = e.target.value;
    setFormData({
      ...formData,
      name,
      slug: name.toLowerCase().replace(/\s+/g, '-').replace(/[^a-z0-9-]/g, ''),
    });
  };

  /**
   * Add feature
   */
  const handleAddFeature = () => {
    if (!newFeature.featureCode || !newFeature.featureName) {
      setErrors({
        ...errors,
        featureError: 'Feature code and name are required',
      });
      return;
    }

    setFeatures([...features, { ...newFeature }]);
    setNewFeature({ featureCode: '', featureName: '', isIncluded: false });
  };

  /**
   * Remove feature
   */
  const handleRemoveFeature = (index) => {
    setFeatures(features.filter((_, i) => i !== index));
  };

  /**
   * Validate form
   */
  const validateForm = () => {
    const newErrors = {};

    if (!formData.name.trim()) {
      newErrors.name = 'Plan name is required';
    }
    if (!formData.slug.trim()) {
      newErrors.slug = 'Plan slug is required';
    }
    if (!formData.priceMonthly || parseFloat(formData.priceMonthly) < 0) {
      newErrors.priceMonthly = 'Valid monthly price is required';
    }

    setErrors(newErrors);
    return Object.keys(newErrors).length === 0;
  };

  /**
   * Handle submit
   */
  const handleSubmit = async (e) => {
    e.preventDefault();

    if (!validateForm()) {
      return;
    }

    const submitData = {
      ...formData,
      priceMonthly: parseFloat(formData.priceMonthly) || 0,
      priceQuarterly: formData.priceQuarterly ? parseFloat(formData.priceQuarterly) : null,
      priceAnnual: formData.priceAnnual ? parseFloat(formData.priceAnnual) : null,
      trialDays: parseInt(formData.trialDays) || 0,
      gracePeriodDays: parseInt(formData.gracePeriodDays) || 0,
      maxHostels: formData.maxHostels ? parseInt(formData.maxHostels) : null,
      maxUsers: formData.maxUsers ? parseInt(formData.maxUsers) : null,
      maxBookingsPerMonth: formData.maxBookingsPerMonth ? parseInt(formData.maxBookingsPerMonth) : null,
      maxRooms: formData.maxRooms ? parseInt(formData.maxRooms) : null,
      maxTenants: formData.maxTenants ? parseInt(formData.maxTenants) : null,
      maxStaff: formData.maxStaff ? parseInt(formData.maxStaff) : null,
      storageGb: formData.storageGb ? parseInt(formData.storageGb) : null,
      apiRateLimitPerHour: formData.apiRateLimitPerHour ? parseInt(formData.apiRateLimitPerHour) : null,
      features: features.map(f => ({
        featureCode: f.featureCode,
        featureName: f.featureName,
        description: f.description || '',
        isIncluded: f.isIncluded,
      })),
    };

    await onSubmit(submitData);
  };

  return (
    <div className="modal-overlay">
      <div className="modal-content modal-lg">
        <div className="modal-header">
          <h2>Create New Subscription Plan</h2>
          <button className="modal-close" onClick={onClose}>✕</button>
        </div>

        <div className="modal-body">
          <form onSubmit={handleSubmit}>
            {/* Basic Information */}
            <div className="form-section">
              <h3>Basic Information</h3>

              <div className="form-group">
                <label>Plan Name *</label>
                <input
                  type="text"
                  name="name"
                  value={formData.name}
                  onChange={handleNameChange}
                  placeholder="e.g., Professional Plan"
                  disabled={loading}
                />
                {errors.name && <span className="error-message">{errors.name}</span>}
              </div>

              <div className="form-group">
                <label>Plan Slug *</label>
                <input
                  type="text"
                  name="slug"
                  value={formData.slug}
                  onChange={handleInputChange}
                  placeholder="e.g., professional-plan"
                  pattern="^[a-z0-9-]+$"
                  disabled={loading}
                />
                {errors.slug && <span className="error-message">{errors.slug}</span>}
              </div>

              <div className="form-group">
                <label>Description</label>
                <textarea
                  name="description"
                  value={formData.description}
                  onChange={handleInputChange}
                  placeholder="Plan description"
                  rows="3"
                  disabled={loading}
                />
              </div>

              <div className="form-group checkbox">
                <label>
                  <input
                    type="checkbox"
                    name="isCustom"
                    checked={formData.isCustom}
                    onChange={handleInputChange}
                    disabled={loading}
                  />
                  <span>This is a custom plan</span>
                </label>
              </div>

              <div className="form-group checkbox">
                <label>
                  <input
                    type="checkbox"
                    name="isDefaultPlan"
                    checked={formData.isDefaultPlan}
                    onChange={handleInputChange}
                    disabled={loading}
                  />
                  <span>Set as default plan (only one plan can be default)</span>
                </label>
              </div>
            </div>

            {/* Pricing */}
            <div className="form-section">
              <h3>Pricing</h3>

              <div className="form-row">

                <div className="form-group">
                  <label>Monthly Price *</label>
                  <input
                    type="number"
                    name="priceMonthly"
                    value={formData.priceMonthly}
                    onChange={handleInputChange}
                    placeholder="0.00"
                    step="0.01"
                    min="0"
                    disabled={loading}
                  />
                  {errors.priceMonthly && <span className="error-message">{errors.priceMonthly}</span>}
                </div>
                
                <div className="form-group">
                  <label>Quarterly Price</label>
                  <input
                    type="number"
                    name="priceQuarterly"
                    value={formData.priceQuarterly}
                    onChange={handleInputChange}
                    placeholder="0.00"
                    step="0.01"
                    min="0"
                    disabled={loading}
                  />
                </div>
                <div className="form-group">
                  <label>Annual Price</label>
                  <input
                    type="number"
                    name="priceAnnual"
                    value={formData.priceAnnual}
                    onChange={handleInputChange}
                    placeholder="0.00"
                    step="0.01"
                    min="0"
                    disabled={loading}
                  />
                </div>
              </div>

              <div className="form-row">
                <div className="form-group">
                  <label>Trial Days</label>
                  <input
                    type="number"
                    name="trialDays"
                    value={formData.trialDays}
                    onChange={handleInputChange}
                    placeholder="0"
                    min="0"
                    disabled={loading}
                  />
                </div>

                <div className="form-group">
                  <label>Grace Period Days</label>
                  <input
                    type="number"
                    name="gracePeriodDays"
                    value={formData.gracePeriodDays}
                    onChange={handleInputChange}
                    placeholder="0"
                    min="0"
                    disabled={loading}
                  />
                </div>

              </div>
            </div>

            {/* Limits */}
            <div className="form-section">
              <h3>Plan Limits</h3>

              <div className="form-row">
                <div className="form-group">
                  <label>Max Hostels</label>
                  <input
                    type="number"
                    name="maxHostels"
                    value={formData.maxHostels}
                    onChange={handleInputChange}
                    placeholder="Unlimited if empty"
                    min="0"
                    disabled={loading}
                  />
                </div>

                <div className="form-group">
                  <label>Max Users</label>
                  <input
                    type="number"
                    name="maxUsers"
                    value={formData.maxUsers}
                    onChange={handleInputChange}
                    placeholder="Unlimited if empty"
                    min="0"
                    disabled={loading}
                  />
                </div>

                <div className="form-group">
                  <label>Max Rooms</label>
                  <input
                    type="number"
                    name="maxRooms"
                    value={formData.maxRooms}
                    onChange={handleInputChange}
                    placeholder="Unlimited if empty"
                    min="0"
                    disabled={loading}
                  />
                </div>
              </div>

              <div className="form-row">
                <div className="form-group">
                  <label>Max Tenants</label>
                  <input
                    type="number"
                    name="maxTenants"
                    value={formData.maxTenants}
                    onChange={handleInputChange}
                    placeholder="Unlimited if empty"
                    min="0"
                    disabled={loading}
                  />
                </div>

                <div className="form-group">
                  <label>Max Staff</label>
                  <input
                    type="number"
                    name="maxStaff"
                    value={formData.maxStaff}
                    onChange={handleInputChange}
                    placeholder="Unlimited if empty"
                    min="0"
                    disabled={loading}
                  />
                </div>

                <div className="form-group">
                  <label>Max Bookings/Month</label>
                  <input
                    type="number"
                    name="maxBookingsPerMonth"
                    value={formData.maxBookingsPerMonth}
                    onChange={handleInputChange}
                    placeholder="Unlimited if empty"
                    min="0"
                    disabled={loading}
                  />
                </div>
              </div>

              <div className="form-row">
                <div className="form-group">
                  <label>Storage (GB)</label>
                  <input
                    type="number"
                    name="storageGb"
                    value={formData.storageGb}
                    onChange={handleInputChange}
                    placeholder="Unlimited if empty"
                    min="0"
                    disabled={loading}
                  />
                </div>

                <div className="form-group">
                  <label>API Rate Limit/Hour</label>
                  <input
                    type="number"
                    name="apiRateLimitPerHour"
                    value={formData.apiRateLimitPerHour}
                    onChange={handleInputChange}
                    placeholder="Unlimited if empty"
                    min="0"
                    disabled={loading}
                  />
                </div>
              </div>
            </div>

            {/* Features */}
            <div className="form-section">
              <h3>Features</h3>

              {errors.featureError && (
                <div className="error-message">{errors.featureError}</div>
              )}

              <div className="features-list">
                {features.map((feature, index) => (
                  <div key={index} className="feature-item">
                    <span className="feature-code">{feature.featureCode}</span>
                    <span className="feature-name">{feature.featureName}</span>
                    {feature.isIncluded && <span className="feature-included">✓ Included</span>}
                    <button
                      type="button"
                      className="btn-remove"
                      onClick={() => handleRemoveFeature(index)}
                      disabled={loading}
                    >
                      Remove
                    </button>
                  </div>
                ))}
              </div>

              <div className="feature-form">
                <input
                  type="text"
                  placeholder="Feature Code"
                  value={newFeature.featureCode}
                  onChange={(e) =>
                    setNewFeature({ ...newFeature, featureCode: e.target.value })
                  }
                  disabled={loading}
                />
                <input
                  type="text"
                  placeholder="Feature Name"
                  value={newFeature.featureName}
                  onChange={(e) =>
                    setNewFeature({ ...newFeature, featureName: e.target.value })
                  }
                  disabled={loading}
                />
                <label className="checkbox">
                  <input
                    type="checkbox"
                    checked={newFeature.isIncluded}
                    onChange={(e) =>
                      setNewFeature({
                        ...newFeature,
                        isIncluded: e.target.checked,
                      })
                    }
                    disabled={loading}
                  />
                  <span>Included</span>
                </label>
                <button
                  type="button"
                  className="btn-add"
                  onClick={handleAddFeature}
                  disabled={loading}
                >
                  Add Feature
                </button>
              </div>
            </div>
          </form>
        </div>

        <div className="modal-footer">
          <button
            className="btn-secondary"
            onClick={onClose}
            disabled={loading}
          >
            Cancel
          </button>
          <button
            className="btn-primary"
            onClick={handleSubmit}
            disabled={loading}
          >
            {loading ? 'Creating...' : 'Create Plan'}
          </button>
        </div>
      </div>
    </div>
  );
};

export default CreatePlanModal;
