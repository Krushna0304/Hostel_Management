import { createContext, useContext, useEffect, useState } from 'react'
import adminPreferenceService from '../services/adminPreferenceService'

const defaultPreferences = {
  timeZone: 'Asia/Kolkata',
  dateFormat: 'LOCAL',
  defaultPageSize: 20,
  systemRefreshSeconds: 0,
  updatedAt: null,
}

const AdminPreferencesContext = createContext(null)

const toDate = (value) => {
  if (!value) return null
  const normalized = typeof value === 'string' && !value.includes('T') ? `${value}T00:00:00` : value
  const date = new Date(normalized)
  return Number.isNaN(date.getTime()) ? null : date
}

const toCalendarDate = (value) => {
  if (typeof value !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(value)) return toDate(value)
  const [year, month, day] = value.split('-').map(Number)
  // Midday UTC keeps a date-only value on the same calendar day in every supported timezone.
  return new Date(Date.UTC(year, month - 1, day, 12))
}

export function AdminPreferencesProvider({ children }) {
  const [preferences, setPreferences] = useState(defaultPreferences)
  const [loading, setLoading] = useState(true)

  const refreshPreferences = async () => {
    const response = await adminPreferenceService.get()
    const payload = response.data?.data
    if (!payload) throw new Error('The admin settings response has an unexpected format.')
    setPreferences(payload)
    return payload
  }

  useEffect(() => {
    let active = true
    refreshPreferences().catch(() => {
      if (active) setPreferences(defaultPreferences)
    }).finally(() => {
      if (active) setLoading(false)
    })
    return () => { active = false }
  }, [])

  const updatePreferences = async (nextPreferences) => {
    const response = await adminPreferenceService.update(nextPreferences)
    const payload = response.data?.data
    if (!payload) throw new Error('The admin settings update response has an unexpected format.')
    setPreferences(payload)
    return payload
  }

  const formatDate = (value) => {
    const date = toCalendarDate(value)
    if (!date) return 'Not applicable'
    if (preferences.dateFormat === 'ISO') {
      return new Intl.DateTimeFormat('en-CA', { timeZone: preferences.timeZone, year: 'numeric', month: '2-digit', day: '2-digit' }).format(date)
    }
    return new Intl.DateTimeFormat('en-IN', { timeZone: preferences.timeZone, day: '2-digit', month: 'short', year: 'numeric' }).format(date)
  }

  const formatDateTime = (value) => {
    const date = toDate(value)
    if (!date) return 'Not recorded yet'
    if (preferences.dateFormat === 'ISO') {
      return new Intl.DateTimeFormat('en-CA', { timeZone: preferences.timeZone, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hour12: false }).format(date)
    }
    return new Intl.DateTimeFormat('en-IN', { timeZone: preferences.timeZone, dateStyle: 'medium', timeStyle: 'short' }).format(date)
  }

  return <AdminPreferencesContext.Provider value={{ preferences, loading, updatePreferences, refreshPreferences, formatDate, formatDateTime }}>{children}</AdminPreferencesContext.Provider>
}

export function useAdminPreferences() {
  const context = useContext(AdminPreferencesContext)
  if (!context) throw new Error('useAdminPreferences must be used within AdminPreferencesProvider.')
  return context
}
