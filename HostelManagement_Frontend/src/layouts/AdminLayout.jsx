import { useState, useEffect } from 'react'
import { useNavigate, Outlet, useLocation } from 'react-router-dom'
import { adminNavigation } from '../constants/navigation'
import { Button } from '../components/ui'
import { AdminPreferencesProvider } from '../contexts/AdminPreferencesContext'
import {
  ActivityIcon,
  BellIcon,
  BuildingIcon,
  ChartIcon,
  CreditCardIcon,
  DocumentIcon,
  HeadsetIcon,
  HistoryIcon,
  HomeIcon,
  ProfileIcon,
  ReceiptIcon,
  ServerIcon,
  SettingsIcon,
  ShieldCheckIcon,
  SlidersHorizontalIcon,
  UsersIcon,
  WalletIcon,
} from '../components/icons/AppIcons'

const iconMap = {
  home: HomeIcon,
  users: UsersIcon,
  building: BuildingIcon,
  'credit-card': CreditCardIcon,
  document: DocumentIcon,
  bell: BellIcon,
  settings: SettingsIcon,
  profile: ProfileIcon,
  activity: ActivityIcon,
  wallet: WalletIcon,
  'file-text': DocumentIcon,
  headset: HeadsetIcon,
  chart: ChartIcon,
  'chart-no-axes-combined': ChartIcon,
  'shield-check': ShieldCheckIcon,
  server: ServerIcon,
  'user-round': ProfileIcon,
  'sliders-horizontal': SlidersHorizontalIcon,
  history: HistoryIcon,
  receipt: ReceiptIcon,
}

