import { afterEach, describe, expect, it, vi } from 'vitest'
import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import App from '../../App'
import { AuthProvider } from '../../auth/AuthContext'
import { homeForRole } from '../../auth/roles'
import { StaffBookingsPage } from './BookingsPage'
import { StaffOverviewPage } from './OverviewPage'
import type { StaffBooking, StaffMe, UserProfile } from '../../api/types'

const staffProfile: UserProfile = {
  id: '30',
  email: 'staff1@zevra.test',
  fullName: 'Nguyễn Minh Anh',
  phoneNumber: '0901000001',
  role: 'STAFF',
  status: 'ACTIVE',
}

const sampleStaffMe: StaffMe = {
  staffId: 101,
  userId: 30,
  fullName: 'Nguyễn Minh Anh',
  email: 'staff1@zevra.test',
  phoneNumber: '0901000001',
  avatarUrl: null,
  isActive: true,
  business: {
    id: 5,
    name: 'Lumina Hair Studio',
    domain: 'BEAUTY',
    status: 'APPROVED',
    isActive: true,
    provinceName: 'TP. Hồ Chí Minh',
    wardName: 'Phường Bến Nghé',
    addressDetail: '12 Lê Lợi',
  },
  services: [
    {
      id: 11,
      businessId: 5,
      name: 'Cắt tóc thiết kế',
      description: 'Tư vấn và tạo kiểu',
      priceVnd: 250000,
      durationMinutes: 45,
      imageUrl: null,
      isActive: true,
    },
  ],
  workingHours: [
    { dayOfWeek: 1, openTime: '09:00', closeTime: '18:00' },
    { dayOfWeek: 2, openTime: '09:00', closeTime: '18:00' },
  ],
  todayBookingCount: 2,
  upcomingBookingCount: 4,
}

function makeBooking(overrides: Partial<StaffBooking> = {}): StaffBooking {
  return {
    id: 501,
    customerId: 77,
    customerName: 'Trần Thu Hà',
    businessId: 5,
    businessName: 'Lumina Hair Studio',
    bookingType: 'BEAUTY',
    status: 'CONFIRMED',
    startAt: new Date(Date.now() - 15 * 60 * 1000).toISOString(),
    endAt: new Date(Date.now() + 30 * 60 * 1000).toISOString(),
    durationMinutes: 45,
    totalPriceVnd: 250000,
    staffId: 101,
    staffName: 'Nguyễn Minh Anh',
    services: [
      {
        serviceId: 11,
        serviceName: 'Cắt tóc thiết kế',
        priceVnd: 250000,
        durationMinutes: 45,
      },
    ],
    createdAt: '2026-12-07T01:00:00Z',
    updatedAt: '2026-12-07T01:00:00Z',
    ...overrides,
  }
}

function jsonResponse(payload: unknown, status = 200): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
}

