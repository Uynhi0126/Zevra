import { useState, type FormEvent } from 'react'
import { adminApi } from '../../api/endpoints'
import { ApiError } from '../../api/client'
import type { AdminUser } from '../../api/types'
import { ApiErrorDetails, ErrorState, FieldError, PageTitle, Panel } from '../../components/feedback'
import { roleLabel } from '../../utils/format'

export function CreateProviderPage() {
  const [email, setEmail] = useState('')
  const [fullName, setFullName] = useState('')
  const [phoneNumber, setPhoneNumber] = useState('')
  const [password, setPassword] = useState('')
  const [created, setCreated] = useState<AdminUser | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError(null)
    if (new TextEncoder().encode(password).length > 72) {
      setError(new ApiError('Mật khẩu vượt quá giới hạn 72 byte UTF-8.', 400, 'VALIDATION_ERROR', { password: 'Mật khẩu quá dài.' }))
      return
    }
    setBusy(true)
    try {
      const account = await adminApi.createProvider({ email: email.trim(), password, fullName: fullName.trim(), phoneNumber: phoneNumber.trim() || null })
      setCreated(account)
      setPassword('')
      setEmail('')
      setFullName('')
      setPhoneNumber('')
    } catch (requestError) {
      setError(requestError)
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <PageTitle title="Cấp tài khoản Đối tác" description="Tạo tài khoản Provider do Quản trị viên quản lý." />
      {created && <div className="alert alert-success" role="status">Đã tạo tài khoản {created.email} với vai trò {roleLabel(created.role)}. Mật khẩu không được lưu hoặc hiển thị lại.</div>}
      {Boolean(error) && <><ErrorState error={error} /><ApiErrorDetails error={error} /></>}
      <Panel title="Thông tin tài khoản">
        <form className="form-stack" onSubmit={(event) => void submit(event)}>
          <div className="form-grid">
            <label>Email
              <input type="email" autoComplete="off" required maxLength={254} value={email} onChange={(event) => setEmail(event.target.value)} />
              <FieldError error={error} field="email" />
            </label>
            <label>Họ và tên
              <input required minLength={2} maxLength={120} value={fullName} onChange={(event) => setFullName(event.target.value)} />
              <FieldError error={error} field="fullName" />
            </label>
            <label>Mật khẩu tạm thời
              <input type="password" autoComplete="new-password" required minLength={8} value={password} onChange={(event) => setPassword(event.target.value)} />
              <small className="muted">Tối thiểu 8 ký tự; mật khẩu chỉ gửi đến API và không được hiển thị lại.</small>
              <FieldError error={error} field="password" />
            </label>
            <label>Số điện thoại (không bắt buộc)
              <input type="tel" maxLength={32} value={phoneNumber} onChange={(event) => setPhoneNumber(event.target.value)} />
              <FieldError error={error} field="phoneNumber" />
            </label>
          </div>
          <div><button className="button button-primary" disabled={busy}>{busy ? 'Đang tạo...' : 'Tạo tài khoản Provider'}</button></div>
        </form>
      </Panel>
    </>
  )
}
