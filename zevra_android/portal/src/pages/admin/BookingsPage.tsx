import { useCallback, useState } from 'react'
import { adminApi } from '../../api/endpoints'
import type { Booking, BookingHistory, BookingStatus } from '../../api/types'
import { useApiResource } from '../../hooks/useApiResource'
import { formatDateTime, formatVnd, statusLabel } from '../../utils/format'
import { ApiErrorDetails, ConfirmDialog, EmptyState, ErrorState, FieldError, LoadingState, PageTitle, Pagination, StatusPill } from '../../components/feedback'

const pageSize = 20

export function AdminBookingsPage() {
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [selected, setSelected] = useState<Booking | null>(null)
  const [detail, setDetail] = useState<Booking | null>(null)
  const [history, setHistory] = useState<BookingHistory[]>([])
  const [detailLoading, setDetailLoading] = useState(false)
  const [detailError, setDetailError] = useState<unknown>(null)
  const [action, setAction] = useState<'CANCEL' | 'COMPLETE' | null>(null)
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [actionError, setActionError] = useState<unknown>(null)
  const [notice, setNotice] = useState('')
  const load = useCallback(() => adminApi.bookings((status || undefined) as BookingStatus | undefined, page, pageSize), [status, page])
  const { data, loading, error, reload } = useApiResource(`${status}:${page}`, load)

  async function showDetail(booking: Booking) {
    setSelected(booking)
    setDetailLoading(true)
    setDetailError(null)
    try {
      const [bookingDetail, bookingHistory] = await Promise.all([
        adminApi.booking(booking.id),
        adminApi.bookingHistory(booking.id),
      ])
      setDetail(bookingDetail)
      setHistory(bookingHistory)
    } catch (requestError) {
      setDetailError(requestError)
    } finally {
      setDetailLoading(false)
    }
  }

  async function runException() {
    if (!selected || !action || !reason.trim() || busy) return
    setBusy(true)
    setActionError(null)
    try {
      await adminApi.bookingException(selected.id, action, reason.trim())
      setAction(null)
      setNotice(`Đã xử lý ngoại lệ cho lượt đặt #${selected.id}.`)
      reload()
      await showDetail(selected)
    } catch (requestError) {
      setActionError(requestError)
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <PageTitle title="Đặt chỗ" description="Xem booking và xử lý ngoại lệ theo quyền Quản trị viên." />
      {notice && <div className="alert alert-success" role="status">{notice}<button className="button button-light" onClick={() => setNotice('')}>Đóng</button></div>}
      <section className="panel">
        <div className="toolbar">
          <label>Trạng thái
            <select value={status} onChange={(event) => { setStatus(event.target.value); setPage(0) }}>
              <option value="">Tất cả</option>
              <option value="CONFIRMED">Đã xác nhận</option>
              <option value="COMPLETED">Hoàn thành</option>
              <option value="CANCELLED">Đã hủy</option>
            </select>
          </label>
        </div>
        {loading && !data && <LoadingState />}
        {Boolean(error) && <ErrorState error={error} onRetry={reload} />}
        {data && (data.items.length === 0 ? <EmptyState>Chưa có đặt chỗ.</EmptyState> : (
          <div className="table-wrap"><table>
            <thead><tr><th>Mã</th><th>Cơ sở</th><th>Loại</th><th>Bắt đầu</th><th>Giá trị</th><th>Trạng thái</th><th></th></tr></thead>
            <tbody>{data.items.map((booking) => (
              <tr key={booking.id}>
                <td>#{booking.id}</td><td><strong>{booking.businessName}</strong></td>
                <td>{booking.bookingType === 'BEAUTY' ? 'Làm đẹp' : 'Ẩm thực'}</td>
                <td>{formatDateTime(booking.startAt)}</td><td>{formatVnd(booking.totalPriceVnd)}</td>
                <td><StatusPill status={booking.status.toLowerCase()} label={statusLabel(booking.status)} /></td>
                <td><div className="button-row">
                  <button className="button button-link" onClick={() => void showDetail(booking)}>Chi tiết</button>
                  {booking.status === 'CONFIRMED' && <>
                    <button className="button button-light" onClick={() => { setSelected(booking); setAction('CANCEL'); setReason(''); setActionError(null) }}>Hủy ngoại lệ</button>
                    <button className="button button-light" onClick={() => { setSelected(booking); setAction('COMPLETE'); setReason(''); setActionError(null) }}>Hoàn thành ngoại lệ</button>
                  </>}
                </div></td>
              </tr>
            ))}</tbody>
          </table></div>
        ))}
        {data && <Pagination page={data.page} size={data.size} total={data.total} onPage={setPage} />}
      </section>
      {selected && !action && (
        <div className="dialog-backdrop" role="presentation">
          <section className="dialog" role="dialog" aria-modal="true" aria-labelledby="booking-detail-title">
            <h2 id="booking-detail-title">Đặt chỗ #{selected.id}</h2>
            {detailLoading && <LoadingState />}
            {Boolean(detailError) && <ErrorState error={detailError} />}
            {detail && <>
              <div className="detail-grid">
                <Detail label="Cơ sở" value={detail.businessName} />
                <Detail label="Loại" value={detail.bookingType === 'BEAUTY' ? 'Làm đẹp' : 'Ẩm thực'} />
                <Detail label="Trạng thái" value={statusLabel(detail.status)} />
                <Detail label="Thời gian" value={`${formatDateTime(detail.startAt)} – ${formatDateTime(detail.endAt)}`} />
                <Detail label="Thời lượng" value={`${detail.durationMinutes} phút`} />
                <Detail label="Giá" value={formatVnd(detail.totalPriceVnd)} />
                <Detail label="Khách hàng ID" value={String(detail.customerId)} />
                <Detail label="Nhân viên" value={detail.staffName || 'Chưa gán'} />
              </div>
              {detail.services.length > 0 && <p className="muted note">Dịch vụ: {detail.services.map((service) => service.serviceName).join(', ')}</p>}
              <h3>Lịch sử</h3>
              {history.length === 0 ? <p className="muted">Chưa có sự kiện lịch sử.</p> : <ul>{history.map((event) => <li key={event.id}>{formatDateTime(event.createdAt)} · {event.eventType} · {event.reason || 'Không có lý do'}</li>)}</ul>}
            </>}
            <div className="button-row end-row"><button className="button button-light" onClick={() => { setSelected(null); setDetail(null) }}>Đóng</button></div>
          </section>
        </div>
      )}
      <ConfirmDialog
        open={Boolean(selected && action)}
        title={action === 'CANCEL' ? 'Hủy booking ngoại lệ' : 'Hoàn thành booking ngoại lệ'}
        confirmLabel="Gửi yêu cầu"
        busy={busy}
        confirmDisabled={!reason.trim()}
        onCancel={() => { if (!busy) setAction(null) }}
        onConfirm={() => void runException()}
      >
        <p>Thao tác này được ghi vào lịch sử booking. Lý do là bắt buộc.</p>
        <label>Lý do
          <textarea required maxLength={500} value={reason} onChange={(event) => setReason(event.target.value)} />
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
