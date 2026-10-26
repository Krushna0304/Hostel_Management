import React, { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import adminSubscriptionPlanService from '../../services/adminSubscriptionPlanService';
import ConfirmActionModal from '../../components/Admin/ConfirmActionModal';
import PlanVersionDetailModal from '../../components/Admin/Subscription/PlanVersionDetailModal';
import SetCurrentVersionModal from '../../components/Admin/Subscription/SetCurrentVersionModal';
import './SubscriptionPlanVersion.css';

/**
 * Subscription Plan Version Management Page
 * List, view, edit, and delete versions for a plan
 */
const SubscriptionPlanVersionManagement = () => {
  const { planId } = useParams();
  const navigate = useNavigate();

  const [plan, setPlan] = useState(null);
  const [versions, setVersions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState(null);

  const [pagination, setPagination] = useState({
    totalElements: 0,
    totalPages: 0,
    currentPage: 0,
    pageSize: 10,
    hasNextPage: false,
    hasPreviousPage: false,
  });

  const [pageNumber, setPageNumber] = useState(0);
  const [pageSize] = useState(10);

  const [showDetailModal, setShowDetailModal] = useState(false);
  const [selectedVersion, setSelectedVersion] = useState(null);

  const [showConfirmModal, setShowConfirmModal] = useState(false);
  const [confirmAction, setConfirmAction] = useState(null);
  const [confirmMessage, setConfirmMessage] = useState('');

  const [showSetCurrentModal, setShowSetCurrentModal] = useState(false);

  useEffect(() => {
    fetchPlanDetail();
    fetchVersions();
  }, [planId, pageNumber, pageSize]);

  /**
   * Fetch plan details
   */
  const fetchPlanDetail = async () => {
    try {
      const response = await adminSubscriptionPlanService.getSubscriptionPlanDetail(planId);
      if (response.success) {
        setPlan(response.data);
      } else {
        setError('Failed to load plan details');
      }
    } catch (err) {
      console.error('Error fetching plan:', err);
      setError(err.response?.data?.message || 'Error loading plan details');
    }
  };

  /**
   * Fetch versions for the plan
   */
  const fetchVersions = async () => {
    try {
      setLoading(true);
      const response = await adminSubscriptionPlanService.listPlanVersions(
        planId,
        pageNumber,
        pageSize,
        'versionNumber',
        'DESC'
      );

      if (response.success) {
        const data = response.data;
        setVersions(data.versions || []);
        setPagination({
          totalElements: data.totalElements,
          totalPages: data.totalPages,
          currentPage: data.currentPage,
          pageSize: data.pageSize,
          hasNextPage: data.hasNextPage,
          hasPreviousPage: data.hasPreviousPage,
        });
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
   * Handle view version details
   */
  const handleViewVersion = (version) => {
    setSelectedVersion(version);
    setShowDetailModal(true);
  };

  /**
   * Handle edit version
   */
  const handleEditVersion = (version) => {
    if (version.isLocked) {
      setError('This version is locked and cannot be edited. Create a new version instead.');
      return;
    }
    navigate(`/admin/subscription-plans/${planId}/versions/${version.versionId}/edit`);
  };

  /**
   * Handle delete version
   */
  const handleDeleteVersion = (version) => {
    if (version.isCurrent) {
      setError('The current version cannot be deleted. Create a new version first.');
      return;
    }
    if (version.isLocked) {
      setError('Locked versions cannot be deleted. This version is assigned to owners.');
      return;
    }

    setSelectedVersion(version);
    setConfirmAction('delete');
    setConfirmMessage(
      `Are you sure you want to delete version ${version.versionNumber}? This action cannot be undone.`
    );
    setShowConfirmModal(true);
  };

  /**
   * Handle confirm delete
   */
  const handleConfirmDelete = async () => {
    try {
      setLoading(true);
      const response = await adminSubscriptionPlanService.deletePlanVersion(
        planId,
        selectedVersion.versionId
      );

      if (response.success) {
        setSuccess('Version deleted successfully!');
        setShowConfirmModal(false);
        await fetchVersions();
        setTimeout(() => setSuccess(null), 3000);
      } else {
        setError(response.message || 'Failed to delete version');
      }
    } catch (err) {
      console.error('Error deleting version:', err);
      setError(err.response?.data?.message || 'Error deleting version');
    } finally {
      setLoading(false);
    }
  };

  /**
   * Handle pagination
   */
  const handlePageChange = (direction) => {
    if (direction === 'next' && pagination.hasNextPage) {
      setPageNumber(pageNumber + 1);
    } else if (direction === 'prev' && pagination.hasPreviousPage) {
      setPageNumber(pageNumber - 1);
    }
  };

  return (
    <div className="version-management-page">
      <div className="page-header">
        <div className="header-nav">
          <button className="btn-back" onClick={() => navigate(`/admin/subscription-plans`)}>
            ← Back to Plans
          </button>
        </div>
        <div className="header-title">
          <h1>Manage Versions - {plan?.name}</h1>
          <p>View and manage all versions for this subscription plan</p>
        </div>
      </div>

      {error && <div className="alert alert-error">{error}</div>}
      {success && <div className="alert alert-success">{success}</div>}

      <div className="version-header">
        <div>
          <h2>Plan Versions</h2>
        </div>
        <button
          className="btn-create-version"
          onClick={() => navigate(`/admin/subscription-plans/${planId}/versions/create`)}
          disabled={loading}
        >
          + Create New Version
        </button>
      </div>

      {/* Versions Table */}
      <div className="versions-table-container">
        {loading && versions.length === 0 ? (
          <div style={{ padding: '2rem', textAlign: 'center' }}>
            Loading versions...
          </div>
        ) : versions.length === 0 ? (
          <div className="empty-state">
            <p>No versions created yet for this plan</p>
            <button
              className="btn-create-version"
              onClick={() => navigate(`/admin/subscription-plans/${planId}/versions/create`)}
            >
              Create First Version
            </button>
          </div>
        ) : (
          <>
            <table className="versions-table">
              <thead>
                <tr>
                  <th>Version</th>
                  <th>Monthly Price</th>
                  <th>Quarterly Price</th>
                  <th>Annual Price</th>
                  <th>Features</th>
                  <th>Status</th>
                  <th>Created</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {versions.map((version) => (
                  <tr key={version.versionId} className={version.isLocked ? 'locked' : ''}>
                    <td data-label="Version">
                      <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center' }}>
                        <span>v{version.versionNumber}</span>
                        {version.isCurrent && (
                          <span className="version-badge current">Current</span>
                        )}
                        {version.isLocked && (
                          <span className="version-badge locked">🔒 Locked</span>
                        )}
                      </div>
                    </td>
                    <td data-label="Monthly price">₹{version.priceMonthly?.toFixed(2) || '0.00'}</td>
                    <td data-label="Quarterly price">₹{version.priceQuarterly?.toFixed(2) || '-'}</td>
                    <td data-label="Annual price">₹{version.priceAnnual?.toFixed(2) || '-'}</td>
                    <td data-label="Features">
                      {version.totalFeatures ? (
                        <span className="badge-small">
                          {version.includedFeatures}/{version.totalFeatures}
                        </span>
                      ) : (
                        '-'
                      )}
                    </td>
                    <td data-label="Status">
                      <span className={`status-badge ${version.isCurrent ? 'active' : 'inactive'}`}>
                        {version.isCurrent ? 'Active' : 'Inactive'}
                      </span>
                    </td>
                    <td data-label="Created" className="text-muted">
                      {new Date(version.createdAt).toLocaleDateString()}
                    </td>
                    <td data-label="Actions" className="version-actions-cell">
                      <div className="version-actions">
                        <button
                          className="btn-small btn-info"
                          onClick={() => handleViewVersion(version)}
                          title="View Details"
                          aria-label={`View version ${version.versionNumber} details`}
                        >
                          📋
                        </button>
                        {!version.isCurrent && !version.isLocked && (
                          <button
                            className="btn-small btn-success"
                            onClick={() => setShowSetCurrentModal(true) || setSelectedVersion(version)}
                            title="Set as Current"
                            aria-label={`Set version ${version.versionNumber} as current`}
                          >
                            ⭐
                          </button>
                        )}
                        <button
                          className="btn-small btn-warning"
                          onClick={() => handleEditVersion(version)}
                          disabled={version.isLocked}
                          title={version.isLocked ? 'Locked - Cannot edit' : 'Edit'}
                          aria-label={`Edit version ${version.versionNumber}`}
                        >
                          ✏️
                        </button>
                        <button
                          className="btn-small btn-danger"
                          onClick={() => handleDeleteVersion(version)}
                          disabled={version.isCurrent || version.isLocked}
                          title={
                            version.isCurrent
                              ? 'Current - Cannot delete'
                              : version.isLocked
                              ? 'Locked - Cannot delete'
                              : 'Delete'
                          }
                          aria-label={`Delete version ${version.versionNumber}`}
                        >
                          🗑️
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>

            {/* Pagination */}
            {pagination.totalPages > 1 && (
              <div className="pagination" style={{ padding: '1rem', textAlign: 'center' }}>
                <button
                  onClick={() => handlePageChange('prev')}
                  disabled={!pagination.hasPreviousPage || loading}
                >
                  ← Previous
                </button>
                <span style={{ margin: '0 1rem' }}>
                  Page {pagination.currentPage + 1} of {pagination.totalPages}
                  ({pagination.totalElements} total)
                </span>
                <button
                  onClick={() => handlePageChange('next')}
                  disabled={!pagination.hasNextPage || loading}
                >
                  Next →
                </button>
              </div>
            )}
          </>
        )}
      </div>

      {/* Modals */}
      {showDetailModal && selectedVersion && (
        <PlanVersionDetailModal
          version={selectedVersion}
          planId={planId}
          onClose={() => setShowDetailModal(false)}
          onEdit={() => {
            setShowDetailModal(false);
            handleEditVersion(selectedVersion);
          }}
        />
      )}

      {showConfirmModal && (
        <ConfirmActionModal
          title="Delete Version"
          message={confirmMessage}
          onConfirm={handleConfirmDelete}
          onCancel={() => setShowConfirmModal(false)}
          loading={loading}
          isDangerous={true}
        />
      )}

      {showSetCurrentModal && selectedVersion && (
        <SetCurrentVersionModal
          planId={planId}
          currentVersionId={versions.find(v => v.isCurrent)?.versionId}
          onClose={() => setShowSetCurrentModal(false)}
          onSuccess={() => {
            setSuccess('Current version updated successfully!');
            setShowSetCurrentModal(false);
            fetchVersions();
            setTimeout(() => setSuccess(null), 3000);
          }}
          loading={loading}
        />
      )}
    </div>
  );
};

export default SubscriptionPlanVersionManagement;
