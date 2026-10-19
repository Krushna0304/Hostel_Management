import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { PageHeader, Button } from '../../components/ui'
import apiClient from '../../services/apiClient'
import authService from '../../services/authService'
import EditProfileModal from '../../components/Admin/EditProfileModal'
import ChangePasswordModal from '../../components/Admin/ChangePasswordModal'

const AdminProfile = () => {
  const [profile, setProfile] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [showEditModal, setShowEditModal] = useState(false)
  const [showPasswordModal, setShowPasswordModal] = useState(false)
  const [successMessage, setSuccessMessage] = useState('')
  const [mfaStatus, setMfaStatus] = useState(null)
  const [mfaLoading, setMfaLoading] = useState(false)
  const navigate = useNavigate()

  useEffect(() => {
    fetchProfile()
  }, [])

  useEffect(() => {
    if (profile) {
      fetchMfaStatus()
    }
  }, [profile])

  const fetchProfile = async () => {
    try {
      setLoading(true)
      setError('')
      const response = await apiClient.get('/admin/profile')
      if (response.data?.data) {
        setProfile(response.data.data)
      }
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to load profile')
    } finally {
      setLoading(false)
    }
  }

  const fetchMfaStatus = async () => {
    try {
      setMfaLoading(true)
      const response = await authService.getMfaStatus()
      setMfaStatus(response.data)
    } catch (err) {
      console.error('Failed to fetch MFA status:', err)
      setMfaStatus(null)
    } finally {
      setMfaLoading(false)
    }
  }

  const handleEditSuccess = () => {
    fetchProfile()
    setShowEditModal(false)
    setSuccessMessage('Profile updated successfully')
    setTimeout(() => setSuccessMessage(''), 5000)
  }

  const handlePasswordSuccess = () => {
    setShowPasswordModal(false)
    setSuccessMessage('Password changed successfully')
    setTimeout(() => setSuccessMessage(''), 5000)
  }

  return (
    <div className="space-y-6 max-w-2xl">
      <PageHeader
        eyebrow="Account"
        title="Admin Profile"
        description="View and manage your admin account"
      />

      {successMessage && (
        <div className="bg-green-50 border border-green-200 rounded-lg p-4">
          <p className="text-sm text-green-700">{successMessage}</p>
        </div>
      )}

      {error && (
        <div className="bg-red-50 border border-red-200 rounded-lg p-4">
          <p className="text-sm text-red-700">{error}</p>
        </div>
      )}

      {loading ? (
        <div className="bg-white rounded-lg border border-slate-200 p-8">
          <div className="h-64 bg-slate-100 rounded animate-pulse"></div>
        </div>
      ) : (
        <div className="bg-white rounded-lg border border-slate-200 p-8 space-y-6">
          {/* Profile Info */}
          <div className="flex items-center space-x-6">
            <div className="w-20 h-20 bg-blue-600 rounded-full flex items-center justify-center text-white text-2xl font-bold">
              {profile?.displayName?.[0]?.toUpperCase() || 'A'}
            </div>
            <div>
              <h2 className="text-2xl font-bold text-slate-900">{profile?.displayName || 'Admin User'}</h2>
              <p className="text-sm text-slate-500">@{profile?.username || 'admin'}</p>
              <span className="inline-block mt-2 px-3 py-1 bg-blue-100 text-blue-700 rounded-full text-xs font-medium">
                {profile?.role || 'ADMIN'}
              </span>
            </div>
          </div>

          {/* Profile Details */}
          <div className="grid gap-6 sm:grid-cols-2 border-t border-slate-200 pt-6">
            <div>
              <label className="text-xs uppercase tracking-wider text-slate-500 font-semibold">User ID</label>
              <p className="text-sm text-slate-900 font-mono mt-2">{profile?.userId || 'N/A'}</p>
            </div>
            <div>
              <label className="text-xs uppercase tracking-wider text-slate-500 font-semibold">Username</label>
              <p className="text-sm text-slate-900 mt-2">{profile?.username || 'N/A'}</p>
            </div>
            <div>
              <label className="text-xs uppercase tracking-wider text-slate-500 font-semibold">Display Name</label>
              <p className="text-sm text-slate-900 mt-2">{profile?.displayName || 'N/A'}</p>
            </div>
            <div>
              <label className="text-xs uppercase tracking-wider text-slate-500 font-semibold">Role</label>
              <p className="text-sm text-slate-900 mt-2">{profile?.role || 'N/A'}</p>
            </div>
          </div>

          {/* Account Status */}
          <div className="bg-slate-50 rounded-lg p-4 border-t border-slate-200 pt-6">
            <h3 className="font-semibold text-slate-900 mb-4">Account Status</h3>
            <div className="space-y-2">
              <div className="flex items-center justify-between text-sm">
                <span className="text-slate-600">Account Status</span>
                <span className="inline-flex items-center gap-2 font-medium text-green-600">
                  <span className="w-2 h-2 bg-green-600 rounded-full"></span>
                  Active
                </span>
              </div>
              <div className="flex items-center justify-between text-sm">
                <span className="text-slate-600">MFA Enabled</span>
                {mfaLoading ? (
                  <span className="text-slate-400">Loading...</span>
                ) : mfaStatus?.mfaEnabled ? (
                  <span className="inline-flex items-center gap-2 font-medium text-green-600">
                    <span className="w-2 h-2 bg-green-600 rounded-full"></span>
                    Yes ({mfaStatus.mfaMethod})
                  </span>
                ) : (
                  <span className="text-slate-600">No</span>
                )}
              </div>
              <div className="flex items-center justify-between text-sm">
                <span className="text-slate-600">Last Login</span>
                <span className="text-slate-600">Today</span>
              </div>
            </div>
          </div>

          {/* Actions */}
          <div className="flex gap-3 border-t border-slate-200 pt-6">
            <Button 
              label="Edit Profile" 
              variant="secondary" 
              onClick={() => setShowEditModal(true)}
            />
            <Button 
              label="Change Password" 
              variant="secondary"
              onClick={() => setShowPasswordModal(true)}
            />
            <Button 
              label="Manage MFA" 
              variant="secondary"
              onClick={() => navigate('/admin/security')}
            />
          </div>
        </div>
      )}

      {/* Modals */}
      {showEditModal && (
        <EditProfileModal
          open={showEditModal}
          onClose={() => setShowEditModal(false)}
          profile={profile}
          onSuccess={handleEditSuccess}
        />
      )}
      
      {showPasswordModal && (
        <ChangePasswordModal
          open={showPasswordModal}
          onClose={() => setShowPasswordModal(false)}
          profile={profile}
          onSuccess={handlePasswordSuccess}
        />
      )}
    </div>
  )
}

export default AdminProfile