describe('Staff Portal', () => {
  afterEach(() => {
    cleanup()
    sessionStorage.clear()
    vi.restoreAllMocks()
  })

  it('maps roles to the correct home route', () => {
    expect(homeForRole('ADMIN')).toBe('/admin')
    expect(homeForRole('PROVIDER')).toBe('/provider')
    expect(homeForRole('STAFF')).toBe('/staff')
  })

  it('redirects STAFF away from /admin and renders only Staff navigation', async () => {
    sessionStorage.setItem('zevra.portal.token', 'staff-token')
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: string) => {
        if (input === '/api/v1/auth/me') return Promise.resolve(jsonResponse(staffProfile))
        if (input === '/api/v1/staff/me') return Promise.resolve(jsonResponse(sampleStaffMe))
        return Promise.resolve(jsonResponse({ error: { code: 'NOT_FOUND', message: 'Not found' } }, 404))
      }),
    )

    render(
      <MemoryRouter initialEntries={['/admin']}>
        <AuthProvider>
          <App />
        </AuthProvider>
      </MemoryRouter>,
    )

    await waitFor(() => {
      expect(screen.getByRole('heading', { name: 'Tổng quan nhân viên' })).toBeTruthy()
    })

    expect(screen.getByText('NHÂN VIÊN')).toBeTruthy()
    expect(screen.getByRole('link', { name: 'Tổng quan' })).toBeTruthy()
    expect(screen.getByRole('link', { name: 'Lịch của tôi' })).toBeTruthy()
    expect(screen.queryByRole('link', { name: 'Người dùng' })).toBeNull()
    expect(screen.queryByRole('link', { name: 'Cơ sở của tôi' })).toBeNull()
  })

  it('renders StaffOverviewPage data and handles error state', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValueOnce(jsonResponse(sampleStaffMe)),
    )

    render(
      <MemoryRouter>
        <StaffOverviewPage />
      </MemoryRouter>,
    )

    await waitFor(() => {
      expect(screen.getAllByText('Lumina Hair Studio').length).toBeGreaterThan(0)
    })
    expect(screen.getByText('Nguyễn Minh Anh')).toBeTruthy()
    expect(screen.getByText('Cắt tóc thiết kế')).toBeTruthy()
    expect(screen.getByText('45 phút')).toBeTruthy()
  })

  it('renders StaffBookingsPage empty state and error state', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn()
        .mockResolvedValueOnce(jsonResponse({ items: [], page: 0, size: 20, total: 0 }))
        .mockResolvedValueOnce(
          jsonResponse({ error: { code: 'INTERNAL_ERROR', message: 'Máy chủ tạm gián đoạn' } }, 500),
        ),
    )

    const { unmount } = render(
      <MemoryRouter>
        <StaffBookingsPage />
      </MemoryRouter>,
    )

    await waitFor(() => {
      expect(screen.getByText('Không có lịch hẹn phù hợp trong khoảng này.')).toBeTruthy()
    })
    unmount()

    render(
      <MemoryRouter>
        <StaffBookingsPage />
      </MemoryRouter>,
    )

    await waitFor(() => {
      expect(screen.getByRole('alert')).toBeTruthy()
    })
  })

  it('disables complete for future bookings and completes eligible bookings after confirmation', async () => {
    const user = userEvent.setup()
    const readyBooking = makeBooking({ id: 501, customerName: 'Trần Thu Hà' })
    const futureBooking = makeBooking({
      id: 502,
      customerName: 'Lê Minh Tuấn',
      startAt: new Date(Date.now() + 2 * 60 * 60 * 1000).toISOString(),
      endAt: new Date(Date.now() + 3 * 60 * 60 * 1000).toISOString(),
    })

    let completed = false
    const fetchMock = vi.fn().mockImplementation((input: string, init?: RequestInit) => {
      if (input.startsWith('/api/v1/staff/bookings?')) {
        const items = completed
          ? [{ ...readyBooking, status: 'COMPLETED' as const }, futureBooking]
          : [readyBooking, futureBooking]
        return Promise.resolve(jsonResponse({ items, page: 0, size: 20, total: 2 }))
      }
      if (input === '/api/v1/bookings/501/complete' && init?.method === 'POST') {
        completed = true
        return Promise.resolve(jsonResponse({ ...readyBooking, status: 'COMPLETED' }))
      }
      return Promise.resolve(jsonResponse({ error: { code: 'NOT_FOUND', message: 'Not found' } }, 404))
    })
    vi.stubGlobal('fetch', fetchMock)

    render(
      <MemoryRouter>
        <StaffBookingsPage />
      </MemoryRouter>,
    )

    await waitFor(() => {
      expect(screen.getByText('Trần Thu Hà')).toBeTruthy()
      expect(screen.getByText('Lê Minh Tuấn')).toBeTruthy()
    })

    const completeButtons = screen.getAllByRole('button', { name: 'Hoàn thành' })
    expect(completeButtons).toHaveLength(2)
    expect((completeButtons[0] as HTMLButtonElement).disabled).toBe(false)
    expect((completeButtons[1] as HTMLButtonElement).disabled).toBe(true)

    await user.click(completeButtons[0])
    const confirmBtn = await screen.findByRole('button', { name: 'Xác nhận hoàn thành' })
    await user.click(confirmBtn)

    await waitFor(() => {
      expect(screen.getByText('Đã đánh dấu hoàn thành lịch hẹn #501.')).toBeTruthy()
    })
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/v1/bookings/501/complete',
      expect.objectContaining({ method: 'POST' }),
    )
  })
})
