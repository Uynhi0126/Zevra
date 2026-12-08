import { useCallback, useState } from 'react'
import { staffApi, type StaffBookingScope } from '../../api/endpoints'
import type { BookingStatus, StaffBooking } from '../../api/types'
import { useApiResource } from '../../hooks/useApiResource'
import { formatDateTime, formatVnd, statusLabel } from '../../utils/format'
import {
  ApiErrorDetails,
  ConfirmDialog,
  EmptyState,
  ErrorState,
  LoadingState,
  PageTitle,
  Pagination,
  StatusPill,
} from '../../components/feedback'

const pageSize = 20

const scopeTabs: { id: StaffBookingScope; label: string }[] = [
  { id: 'today', label: 'Hôm nay' },
  { id: 'upcoming', label: 'Sắp tới' },
  { id: 'history', label: 'Lịch sử' },
]

function canCompleteBooking(booking: StaffBooking): boolean {
  if (booking.status !== 'CONFIRMED') return false
  const startMs = Date.parse(booking.startAt)
  if (Number.isNaN(startMs)) return false
  return Date.now() >= startMs
}

function summarizeServices(booking: StaffBooking): string {
  if (!booking.services.length) return '—'
  return booking.services.map((item) => item.serviceName).join(', ')
}

export function StaffBookingsPage() {
  const [scope, setScope] = useState<StaffBookingScope>('today')
  const [date, setDate] = useState('')
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)

  const [selected, setSelected] = useState<StaffBooking | null>(null)
  const [detail, setDetail] = useState<StaffBooking | null>(null)
  const [detailLoading, setDetailLoading] = useState(false)
  const [detailError, setDetailError] = useState<unknown>(null)

  const [confirmTarget, setConfirmTarget] = useState<StaffBooking | null>(null)
  const [busy, setBusy] = useState(false)
  const [actionError, setActionError] = useState<unknown>(null)
  const [notice, setNotice] = useState('')

  const load = useCallback(
    () =>
      staffApi.bookings({
        scope: date ? 'all' : scope,
        date: date || undefined,
        status: (status || undefined) as BookingStatus | undefined,
        page,
        size: pageSize,
      }),
    [scope, date, status, page],
  )
  const { data, loading, error, reload } = useApiResource(
    `staff-bookings:${scope}:${date}:${status}:${page}`,
    load,
  )

  async function openDetail(booking: StaffBooking) {
    setSelected(booking)
    setDetail(null)
    setDetailLoading(true)
    setDetailError(null)
    try {
      const bookingDetail = await staffApi.booking(booking.id)
      setDetail(bookingDetail)
    } catch (requestError) {
      setDetailError(requestError)
    } finally {
      setDetailLoading(false)
    }
  }

  async function handleComplete() {
    if (!confirmTarget || busy) return
    setBusy(true)
    setActionError(null)
    try {
      await staffApi.completeBooking(confirmTarget.id)
      setNotice(`Đã đánh dấu hoàn thành lịch hẹn #${confirmTarget.id}.`)
      const updatedId = confirmTarget.id
      setConfirmTarget(null)
      reload()
      if (selected?.id === updatedId) {
        const refreshed = await staffApi.booking(updatedId)
        setDetail(refreshed)
      }
    } catch (requestError) {
      setActionError(requestError)
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <PageTitle
        title="Lịch của tôi"
        description="Danh sách lịch hẹn Làm đẹp được phân công cho bạn."
      />
      {notice && (
        <div className="alert alert-success" role="status">
          <span>{notice}</span>
          <button className="button button-light" onClick={() => setNotice('')}>Đóng</button>
        </div>
      )}
      <section className="panel">
        <div className="tabs" role="tablist" aria-label="Phạm vi lịch hẹn">
          {scopeTabs.map((tab) => {
            const active = !date && scope === tab.id
            return (
              <button
                key={tab.id}
                type="button"
                role="tab"
                aria-selected={active}
                className={active ? 'tab-button active' : 'tab-button'}
                onClick={() => {
                  setScope(tab.id)
                  setDate('')
                  setPage(0)
                }}
              >
                {tab.label}
              </button>
            )
          })}
        </div>

        <div className="toolbar">
          <label>
            Ngày cụ thể
            <input
              type="date"
              aria-label="Lọc theo ngày"
              value={date}
              onChange={(event) => {
                setDate(event.target.value)
                setPage(0)
              }}
            />
          </label>
          <label>
            Trạng thái
            <select
              aria-label="Lọc theo trạng thái"
              value={status}
              onChange={(event) => {
                setStatus(event.target.value)
                setPage(0)
              }}
            >
              <option value="">Tất cả</option>
              <option value="CONFIRMED">Đã xác nhận</option>
              <option value="COMPLETED">Hoàn thành</option>
              <option value="CANCELLED">Đã hủy</option>
            </select>
          </label>
          {(date || status) && (
            <button
              type="button"
              className="button button-light"
              onClick={() => {
                setDate('')
                setStatus('')
                setPage(0)
              }}
            >
              Xóa bộ lọc
            </button>
          )}
        </div>

        {loading && !data && <LoadingState />}
        {Boolean(error) && <ErrorState error={error} onRetry={reload} />}
        {data && (
          data.items.length === 0 ? (
            <EmptyState>Không có lịch hẹn phù hợp trong khoảng này.</EmptyState>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Mã</th>
                    <th>Khách hàng</th>
                    <th>Dịch vụ</th>
                    <th>Thời gian</th>
                    <th>Tổng tiền</th>
                    <th>Trạng thái</th>
                    <th>Thao tác</th>
                  </tr>
                </thead>
                <tbody>
                  {data.items.map((booking) => {
                    const completable = canCompleteBooking(booking)
                    return (
                      <tr key={booking.id}>
                        <td>#{booking.id}</td>
                        <td><strong>{booking.customerName}</strong></td>
                        <td>{summarizeServices(booking)}</td>
                        <td>{formatDateTime(booking.startAt)}</td>
                        <td>{formatVnd(booking.totalPriceVnd)}</td>
                        <td>
                          <StatusPill
                            status={booking.status.toLowerCase()}
                            label={statusLabel(booking.status)}
                          />
                        </td>
                        <td>
                          <div className="button-row">
                            <button
                              type="button"
                              className="button button-link"
                              onClick={() => void openDetail(booking)}
                            >
                              Chi tiết
                            </button>
                            {booking.status === 'CONFIRMED' && (
                              <button
                                type="button"
                                className="button button-light"
                                disabled={!completable}
                                title={
                                  completable
                                    ? 'Đánh dấu hoàn thành lịch hẹn'
                                    : 'Chỉ có thể hoàn thành từ thời điểm bắt đầu lịch hẹn'
                                }
                                onClick={() => {
                                  setConfirmTarget(booking)
                                  setActionError(null)
                                }}
                              >
                                Hoàn thành
                              </button>
                            )}
                          </div>
                        </td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>
          )
        )}
        {data && <Pagination page={data.page} size={data.size} total={data.total} onPage={setPage} />}
      </section>

      {selected && !confirmTarget && (
        <div className="dialog-backdrop" role="presentation">
          <section className="dialog" role="dialog" aria-modal="true" aria-labelledby="staff-booking-title">
            <h2 id="staff-booking-title">Chi tiết lịch hẹn #{selected.id}</h2>
            {detailLoading && <LoadingState />}
            {Boolean(detailError) && <ErrorState error={detailError} />}
            {detail && (
              <>
                <div className="detail-grid">
                  <Detail label="Khách hàng" value={detail.customerName} />
                  <Detail label="Cơ sở" value={detail.businessName} />
                  <Detail label="Trạng thái" value={statusLabel(detail.status)} />
                  <Detail
                    label="Thời gian"
                    value={`${formatDateTime(detail.startAt)} – ${formatDateTime(detail.endAt)}`}
                  />
                  <Detail label="Thời lượng" value={`${detail.durationMinutes} phút`} />
                  <Detail label="Tổng tiền" value={formatVnd(detail.totalPriceVnd)} />
                </div>
                {detail.services.length > 0 && (
                  <>
                    <h3>Dịch vụ đã đặt</h3>
                    <ul className="plain-list">
                      {detail.services.map((service) => (
                        <li key={service.serviceId}>
                          <strong>{service.serviceName}</strong> · {service.durationMinutes} phút · {formatVnd(service.priceVnd)}
                        </li>
                      ))}
                    </ul>
                  </>
                )}
                {detail.status === 'CONFIRMED' && !canCompleteBooking(detail) && (
                  <p className="muted note">
                    Chỉ có thể hoàn thành từ thời điểm bắt đầu lịch hẹn.
                  </p>
                )}
              </>
            )}
            <div className="button-row">
              {detail && detail.status === 'CONFIRMED' && canCompleteBooking(detail) && (
                <button
                  type="button"
                  className="button button-primary"
                  onClick={() => {
                    setConfirmTarget(detail)
                    setActionError(null)
                  }}
                >
                  Hoàn thành
                </button>
              )}
              <button
                type="button"
                className="button button-light"
                onClick={() => {
                  setSelected(null)
                  setDetail(null)
                  setDetailError(null)
                }}
              >
                Đóng
              </button>
            </div>
          </section>
        </div>
      )}

      <ConfirmDialog
        open={Boolean(confirmTarget)}
        title={`Hoàn thành lịch hẹn #${confirmTarget?.id ?? ''}`}
        confirmLabel="Xác nhận hoàn thành"
        busy={busy}
        onCancel={() => {
          setConfirmTarget(null)
          setActionError(null)
        }}
        onConfirm={() => void handleComplete()}
      >
        <p>
          Xác nhận đánh dấu hoàn thành lịch hẹn của khách{' '}
          <strong>{confirmTarget?.customerName}</strong>?
        </p>
        {Boolean(actionError) && <ErrorState error={actionError} />}
        <ApiErrorDetails error={actionError} />
      </ConfirmDialog>
    </>
  )
}

function Detail({ label, value }: { label: string; value: string }) {
  return (
    <div className="detail-cell">
      <span>{label}</span>
      <strong>{value}</strong>
    </div>
  )
}
