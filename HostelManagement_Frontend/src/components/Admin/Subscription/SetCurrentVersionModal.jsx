import React, { useState, useEffect } from 'react';
import adminSubscriptionPlanService from '../../../services/adminSubscriptionPlanService';
import '../Modal.css';

/**
 * Set Current Version Modal
 * Allows admin to select and set a different version as current
 * Only one version can be current per plan at a time
 */
const SetCurrentVersionModal = ({ planId, currentVersionId, onClose, onSuccess, loading: parentLoading }) => {
  const [versions, setVersions] = useState([]);
  const [selectedVersionId, setSelectedVersionId] = useState(null);
  const [reason, setReason] = useState('');
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    fetchVersions();
  }, [planId]);

  /**
   * Fetch all versions for the plan
   */
  const fetchVersions = async () => {
    try {
      setLoading(true);
      const response = await adminSubscriptionPlanService.listPlanVersions(
        planId,
        0,
        100, // Get all versions (up to 100)
        'versionNumber',
        'DESC'
      );

      if (response.success) {
        setVersions(response.data.versions || []);
        
        // Filter out locked versions - can only set current to non-locked versions
        const availableVersions = (response.data.versions || []).filter(v => !v.isLocked);
        
        if (availableVersions.length > 0 && !selectedVersionId) {
          // Select the first non-current, non-locked version by default
          const defaultVersion = availableVersions.find(v => !v.isCurrent) || availableVersions[0];
          setSelectedVersionId(defaultVersion.versionId);
        }
      } else {
        setError('Failed to load versions');
      }
    } catch (err) {
      console.error('Error fetching versions:', err);
      setError(err.response?.data?.message || 'Error loading versions');
    } finally {
      setLoading(false);
    }
  };

  /**
   * Handle version selection change
   */
  const handleVersionChange = (e) => {
    setSelectedVersionId(e.target.value);
    setError(null);
  };

  /**
   * Handle reason change
   */
  const handleReasonChange = (e) => {
    setReason(e.target.value);
  };

  /**
   * Handle set current version
   */
  const handleSetCurrent = async () => {
    if (!selectedVersionId) {
      setError('Please select a version');
      return;
    }

    if (selectedVersionId === currentVersionId) {
      setError('This version is already the current version');
      return;
    }

    try {
      setSaving(true);
      setError(null);

      const response = await adminSubscriptionPlanService.setCurrentPlanVersion(
        planId,
        selectedVersionId,
        reason
      );

      if (response.success) {
        onSuccess();
        onClose();
      } else {
        setError(response.message || 'Failed to set current version');
      }
    } catch (err) {
      console.error('Error setting current version:', err);
      setError(err.response?.data?.message || 'Error setting current version');
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return (
      <div className="modal-overlay">
        <div className="modal-content">
          <div className="modal-body" style={{ textAlign: 'center', padding: '2rem' }}>
            Loading versions...
          </div>
        </div>
      </div>
    );
  }

  const selectedVersion = versions.find(v => v.versionId === selectedVersionId);
  const nonLockedVersions = versions.filter(v => !v.isLocked);

  return (
    <div className="modal-overlay">
      <div className="modal-content modal-md">
        <div className="modal-header">
          <h2>Set Current Version</h2>
          <button className="modal-close" onClick={onClose} disabled={saving}>✕</button>
        </div>

        <div className="modal-body">
          {error && <div className="alert alert-error" style={{ marginBottom: '1rem' }}>{error}</div>}

          {nonLockedVersions.length === 0 ? (
            <div className="alert alert-warning">
              No available versions to set as current. All versions are locked.
            </div>
          ) : (
            <>
              <div className="form-group">
                <label>Select Version *</label>
                <p style={{ fontSize: '0.9rem', color: '#7f8c8d', marginBottom: '0.5rem' }}>
                  Choose a version to make current for this plan. Only unlocked versions are available.
                </p>
                <select
                  value={selectedVersionId || ''}
                  onChange={handleVersionChange}
                  disabled={saving || parentLoading}
                  style={{
                    width: '100%',
                    padding: '0.7rem',
                    border: '1px solid #ddd',
                    borderRadius: '4px',
                    fontSize: '0.95rem',
                    backgroundColor: 'white',
                  }}
                >
                  <option value="">-- Select a version --</option>
                  {nonLockedVersions.map((version) => (
                    <option
                      key={version.versionId}
                      value={version.versionId}
                      disabled={version.isCurrent}
                    >
                      v{version.versionNumber}
                      {version.isCurrent ? ' (Current)' : ''}
                      {version.isLocked ? ' (Locked)' : ''}
                      - ${version.priceMonthly?.toFixed(2) || '0.00'}/mo
                      ({version.totalFeatures} features)
                    </option>
                  ))}
                </select>
              </div>

              {selectedVersion && !selectedVersion.isCurrent && (
                <div
                  style={{
                    backgroundColor: '#f0f8ff',
                    border: '1px solid #b3d9ff',
                    borderRadius: '4px',
                    padding: '1rem',
                    marginBottom: '1rem',
                  }}
                >
                  <h4 style={{ margin: '0 0 0.5rem 0', color: '#2c3e50' }}>Version Details</h4>
                  <div style={{ fontSize: '0.9rem', color: '#555' }}>
                    <p style={{ margin: '0.25rem 0' }}>
                      <strong>Version Number:</strong> v{selectedVersion.versionNumber}
                    </p>
                    <p style={{ margin: '0.25rem 0' }}>
                      <strong>Monthly Price:</strong> ${selectedVersion.priceMonthly?.toFixed(2) || '0.00'}
                    </p>
                    {selectedVersion.priceAnnual && (
                      <p style={{ margin: '0.25rem 0' }}>
                        <strong>Annual Price:</strong> ${selectedVersion.priceAnnual?.toFixed(2)}
                      </p>
                    )}
                    {selectedVersion.priceQuarterly != null && <p style={{ margin: '0.25rem 0' }}><strong>Quarterly Price:</strong> ${selectedVersion.priceQuarterly.toFixed(2)}</p>}
                    <p style={{ margin: '0.25rem 0' }}><strong>Available Billing:</strong> {selectedVersion.availableBillingCycles?.join(', ') || 'MONTHLY'}</p>
                    <p style={{ margin: '0.25rem 0' }}>
                      <strong>Features:</strong> {selectedVersion.includedFeatures}/{selectedVersion.totalFeatures}
                    </p>
                    <p style={{ margin: '0.25rem 0' }}>
                      <strong>Created:</strong> {new Date(selectedVersion.createdAt).toLocaleDateString()}
                    </p>
                  </div>
                </div>
              )}

              <div className="form-group">
                <label>Reason (Optional)</label>
                <textarea
                  value={reason}
                  onChange={handleReasonChange}
                  placeholder="Enter reason for changing the current version (optional)"
                  rows="3"
                  disabled={saving || parentLoading}
                  style={{
                    width: '100%',
                    padding: '0.7rem',
                    border: '1px solid #ddd',
                    borderRadius: '4px',
                    fontSize: '0.95rem',
                    fontFamily: 'inherit',
                    resize: 'vertical',
                  }}
                />
              </div>

              <div
                style={{
                  backgroundColor: '#fff3cd',
                  border: '1px solid #ffc107',
                  borderRadius: '4px',
                  padding: '0.75rem',
                  marginBottom: '1rem',
                  fontSize: '0.9rem',
                  color: '#856404',
                }}
              >
                <strong>⚠️ Important:</strong> Changing the current version will affect all new subscriptions.
                Existing subscriptions will continue using their assigned versions.
              </div>
            </>
          )}
        </div>

        <div className="modal-footer">
          <button
            className="btn-secondary"
            onClick={onClose}
            disabled={saving || parentLoading}
          >
            Cancel
          </button>
          {nonLockedVersions.length > 0 && (
            <button
              className="btn-primary"
              onClick={handleSetCurrent}
              disabled={!selectedVersionId || selectedVersionId === currentVersionId || saving || parentLoading}
            >
              {saving ? 'Setting...' : 'Set as Current'}
            </button>
          )}
        </div>
      </div>
    </div>
  );
};

export default SetCurrentVersionModal;
