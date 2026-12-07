import { useCallback, useState } from 'react'
import type { AccountStatus, AdminUser } from '../../api/types'
import { adminApi } from '../../api/endpoints'
import { useApiResource } from '../../hooks/useApiResource'
import { formatDateTime, roleLabel, statusLabel } from '../../utils/format'
import { ApiErrorDetails, ConfirmDialog, EmptyState, ErrorState, FieldError, LoadingState, PageTitle, Pagination, StatusPill } from '../../components/feedback'

const pageSize = 20
const roles = ['ADMIN', 'PROVIDER', 'STAFF', 'CUSTOMER']
const statuses: AccountStatus[] = ['ACTIVE', 'LOCKED', 'DISABLED']

export function AdminUsersPage() {
  const [role, setRole] = useState('')
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [selected, setSelected] = useState<AdminUser | null>(null)
  const [detail, setDetail] = useState<AdminUser | null>(null)
  const [action, setAction] = useState<AccountStatus | null>(null)
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [actionError, setActionError] = useState<unknown>(null)
  const [notice, setNotice] = useState('')
  const key = `${role}:${status}:${page}`
  const load = useCallback(() => adminApi.users({ role: role || undefined, status: status || undefined, page, size: pageSize }), [role, status, page])
  const { data, loading, error, reload } = useApiResource(key, load)

  async function showDetails(user: AdminUser) {
    setSelected(user)
    setDetail(null)
    setActionError(null)
    try {
      setDetail(await adminApi.user(user.id))
    } catch (requestError) {
      setActionError(requestError)
    }
  }

  function beginStatusChange(user: AdminUser, next: AccountStatus) {
    setSelected(user)
    setAction(next)
    setReason('')
    setActionError(null)
  }

  async function confirmStatusChange() {
    if (!selected || !action || busy) return
    setBusy(true)
    setActionError(null)
    try {
      await adminApi.updateUserStatus(selected.id, action, reason)
      setNotice(`Đã cập nhật trạng thái tài khoản ${selected.email}.`)
      setAction(null)
      reload()
    } catch (requestError) {
      setActionError(requestError)
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <PageTitle title="Người dùng" description="Tìm tài khoản, xem chi tiết và cập nhật trạng thái." />
      {notice && <div className="alert alert-success" role="status">{notice}<button className="button button-light" onClick={() => setNotice('')}>Đóng</button></div>}
      <section className="panel">
        <div className="toolbar">
          <label>Vai trò
            <select value={role} onChange={(event) => { setRole(event.target.value); setPage(0) }}>
              <option value="">Tất cả vai trò</option>{roles.map((item) => <option key={item} value={item}>{roleLabel(item as AdminUser['role'])}</option>)}
            </select>
          </label>
          <label>Trạng thái
            <select value={status} onChange={(event) => { setStatus(event.target.value); setPage(0) }}>
              <option value="">Tất cả trạng thái</option>{statuses.map((item) => <option key={item} value={item}>{statusLabel(item)}</option>)}
            </select>
          </label>
        </div>
        {loading && !data && <LoadingState />}
        {Boolean(error) && <ErrorState error={error} onRetry={reload} />}
        {data && (data.items.length === 0 ? <EmptyState>Không tìm thấy người dùng phù hợp.</EmptyState> : (
          <div className="table-wrap">
            <table>
              <thead><tr><th>Tài khoản</th><th>Vai trò</th><th>Trạng thái</th><th>Tạo lúc</th><th>Thao tác</th></tr></thead>
              <tbody>{data.items.map((user) => (
                <tr key={user.id}>
                  <td><strong>{user.fullName}</strong><br /><span className="muted">{user.email}</span></td>
                  <td>{roleLabel(user.role)}</td>
                  <td><StatusPill status={user.status.toLowerCase()} label={statusLabel(user.status)} /></td>
                  <td>{formatDateTime(user.createdAt)}</td>
                  <td><div className="button-row">
                    <button className="button button-link" onClick={() => void showDetails(user)}>Chi tiết</button>
                    {user.status !== 'ACTIVE' && <button className="button button-light" onClick={() => beginStatusChange(user, 'ACTIVE')}>Kích hoạt</button>}
                    {user.status === 'ACTIVE' && <button className="button button-light" onClick={() => beginStatusChange(user, 'LOCKED')}>Khóa</button>}
                    {user.status !== 'DISABLED' && <button className="button button-light" onClick={() => beginStatusChange(user, 'DISABLED')}>Vô hiệu hóa</button>}
                  </div></td>
                </tr>
              ))}</tbody>
            </table>
          </div>
        ))}
        {data && <Pagination page={data.page} size={data.size} total={data.total} onPage={setPage} />}
      </section>
      {selected && detail && !action && (
        <div className="dialog-backdrop" role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget) { setSelected(null); setDetail(null) } }}>
          <section className="dialog" role="dialog" aria-modal="true" aria-labelledby="user-detail-title">
            <h2 id="user-detail-title">Thông tin người dùng</h2>
            <div className="detail-grid">
              <Detail label="Họ tên" value={detail.fullName} />
              <Detail label="Email" value={detail.email} />
              <Detail label="Điện thoại" value={detail.phoneNumber || 'Chưa cập nhật'} />
              <Detail label="Vai trò" value={roleLabel(detail.role)} />
              <Detail label="Trạng thái" value={statusLabel(detail.status)} />
              <Detail label="Tạo lúc" value={formatDateTime(detail.createdAt)} />
            </div>
            <div className="button-row end-row"><button className="button button-light" onClick={() => { setSelected(null); setDetail(null) }}>Đóng</button></div>
          </section>
        </div>
      )}
      {selected && !detail && !action && actionError && (
        <div className="dialog-backdrop" role="presentation">
          <section className="dialog" role="dialog" aria-modal="true"><h2>Không tải được chi tiết</h2><ErrorState error={actionError} /><button className="button button-light" onClick={() => setSelected(null)}>Đóng</button></section>
        </div>
      )}
      <ConfirmDialog
        open={Boolean(selected && action)}
        title={`${action ? statusLabel(action) : ''} tài khoản`}
        confirmLabel="Cập nhật trạng thái"
        busy={busy}
        onCancel={() => { if (!busy) setAction(null) }}
        onConfirm={() => void confirmStatusChange()}
      >
        {selected && <p>Bạn xác nhận cập nhật tài khoản <strong>{selected.email}</strong> thành <strong>{action && statusLabel(action)}</strong>?</p>}
        <label>Lý do (không bắt buộc)
          <textarea maxLength={500} value={reason} onChange={(event) => setReason(event.target.value)} />
          <FieldError error={actionError} field="reason" />
        </label>
        {Boolean(actionError) && <><ErrorState error={actionError} /><ApiErrorDetails error={actionError} /></>}
      </ConfirmDialog>
    </>
  )
}

function Detail({ label, value }: { label: string; value: string }) {
  return <div className="detail-cell"><span>{label}</span><strong>{value}</strong></div>
}
