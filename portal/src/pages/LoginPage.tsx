import { useState, type FormEvent } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { ApiError } from '../api/client'
import { useAuth } from '../auth/useAuth'
import { homeForRole } from '../auth/roles'
import { FieldError } from '../components/feedback'

export function LoginPage() {
  const { login, notice, clearNotice, user } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)

  if (user) {
    return <Navigate to={homeForRole(user.role)} replace />
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError(null)
    setBusy(true)
    clearNotice()
    try {
      const profile = await login(email.trim(), password)
      const requestedPath = (location.state as { from?: string } | null)?.from
      navigate(requestedPath?.startsWith(`/${profile.role.toLowerCase()}`) ? requestedPath : homeForRole(profile.role), { replace: true })
    } catch (reason) {
      setError(reason)
    } finally {
      setBusy(false)
    }
  }

  const fieldError = error instanceof ApiError ? error : null
  return (
    <main className="login-shell">
      <section className="login-card">
        <div className="login-brand"><span className="brand-mark">Z</span><span>ZEVRA <small>PORTAL</small></span></div>
        <p className="eyebrow">CỔNG VẬN HÀNH</p>
        <h1>Đăng nhập</h1>
        <p className="muted">Dành cho Quản trị viên, Đối tác và Nhân viên ZEVRA.</p>
        {notice && <div className="alert alert-info" role="status">{notice}</div>}
        {Boolean(error) && <div className="alert alert-error" role="alert">{error instanceof Error ? error.message : 'Không thể đăng nhập.'}</div>}
        <form className="form-stack" onSubmit={submit}>
          <label>
            Email
            <input autoComplete="username" type="email" required maxLength={254} value={email} onChange={(event) => setEmail(event.target.value)} />
            <FieldError error={fieldError} field="email" />
          </label>
          <label>
            Mật khẩu
            <input autoComplete="current-password" type="password" required value={password} onChange={(event) => setPassword(event.target.value)} />
            <FieldError error={fieldError} field="password" />
          </label>
          <button className="button button-primary button-wide" disabled={busy}>
            {busy ? 'Đang xác thực...' : 'Đăng nhập'}
          </button>
        </form>
        <p className="login-footnote">Quyền truy cập được xác minh bằng hồ sơ tài khoản từ máy chủ.</p>
      </section>
    </main>
  )
}
