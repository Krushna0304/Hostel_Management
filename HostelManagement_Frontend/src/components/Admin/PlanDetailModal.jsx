import React, { useState, useEffect } from 'react';
import adminSubscriptionPlanService from '../../services/adminSubscriptionPlanService';
import './Modal.css';

/**
 * Plan Detail Modal - displays full plan information
 */
const PlanDetailModal = ({ plan, onClose, onEdit, onToggleStatus }) => {
  const [detail, setDetail] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    fetchDetail();
  }, [plan.id]);

  const fetchDetail = async () => {
    try {
      const response = await adminSubscriptionPlanService.getSubscriptionPlanDetail(plan.id);
      if (response.success) {
        setDetail(response.data);
      }
    } catch (err) {
      console.error('Error fetching plan detail:', err);
    } finally {
      setLoading(false);
    }
  };

  if (loading) {
    return (
      <div className="modal-overlay">
        <div className="modal-content">
          <div className="modal-body">Loading...</div>
        </div>
      </div>
    );
  }

  if (!detail) {
    return (
      <div className="modal-overlay">
        <div className="modal-content">
          <div className="modal-header">
            <h2>Plan Details</h2>
            <button className="modal-close" onClick={onClose}>✕</button>
          </div>
          <div className="modal-body">Error loading plan details</div>
        </div>
      </div>
    );
  }

  return (
    <div className="modal-overlay">
      <div className="modal-content modal-lg">
        <div className="modal-header">
          <h2>{detail.name}</h2>
          <button className="modal-close" onClick={onClose}>✕</button>
        </div>

        <div className="modal-body">
          <div className="detail-grid">
            {/* Left Column */}
            <div className="detail-column">
              <div className="detail-section">
                <h3>Basic Information</h3>
                <div className="detail-item">
                  <span className="label">Slug:</span>
                  <code>{detail.slug}</code>
                </div>
                <div className="detail-item">
                  <span className="label">Description:</span>
                  <p>{detail.description || 'No description'}</p>
                </div>
                <div className="detail-item">
                  <span className="label">Status:</span>
                  <span className={`status-badge ${detail.isActive ? 'active' : 'inactive'}`}>
                    {detail.isActive ? 'Active' : 'Inactive'}
                  </span>
                </div>
                <div className="detail-item">
                  <span className="label">Type:</span>
                  <span className={`type-badge ${detail.isCustom ? 'custom' : 'standard'}`}>
                    {detail.isCustom ? 'Custom' : 'Standard'}
                  </span>
                </div>
              </div>

              <div className="detail-section">
                <h3>Pricing</h3>
                <div className="detail-item">
                  <span className="label">Monthly Price:</span>
                  <strong>${detail.priceMonthly ? detail.priceMonthly.toFixed(2) : '0.00'}</strong>
                </div>
                
                {detail.priceAnnual && (
                  <div className="detail-item">
                    <span className="label">Annual Price:</span>
                    <strong>${detail.priceAnnual.toFixed(2)}</strong>
                  </div>
                )}
              </div>

              <div className="detail-section">
                <h3>Trial & Grace Period</h3>
                <div className="detail-item">
                  <span className="label">Trial Period:</span>
                  <span>{detail.trialDays || 0} days</span>
                </div>
                <div className="detail-item">
                  <span className="label">Grace Period:</span>
                  <span>{detail.gracePeriodDays || 0} days</span>
                </div>
              </div>
            </div>

            {/* Right Column */}
            <div className="detail-column">
              <div className="detail-section">
                <h3>Limits</h3>
                <div className="limit-grid">
                  <div className="limit-item">
                    <span className="label">Max Hostels</span>
                    <strong>{detail.maxHostels || '∞'}</strong>
                  </div>
                  <div className="limit-item">
                    <span className="label">Max Users</span>
                    <strong>{detail.maxUsers || '∞'}</strong>
                  </div>
                  <div className="limit-item">
                    <span className="label">Max Rooms</span>
                    <strong>{detail.maxRooms || '∞'}</strong>
                  </div>
                  <div className="limit-item">
                    <span className="label">Max Tenants</span>
                    <strong>{detail.maxTenants || '∞'}</strong>
                  </div>
                  <div className="limit-item">
                    <span className="label">Max Staff</span>
                    <strong>{detail.maxStaff || '∞'}</strong>
                  </div>
                  <div className="limit-item">
                    <span className="label">Max Bookings/mo</span>
                    <strong>{detail.maxBookingsPerMonth || '∞'}</strong>
                  </div>
                  <div className="limit-item">
                    <span className="label">Storage</span>
                    <strong>{detail.storageGb ? `${detail.storageGb}GB` : '∞'}</strong>
                  </div>
                  <div className="limit-item">
                    <span className="label">API Rate Limit</span>
                    <strong>{detail.apiRateLimitPerHour ? `${detail.apiRateLimitPerHour}/hr` : '∞'}</strong>
                  </div>
                </div>
              </div>

              <div className="detail-section">
                <h3>Audit Info</h3>
                <div className="detail-item">
                  <span className="label">Created:</span>
                  <small>{new Date(detail.createdAt).toLocaleDateString()} by {detail.createdByName}</small>
                </div>
                <div className="detail-item">
                  <span className="label">Updated:</span>
                  <small>{new Date(detail.updatedAt).toLocaleDateString()} by {detail.updatedByName}</small>
                </div>
              </div>
            </div>
          </div>

          {/* Features */}
          {detail.features && detail.features.length > 0 && (
            <div className="detail-section full-width">
              <h3>Features</h3>
              <div className="features-table">
                <table>
                  <thead>
                    <tr>
                      <th>Code</th>
                      <th>Name</th>
                      <th>Description</th>
                      <th>Limit</th>
                      <th>Included</th>
                    </tr>
                  </thead>
                  <tbody>
                    {detail.features.map((feature) => (
                      <tr key={feature.id}>
                        <td><code>{feature.featureCode}</code></td>
                        <td>{feature.featureName}</td>
                        <td>{feature.description || '-'}</td>
                        <td>{feature.limitValue || 'Unlimited'}</td>
                        <td>
                          <span className={feature.isIncluded ? 'included' : 'excluded'}>
                            {feature.isIncluded ? '✓ Yes' : '✗ No'}
                          </span>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </div>

        <div className="modal-footer">
          <button className="btn-secondary" onClick={onClose}>
            Close
          </button>
          <button className="btn-warning" onClick={onEdit}>
            Edit Plan
          </button>
          <button
            className={detail.isActive ? 'btn-danger' : 'btn-success'}
            onClick={onToggleStatus}
          >
            {detail.isActive ? 'Deactivate' : 'Activate'}
          </button>
        </div>
      </div>
    </div>
  );
};

export default PlanDetailModal;
