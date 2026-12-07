import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from './useAuth'
import { homeForRole } from './roles'
import type { UserRole } from '../api/types'
import { LoadingState } from '../components/feedback'

export function RequireSession() {
  const { user, ready } = useAuth()
  const location = useLocation()
  if (!ready) return <LoadingState label="Đang xác minh phiên đăng nhập..." />
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />
  return <Outlet />
}

export function RequireRole({ role }: { role: Extract<UserRole, 'ADMIN' | 'PROVIDER' | 'STAFF'> }) {
  const { user } = useAuth()
  if (!user) return <Navigate to="/login" replace />
  if (user.role !== role) {
    return <Navigate to={homeForRole(user.role)} replace />
  }
  return <Outlet />
}
