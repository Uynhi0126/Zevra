import type { ReactNode } from 'react'
import { ApiError } from '../api/client'

export function LoadingState({ label = 'Đang tải dữ liệu...' }: { label?: string }) {
  return <div className="state-card" role="status" aria-live="polite">{label}</div>
}

export function EmptyState({ children }: { children: ReactNode }) {
  return <div className="state-card empty-state">{children}</div>
}

export function ErrorState({ error, onRetry }: { error: unknown; onRetry?: () => void }) {
  const message = error instanceof Error ? error.message : 'Đã xảy ra lỗi không xác định.'
  return (
    <div className="alert alert-error" role="alert">
      <span>{message}</span>
      {onRetry && <button className="button button-light" onClick={onRetry}>Thử lại</button>}
    </div>
  )
}

export function ApiErrorDetails({ error }: { error: unknown }) {
  if (!(error instanceof ApiError)) return null
  const entries = Object.entries(error.fieldErrors)
  if (!entries.length) return null
  return (
    <ul className="field-error-list">
      {entries.map(([field, message]) => <li key={field}><strong>{field}:</strong> {message}</li>)}
    </ul>
  )
}

export function FieldError({ error, field }: { error: unknown; field: string }) {
  if (!(error instanceof ApiError)) return null
  const message = error.fieldErrors[field]
  return message ? <span className="field-error">{message}</span> : null
}

export function PageTitle({
  title,
  description,
  action,
}: {
  title: string
  description?: string
  action?: ReactNode
}) {
  return (
    <header className="page-title">
      <div>
        <h1>{title}</h1>
        {description && <p className="muted">{description}</p>}
      </div>
      {action}
    </header>
  )
}

export function Panel({ title, children, className = '' }: { title?: string; children: ReactNode; className?: string }) {
  return (
    <section className={`panel ${className}`}>
      {title && <h2 className="panel-title">{title}</h2>}
      {children}
    </section>
  )
}

export function ConfirmDialog({
  open,
  title,
  children,
  confirmLabel = 'Xác nhận',
  busy = false,
  confirmDisabled = false,
  onCancel,
  onConfirm,
}: {
  open: boolean
  title: string
  children?: ReactNode
  confirmLabel?: string
  busy?: boolean
  confirmDisabled?: boolean
  onCancel: () => void
  onConfirm: () => void
}) {
  if (!open) return null
  return (
    <div className="dialog-backdrop" role="presentation">
      <section className="dialog" role="dialog" aria-modal="true" aria-labelledby="confirm-title">
        <h2 id="confirm-title">{title}</h2>
        <div className="dialog-body">{children}</div>
        <div className="button-row">
          <button className="button button-light" disabled={busy} onClick={onCancel}>Đóng</button>
          <button className="button button-danger" disabled={busy || confirmDisabled} onClick={onConfirm}>
            {busy ? 'Đang xử lý...' : confirmLabel}
          </button>
        </div>
      </section>
    </div>
  )
}

export function Pagination({
  page,
  size,
  total,
  onPage,
}: {
  page: number
  size: number
  total: number
  onPage: (page: number) => void
}) {
  const pages = Math.max(1, Math.ceil(total / size))
  return (
    <div className="pagination">
      <span className="muted">Tổng {total.toLocaleString('vi-VN')} mục · Trang {page + 1}/{pages}</span>
      <div className="button-row">
        <button className="button button-light" disabled={page <= 0} onClick={() => onPage(page - 1)}>Trước</button>
        <button className="button button-light" disabled={page + 1 >= pages} onClick={() => onPage(page + 1)}>Sau</button>
      </div>
    </div>
  )
}

export function StatusPill({ label, status }: { label: string; status: string }) {
  const normalized = status.toLowerCase()
  return <span className={`status-pill status-${normalized}`}>{label}</span>
}
