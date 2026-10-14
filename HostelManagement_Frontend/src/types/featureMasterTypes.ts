/**
 * Feature Master Types
 * TypeScript definitions for Feature Master API
 */

export enum FeatureValueType {
  BOOLEAN = 'BOOLEAN',
  LIMIT = 'LIMIT'
}

/**
 * Feature Master entity - core feature definition
 */
export interface FeatureMaster {
  featureMasterId: string
  featureCode: string
  featureName: string
  featureDescription?: string
  valueType: FeatureValueType
  isActive: boolean
  createdAt: string
  updatedAt: string
}

/**
 * Feature list item (used in tables/lists)
 */
export interface FeatureListItem {
  featureMasterId: string
  featureCode: string
  featureName: string
  featureDescription?: string
  valueType: FeatureValueType
  isActive: boolean
  createdAt: string
}

/**
 * Request DTO for creating a new feature
 */
export interface CreateFeatureRequest {
  featureCode: string
  featureName: string
  featureDescription?: string
  valueType?: FeatureValueType
}

/**
 * Request DTO for updating a feature
 */
export interface UpdateFeatureRequest {
  featureName?: string
  featureDescription?: string
  valueType?: FeatureValueType
}

/**
 * Response DTO for feature creation
 */
export interface FeatureCreateResponse {
  featureMasterId: string
  featureCode: string
  featureName: string
  isActive: boolean
  createdAt: string
  message: string
}

/**
 * Response DTO for feature update
 */
export interface FeatureUpdateResponse {
  featureMasterId: string
  featureCode: string
  featureName: string
  updatedAt: string
  message: string
}

/**
 * Response DTO for feature status change
 */
export interface FeatureStatusResponse {
  featureMasterId: string
  featureCode: string
  isActive: boolean
  updatedAt: string
  message: string
}

/**
 * Response DTO for feature deletion
 */
export interface FeatureDeleteResponse {
  featureMasterId: string
  featureCode?: string
  deletedAt: string
  message: string
}

/**
 * Response DTO for feature statistics
 */
export interface FeatureStatisticsResponse {
  totalFeatures: number
  activeFeatures: number
  inactiveFeatures: number
}

/**
 * Pagination info
 */
export interface PaginationInfo {
  totalElements: number
  totalPages: number
  currentPage: number
  pageSize: number
  hasNextPage: boolean
  hasPreviousPage: boolean
}

/**
 * Generic API response wrapper
 */
export interface ApiResponse<T> {
  success: boolean
  data: T
  pagination?: PaginationInfo
  timestamp?: string
  message?: string
}

/**
 * Feature list response with pagination
 */
export interface FeatureListResponse extends ApiResponse<FeatureListItem[]> {
  pagination: PaginationInfo
}

/**
 * Feature detail response
 */
export interface FeatureDetailResponse extends ApiResponse<FeatureMaster> {}

/**
 * Create/Update/Delete/Status response
 */
export interface FeatureActionResponse<T> extends ApiResponse<T> {
  message: string
}

/**
 * Component state for feature management
 */
export interface FeatureMasterState {
  features: FeatureMaster[]
  loading: boolean
  error: string | null
  success: string | null
  currentPage: number
  pageSize: number
  totalPages: number
  totalElements: number
  searchTerm: string
  showModal: boolean
  editingFeature: FeatureMaster | null
}

/**
 * Table column configuration
 */
export interface TableColumn {
  key: string
  label: string
  sortable?: boolean
  width?: string
  render?: (value: any, item: FeatureMaster) => React.ReactNode
}

/**
 * Filter options
 */
export interface FilterOptions {
  status?: 'all' | 'active' | 'inactive'
  valueType?: FeatureValueType | 'all'
  search?: string
}
