import { Suspense, lazy } from 'react'
import { BrowserRouter as Router, Navigate, Route, Routes } from 'react-router-dom'
import ProtectedRoute from './components/ProtectedRoute'
import DashboardLayout from './layouts/DashboardLayout'
import { useAuthState } from './hooks/useAuthState'
import { LoadingScreen, ConfirmationProvider } from './components/ui'
import './styles/realtime-animations.css'
import './styles/cross-browser-compatibility.css'
import AdminReports from './pages/Admin/Reports'

const Login = lazy(() => import('./pages/Auth/Login'))
const Register = lazy(() => import('./pages/Auth/Register'))
const MfaVerify = lazy(() => import('./pages/Auth/MfaVerify'))
const OwnerRegistration = lazy(() => import('./pages/Auth/OwnerRegistration'))
const Landing = lazy(() => import('./pages/Public/Landing'))
const Maintenance = lazy(() => import('./pages/Public/Maintenance'))
const PublicSupport = lazy(() => import('./pages/Support/PublicSupport'))
const MySupport = lazy(() => import('./pages/Support/MySupport'))

// Admin imports
const AdminLayout = lazy(() => import('./layouts/AdminLayout'))
const AdminDashboard = lazy(() => import('./pages/Admin/Dashboard'))
const AdminProfile = lazy(() => import('./pages/Admin/Profile'))
const AdminOwners = lazy(() => import('./pages/Admin/Owners'))
const AdminUsers = lazy(() => import('./pages/Admin/Users'))
const AdminOwnerSubscriptions = lazy(() => import('./pages/Admin/OwnerSubscriptions'))
const AdminSubscriptionActivity = lazy(() => import('./pages/Admin/SubscriptionActivity'))
const AdminSystemManagement = lazy(() => import('./pages/Admin/SystemManagement'))
const AdminSettings = lazy(() => import('./pages/Admin/Settings'))
const AdminHostels = lazy(() => import('./pages/Admin/Hostels'))
const AdminTenants = lazy(() => import('./pages/Admin/Tenants'))
const AdminPayments = lazy(() => import('./pages/Admin/Payments'))
const AdminAgreements = lazy(() => import('./pages/Admin/Agreements'))
const AdminSubscriptions = lazy(() => import('./pages/Admin/SubscriptionPlans'))
const AdminSubscriptionVersionCreate = lazy(() => import('./pages/Admin/SubscriptionPlanVersionCreate'))
const AdminSubscriptionVersionManagement = lazy(() => import('./pages/Admin/SubscriptionPlanVersionManagement'))
const AdminSubscriptionVersionEdit = lazy(() => import('./pages/Admin/SubscriptionPlanVersionEdit'))
const AdminFeatureMaster = lazy(() => import('./pages/Admin/FeatureMaster'))
const AdminSupport = lazy(() => import('./pages/Admin/Support'))
const AdminRevenuePayments = lazy(() => import('./pages/Admin/RevenuePayments'))
const AdminAuditSecurity = lazy(() => import('./pages/Admin/AuditSecurity'))
const AdminNotifications = lazy(() => import('./pages/Admin/Notifications'))
const AdminNotificationManagement = lazy(() => import('./pages/Admin/NotificationManagement'))

