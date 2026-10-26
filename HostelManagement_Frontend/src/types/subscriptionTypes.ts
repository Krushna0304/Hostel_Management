/**
 * Subscription Management TypeScript Types
 * Matches the new backend subscription architecture with versioned plans and dynamic features
 */

export type FeatureValueType = 'BOOLEAN' | 'LIMIT';

/**
 * Feature Request - used when creating/updating plan versions
 */
export interface FeatureRequest {
  featureCode: string;
  featureName: string;
  description?: string;
  valueType: FeatureValueType;
  isIncluded: boolean;
  limitValue?: number; // Only for LIMIT type
}

/**
 * Feature Info - returned from API
 */
export interface FeatureInfo {
  id: string;
  featureCode: string;
  featureName: string;
  description?: string;
  valueType: FeatureValueType;
  isIncluded: boolean;
  limitValue?: number;
}

/**
 * Create Plan Request - minimal plan creation
 */
export interface CreatePlanRequest {
  name: string;
  slug: string;
  description?: string;
  isCustom?: boolean;
  isDefaultPlan?: boolean;
  metadata?: Record<string, any>;
}

/**
 * Update Plan Request
 */
export interface UpdatePlanRequest {
  name?: string;
  description?: string;
  isCustom?: boolean;
  isDefaultPlan?: boolean;
  metadata?: Record<string, any>;
}

/**
 * Create Plan Version Request - pricing and features
 */
export interface CreatePlanVersionRequest {
  priceMonthly: number;
  priceQuarterly?: number;
  priceAnnual?: number;
  trialDays?: number;
  gracePeriodDays?: number;
  features: FeatureRequest[];
  metadata?: Record<string, any>;
}

/**
 * Update Plan Version Request
 */
export interface UpdatePlanVersionRequest {
  priceMonthly?: number;
  priceQuarterly?: number;
  priceAnnual?: number;
  trialDays?: number;
  gracePeriodDays?: number;
  features?: FeatureRequest[];
  metadata?: Record<string, any>;
}

/**
 * Activation Request
 */
export interface ActivationRequest {
  isActive: boolean;
  reason?: string;
}

/**
 * Set Current Version Request
 */
export interface SetCurrentVersionRequest {
  versionId: string;
  reason?: string;
}

/**
 * Plan Summary - listing view
 */
export interface PlanSummary {
  id: string;
  name: string;
  slug: string;
  description?: string;
  isActive: boolean;
  isCustom: boolean;
  isDefaultPlan: boolean;
  currentVersionId?: string;
  currentVersionNumber?: number;
  priceMonthly?: number;
  priceQuarterly?: number;
  priceAnnual?: number;
  availableBillingCycles?: string[];
  trialDays?: number;
  gracePeriodDays?: number;
  totalFeatures?: number;
  includedFeatures?: number;
  createdAt: string;
  updatedAt: string;
}

/**
 * Plan Detail - full plan information
 */
export interface PlanDetail {
  id: string;
  name: string;
  slug: string;
  description?: string;
  isActive: boolean;
  isCustom: boolean;
  isDefaultPlan: boolean;
  metadata?: Record<string, any>;
  currentVersionId?: string;
  currentVersionNumber?: number;
  priceMonthly?: number;
  priceQuarterly?: number;
  priceAnnual?: number;
  availableBillingCycles?: string[];
  trialDays?: number;
  gracePeriodDays?: number;
  versionLocked?: boolean;
  features?: FeatureInfo[];
  createdAt: string;
  updatedAt: string;
  createdByName?: string;
  updatedByName?: string;
}

/**
 * Plan Version Summary - for version listings
 */
export interface PlanVersionSummary {
  versionId: string;
  planId: string;
  planName: string;
  versionNumber: number;
  priceMonthly: number;
  priceQuarterly?: number;
  priceAnnual?: number;
  availableBillingCycles: string[];
  trialDays?: number;
  gracePeriodDays?: number;
  isCurrent: boolean;
  isLocked: boolean;
  totalFeatures?: number;
  includedFeatures?: number;
  createdAt: string;
}

/**
 * Plan Version Detail - full version information
 */
export interface PlanVersionDetail {
  versionId: string;
  planId: string;
  planName: string;
  versionNumber: number;
  priceMonthly: number;
  priceQuarterly?: number;
  priceAnnual?: number;
  availableBillingCycles: string[];
  trialDays?: number;
  gracePeriodDays?: number;
  isCurrent: boolean;
  isLocked: boolean;
  features: FeatureInfo[];
  metadata?: Record<string, any>;
  createdAt: string;
  updatedAt: string;
}

/**
 * Plan Filter for list queries
 */
export interface PlanFilter {
  search?: string;
  isActive?: boolean;
  isCustom?: boolean;
  pageNumber?: number;
  pageSize?: number;
  sortBy?: string;
  sortDirection?: string;
}

/**
 * Plan List Response - paginated plans
 */
export interface PlanListResponse {
  plans: PlanSummary[];
  totalElements: number;
  totalPages: number;
  currentPage: number;
  pageSize: number;
  hasNextPage: boolean;
  hasPreviousPage: boolean;
}

/**
 * Plan Version List Response - paginated versions
 */
export interface PlanVersionListResponse {
  versions: PlanVersionSummary[];
  totalElements: number;
  totalPages: number;
  currentPage: number;
  pageSize: number;
  hasNextPage: boolean;
  hasPreviousPage: boolean;
}

/**
 * Action Response - generic action result
 */
export interface ActionResponse {
  success: boolean;
  message: string;
  planId?: string;
  versionId?: string;
  timestamp?: string;
}

/**
 * Plan Statistics Response
 */
export interface PlanStatisticsResponse {
  totalPlans: number;
  activePlans: number;
  inactivePlans: number;
  customPlans: number;
  defaultPlans: number;
  totalVersions: number;
  activeVersions: number;
  totalSubscriptions: number;
  avgPriceMonthly: number;
  timestamp?: string;
}

/**
 * API Response Wrapper
 */
export interface ApiResponse<T> {
  success: boolean;
  message?: string;
  data?: T;
  timestamp?: string;
}

/**
 * Feature validation state for forms
 */
export interface FeatureValidationError {
  featureIndex: number;
  field: keyof FeatureRequest;
  error: string;
}

/**
 * Form state for version creation
 */
export interface VersionFormState {
  priceMonthly: string;
  priceQuarterly: string;
  priceAnnual: string;
  trialDays: string;
  gracePeriodDays: string;
  features: FeatureRequest[];
  metadata?: Record<string, any>;
}

/**
 * Form state for plan creation
 */
export interface PlanFormState {
  name: string;
  slug: string;
  description: string;
  isCustom: boolean;
  isDefaultPlan: boolean;
  metadata?: Record<string, any>;
}
