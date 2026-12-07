import { apiRequest, queryString } from './client'
import type {
  AccountStatus,
  AdminUser,
  Booking,
  BookingHistory,
  BookingStatus,
  Business,
  BusinessRequest,
  Category,
  DiningArea,
  DiningTable,
  HourEntry,
  ImageEntry,
  PageResponse,
  ServiceEntry,
  StaffBooking,
  StaffEntry,
  StaffMe,
  UserProfile,
} from './types'

const json = (method: string, body?: unknown): { method: string; body?: unknown } => ({
  method,
  ...(body === undefined ? {} : { body }),
})

export const authApi = {
  login: (email: string, password: string) =>
    apiRequest<{ accessToken: string; tokenType: string; expiresIn: number }>(
      '/v1/auth/login',
      { ...json('POST', { email, password }), auth: false },
    ),
  me: (token?: string) => apiRequest<UserProfile>('/v1/auth/me', { token }),
}

export const publicApi = {
  categories: () => apiRequest<Category[]>('/v1/categories'),
}

export const adminApi = {
  users: (filters: { role?: string; status?: string; page: number; size: number }) =>
    apiRequest<PageResponse<AdminUser>>(`/v1/admin/users${queryString(filters)}`),
  user: (id: string) => apiRequest<AdminUser>(`/v1/admin/users/${encodeURIComponent(id)}`),
  createProvider: (body: { email: string; password: string; fullName: string; phoneNumber: string | null }) =>
    apiRequest<AdminUser>('/v1/admin/providers', json('POST', body)),
  updateUserStatus: (id: string, status: AccountStatus, reason: string) =>
    apiRequest<AdminUser>(`/v1/admin/users/${encodeURIComponent(id)}/status`, json('PATCH', { status, reason })),
  businesses: (status: string | undefined, page: number, size: number) =>
    apiRequest<PageResponse<Business>>(
      `/v1/admin/businesses${queryString({ status, page, size })}`,
    ),
  business: (id: number) => apiRequest<Business>(`/v1/admin/businesses/${id}`),
  businessAction: (id: number, action: 'approve' | 'reject' | 'suspend' | 'reinstate', reason = '') =>
    apiRequest<Business>(`/v1/admin/businesses/${id}/${action}`, {
      ...json('POST', action === 'reject' ? { reason } : undefined),
    }),
  bookings: (status: BookingStatus | undefined, page: number, size: number) =>
    apiRequest<PageResponse<Booking>>(`/v1/bookings${queryString({ status, page, size })}`),
  booking: (id: number) => apiRequest<Booking>(`/v1/bookings/${id}`),
  bookingHistory: (id: number) => apiRequest<BookingHistory[]>(`/v1/bookings/${id}/history`),
  bookingException: (id: number, action: 'CANCEL' | 'COMPLETE', reason: string) =>
    apiRequest<Booking>(`/v1/admin/bookings/${id}/exception`, json('POST', { action, reason })),
}

