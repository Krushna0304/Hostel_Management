import { useState, useEffect } from 'react'
import { useNavigate, Outlet, useLocation } from 'react-router-dom'
import { adminNavigation } from '../constants/navigation'
import { Button } from '../components/ui'
import { AdminPreferencesProvider } from '../contexts/AdminPreferencesContext'

const AdminLayout = () => {
  const navigate = useNavigate()
  const location = useLocation()
  const [sidebarOpen, setSidebarOpen] = useState(true)
  const [adminUser, setAdminUser] = useState(null)
  const [profileMenuOpen, setProfileMenuOpen] = useState(false)

  useEffect(() => {
    // Get admin user info from JWT (can be extracted from token later)
    const username = localStorage.getItem('username') || 'Admin'
    setAdminUser({ username })
  }, [])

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
      {/* Sidebar */}
      <div
        className={`${
          sidebarOpen ? 'w-64' : 'w-20'
        } bg-slate-900 text-white transition-all duration-300 overflow-y-auto`}
      >
        {/* Logo/Header */}
        <div className="p-6 border-b border-slate-800">
          <div className="flex items-center justify-between">
            <div className={`${!sidebarOpen && 'hidden'}`}>
              <h1 className="text-xl font-bold">Admin Panel</h1>
              <p className="text-xs text-slate-400">Platform Management</p>
            </div>
            <button
              onClick={() => setSidebarOpen(!sidebarOpen)}
              className="p-1 hover:bg-slate-800 rounded"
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
              <span className="text-lg">
                {item.icon === 'home' && '🏠'}
                {item.icon === 'users' && '👥'}
                {item.icon === 'building' && '🏢'}
                {item.icon === 'credit-card' && '💳'}
                {item.icon === 'document' && '📄'}
                {item.icon === 'bell' && '🔔'}
                {item.icon === 'lock' && '🔐'}
                {item.icon === 'settings' && '⚙️'}
                {item.icon === 'profile' && '👤'}
              </span>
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
      <div className="flex-1 flex flex-col overflow-hidden">
        {/* Header */}
        <header className="bg-white border-b border-slate-200 px-6 py-4 flex items-center justify-between">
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
                  className="block px-4 py-2 text-sm text-slate-700 hover:bg-slate-50 first:rounded-t-lg"
                >
                  My Profile
                </a>
                <a
                  href="/admin/settings"
                  onClick={(e) => {
                    e.preventDefault()
                    navigate('/admin/settings')
                    setProfileMenuOpen(false)
                  }}
                  className="block px-4 py-2 text-sm text-slate-700 hover:bg-slate-50"
                >
                  Settings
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
