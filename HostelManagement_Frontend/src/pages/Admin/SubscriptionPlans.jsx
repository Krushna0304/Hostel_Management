import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import adminSubscriptionPlanService from '../../services/adminSubscriptionPlanService';
import './SubscriptionPlans.css';
import CreatePlanModal from '../../components/Admin/Subscription/CreatePlanModal';
import PlanDetailModal from '../../components/Admin/Subscription/PlanDetailModal';
import ConfirmActionModal from '../../components/Admin/ConfirmActionModal';

/**
 * Admin Subscription Plans Management Page
 * Features: List plans, Create plan, View details, Manage versions, Activate/Deactivate, Delete
 */
const SubscriptionPlans = () => {
  const navigate = useNavigate();

  // State management
  const [plans, setPlans] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [success, setSuccess] = useState(null);

  // Filters and pagination
  const [filters, setFilters] = useState({
    search: '',
    isActive: null,
    isCustom: null,
    page: 0,
    size: 10,
    sortBy: 'createdAt',
    sortDir: 'DESC',
  });

  // Pagination info
  const [pagination, setPagination] = useState({
    totalElements: 0,
    totalPages: 0,
    currentPage: 0,
    pageSize: 10,
    hasNextPage: false,
    hasPreviousPage: false,
  });

  // Modal states
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [showDetailModal, setShowDetailModal] = useState(false);
  const [showConfirmModal, setShowConfirmModal] = useState(false);

  // Selected plan for actions
  const [selectedPlan, setSelectedPlan] = useState(null);
  const [confirmAction, setConfirmAction] = useState(null);
  const [confirmMessage, setConfirmMessage] = useState('');

  // Statistics
  const [statistics, setStatistics] = useState(null);

  // Load plans on mount and filter changes
  useEffect(() => {
    fetchPlans();
    fetchStatistics();
  }, [filters]);

  /**
   * Fetch subscription plans list
   */
  const fetchPlans = async () => {
    try {
      setLoading(true);
      setError(null);

      const response = await adminSubscriptionPlanService.listSubscriptionPlans({
        search: filters.search || undefined,
        isActive: filters.isActive,
        isCustom: filters.isCustom,
        page: filters.page,
        size: filters.size,
        sortBy: filters.sortBy,
        sortDir: filters.sortDir,
      });

      if (response.success) {
        const data = response.data;
        setPlans(data.plans || []);
        setPagination({
          totalElements: data.totalElements,
          totalPages: data.totalPages,
          currentPage: data.currentPage,
          pageSize: data.pageSize,
          hasNextPage: data.hasNextPage,
          hasPreviousPage: data.hasPreviousPage,
        });
      } else {
        setError(response.message || 'Failed to load subscription plans');
      }
    } catch (err) {
      console.error('Error fetching plans:', err);
      setError(err.response?.data?.message || 'Error loading subscription plans');
    } finally {
      setLoading(false);
    }
  };

  /**
   * Fetch subscription plan statistics
   */
  const fetchStatistics = async () => {
    try {
      const response = await adminSubscriptionPlanService.getSubscriptionPlanStatistics();
      if (response.success) {
        setStatistics(response.data);
      }
    } catch (err) {
      console.error('Error fetching statistics:', err);
    }
  };

  /**
   * Handle search input change
   */
  const handleSearchChange = (e) => {
    setFilters({ ...filters, search: e.target.value, page: 0 });
  };

  /**
   * Handle filter change
   */
  const handleFilterChange = (key, value) => {
    setFilters({ ...filters, [key]: value, page: 0 });
  };

  /**
   * Handle sort change
   */
  const handleSortChange = (sortBy) => {
    const newDirection =
      filters.sortBy === sortBy && filters.sortDir === 'ASC' ? 'DESC' : 'ASC';
    setFilters({ ...filters, sortBy, sortDir: newDirection });
  };

  /**
   * Handle pagination
   */
  const handlePageChange = (direction) => {
    if (direction === 'next' && pagination.hasNextPage) {
      setFilters({ ...filters, page: filters.page + 1 });
    } else if (direction === 'prev' && pagination.hasPreviousPage) {
      setFilters({ ...filters, page: filters.page - 1 });
    }
  };

  /**
   * Handle create plan - only creates logical plan, then navigate to version creation
   */
  const handleCreatePlan = async (planData) => {
    try {
      setLoading(true);
      const response = await adminSubscriptionPlanService.createSubscriptionPlan(planData);

      if (response.success) {
        setSuccess('Subscription plan created successfully!');
        setShowCreateModal(false);
        await fetchPlans();
        await fetchStatistics();
        
        // Navigate to version creation for the new plan
        const newPlanId = response.data?.planId;
        if (newPlanId) {
          setTimeout(() => {
            navigate(`/admin/subscription-plans/${newPlanId}/versions/create`);
          }, 1500);
        }
        
        setTimeout(() => setSuccess(null), 3000);
      } else {
        setError(response.message || 'Failed to create subscription plan');
      }
    } catch (err) {
      console.error('Error creating plan:', err);
      setError(err.response?.data?.message || 'Error creating subscription plan');
    } finally {
      setLoading(false);
    }
  };

  /**
   * Handle view plan details
   */
  const handleViewDetails = (plan) => {
    setSelectedPlan(plan);
    setShowDetailModal(true);
  };

  /**
   * Handle activate/deactivate plan
   */
  const handleToggleStatus = (plan) => {
    setSelectedPlan(plan);
    setConfirmAction(plan.isActive ? 'deactivate' : 'activate');
    setConfirmMessage(
      plan.isActive
        ? `Are you sure you want to deactivate the plan "${plan.name}"?`
        : `Are you sure you want to activate the plan "${plan.name}"?`
    );
    setShowConfirmModal(true);
  };

  /**
   * Handle delete plan
   */
  const handleDeletePlan = (plan) => {
    setSelectedPlan(plan);
    setConfirmAction('delete');
    setConfirmMessage(
      `Are you sure you want to delete the plan "${plan.name}"? This action cannot be undone.`
    );
    setShowConfirmModal(true);
  };

  /**
   * Handle confirm action
   */
  const handleConfirmAction = async () => {
    try {
      setLoading(true);
      let response;

      if (confirmAction === 'activate') {
        response = await adminSubscriptionPlanService.activateSubscriptionPlan(selectedPlan.id);
      } else if (confirmAction === 'deactivate') {
        response = await adminSubscriptionPlanService.deactivateSubscriptionPlan(selectedPlan.id);
      } else if (confirmAction === 'delete') {
        response = await adminSubscriptionPlanService.deleteSubscriptionPlan(selectedPlan.id);
      }

      if (response.success) {
        setSuccess(response.message || 'Action completed successfully!');
        setShowConfirmModal(false);
        await fetchPlans();
        await fetchStatistics();
        setTimeout(() => setSuccess(null), 3000);
      } else {
        setError(response.message || 'Failed to complete action');
      }
    } catch (err) {
      console.error('Error in action:', err);
      setError(err.response?.data?.message || 'Error completing action');
    } finally {
      setLoading(false);
    }
  };

  /**
   * Navigate to manage versions
   */
  const handleManageVersions = (plan) => {
    navigate(`/admin/subscription-plans/${plan.id}/versions`);
  };

  /**
   * Clear filters
   */
  const handleClearFilters = () => {
    setFilters({
      search: '',
      isActive: null,
      isCustom: null,
      page: 0,
      size: 10,
      sortBy: 'createdAt',
      sortDir: 'DESC',
    });
  };

  return (
    <div className="subscription-plans-container">
      {/* Header */}
      <div className="plans-header">
        <div className="header-title">
          <h1>Subscription Plans</h1>
          <p>Manage subscription plans, features, and pricing</p>
        </div>
        <button
          className="btn-primary"
          onClick={() => setShowCreateModal(true)}
          disabled={loading}
        >
          + Create Plan
        </button>
      </div>

      {/* Statistics Cards */}
      {statistics && (
        <div className="statistics-grid">
          <div className="stat-card">
            <div className="stat-value">{statistics.totalPlans}</div>
            <div className="stat-label">Total Plans</div>
          </div>
          <div className="stat-card active">
            <div className="stat-value">{statistics.activePlans}</div>
            <div className="stat-label">Active Plans</div>
          </div>
          <div className="stat-card inactive">
            <div className="stat-value">{statistics.inactivePlans}</div>
            <div className="stat-label">Inactive Plans</div>
          </div>
          <div className="stat-card">
            <div className="stat-value">{statistics.totalVersions}</div>
            <div className="stat-label">Total Versions</div>
          </div>
          <div className="stat-card">
            <div className="stat-value">{statistics.totalSubscriptions}</div>
            <div className="stat-label">Total Subscriptions</div>
          </div>
        </div>
      )}

      {/* Alerts */}
      {error && <div className="alert alert-error">{error}</div>}
      {success && <div className="alert alert-success">{success}</div>}

      {/* Filters */}
      <div className="filters-section">
        <div className="search-box">
          <input
            type="text"
            placeholder="Search plans by name or slug..."
            value={filters.search}
            onChange={handleSearchChange}
            disabled={loading}
          />
        </div>

        <div className="filter-controls">
          <select
            value={filters.isActive === null ? '' : filters.isActive}
            onChange={(e) =>
              handleFilterChange('isActive', e.target.value === '' ? null : e.target.value === 'true')
            }
            disabled={loading}
          >
            <option value="">All Status</option>
            <option value="true">Active</option>
            <option value="false">Inactive</option>
          </select>

          <select
            value={filters.isCustom === null ? '' : filters.isCustom}
            onChange={(e) =>
              handleFilterChange('isCustom', e.target.value === '' ? null : e.target.value === 'true')
            }
            disabled={loading}
          >
            <option value="">All Types</option>
            <option value="true">Custom</option>
            <option value="false">Standard</option>
          </select>

          <button className="btn-secondary" onClick={handleClearFilters} disabled={loading}>
            Clear Filters
          </button>
        </div>
      </div>

      {/* Plans Table */}
      <div className="plans-table-container">
        {loading && plans.length === 0 ? (
          <div className="loading">Loading subscription plans...</div>
        ) : plans.length === 0 ? (
          <div className="empty-state">
            <p>No subscription plans found</p>
            <button className="btn-primary" onClick={() => setShowCreateModal(true)}>
              Create First Plan
            </button>
          </div>
        ) : (
          <>
            <table className="plans-table">
              <thead>
                <tr>
                  <th onClick={() => handleSortChange('name')}>
                    Name {filters.sortBy === 'name' && `↓`}
                  </th>
                  <th>Slug</th>
                  <th>Current Version</th>
                  <th>Monthly Price</th>
                  <th>Features</th>
                  <th>Status</th>
                  <th>Type</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {plans.map((plan) => (
                  <tr key={plan.id} className={!plan.isActive ? 'inactive' : ''}>
                    <td className="plan-name">
                      {plan.name}
                      {plan.isDefaultPlan && <span className="default-label">Default</span>}
                    </td>
                    <td className="plan-slug">
                      <code>{plan.slug}</code>
                    </td>
                    <td className="plan-version">
                      {plan.currentVersionNumber ? `v${plan.currentVersionNumber}` : 'No version'}
                    </td>
                    <td className="plan-price">
                      {plan.priceMonthly ? `$${plan.priceMonthly.toFixed(2)}/mo` : '-'}
                    </td>
                    <td className="plan-features">
                      {plan.totalFeatures ? (
                        <span className="badge">
                          {plan.includedFeatures}/{plan.totalFeatures}
                        </span>
                      ) : (
                        '-'
                      )}
                    </td>
                    <td className="plan-status">
                      <span className={`status-badge ${plan.isActive ? 'active' : 'inactive'}`}>
                        {plan.isActive ? 'Active' : 'Inactive'}
                      </span>
                    </td>
                    <td className="plan-type">
                      <span className={`type-badge ${plan.isCustom ? 'custom' : 'standard'}`}>
                        {plan.isCustom ? 'Custom' : 'Standard'}
                      </span>
                    </td>
                    <td className="plan-actions">
                      <button
                        className="btn-small btn-info"
                        onClick={() => handleViewDetails(plan)}
                        title="View Details"
                      >
                        📋
                      </button>
                      <button
                        className="btn-small btn-warning"
                        onClick={() => handleManageVersions(plan)}
                        title="Manage Versions"
                      >
                        ⚙️
                      </button>
                      <button
                        className={`btn-small ${plan.isActive ? 'btn-danger' : 'btn-success'}`}
                        onClick={() => handleToggleStatus(plan)}
                        title={plan.isActive ? 'Deactivate' : 'Activate'}
                      >
                        {plan.isActive ? '🔒' : '🔓'}
                      </button>
                      {plan.isCustom && (
                        <button
                          className="btn-small btn-error"
                          onClick={() => handleDeletePlan(plan)}
                          title="Delete"
                        >
                          🗑️
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>

            {/* Pagination */}
            <div className="pagination">
              <button
                onClick={() => handlePageChange('prev')}
                disabled={!pagination.hasPreviousPage || loading}
              >
                ← Previous
              </button>
              <span className="page-info">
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
          </>
        )}
      </div>

      {/* Modals */}
      {showCreateModal && (
        <CreatePlanModal
          onClose={() => setShowCreateModal(false)}
          onSubmit={handleCreatePlan}
          loading={loading}
        />
      )}

      {showDetailModal && selectedPlan && (
        <PlanDetailModal
          plan={selectedPlan}
          onClose={() => setShowDetailModal(false)}
          onManageVersions={() => {
            setShowDetailModal(false);
            handleManageVersions(selectedPlan);
          }}
          onToggleStatus={() => {
            setShowDetailModal(false);
            handleToggleStatus(selectedPlan);
          }}
        />
      )}

      {showConfirmModal && (
        <ConfirmActionModal
          title={confirmAction === 'delete' ? 'Delete Plan' : 'Confirm Action'}
          message={confirmMessage}
          onConfirm={handleConfirmAction}
          onCancel={() => setShowConfirmModal(false)}
          loading={loading}
          isDangerous={confirmAction === 'delete'}
        />
      )}
    </div>
  );
};

export default SubscriptionPlans;
