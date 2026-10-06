import React, { useState } from 'react';
import '../Modal.css';

/**
 * Create Subscription Plan Modal
 * Creates only the logical plan (name, slug, description)
 * Version creation is handled separately
 */
const CreatePlanModal = ({ onClose, onSubmit, loading }) => {
  const [formData, setFormData] = useState({
    name: '',
    slug: '',
    description: '',
    isCustom: false,
    isDefaultPlan: false,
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
      slug: name
        .toLowerCase()
        .replace(/\s+/g, '-')
        .replace(/[^a-z0-9-]/g, ''),
    });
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
      name: formData.name,
      slug: formData.slug,
      description: formData.description || '',
      isCustom: formData.isCustom,
      isDefaultPlan: formData.isDefaultPlan,
    };

    await onSubmit(submitData);
  };

  return (
    <div className="modal-overlay">
      <div className="modal-content modal-md">
        <div className="modal-header">
          <h2>Create New Subscription Plan</h2>
          <button className="modal-close" onClick={onClose}>✕</button>
        </div>

        <div className="modal-body">
          <form onSubmit={handleSubmit}>
            <div className="form-section">
              <h3>Plan Information</h3>
              <p className="section-note">
                Create the logical plan first. You'll add pricing and features in the next step.
              </p>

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
                  placeholder="Plan description (optional)"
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
                  <span>Set as default plan</span>
                </label>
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