// Owner imports
const OwnerDashboard = lazy(() => import('./pages/Owner/Dashboard'))
const CreateHostel = lazy(() => import('./pages/Owner/CreateHostel'))
const Hostels = lazy(() => import('./pages/Owner/Hostels'))
const Floors = lazy(() => import('./pages/Owner/Floors'))
const CreateFloorPage = lazy(() => import('./pages/Owner/CreateFloorPage'))
const Rooms = lazy(() => import('./pages/Owner/Rooms'))
const CreateRoomPage = lazy(() => import('./pages/Owner/CreateRoomPage'))
const AgreementsLayout = lazy(() => import('./pages/Owner/Agreements/AgreementsLayout'))
const Plans = lazy(() => import('./pages/Owner/Plans'))
const CreatePlanPage = lazy(() => import('./pages/Owner/CreatePlanPage'))
const PaymentSettings = lazy(() => import('./pages/Owner/PaymentSettings'))
const OwnerOtherCharges = lazy(() => import('./pages/Owner/OtherCharges'))
const OwnerElectricityBills = lazy(() => import('./pages/Owner/ElectricityBills'))
const OwnerSettlements = lazy(() => import('./pages/Owner/Settlements'))
const TenantActivatePage = lazy(() => import('./pages/Tenant/Activate/TenantActivatePage'))
const TenantDashboard = lazy(() => import('./pages/Tenant/Dashboard'))
const TenantAgreements = lazy(() => import('./pages/Tenant/Agreements'))
const TenantOtherCharges = lazy(() => import('./pages/Tenant/OtherCharges'))
const TenantElectricityBills = lazy(() => import('./pages/Tenant/ElectricityBills'))
const TenantSettlements = lazy(() => import('./pages/Tenant/Settlements'))
const CollectionDashboard = lazy(() => import('./pages/Owner/CollectionDashboard'))
const PaymentMonitoring = lazy(() => import('./pages/MCP/PaymentMonitoring'))
const Profile = lazy(() => import('./pages/Profile/Profile'))
const PaymentHistory = lazy(() => import('./pages/PaymentHistory/PaymentHistory'))
const ReminderSettings = lazy(() => import('./pages/Owner/ReminderSettings'))
const PlanExpiryDashboard = lazy(() => import('./pages/Owner/PlanExpiryDashboard'))
const NotificationPreferences = lazy(() => import('./pages/Owner/NotificationPreferences'))
const TenantPlanExpiryNotifications = lazy(() => import('./pages/Tenant/PlanExpiryNotifications'))
const ExtensionRequestsPage = lazy(() => import('./pages/Owner/ExtensionRequests'))
const Subscription = lazy(() => import('./pages/Owner/Subscription'))
const SubscriptionRecovery = lazy(() => import('./pages/Owner/SubscriptionRecovery'))
const MfaSecurity = lazy(() => import('./pages/Settings/MfaSecurity'))