export const providerApi = {
  businesses: (page: number, size: number) =>
    apiRequest<PageResponse<Business>>(`/v1/provider/businesses${queryString({ page, size })}`),
  business: (id: number) => apiRequest<Business>(`/v1/provider/businesses/${id}`),
  createBusiness: (body: BusinessRequest) =>
    apiRequest<Business>('/v1/provider/businesses', json('POST', body)),
  updateBusiness: (id: number, body: BusinessRequest) =>
    apiRequest<Business>(`/v1/provider/businesses/${id}`, json('PUT', body)),
  submitBusiness: (id: number) =>
    apiRequest<Business>(`/v1/provider/businesses/${id}/submit`, json('POST')),
  setBusinessActive: (id: number, isActive: boolean) =>
    apiRequest<Business>(`/v1/provider/businesses/${id}/active`, json('PATCH', { isActive })),
  images: (id: number) => apiRequest<ImageEntry[]>(`/v1/provider/businesses/${id}/images`),
  addImage: (id: number, imageUrl: string, sortOrder: number) =>
    apiRequest<ImageEntry>(`/v1/provider/businesses/${id}/images`, json('POST', { imageUrl, sortOrder })),
  deleteImage: (id: number, imageId: number) =>
    apiRequest<void>(`/v1/provider/businesses/${id}/images/${imageId}`, json('DELETE')),
  hours: (id: number) => apiRequest<HourEntry[]>(`/v1/provider/businesses/${id}/hours`),
  replaceHours: (id: number, hours: HourEntry[]) =>
    apiRequest<HourEntry[]>(`/v1/provider/businesses/${id}/hours`, json('PUT', { hours })),
  services: (id: number) => apiRequest<ServiceEntry[]>(`/v1/provider/businesses/${id}/services`),
  createService: (id: number, body: Omit<ServiceEntry, 'id' | 'businessId' | 'isActive'>) =>
    apiRequest<ServiceEntry>(`/v1/provider/businesses/${id}/services`, json('POST', body)),
  updateService: (businessId: number, serviceId: number, body: Omit<ServiceEntry, 'id' | 'businessId' | 'isActive'>) =>
    apiRequest<ServiceEntry>(`/v1/provider/businesses/${businessId}/services/${serviceId}`, json('PUT', body)),
  setServiceActive: (businessId: number, serviceId: number, isActive: boolean) =>
    apiRequest<ServiceEntry>(`/v1/provider/businesses/${businessId}/services/${serviceId}/active`, json('PATCH', { isActive })),
  staff: (id: number) => apiRequest<StaffEntry[]>(`/v1/provider/businesses/${id}/staff`),
  createStaff: (id: number, body: { email: string; password: string; fullName: string; phoneNumber: string | null }) =>
    apiRequest<StaffEntry>(`/v1/provider/businesses/${id}/staff`, json('POST', body)),
  setStaffActive: (businessId: number, staffId: number, isActive: boolean) =>
    apiRequest<StaffEntry>(`/v1/provider/businesses/${businessId}/staff/${staffId}/active`, json('PATCH', { isActive })),
  setStaffServices: (businessId: number, staffId: number, serviceIds: number[]) =>
    apiRequest<StaffEntry>(`/v1/provider/businesses/${businessId}/staff/${staffId}/services`, json('PUT', { serviceIds })),
  staffHours: (businessId: number, staffId: number) =>
    apiRequest<HourEntry[]>(`/v1/provider/businesses/${businessId}/staff/${staffId}/working-hours`),
  setStaffHours: (businessId: number, staffId: number, hours: HourEntry[]) =>
    apiRequest<HourEntry[]>(`/v1/provider/businesses/${businessId}/staff/${staffId}/working-hours`, json('PUT', { hours })),
  diningAreas: (id: number) => apiRequest<DiningArea[]>(`/v1/provider/businesses/${id}/dining-areas`),
  createDiningArea: (id: number, name: string) =>
    apiRequest<DiningArea>(`/v1/provider/businesses/${id}/dining-areas`, json('POST', { name })),
  updateDiningArea: (businessId: number, areaId: number, name: string) =>
    apiRequest<DiningArea>(`/v1/provider/businesses/${businessId}/dining-areas/${areaId}`, json('PUT', { name })),
  setDiningAreaActive: (businessId: number, areaId: number, isActive: boolean) =>
    apiRequest<DiningArea>(`/v1/provider/businesses/${businessId}/dining-areas/${areaId}/active`, json('PATCH', { isActive })),
  diningTables: (id: number) => apiRequest<DiningTable[]>(`/v1/provider/businesses/${id}/dining-tables`),
  createDiningTable: (id: number, body: { code: string; diningAreaId: number; capacity: number }) =>
    apiRequest<DiningTable>(`/v1/provider/businesses/${id}/dining-tables`, json('POST', body)),
  updateDiningTable: (businessId: number, tableId: number, body: { code: string; diningAreaId: number; capacity: number }) =>
    apiRequest<DiningTable>(`/v1/provider/businesses/${businessId}/dining-tables/${tableId}`, json('PUT', body)),
  setDiningTableActive: (businessId: number, tableId: number, isActive: boolean) =>
    apiRequest<DiningTable>(`/v1/provider/businesses/${businessId}/dining-tables/${tableId}/active`, json('PATCH', { isActive })),
  menuPreviews: (id: number) => apiRequest<ImageEntry[]>(`/v1/provider/businesses/${id}/menu-previews`),
  addMenuPreview: (id: number, imageUrl: string, sortOrder: number) =>
    apiRequest<ImageEntry>(`/v1/provider/businesses/${id}/menu-previews`, json('POST', { imageUrl, sortOrder })),
  deleteMenuPreview: (businessId: number, imageId: number) =>
    apiRequest<void>(`/v1/provider/businesses/${businessId}/menu-previews/${imageId}`, json('DELETE')),
  bookings: (businessId: number | undefined, status: BookingStatus | undefined, page: number, size: number) =>
    apiRequest<PageResponse<Booking>>(
      `/v1/bookings${queryString({ businessId, status, page, size })}`,
    ),
  booking: (id: number) => apiRequest<Booking>(`/v1/bookings/${id}`),
  bookingHistory: (id: number) => apiRequest<BookingHistory[]>(`/v1/bookings/${id}/history`),
  completeBooking: (id: number) => apiRequest<Booking>(`/v1/bookings/${id}/complete`, json('POST')),
  cancelBooking: (id: number, reason: string) =>
    apiRequest<Booking>(`/v1/bookings/${id}/cancel`, json('POST', { reason })),
  reassignBooking: (id: number, staffId: number, reason: string) =>
    apiRequest<Booking>(`/v1/bookings/${id}/reassign-staff`, json('POST', { staffId, reason })),
}

export type StaffBookingScope = 'today' | 'upcoming' | 'history' | 'all'

export const staffApi = {
  me: () => apiRequest<StaffMe>('/v1/staff/me'),
  bookings: (params: { scope?: StaffBookingScope; date?: string; status?: BookingStatus; page: number; size: number }) =>
    apiRequest<PageResponse<StaffBooking>>(`/v1/staff/bookings${queryString(params)}`),
  booking: (id: number) => apiRequest<StaffBooking>(`/v1/staff/bookings/${id}`),
  completeBooking: (id: number) => apiRequest<Booking>(`/v1/bookings/${id}/complete`, json('POST')),
}
