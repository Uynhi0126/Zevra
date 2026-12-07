import type { AccountStatus, BookingStatus, BusinessDomain, BusinessStatus, UserRole } from '../api/types'

const dateTimeFormatter = new Intl.DateTimeFormat('vi-VN', {
  dateStyle: 'medium',
  timeStyle: 'short',
  timeZone: 'Asia/Ho_Chi_Minh',
})

const currencyFormatter = new Intl.NumberFormat('vi-VN', {
  style: 'currency',
  currency: 'VND',
  maximumFractionDigits: 0,
})

export function formatDateTime(value: string | null | undefined): string {
  if (!value) return '—'
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? '—' : dateTimeFormatter.format(date)
}

export function formatVnd(value: number | null | undefined): string {
  return value == null ? '—' : currencyFormatter.format(value)
}

export function roleLabel(value: UserRole): string {
  return { ADMIN: 'Quản trị viên', PROVIDER: 'Đối tác', STAFF: 'Nhân viên', CUSTOMER: 'Khách hàng' }[value]
}

export function statusLabel(value: AccountStatus | BusinessStatus | BookingStatus): string {
  const labels: Record<AccountStatus | BusinessStatus | BookingStatus, string> = {
    ACTIVE: 'Hoạt động',
    LOCKED: 'Đã khóa',
    DISABLED: 'Đã vô hiệu hóa',
    DRAFT: 'Bản nháp',
    PENDING_APPROVAL: 'Chờ duyệt',
    APPROVED: 'Đã duyệt',
    REJECTED: 'Từ chối',
    SUSPENDED: 'Tạm ngưng',
    CONFIRMED: 'Đã xác nhận',
    COMPLETED: 'Hoàn thành',
    CANCELLED: 'Đã hủy',
  }
  return labels[value]
}

export function domainLabel(value: BusinessDomain): string {
  return value === 'BEAUTY' ? 'Làm đẹp' : 'Ẩm thực'
}

export function categoryLabel(value: string): string {
  const labels: Record<string, string> = {
    'Hair Salon': 'Tiệm tóc',
    Nail: 'Làm móng',
    'Spa / Skincare': 'Spa / Chăm sóc da',
    Makeup: 'Trang điểm',
    Restaurant: 'Nhà hàng',
    Cafe: 'Quán cà phê',
    'Beverage / Tea': 'Đồ uống / Trà',
    'Dessert / Bakery': 'Bánh ngọt / Tiệm bánh',
  }
  return labels[value] || value
}
