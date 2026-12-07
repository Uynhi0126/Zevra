import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import { providerApi } from '../../api/endpoints'
import { useApiResource } from '../../hooks/useApiResource'
import { categoryLabel, domainLabel, statusLabel } from '../../utils/format'
import { EmptyState, ErrorState, LoadingState, PageTitle, Pagination, StatusPill } from '../../components/feedback'

const pageSize = 20

export function ProviderBusinessesPage() {
  const [page, setPage] = useState(0)
  const load = useCallback(() => providerApi.businesses(page, pageSize), [page])
  const { data, loading, error, reload } = useApiResource(`provider-businesses:${page}`, load)

  return (
    <>
      <PageTitle
        title="Cơ sở của tôi"
        description="Quản lý thông tin, catalog và trạng thái hoạt động."
        action={<Link className="button button-primary" to="/provider/businesses/new">Thêm cơ sở</Link>}
      />
      {loading && !data && <LoadingState />}
      {Boolean(error) && <ErrorState error={error} onRetry={reload} />}
      {data && (data.items.length === 0 ? (
        <EmptyState>Bạn chưa có cơ sở. Hãy tạo hồ sơ để bắt đầu.</EmptyState>
      ) : (
        <section className="panel">
          <div className="table-wrap">
            <table>
              <thead><tr><th>Cơ sở</th><th>Loại hình</th><th>Địa chỉ</th><th>Trạng thái</th><th>Hoạt động</th><th></th></tr></thead>
              <tbody>{data.items.map((business) => (
                <tr key={business.id}>
                  <td><strong>{business.name}</strong><br /><span className="muted">{categoryLabel(business.categoryName)}</span></td>
                  <td>{domainLabel(business.domain)}</td>
                  <td>{[business.wardName, business.provinceName].filter(Boolean).join(', ') || 'Chưa cập nhật'}</td>
                  <td><StatusPill status={business.status.toLowerCase()} label={statusLabel(business.status)} /></td>
                  <td>{business.isActive ? 'Đang bật' : 'Đang tắt'}</td>
                  <td><Link className="button button-link" to={`/provider/businesses/${business.id}`}>Quản lý</Link></td>
                </tr>
              ))}</tbody>
            </table>
          </div>
          <Pagination page={data.page} size={data.size} total={data.total} onPage={setPage} />
        </section>
      ))}
    </>
  )
}
