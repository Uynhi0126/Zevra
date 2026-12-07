import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from './auth/useAuth'
import { homeForRole } from './auth/roles'
import { RequireRole, RequireSession } from './auth/RouteGuard'
import { PortalLayout } from './components/PortalLayout'
import { LoadingState } from './components/feedback'
import { LoginPage } from './pages/LoginPage'
import { AdminOverviewPage } from './pages/admin/OverviewPage'
import { AdminUsersPage } from './pages/admin/UsersPage'
import { CreateProviderPage } from './pages/admin/CreateProviderPage'
import { AdminBusinessesPage } from './pages/admin/BusinessesPage'
import { AdminBookingsPage } from './pages/admin/BookingsPage'
import { ProviderBusinessesPage } from './pages/provider/BusinessesPage'
import { ProviderBusinessPage } from './pages/provider/BusinessPage'
import { ProviderBookingsPage } from './pages/provider/BookingsPage'
import { StaffOverviewPage } from './pages/staff/OverviewPage'
import { StaffBookingsPage } from './pages/staff/BookingsPage'

function HomeRedirect() {
  const { user, ready } = useAuth()
  if (!ready) return <LoadingState label="Đang kiểm tra phiên..." />
  return <Navigate to={user ? homeForRole(user.role) : '/login'} replace />
}

function NotFoundPage() {
  return (
    <section className="state-card">
      <h1>Không tìm thấy trang</h1>
      <a className="button button-primary" href="/">Về trang chính</a>
    </section>
  )
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/" element={<HomeRedirect />} />
      <Route element={<RequireSession />}>
        <Route element={<PortalLayout />}>
          <Route element={<RequireRole role="ADMIN" />}>
            <Route path="/admin" element={<AdminOverviewPage />} />
            <Route path="/admin/users" element={<AdminUsersPage />} />
            <Route path="/admin/providers/new" element={<CreateProviderPage />} />
            <Route path="/admin/businesses" element={<AdminBusinessesPage />} />
            <Route path="/admin/bookings" element={<AdminBookingsPage />} />
          </Route>
          <Route element={<RequireRole role="PROVIDER" />}>
            <Route path="/provider" element={<ProviderBusinessesPage />} />
            <Route path="/provider/businesses/new" element={<ProviderBusinessPage create />} />
            <Route path="/provider/businesses/:businessId" element={<ProviderBusinessPage />} />
            <Route path="/provider/bookings" element={<ProviderBookingsPage />} />
          </Route>
          <Route element={<RequireRole role="STAFF" />}>
            <Route path="/staff" element={<StaffOverviewPage />} />
            <Route path="/staff/bookings" element={<StaffBookingsPage />} />
          </Route>
        </Route>
      </Route>
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  )
}
