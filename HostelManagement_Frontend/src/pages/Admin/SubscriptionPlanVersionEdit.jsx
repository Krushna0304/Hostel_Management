import React, { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import adminSubscriptionPlanService from '../../services/adminSubscriptionPlanService';
import FeatureSelector from '../../components/Admin/FeatureSelector';
import ConfirmActionModal from '../../components/Admin/ConfirmActionModal';
import './SubscriptionPlanVersion.css';

/**
 * Edit Subscription Plan Version Page
 * Allows editing pricing, billing, and features (only for unlocked versions)
 */
const SubscriptionPlanVersionEdit = () => {
  const { planId, versionId } = useParams();
  const navigate = useNavigate();

  const [version, setVersion] = useState(null);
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
    fetchVersionDetail();
  }, [planId, versionId]);

  /**
   * Fetch version details
   */
  const fetchVersionDetail = async () => {
    try {
      setLoading(true);
      const response = await adminSubscriptionPlanService.getPlanVersion(planId, versionId);
      if (response.success) {
        const v = response.data;
        setVersion(v);

        // Check if locked
        if (v.isLocked) {
          setError('This version is locked and cannot be edited.');
        }

        setFormData({
          priceMonthly: v.priceMonthly?.toString() || '',
          priceQuarterly: v.priceQuarterly?.toString() || '',
          priceAnnual: v.priceAnnual?.toString() || '',
          trialDays: (v.trialDays || 0).toString(),
          gracePeriodDays: (v.gracePeriodDays || 0).toString(),
        });

        setFeatures(v.features || []);
      } else {
        setError('Failed to load version details');
      }
    } catch (err) {
      console.error('Error fetching version:', err);
      setError(err.response?.data?.message || 'Error loading version details');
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
   * Confirm and update version
   */
  const handleConfirmUpdate = async () => {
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
          description: f.description || undefined,
          valueType: f.valueType,
          isIncluded: f.isIncluded,
          limitValue: f.valueType === 'LIMIT' ? f.limitValue : undefined,
        })),
      };

      const response = await adminSubscriptionPlanService.updatePlanVersion(
        planId,
        versionId,
        submitData
      );

      if (response.success) {
        setSuccess('Version updated successfully!');
        setTimeout(() => {
          navigate(`/admin/subscription-plans/${planId}/versions`);
        }, 1500);
      } else {
        setError(response.message || 'Failed to update version');
      }
    } catch (err) {
      console.error('Error updating version:', err);
      setError(err.response?.data?.message || 'Error updating version');
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return <div className="page-loading">Loading version details...</div>;
  }

  if (!version) {
    return <div className="page-error">Version not found</div>;
  }

  const isLocked = version.isLocked;

  return (
    <div className="subscription-version-page">
      <div className="page-header">
        <div className="header-nav">
          <button className="btn-back" onClick={() => navigate(`/admin/subscription-plans/${planId}/versions`)}>
            ← Back to Versions
          </button>
        </div>
        <div className="header-title">
          <h1>Edit Version {version.versionNumber} - {version.planName}</h1>
          <p>Update pricing, billing, and features</p>
        </div>
      </div>

      {error && <div className="alert alert-error">{error}</div>}
      {success && <div className="alert alert-success">{success}</div>}

      {isLocked && (
        <div className="locked-warning">
          <strong>🔒 Version Locked</strong>
          <p>
            This version is locked because it has been assigned to owners. You cannot edit a locked version.
            Create a new version instead to offer updated pricing and features.
          </p>
        </div>
      )}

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
                disabled={saving || isLocked}
              />
              {formErrors.priceMonthly && (
                <span className="error-message">{formErrors.priceMonthly}</span>
              )}
            </div>

            <div className="form-group">
              <label>Quarterly Price</label>
              <input type="number" name="priceQuarterly" value={formData.priceQuarterly} onChange={handleInputChange} placeholder="0.00" step="0.01" min="0" disabled={saving || isLocked} />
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
                disabled={saving || isLocked}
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
                disabled={saving || isLocked}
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
                disabled={saving || isLocked}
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
            disabled={saving || isLocked}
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
          {!isLocked && (
            <button type="submit" className="btn-primary" disabled={saving || features.length === 0}>
              {saving ? 'Updating...' : 'Update Version'}
            </button>
          )}
        </div>
      </form>

      {/* Confirm Modal */}
      {showConfirmModal && !isLocked && (
        <ConfirmActionModal
          title="Update Version"
          message={`Update this version with ${features.length} feature(s) at ₹${formData.priceMonthly}/month?`}
          onConfirm={handleConfirmUpdate}
          onCancel={() => setShowConfirmModal(false)}
          loading={saving}
          isDangerous={false}
        />
      )}
    </div>
  );
};

export default SubscriptionPlanVersionEdit;
