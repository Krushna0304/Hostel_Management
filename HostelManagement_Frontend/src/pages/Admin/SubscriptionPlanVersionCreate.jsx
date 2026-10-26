import React, { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import adminSubscriptionPlanService from '../../services/adminSubscriptionPlanService';
import FeatureSelector from '../../components/Admin/FeatureSelector';
import ConfirmActionModal from '../../components/Admin/ConfirmActionModal';
import './SubscriptionPlanVersion.css';

/**
 * Create Subscription Plan Version Page
 * Handles pricing, billing, and feature configuration
 */
const SubscriptionPlanVersionCreate = () => {
  const { planId } = useParams();
  const navigate = useNavigate();

  const [plan, setPlan] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState(null);

  const [formData, setFormData] = useState({
    priceMonthly: '',
    priceQuarterly: '',
    priceAnnual: '',
    trialDays: '0',
    gracePeriodDays: '0',
  });

  const [features, setFeatures] = useState([]);
  const [formErrors, setFormErrors] = useState({});
  const [showConfirmModal, setShowConfirmModal] = useState(false);

  useEffect(() => {
    fetchPlanDetail();
  }, [planId]);

  /**
   * Fetch plan details
   */
  const fetchPlanDetail = async () => {
    try {
      setLoading(true);
      const response = await adminSubscriptionPlanService.getSubscriptionPlanDetail(planId);
      if (response.success) {
        setPlan(response.data);
      } else {
        setError('Failed to load plan details');
      }
    } catch (err) {
      console.error('Error fetching plan:', err);
      setError(err.response?.data?.message || 'Error loading plan details');
    } finally {
      setLoading(false);
    }
  };

  /**
   * Handle form input change
   */
  const handleInputChange = (e) => {
    const { name, value } = e.target;
    setFormData({ ...formData, [name]: value });
    if (formErrors[name]) {
      setFormErrors({ ...formErrors, [name]: '' });
    }
  };

  /**
   * Validate form
   */
  const validateForm = () => {
    const errors = {};

    if (!formData.priceMonthly || parseFloat(formData.priceMonthly) < 0) {
      errors.priceMonthly = 'Valid monthly price is required (≥ 0)';
    }

    if (formData.priceAnnual && parseFloat(formData.priceAnnual) < 0) {
      errors.priceAnnual = 'Annual price must be ≥ 0';
    }
    if (formData.priceQuarterly && parseFloat(formData.priceQuarterly) < 0) {
      errors.priceQuarterly = 'Quarterly price must be ≥ 0';
    }

    if (parseInt(formData.trialDays) < 0) {
      errors.trialDays = 'Trial days must be ≥ 0';
    }

    if (parseInt(formData.gracePeriodDays) < 0) {
      errors.gracePeriodDays = 'Grace period must be ≥ 0';
    }
    if (features.length === 0) {
      errors.features = 'At least one feature is required';
    }

    setFormErrors(errors);
    return Object.keys(errors).length === 0;
  };

  /**
   * Handle submit
   */
  const handleSubmit = async (e) => {
    e.preventDefault();

    if (!validateForm()) {
      return;
    }

    setShowConfirmModal(true);
  };

  /**
   * Confirm and create version
   */
  const handleConfirmCreate = async () => {
    try {
      setSaving(true);
      setShowConfirmModal(false);

      const submitData = {
        priceMonthly: parseFloat(formData.priceMonthly),
        priceQuarterly: formData.priceQuarterly ? parseFloat(formData.priceQuarterly) : undefined,
        priceAnnual: formData.priceAnnual ? parseFloat(formData.priceAnnual) : undefined,
        trialDays: parseInt(formData.trialDays) || 0,
        gracePeriodDays: parseInt(formData.gracePeriodDays) || 0,
        features: features.map(f => ({
          featureMasterId: f.featureMasterId,
          featureCode: f.featureCode,
          featureName: f.featureName,
          valueType: f.valueType,
          isIncluded: f.isIncluded,
          limitValue: f.valueType === 'LIMIT' ? f.limitValue : null,
        })),
      };

      const response = await adminSubscriptionPlanService.createPlanVersion(planId, submitData);

      if (response.success) {
        setSuccess('Version created successfully!');
        setTimeout(() => {
          navigate(`/admin/subscription-plans/${planId}/versions`);
        }, 1500);
      } else {
        setError(response.message || 'Failed to create version');
      }
    } catch (err) {
      console.error('Error creating version:', err);
      setError(err.response?.data?.message || 'Error creating version');
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return <div className="page-loading">Loading plan details...</div>;
  }

  if (!plan) {
    return <div className="page-error">Plan not found</div>;
  }

  return (
    <div className="subscription-version-page">
      <div className="page-header">
        <div className="header-nav">
          <button className="btn-back" onClick={() => navigate(-1)}>
            ← Back
          </button>
        </div>
        <div className="header-title">
          <h1>Create Version for "{plan.name}"</h1>
          <p>Define pricing, billing, and features for this version</p>
        </div>
      </div>

      {error && <div className="alert alert-error">{error}</div>}
      {success && <div className="alert alert-success">{success}</div>}

      <form onSubmit={handleSubmit} className="version-form">
        {/* Pricing Section */}
        <div className="form-section">
          <h2>Pricing</h2>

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
                disabled={saving}
              />
              {formErrors.priceMonthly && (
                <span className="error-message">{formErrors.priceMonthly}</span>
              )}
            </div>
            
            <div className="form-group">
              <label>Quarterly Price</label>
              <input type="number" name="priceQuarterly" value={formData.priceQuarterly} onChange={handleInputChange} placeholder="0.00" step="0.01" min="0" disabled={saving} />
              {formErrors.priceQuarterly && <span className="error-message">{formErrors.priceQuarterly}</span>}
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
                disabled={saving}
              />
              {formErrors.priceAnnual && (
                <span className="error-message">{formErrors.priceAnnual}</span>
              )}
            </div>
          </div>
        </div>

        {/* Billing Section */}
        <div className="form-section">
          <h2>Billing & Trial</h2>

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
                disabled={saving}
              />
              {formErrors.trialDays && (
                <span className="error-message">{formErrors.trialDays}</span>
              )}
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
                disabled={saving}
              />
              {formErrors.gracePeriodDays && (
                <span className="error-message">{formErrors.gracePeriodDays}</span>
              )}
            </div>
          </div>
        </div>

        {/* Features Section */}
        <div className="form-section">
          <h2>Features</h2>
          <p className="section-note">
            Add all features available in this version. Use BOOLEAN for yes/no features
            and LIMIT for features with numeric limits.
          </p>

          {formErrors.features && (
            <div className="error-message">{formErrors.features}</div>
          )}

          <FeatureSelector
            selectedFeatures={features}
            onFeaturesChange={setFeatures}
            disabled={saving}
          />
        </div>

        {/* Form Actions */}
        <div className="form-actions">
          <button
            type="button"
            className="btn-secondary"
            onClick={() => navigate(`/admin/subscription-plans/${planId}/versions`)}
            disabled={saving}
          >
            Cancel
          </button>
          <button type="submit" className="btn-primary" disabled={saving || features.length === 0}>
            {saving ? 'Creating...' : 'Create Version'}
          </button>
        </div>
      </form>

      {/* Confirm Modal */}
      {showConfirmModal && (
        <ConfirmActionModal
          title="Create Version"
          message={`Create a new version with ${features.length} feature(s) at ₹${formData.priceMonthly}/month?`}
          onConfirm={handleConfirmCreate}
          onCancel={() => setShowConfirmModal(false)}
          loading={saving}
          isDangerous={false}
        />
      )}
    </div>
  );
};

export default SubscriptionPlanVersionCreate;