function App() {
  const { isAuthenticated, userRole, authenticate } = useAuthState()

  return (
    <ConfirmationProvider>
      <Router>
        <Suspense fallback={<LoadingScreen />}>
          <Routes>
            <Route path="/login" element={<Login onAuthenticated={authenticate} />} />
            <Route path="/register" element={<Register />} />
            <Route path="/mfa-verify" element={<MfaVerify onAuthenticated={authenticate} />} />
            <Route path="/register-owner" element={<OwnerRegistration />} />
            <Route path="/landing" element={<Landing />} />
            <Route path="/maintenance" element={<Maintenance />} />
            <Route path="/support" element={<PublicSupport />} />
            <Route path="/support/verify" element={<PublicSupport />} />
            <Route path="/support/external" element={<PublicSupport />} />
            <Route path="/tenant/activate" element={<TenantActivatePage />} />

            {/* Admin Routes */}
            <Route
              path="/admin"
              element={
                <ProtectedRoute isAuthenticated={isAuthenticated} userRole={userRole} requiredRole="ADMIN">
                  <AdminLayout />
                </ProtectedRoute>
              }
            >
              <Route path="dashboard" element={<AdminDashboard />} />
              <Route path="profile" element={<AdminProfile />} />
              <Route path="owners" element={<AdminOwners />} />
              <Route path="users" element={<AdminUsers />} />
              <Route path="owner-subscriptions" element={<AdminOwnerSubscriptions />} />
              <Route path="subscription-activity" element={<AdminSubscriptionActivity />} />
              <Route path="hostels" element={<AdminHostels />} />
              <Route path="tenants" element={<AdminTenants />} />
              <Route path="payments" element={<AdminPayments />} />
              <Route path="subscription-plans" element={<AdminSubscriptions />} />
              <Route path="subscription-plans/:planId/versions" element={<AdminSubscriptionVersionManagement />} />
              <Route path="subscription-plans/:planId/versions/create" element={<AdminSubscriptionVersionCreate />} />
              <Route path="subscription-plans/:planId/versions/:versionId/edit" element={<AdminSubscriptionVersionEdit />} />
              <Route path="features" element={<AdminFeatureMaster />} />
              <Route path="agreements" element={<AdminAgreements />} />
              <Route path="support" element={<AdminSupport />} />
              <Route path="notifications" element={<AdminNotifications />} />
              <Route path="notification-management" element={<AdminNotificationManagement />} />
              <Route path="reports" element={<AdminReports/>} />
              <Route path="revenue-payments" element={<AdminRevenuePayments />} />
              <Route path="audit" element={<AdminAuditSecurity />} />
              <Route path="system" element={<AdminSystemManagement />} />
              <Route path="settings" element={<AdminSettings />} />
              <Route path="security" element={<MfaSecurity />} />
            </Route>

            <Route
              path="/owner"
              element={
                <ProtectedRoute isAuthenticated={isAuthenticated} userRole={userRole} requiredRole="OWNER">
                  <DashboardLayout />
                </ProtectedRoute>
              }
            >
              <Route path="dashboard" element={<OwnerDashboard />} />
              <Route path="hostels" element={<Hostels />} />
              <Route path="hostels/create-hostel" element={<CreateHostel />} />
              <Route path="hostels/:hostelId/floors" element={<Floors />} />
              <Route path="hostels/:hostelId/add-floor" element={<CreateFloorPage />} />
              <Route path="hostels/:hostelId/floors/:floorId/rooms" element={<Rooms />} />
              <Route path="hostels/:hostelId/floors/:floorId/add-room" element={<CreateRoomPage />} />
              <Route path="agreements/*" element={<AgreementsLayout />} />
              <Route path="plans" element={<Plans />} />
              <Route path="plans/create" element={<CreatePlanPage />} />
              <Route path="plans/edit" element={<CreatePlanPage />} />
              <Route path="collections" element={<CollectionDashboard />} />
              <Route path="other-charges" element={<OwnerOtherCharges />} />
              <Route path="electricity-bills" element={<OwnerElectricityBills />} />
              <Route path="settlements" element={<OwnerSettlements />} />
              <Route path="payment-settings" element={<PaymentSettings />} />
              <Route path="reminder-settings" element={<ReminderSettings />} />
              <Route path="plan-expiry-dashboard" element={<PlanExpiryDashboard />} />
              <Route path="notification-preferences" element={<NotificationPreferences />} />
              <Route path="extension-requests" element={<ExtensionRequestsPage />} />
              <Route path="subscription" element={<Subscription />} />
              <Route path="subscription/recover" element={<SubscriptionRecovery />} />
              <Route path="support" element={<MySupport />} />
              <Route path="payment-history" element={<PaymentHistory />} />
              <Route path="profile" element={<Profile />} />
              <Route path="security" element={<MfaSecurity />} />
            </Route>

            <Route
              path="/mcp"
              element={
                <ProtectedRoute isAuthenticated={isAuthenticated} userRole={userRole} requiredRole="MCP">
                  <DashboardLayout />
                </ProtectedRoute>
              }
            >
              <Route path="payment-monitoring" element={<PaymentMonitoring />} />
            </Route>

            <Route
              path="/tenant-portal"
              element={
                <ProtectedRoute isAuthenticated={isAuthenticated} userRole={userRole} requiredRole="TENANT">
                  <DashboardLayout />
                </ProtectedRoute>
              }
            >
              <Route path="dashboard" element={<TenantDashboard />} />
              <Route path="agreements" element={<TenantAgreements />} />
              <Route path="other-charges" element={<TenantOtherCharges />} />
              <Route path="electricity-bills" element={<TenantElectricityBills />} />
              <Route path="settlements" element={<TenantSettlements />} />
              <Route path="plan-expiry-notifications" element={<TenantPlanExpiryNotifications />} />
              <Route path="support" element={<MySupport />} />
              <Route path="payment-history" element={<PaymentHistory />} />
              <Route path="profile" element={<Profile />} />
              <Route path="security" element={<MfaSecurity />} />
            </Route>

            <Route
              path="/"
              element={
                isAuthenticated
                  ? <Navigate 
                      to={userRole === 'ADMIN' ? '/admin/dashboard' : userRole === 'TENANT' ? '/tenant-portal/dashboard' : '/owner/dashboard'} 
                      replace 
                    />
                  : <Navigate to="/login" replace />
              }
            />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </Suspense>
      </Router>
    </ConfirmationProvider>
  )
}

export default App
