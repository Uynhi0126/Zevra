import type { UserRole } from '../api/types'

export function homeForRole(role: UserRole): string {
  if (role === 'ADMIN') return '/admin'
  if (role === 'STAFF') return '/staff'
  return '/provider'
}
