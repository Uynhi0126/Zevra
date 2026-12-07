import { useCallback, useEffect, useMemo, useState } from 'react'
import { authApi } from '../api/endpoints'
import { ApiError } from '../api/client'
import { AuthContext, tokenKey } from './context'
import type { UserProfile } from '../api/types'

const ALLOWED_PORTAL_ROLES = ['ADMIN', 'PROVIDER', 'STAFF']

function accessMessage(profile: UserProfile): string {
  if (profile.status !== 'ACTIVE') return 'Tài khoản chưa ở trạng thái hoạt động.'
  if (profile.role === 'CUSTOMER') return 'Tài khoản Khách hàng chỉ dùng trên ứng dụng ZEVRA.'
  return 'Tài khoản không được phép truy cập portal.'
}

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null)
  const [ready, setReady] = useState(() => !sessionStorage.getItem(tokenKey))
  const [notice, setNotice] = useState('')

  const clearSession = useCallback((message = '') => {
    sessionStorage.removeItem(tokenKey)
    setUser(null)
    if (message) setNotice(message)
  }, [])

  useEffect(() => {
    const onUnauthorized = () => clearSession('Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.')
    window.addEventListener('zevra:unauthorized', onUnauthorized)
    const token = sessionStorage.getItem(tokenKey)
    if (!token) {
      return () => window.removeEventListener('zevra:unauthorized', onUnauthorized)
    }

    let active = true
    authApi.me(token)
      .then((profile) => {
        if (!active) return
        if (profile.status !== 'ACTIVE' || !ALLOWED_PORTAL_ROLES.includes(profile.role)) {
          clearSession(accessMessage(profile))
          return
        }
        setUser(profile)
      })
      .catch((error: unknown) => {
        if (active && !(error instanceof ApiError && error.status === 401)) {
          clearSession('Không thể xác minh phiên đăng nhập. Vui lòng đăng nhập lại.')
        }
      })
      .finally(() => {
        if (active) setReady(true)
      })
    return () => {
      active = false
      window.removeEventListener('zevra:unauthorized', onUnauthorized)
    }
  }, [clearSession])

  const login = useCallback(async (email: string, password: string) => {
    sessionStorage.removeItem(tokenKey)
    setUser(null)
    setNotice('')
    const response = await authApi.login(email, password)
    sessionStorage.setItem(tokenKey, response.accessToken)
    const profile = await authApi.me(response.accessToken)
    if (profile.status !== 'ACTIVE' || !ALLOWED_PORTAL_ROLES.includes(profile.role)) {
      clearSession(accessMessage(profile))
      throw new ApiError(accessMessage(profile), 403, 'PORTAL_ROLE_REQUIRED')
    }
    setUser(profile)
    setReady(true)
    return profile
  }, [clearSession])

  const logout = useCallback(() => {
    clearSession()
    setNotice('Bạn đã đăng xuất.')
  }, [clearSession])

  const value = useMemo(
    () => ({ user, ready, notice, login, logout, clearNotice: () => setNotice('') }),
    [user, ready, notice, login, logout],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
