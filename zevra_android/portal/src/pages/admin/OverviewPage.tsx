import { useCallback } from 'react'
import { adminApi } from '../../api/endpoints'
import type { Booking } from '../../api/types'
import { useApiResource } from '../../hooks/useApiResource'
import { formatDateTime, statusLabel } from '../../utils/format'
import { EmptyState, ErrorState, LoadingState, PageTitle, Panel, StatusPill } from '../../components/feedback'

interface DashboardData {
  users: { total: number }
  pendingBusinesses: { total: number }
  bookings: Booking[]
  bookingTotal: number
}

export function AdminOverviewPage() {
  const load = useCallback(async (): Promise<DashboardData> => {
    const [users, businesses, bookings] = await Promise.all([
      adminApi.users({ page: 0, size: 1 }),
      adminApi.businesses('PENDING_APPROVAL', 0, 1),
      adminApi.bookings(undefined, 0, 5),
    ])
    return {
      users: { total: users.total },
      pendingBusinesses: { total: businesses.total },
      bookings: bookings.items,
      bookingTotal: bookings.total,
    }
  }, [])
  const { data, loading, error, reload } = useApiResource('admin-dashboard', load)

  return (
    <>
      <PageTitle title="Tổng quan" description="Số liệu được lấy từ API vận hành, không dùng dữ liệu dựng." />
      {loading && !data && <LoadingState />}
      {Boolean(error) && <ErrorState error={error} onRetry={reload} />}
      {data && (
        <>
          <div className="grid grid-3">
            <article className="metric-card">
              <div className="metric-label">Người dùng</div>
              <div className="metric-value">{data.users.total.toLocaleString('vi-VN')}</div>
              <div className="metric-note">Tổng theo endpoint người dùng</div>
            </article>
            <article className="metric-card">
              <div className="metric-label">Cơ sở chờ duyệt</div>
              <div className="metric-value">{data.pendingBusinesses.total.toLocaleString('vi-VN')}</div>
              <div className="metric-note">Trạng thái PENDING_APPROVAL</div>
            </article>
            <article className="metric-card">
              <div className="metric-label">Đặt chỗ</div>
              <div className="metric-value">{data.bookingTotal.toLocaleString('vi-VN')}</div>
              <div className="metric-note">Tổng từ danh sách booking được cấp quyền</div>
            </article>
          </div>
          <Panel title="Đặt chỗ gần đây">
            {data.bookings.length === 0 ? <EmptyState>Chưa có đặt chỗ.</EmptyState> : (
              <div className="table-wrap">
                <table>
                  <thead><tr><th>Mã</th><th>Cơ sở</th><th>Loại</th><th>Thời gian</th><th>Trạng thái</th></tr></thead>
                  <tbody>{data.bookings.map((booking) => (
                    <tr key={booking.id}>
                      <td>#{booking.id}</td>
                      <td><strong>{booking.businessName}</strong></td>
                      <td>{booking.bookingType === 'BEAUTY' ? 'Làm đẹp' : 'Ẩm thực'}</td>
                      <td>{formatDateTime(booking.startAt)}</td>
                      <td><StatusPill status={booking.status.toLowerCase()} label={statusLabel(booking.status)} /></td>
                    </tr>
                  ))}</tbody>
                </table>
              </div>
            )}
          </Panel>
          <p className="muted note">Backend chưa có endpoint thống kê riêng; các tổng trên lấy từ trường <code>total</code> của danh sách phân trang.</p>
        </>
      )}
    </>
  )
}
