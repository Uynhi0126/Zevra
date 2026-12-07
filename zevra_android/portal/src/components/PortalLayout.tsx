import { useEffect, useState } from 'react'
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'
import { homeForRole } from '../auth/roles'
import { roleLabel } from '../utils/format'

const adminLinks = [
  { to: '/admin', label: 'Tổng quan', end: true },
  { to: '/admin/users', label: 'Người dùng' },
  { to: '/admin/providers/new', label: 'Cấp tài khoản Đối tác' },
  { to: '/admin/businesses', label: 'Duyệt cơ sở' },
  { to: '/admin/bookings', label: 'Đặt chỗ' },
]

const providerLinks = [
  { to: '/provider', label: 'Cơ sở của tôi', end: true },
  { to: '/provider/bookings', label: 'Đặt chỗ' },
]

const staffLinks = [
  { to: '/staff', label: 'Tổng quan', end: true },
  { to: '/staff/bookings', label: 'Lịch của tôi' },
]

export function PortalLayout() {
  const { user, logout, notice } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [openPath, setOpenPath] = useState<string | null>(null)
  const menuOpen = openPath === location.pathname

  useEffect(() => {
    if (!menuOpen) return
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        setOpenPath(null)
      }
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [menuOpen])

  if (!user) return null
  const links = user.role === 'ADMIN' ? adminLinks : user.role === 'STAFF' ? staffLinks : providerLinks
  const navCaption = user.role === 'ADMIN' ? 'QUẢN TRỊ' : user.role === 'STAFF' ? 'NHÂN VIÊN' : 'ĐỐI TÁC'

  function closeMenu() {
    setOpenPath(null)
  }

  function toggleMenu() {
    setOpenPath((prev) => (prev === location.pathname ? null : location.pathname))
  }

  function signOut() {
    closeMenu()
    logout()
    navigate('/login', { replace: true })
  }

  return (
    <div className="portal-shell">
      {menuOpen && (
        <div
          className="sidebar-backdrop"
          aria-hidden="true"
          onClick={closeMenu}
        />
      )}
      <aside id="portal-sidebar" className={menuOpen ? 'sidebar open' : 'sidebar'}>
        <div className="sidebar-header">
          <NavLink
            className="brand"
            to={homeForRole(user.role)}
            aria-label="ZEVRA Portal - trang chủ"
            onClick={closeMenu}
          >
            <span className="brand-mark">Z</span>
            <span>ZEVRA <small>PORTAL</small></span>
          </NavLink>
          <button
            type="button"
            className="sidebar-close"
            aria-label="Đóng menu điều hướng"
            onClick={closeMenu}
          >
            ✕
          </button>
        </div>
        <p className="nav-caption">{navCaption}</p>
        <nav className="side-nav" aria-label="Điều hướng chính">
          {links.map((link) => (
            <NavLink
              key={link.to}
              to={link.to}
              end={link.end}
              className={({ isActive }) => isActive ? 'nav-link active' : 'nav-link'}
              onClick={closeMenu}
            >
              {link.label}
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-note">Dữ liệu hiển thị được tải trực tiếp từ máy chủ ZEVRA.</div>
      </aside>
      <div className="workspace">
        <header className="topbar">
          <div className="topbar-left">
            <button
              type="button"
              className="menu-toggle"
              aria-label={menuOpen ? 'Đóng menu điều hướng' : 'Mở menu điều hướng'}
              aria-expanded={menuOpen}
              aria-controls="portal-sidebar"
              onClick={toggleMenu}
            >
              <span aria-hidden="true">{menuOpen ? '✕' : '☰'}</span>
            </button>
            <div className="mobile-brand">ZEVRA <span>PORTAL</span></div>
          </div>
          <div className="user-menu">
            <div className="user-copy">
              <strong>{user.fullName}</strong>
              <span>{user.email} · {roleLabel(user.role)}</span>
            </div>
            <button className="button button-light" onClick={signOut}>Đăng xuất</button>
          </div>
        </header>
        {notice && <div className="notice-bar" role="status">{notice}</div>}
        <main className="main-content"><Outlet /></main>
      </div>
    </div>
  )
}
