import { useCallback, useState } from 'react'
import { adminApi } from '../../api/endpoints'
import type { Business } from '../../api/types'
import { useApiResource } from '../../hooks/useApiResource'
import { categoryLabel, domainLabel, statusLabel } from '../../utils/format'
import { ApiErrorDetails, ConfirmDialog, EmptyState, ErrorState, FieldError, LoadingState, PageTitle, Pagination, StatusPill } from '../../components/feedback'

const pageSize = 20
const filters: Array<{ value: string; label: string }> = [
  { value: '', label: 'Tất cả trạng thái' },
  { value: 'DRAFT', label: 'Bản nháp' },
  { value: 'PENDING_APPROVAL', label: 'Chờ duyệt' },
  { value: 'APPROVED', label: 'Đã duyệt' },
  { value: 'REJECTED', label: 'Từ chối' },
  { value: 'SUSPENDED', label: 'Tạm ngưng' },
]
type Action = 'approve' | 'reject' | 'suspend' | 'reinstate'

export function AdminBusinessesPage() {
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [selected, setSelected] = useState<Business | null>(null)
  const [detail, setDetail] = useState<Business | null>(null)
  const [action, setAction] = useState<Action | null>(null)
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [errorAction, setErrorAction] = useState<unknown>(null)
  const [notice, setNotice] = useState('')
  const load = useCallback(() => adminApi.businesses(status || undefined, page, pageSize), [status, page])
  const { data, loading, error, reload } = useApiResource(`${status}:${page}`, load)

  async function loadDetail(business: Business) {
    setSelected(business)
    setDetail(null)
    setErrorAction(null)
    try {
      setDetail(await adminApi.business(business.id))
    } catch (requestError) {
      setErrorAction(requestError)
    }
  }

  function beginAction(business: Business, next: Action) {
    setSelected(business)
    setDetail(null)
    setAction(next)
    setReason('')
    setErrorAction(null)
  }

  async function confirmAction() {
    if (!selected || !action || busy) return
    setBusy(true)
    setErrorAction(null)
    try {
      await adminApi.businessAction(selected.id, action, reason)
      setNotice(`Đã cập nhật trạng thái cơ sở “${selected.name}”.`)
      setAction(null)
      setSelected(null)
      reload()
    } catch (requestError) {
      setErrorAction(requestError)
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <PageTitle title="Duyệt cơ sở" description="Xem hồ sơ và thực hiện chuyển trạng thái theo quy trình backend." />
      {notice && <div className="alert alert-success" role="status">{notice}<button className="button button-light" onClick={() => setNotice('')}>Đóng</button></div>}
      <section className="panel">
        <div className="toolbar">
          <label>Trạng thái
            <select value={status} onChange={(event) => { setStatus(event.target.value); setPage(0) }}>
              {filters.map((filter) => <option key={filter.value} value={filter.value}>{filter.label}</option>)}
            </select>
          </label>
        </div>
        {loading && !data && <LoadingState />}
        {Boolean(error) && <ErrorState error={error} onRetry={reload} />}
        {data && (data.items.length === 0 ? <EmptyState>Không có cơ sở ở trạng thái này.</EmptyState> : (
          <div className="table-wrap">
            <table>
              <thead><tr><th>Cơ sở</th><th>Chủ sở hữu</th><th>Loại hình</th><th>Trạng thái</th><th>Hoạt động</th><th>Thao tác</th></tr></thead>
              <tbody>{data.items.map((business) => (
                <tr key={business.id}>
                  <td><strong>{business.name}</strong><br /><span className="muted">{business.provinceName || 'Chưa có tỉnh/thành'}</span></td>
                  <td>#{business.providerId}</td>
                  <td>{domainLabel(business.domain)} · {categoryLabel(business.categoryName)}</td>
                  <td><StatusPill status={business.status.toLowerCase()} label={statusLabel(business.status)} /></td>
                  <td>{business.isActive ? 'Đang bật' : 'Đang tắt'}</td>
                  <td><div className="button-row">
                    <button className="button button-link" onClick={() => void loadDetail(business)}>Chi tiết</button>
                    {business.status === 'PENDING_APPROVAL' && <>
                      <button className="button button-success" onClick={() => beginAction(business, 'approve')}>Duyệt</button>
                      <button className="button button-light" onClick={() => beginAction(business, 'reject')}>Từ chối</button>
                    </>}
                    {business.status === 'APPROVED' && <button className="button button-light" onClick={() => beginAction(business, 'suspend')}>Tạm ngưng</button>}
                    {business.status === 'SUSPENDED' && <button className="button button-light" onClick={() => beginAction(business, 'reinstate')}>Khôi phục</button>}
                  </div></td>
                </tr>
              ))}</tbody>
            </table>
          </div>
        ))}
        {data && <Pagination page={data.page} size={data.size} total={data.total} onPage={setPage} />}
      </section>
      {selected && detail && !action && (
        <div className="dialog-backdrop" role="presentation">
          <section className="dialog" role="dialog" aria-modal="true" aria-labelledby="business-detail-title">
            <h2 id="business-detail-title">Chi tiết cơ sở</h2>
            {isOsmDemo(detail) && <div className="alert alert-info">Địa điểm demo OpenStreetMap; chưa phải đối tác ZEVRA.</div>}
            <div className="detail-grid">
              <Detail label="Tên" value={detail.name} />
              <Detail label="Loại hình" value={`${domainLabel(detail.domain)} · ${categoryLabel(detail.categoryName)}`} />
              <Detail label="Địa chỉ" value={[detail.addressDetail, detail.wardName, detail.provinceName].filter(Boolean).join(', ') || 'Chưa cập nhật'} />
              <Detail label="Tọa độ" value={detail.latitude == null ? 'Chưa cập nhật' : `${detail.latitude}, ${detail.longitude}`} />
              <Detail label="Mô tả" value={detail.description || 'Chưa cập nhật'} />
              <Detail label="Liên hệ" value={isOsmDemo(detail) ? 'Thông tin demo, không phải số liên hệ thật' : detail.phoneNumber || 'Chưa cập nhật'} />
              <Detail label="Trạng thái" value={statusLabel(detail.status)} />
            </div>
            <div className="button-row end-row"><button className="button button-light" onClick={() => { setSelected(null); setDetail(null) }}>Đóng</button></div>
          </section>
        </div>
      )}
      {selected && !detail && !action && errorAction && (
        <div className="dialog-backdrop" role="presentation"><section className="dialog" role="dialog" aria-modal="true">
          <h2>Không tải được hồ sơ</h2><ErrorState error={errorAction} /><button className="button button-light" onClick={() => setSelected(null)}>Đóng</button>
        </section></div>
      )}
      <ConfirmDialog
        open={Boolean(selected && action)}
        title={`${actionLabel(action)} cơ sở`}
        confirmLabel="Xác nhận"
        busy={busy}
        onCancel={() => { if (!busy) { setAction(null); setSelected(null) } }}
        onConfirm={() => void confirmAction()}
      >
        {selected && <p>Xác nhận <strong>{actionLabel(action).toLowerCase()}</strong> cơ sở <strong>{selected.name}</strong>?</p>}
        {action === 'reject' && <label>Lý do từ chối (không bắt buộc)
          <textarea maxLength={500} value={reason} onChange={(event) => setReason(event.target.value)} />
          <FieldError error={errorAction} field="reason" />
        </label>}
        {Boolean(errorAction) && <><ErrorState error={errorAction} /><ApiErrorDetails error={errorAction} /></>}
      </ConfirmDialog>
    </>
  )
}

function isOsmDemo(business: Business): boolean {
  return business.description?.includes('chưa phải đối tác ZEVRA') === true
}

function actionLabel(action: Action | null): string {
  return ({ approve: 'Duyệt', reject: 'Từ chối', suspend: 'Tạm ngưng', reinstate: 'Khôi phục' } as const)[action || 'approve']
}

function Detail({ label, value }: { label: string; value: string }) {
  return <div className="detail-cell"><span>{label}</span><strong>{value}</strong></div>
}
