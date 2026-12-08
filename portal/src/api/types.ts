export type UserRole = 'ADMIN' | 'PROVIDER' | 'STAFF' | 'CUSTOMER'
export type AccountStatus = 'ACTIVE' | 'LOCKED' | 'DISABLED'
export type BusinessStatus =
  | 'DRAFT'
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'REJECTED'
  | 'SUSPENDED'
export type BookingStatus = 'CONFIRMED' | 'COMPLETED' | 'CANCELLED'
export type BusinessDomain = 'BEAUTY' | 'FOOD_DRINK'

export interface PageResponse<T> {
  items: T[]
  page: number
  size: number
  total: number
}

export interface UserProfile {
  id: string
  email: string
  fullName: string
  phoneNumber: string | null
  role: UserRole
  status: AccountStatus
}

export interface AdminUser extends UserProfile {
  createdAt: string
  updatedAt: string
}

export interface Business {
  id: number
  providerId: number
  categoryId: number
  domain: BusinessDomain
  categoryName: string
  name: string
  description: string | null
  phoneNumber: string | null
  provinceName: string | null
  wardName: string | null
  addressDetail: string | null
  latitude: number | null
  longitude: number | null
  avatarUrl: string | null
  status: BusinessStatus
  isActive: boolean
  ratingAvg: number
  ratingCount: number
}

export interface Category {
  id: number
  domain: BusinessDomain
  name: string
}

export interface BusinessRequest {
  name: string
  categoryId: number
  description: string | null
  phoneNumber: string | null
  provinceName: string | null
  wardName: string | null
  addressDetail: string | null
  latitude: number | null
  longitude: number | null
  avatarUrl: string | null
}

export interface ImageEntry {
  id: number
  businessId: number
  imageUrl: string
  sortOrder: number
}

export interface HourEntry {
  dayOfWeek: number
  openTime: string
  closeTime: string
}

export interface ServiceEntry {
  id: number
  businessId: number
  name: string
  description: string | null
  priceVnd: number
  durationMinutes: number
  imageUrl: string | null
  isActive: boolean
}

export interface StaffEntry {
  id: number
  userId: number
  businessId: number
  fullName: string
  email: string
  phoneNumber: string | null
  avatarUrl: string | null
  accountStatus: AccountStatus
  isActive: boolean
  serviceIds: number[]
}

export interface DiningArea {
  id: number
  businessId: number
  name: string
  isActive: boolean
}

export interface DiningTable {
  id: number
  businessId: number
  diningAreaId: number
  code: string
  capacity: number
  isActive: boolean
}

export interface BookingService {
  serviceId: number
  serviceName: string
  priceVnd: number
  durationMinutes: number
}

export interface Booking {
  id: number
  customerId: number
  businessId: number
  businessName: string
  bookingType: BusinessDomain
  status: BookingStatus
  startAt: string
  endAt: string
  durationMinutes: number
  totalPriceVnd: number | null
  staffId: number | null
  staffName: string | null
  diningAreaId: number | null
  diningTableId: number | null
  partySize: number | null
  services: BookingService[]
  createdAt: string
  updatedAt: string
}

export interface BookingHistory {
  id: number
  bookingId: number
  eventType: string
  actorUserId: number
  actorRole: UserRole
  oldStatus: BookingStatus | null
  newStatus: BookingStatus | null
  oldStaffId: number | null
  newStaffId: number | null
  reason: string | null
  createdAt: string
}

export interface StaffBusinessSummary {
  id: number
  name: string
  domain: BusinessDomain
  status: BusinessStatus
  isActive: boolean
  provinceName: string | null
  wardName: string | null
  addressDetail: string | null
}

export interface StaffMe {
  staffId: number
  userId: number
  fullName: string
  email: string
  phoneNumber: string | null
  avatarUrl: string | null
  isActive: boolean
  business: StaffBusinessSummary
  services: ServiceEntry[]
  workingHours: HourEntry[]
  todayBookingCount: number
  upcomingBookingCount: number
}

export interface StaffBooking {
  id: number
  customerId: number
  customerName: string
  businessId: number
  businessName: string
  bookingType: BusinessDomain
  status: BookingStatus
  startAt: string
  endAt: string
  durationMinutes: number
  totalPriceVnd: number | null
  staffId: number | null
  staffName: string | null
  services: BookingService[]
  createdAt: string
  updatedAt: string
}

export interface LoginResponse {
  accessToken: string
  tokenType: string
  expiresIn: number
  user: Omit<UserProfile, 'status'>
}
