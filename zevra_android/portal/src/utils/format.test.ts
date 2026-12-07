import { describe, expect, it } from 'vitest'
import { categoryLabel, domainLabel, formatDateTime, formatVnd, statusLabel } from './format'

describe('portal formatting', () => {
  it('formats currency and domain labels for Vietnamese users', () => {
    expect(formatVnd(250000)).toContain('250.000')
    expect(domainLabel('BEAUTY')).toBe('Làm đẹp')
    expect(domainLabel('FOOD_DRINK')).toBe('Ẩm thực')
    expect(categoryLabel('Hair Salon')).toBe('Tiệm tóc')
  })

  it('labels backend statuses and handles invalid timestamps', () => {
    expect(statusLabel('PENDING_APPROVAL')).toBe('Chờ duyệt')
    expect(formatDateTime('not-a-date')).toBe('—')
  })
})