const AdminLayout = () => {
  const navigate = useNavigate()
  const location = useLocation()
  const [sidebarOpen, setSidebarOpen] = useState(true)
  const [mobileOpen, setMobileOpen] = useState(false)
  const [adminUser, setAdminUser] = useState(null)
  const [profileMenuOpen, setProfileMenuOpen] = useState(false)

  useEffect(() => {
    // Get admin user info from JWT (can be extracted from token later)
    const username = localStorage.getItem('username') || 'Admin'
    setAdminUser({ username })
  }, [])

  // Close mobile drawer on route change
  useEffect(() => {
    setMobileOpen(false)
  }, [location.pathname])

  const handleLogout = () => {
    localStorage.removeItem('authToken')
    localStorage.removeItem('userRole')
    localStorage.removeItem('username')
    navigate('/login')
  }

  const isActive = (path) => location.pathname === path

  return (
    <AdminPreferencesProvider>
    <div className="flex h-screen bg-slate-50">

      {/* Mobile overlay backdrop */}
      {mobileOpen && (
        <div
          className="fixed inset-0 z-40 bg-slate-950/40 md:hidden"
          onClick={() => setMobileOpen(false)}
          aria-hidden="true"
        />
      )}

      {/* Sidebar */}
      <div
        className={[
          // base styles
          'fixed inset-y-0 left-0 z-50 h-full bg-slate-900 text-white transition-all duration-300 overflow-y-auto',
          // mobile: full width, slide in/out
          'w-64',
          mobileOpen ? 'translate-x-0' : '-translate-x-full',
          // desktop: always visible, width toggled by sidebarOpen
          sidebarOpen ? 'md:translate-x-0 md:w-64' : 'md:translate-x-0 md:w-20',
        ].join(' ')}
      >
        {/* Logo/Header */}
        <div className="p-6 border-b border-slate-800">
          <div className="flex items-center justify-between">
            <div className={`${!sidebarOpen && 'hidden md:hidden'}`}>
              <h1 className="text-xl font-bold">Admin Panel</h1>
              <p className="text-xs text-slate-400">Platform Management</p>
            </div>
            {/* Desktop collapse toggle */}
            <button
              onClick={() => setSidebarOpen(!sidebarOpen)}
              className="p-1 hover:bg-slate-800 rounded hidden md:block"
              title={sidebarOpen ? 'Collapse' : 'Expand'}
            >
              <svg
                className="w-5 h-5"
                fill="none"
                stroke="currentColor"
                viewBox="0 0 24 24"
              >
                <path
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  strokeWidth={2}
                  d={sidebarOpen ? 'M15 19l-7-7 7-7' : 'M9 5l7 7-7 7'}
                />
              </svg>
            </button>
            {/* Mobile close button */}
            <button
              onClick={() => setMobileOpen(false)}
              className="p-1 hover:bg-slate-800 rounded md:hidden"
              aria-label="Close navigation"
            >
              <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M6 18L18 6M6 6l12 12" />
              </svg>
            </button>
          </div>
        </div>

        {/* Navigation */}
        <nav className="p-4 space-y-2">
          {adminNavigation.map((item) => (
            <a
              key={item.to}
              href={item.to}
              onClick={(e) => {
                e.preventDefault()
                navigate(item.to)
              }}
              className={`flex items-center px-4 py-3 rounded-lg transition-colors ${
                isActive(item.to)
                  ? 'bg-blue-600 text-white'
                  : 'text-slate-300 hover:bg-slate-800'
              }`}
              title={!sidebarOpen ? item.label : ''}
            >
              {(() => {
                const IconComponent = iconMap[item.icon]
                return IconComponent
                  ? <IconComponent className="h-5 w-5 shrink-0" />
                  : <span className="h-5 w-5 shrink-0" />
              })()}
              {sidebarOpen && (
                <div className="ml-3">
                  <p className="text-sm font-medium">{item.label}</p>
                  <p className="text-xs text-slate-400">{item.description}</p>
                </div>
              )}
            </a>
          ))}
        </nav>
      </div>

      {/* Main Content */}
      <div className={`flex-1 flex flex-col overflow-hidden transition-all duration-300 ${
        sidebarOpen ? 'md:ml-64' : 'md:ml-20'
      }`}>
        {/* Header */}
        <header className="bg-white border-b border-slate-200 px-6 py-4 flex items-center justify-between">
          {/* Hamburger — mobile only */}
          <button
            onClick={() => setMobileOpen(true)}
            className="p-2 rounded-lg hover:bg-slate-100 transition-colors md:hidden"
            aria-label="Open navigation"
          >
            <svg className="w-6 h-6 text-slate-700" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M4 6h16M4 12h16M4 18h16" />
            </svg>
          </button>

          <div>
            <h1 className="text-2xl font-bold text-slate-900">Admin Dashboard</h1>
            <p className="text-sm text-slate-500">Platform Administration & Management</p>
          </div>

          {/* Profile Menu */}
          <div className="relative">
            <button
              onClick={() => setProfileMenuOpen(!profileMenuOpen)}
              className="flex items-center space-x-2 px-4 py-2 rounded-lg hover:bg-slate-100 transition-colors"
            >
              <div className="w-8 h-8 bg-blue-600 rounded-full flex items-center justify-center text-white font-bold">
                {adminUser?.username?.[0]?.toUpperCase() || 'A'}
              </div>
              <span className="text-sm font-medium text-slate-700">{adminUser?.username || 'Admin'}</span>
              <svg
                className={`w-4 h-4 text-slate-400 transition-transform ${
                  profileMenuOpen ? 'rotate-180' : ''
                }`}
                fill="none"
                stroke="currentColor"
                viewBox="0 0 24 24"
              >
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M19 14l-7 7m0 0l-7-7m7 7V3" />
              </svg>
            </button>

            {/* Profile Dropdown */}
            {profileMenuOpen && (
              <div className="absolute right-0 mt-2 w-48 bg-white rounded-lg shadow-lg border border-slate-200 z-50">
                <a
                  href="/admin/profile"
                  onClick={(e) => {
                    e.preventDefault()
                    navigate('/admin/profile')
                    setProfileMenuOpen(false)
                  }}
                  className="flex items-center gap-3 px-4 py-2.5 text-sm text-slate-700 hover:bg-slate-50 first:rounded-t-lg"
                >
                  <ProfileIcon className="w-4 h-4" />
                  <span>My Profile</span>
                </a>
                <a
                  href="/admin/security"
                  onClick={(e) => {
                    e.preventDefault()
                    navigate('/admin/security')
                    setProfileMenuOpen(false)
                  }}
                  className="flex items-center gap-3 px-4 py-2.5 text-sm text-slate-700 hover:bg-slate-50"
                >
                  <ShieldCheckIcon className="w-4 h-4" />
                  <span>Security</span>
                </a>
                <a
                  href="/admin/settings"
                  onClick={(e) => {
                    e.preventDefault()
                    navigate('/admin/settings')
                    setProfileMenuOpen(false)
                  }}
                  className="flex items-center gap-3 px-4 py-2.5 text-sm text-slate-700 hover:bg-slate-50"
                >
                  <SettingsIcon className="w-4 h-4" />
                  <span>Settings</span>
                </a>
                <button
                  onClick={() => {
                    handleLogout()
                    setProfileMenuOpen(false)
                  }}
                  className="w-full text-left px-4 py-2 text-sm text-red-600 hover:bg-slate-50 last:rounded-b-lg"
                >
                  Logout
                </button>
              </div>
            )}
          </div>
        </header>

        {/* Page Content */}
        <main className="flex-1 overflow-auto p-6">
          <Outlet />
        </main>
      </div>
    </div>
    </AdminPreferencesProvider>
  )
}

export default AdminLayout
