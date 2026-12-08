import { createContext, useContext, useEffect, useState, type ReactNode } from 'react'
import { api, tokenStore, type User } from './api'

type AuthState = {
  user: User | null
  loading: boolean
  login: (email: string, password: string) => Promise<void>
  register: (email: string, password: string, username: string) => Promise<void>
  logout: () => void
}

const AuthContext = createContext<AuthState | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null)
  const [loading, setLoading] = useState(() => tokenStore.get() != null)

  // Restore the session from a saved token on page load
  useEffect(() => {
    if (!tokenStore.get()) return
    api.me().then(setUser).catch(() => tokenStore.clear()).finally(() => setLoading(false))
  }, [])

  // api.ts fires this when the server rejects our token
  useEffect(() => {
    const onLoggedOut = () => setUser(null)
    window.addEventListener('ratefm:logged-out', onLoggedOut)
    return () => window.removeEventListener('ratefm:logged-out', onLoggedOut)
  }, [])

  const value: AuthState = {
    user,
    loading,
    login: async (email, password) => {
      const res = await api.login(email, password)
      tokenStore.set(res.token)
      setUser(res.user)
    },
    register: async (email, password, username) => {
      const res = await api.register(email, password, username)
      tokenStore.set(res.token)
      setUser(res.user)
    },
    logout: () => {
      tokenStore.clear()
      setUser(null)
    },
  }

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside <AuthProvider>')
  return ctx
}
