import { createContext } from 'react'
import type { UserProfile } from '../api/types'

export interface AuthContextValue {
  user: UserProfile | null
  ready: boolean
  notice: string
  login: (email: string, password: string) => Promise<UserProfile>
  logout: () => void
  clearNotice: () => void
}

export const AuthContext = createContext<AuthContextValue | null>(null)
export const tokenKey = 'zevra.portal.token'
