import React, { useState, useEffect } from 'react';
import adminSubscriptionPlanService from '../../../services/adminSubscriptionPlanService';
import '../Modal.css';

/**
 * Plan Version Detail Modal
 */
const PlanVersionDetailModal = ({ version, planId, onClose, onEdit }) => {
  const [detail, setDetail] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    fetchVersionDetail();
  }, [version.versionId]);

  const fetchVersionDetail = async () => {
    try {
      const response = await adminSubscriptionPlanService.getPlanVersion(planId, version.versionId);
      if (response.success) {
        setDetail(response.data);
      }
    } catch (err) {
      console.error('Error fetching version detail:', err);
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
            <h2>Version Details</h2>
            <button className="modal-close" onClick={onClose}>✕</button>
          </div>
          <div className="modal-body">Error loading version details</div>
        </div>
      </div>
    );
  }

  return (
    <div className="modal-overlay">
      <div className="modal-content modal-lg">
        <div className="modal-header">
          <h2>Version {detail.versionNumber} - {detail.planName}</h2>
          <button className="modal-close" onClick={onClose}>✕</button>
        </div>

        <div className="modal-body">
          <div className="detail-grid">
            {/* Left Column */}
            <div className="detail-column">
              <div className="detail-section">
                <h3>Version Information</h3>
                <div className="detail-item">
                  <span className="label">Version:</span>
                  <strong>v{detail.versionNumber}</strong>
                </div>
                <div className="detail-item">
                  <span className="label">Status:</span>
                  <span className={`status-badge ${detail.isCurrent ? 'active' : 'inactive'}`}>
                    {detail.isCurrent ? 'Current (Active)' : 'Inactive'}
                  </span>
                </div>
                {detail.isLocked && (
                  <div className="detail-item warning">
                    <span>🔒 Locked</span>
                    <p style={{ fontSize: '0.85rem', color: '#7f8c8d', margin: '0.5rem 0 0 0' }}>
                      This version cannot be edited or deleted as it's assigned to owners.
                    </p>
                  </div>
                )}
              </div>

              <div className="detail-section">
                <h3>Pricing</h3>
                <div className="detail-item">
                  <span className="label">Monthly Price:</span>
                  <strong>₹{detail.priceMonthly?.toFixed(2) || '0.00'}</strong>
                </div>
                {detail.priceQuarterly != null && (
                  <div className="detail-item"><span className="label">Quarterly Price:</span><strong>₹{detail.priceQuarterly.toFixed(2)}</strong></div>
                )}
                {detail.priceAnnual && (
                  <div className="detail-item">
                    <span className="label">Annual Price:</span>
                    <strong>₹{detail.priceAnnual.toFixed(2)}</strong>
                  </div>
                )}
              </div>
            </div>

            {/* Right Column */}
            <div className="detail-column">
              <div className="detail-section">
                <h3>Billing & Trial</h3>
                <div className="detail-item"><span className="label">Available billing:</span><span>{detail.availableBillingCycles?.join(', ') || 'Monthly'}</span></div>
                <div className="detail-item">
                  <span className="label">Trial Period:</span>
                  <span>{detail.trialDays || 0} days</span>
                </div>
                <div className="detail-item">
                  <span className="label">Grace Period:</span>
                  <span>{detail.gracePeriodDays || 0} days</span>
                </div>
              </div>

              <div className="detail-section">
                <h3>Audit Information</h3>
                <div className="detail-item">
                  <span className="label">Created:</span>
                  <small>{new Date(detail.createdAt).toLocaleDateString()}</small>
                </div>
                {detail.updatedAt && (
                  <div className="detail-item">
                    <span className="label">Updated:</span>
                    <small>{new Date(detail.updatedAt).toLocaleDateString()}</small>
                  </div>
                )}
              </div>
            </div>
          </div>

          {/* Features */}
          {detail.features && detail.features.length > 0 && (
            <div className="detail-section full-width">
              <h3>Features ({detail.features.length})</h3>
              <div className="features-table">
                <table>
                  <thead>
                    <tr>
                      <th>Code</th>
                      <th>Name</th>
                      <th>Description</th>
                      <th>Type</th>
                      <th>Included</th>
                      <th>Limit</th>
                    </tr>
                  </thead>
                  <tbody>
                    {detail.features.map((feature, idx) => (
                      <tr key={idx}>
                        <td><code>{feature.featureCode}</code></td>
                        <td>{feature.featureName}</td>
                        <td>{feature.description || '-'}</td>
                        <td><span className="badge-small">{feature.valueType}</span></td>
                        <td>
                          <span className={feature.isIncluded ? 'included' : 'excluded'}>
                            {feature.isIncluded ? '✓' : '✗'}
                          </span>
                        </td>
                        <td>
                          {feature.valueType === 'LIMIT' && feature.limitValue !== null
                            ? feature.limitValue
                            : '-'}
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
          {!detail.isLocked && (
            <button className="btn-warning" onClick={onEdit}>
              Edit Version
            </button>
          )}
        </div>
      </div>
    </div>
  );
};

export default PlanVersionDetailModal;
