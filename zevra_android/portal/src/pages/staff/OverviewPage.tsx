import { useCallback } from 'react'
import { Link } from 'react-router-dom'
import { staffApi } from '../../api/endpoints'
import type { HourEntry } from '../../api/types'
import { useApiResource } from '../../hooks/useApiResource'
import { formatVnd, statusLabel } from '../../utils/format'
import { EmptyState, ErrorState, LoadingState, PageTitle, Panel, StatusPill } from '../../components/feedback'

const weekdays = ['Thứ Hai', 'Thứ Ba', 'Thứ Tư', 'Thứ Năm', 'Thứ Sáu', 'Thứ Bảy', 'Chủ Nhật']

function currentHoChiMinhDayOfWeek(): number {
  const weekday = new Intl.DateTimeFormat('en-US', {
    weekday: 'short',
    timeZone: 'Asia/Ho_Chi_Minh',
  }).format(new Date())
  const map: Record<string, number> = {
    Mon: 1,
    Tue: 2,
    Wed: 3,
    Thu: 4,
    Fri: 5,
    Sat: 6,
    Sun: 7,
  }
  return map[weekday] ?? 1
}

function formatDayLabel(dayOfWeek: number): string {
  return weekdays[dayOfWeek - 1] ?? `Ngày ${dayOfWeek}`
}

function formatHours(hours: HourEntry[]): string {
  if (hours.length === 0) return 'Nghỉ / chưa cấu hình'
  return hours.map((item) => `${item.openTime} – ${item.closeTime}`).join(', ')
}

export function StaffOverviewPage() {
  const load = useCallback(() => staffApi.me(), [])
  const { data, loading, error, reload } = useApiResource('staff-me', load)
  const todayDow = currentHoChiMinhDayOfWeek()

  return (
    <>
      <PageTitle
        title="Tổng quan nhân viên"
        description="Thông tin cơ sở, dịch vụ được phân công, ca làm việc và thống kê lịch hẹn của bạn."
        action={<Link className="button button-primary" to="/staff/bookings">Xem lịch của tôi</Link>}
      />
      {loading && !data && <LoadingState />}
      {Boolean(error) && <ErrorState error={error} onRetry={reload} />}
      {data && (
        <>
          <div className="grid grid-3">
            <article className="metric-card">
              <div className="metric-label">Lịch hôm nay</div>
              <div className="metric-value">{data.todayBookingCount.toLocaleString('vi-VN')}</div>
              <div className="metric-note">Theo múi giờ Việt Nam (ICT)</div>
            </article>
            <article className="metric-card">
              <div className="metric-label">Lịch sắp tới</div>
              <div className="metric-value">{data.upcomingBookingCount.toLocaleString('vi-VN')}</div>
              <div className="metric-note">Lịch hẹn đã xác nhận chưa kết thúc</div>
            </article>
            <article className="metric-card">
              <div className="metric-label">Giờ làm hôm nay ({formatDayLabel(todayDow)})</div>
              <div className="metric-value" style={{ fontSize: '1.25rem' }}>
                {formatHours(data.workingHours.filter((item) => item.dayOfWeek === todayDow))}
              </div>
              <div className="metric-note">{data.business.name}</div>
            </article>
          </div>

          <Panel title="Thông tin nhân viên & cơ sở">
            <div className="detail-grid">
              <div className="detail-cell">
                <span>Họ và tên</span>
                <strong>{data.fullName}</strong>
              </div>
              <div className="detail-cell">
                <span>Email</span>
                <strong>{data.email}</strong>
              </div>
              <div className="detail-cell">
                <span>Số điện thoại</span>
                <strong>{data.phoneNumber || 'Chưa cập nhật'}</strong>
              </div>
              <div className="detail-cell">
                <span>Cơ sở làm việc</span>
                <strong>{data.business.name}</strong>
              </div>
              <div className="detail-cell">
                <span>Địa chỉ cơ sở</span>
                <strong>
                  {[data.business.addressDetail, data.business.wardName, data.business.provinceName]
                    .filter(Boolean)
                    .join(', ') || 'Chưa cập nhật'}
                </strong>
              </div>
              <div className="detail-cell">
                <span>Trạng thái cơ sở</span>
                <strong>
                  <StatusPill
                    status={data.business.status.toLowerCase()}
                    label={statusLabel(data.business.status)}
                  />
                </strong>
              </div>
            </div>
          </Panel>

          <Panel title="Dịch vụ được phân công">
            {data.services.length === 0 ? (
              <EmptyState>Bạn chưa được phân công dịch vụ nào đang hoạt động.</EmptyState>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Dịch vụ</th>
                      <th>Thời lượng</th>
                      <th>Giá</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.services.map((service) => (
                      <tr key={service.id}>
                        <td>
                          <strong>{service.name}</strong>
                          {service.description && <div className="muted">{service.description}</div>}
                        </td>
                        <td>{service.durationMinutes} phút</td>
                        <td>{formatVnd(service.priceVnd)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Panel>

          <Panel title="Lịch làm việc trong tuần">
            {data.workingHours.length === 0 ? (
              <EmptyState>Chưa có giờ làm việc được cấu hình.</EmptyState>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Thứ</th>
                      <th>Khung giờ</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.workingHours.map((item, idx) => (
                      <tr key={`${item.dayOfWeek}-${item.openTime}-${idx}`}>
                        <td>
                          <strong>{formatDayLabel(item.dayOfWeek)}</strong>
                          {item.dayOfWeek === todayDow && <span className="muted"> (Hôm nay)</span>}
                        </td>
                        <td>{item.openTime} – {item.closeTime}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Panel>
        </>
      )}
    </>
  )
}
