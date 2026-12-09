import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import * as authApi from '../api/auth.js'
import { AUTH_STORAGE_KEY } from '../api/http.js'

const AuthContext = createContext(null)

function loadSession() {
  try {
    const raw = localStorage.getItem(AUTH_STORAGE_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

export function AuthProvider({ children }) {
  const [session, setSession] = useState(loadSession)

  useEffect(() => {
    if (session) {
      localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(session))
    } else {
      localStorage.removeItem(AUTH_STORAGE_KEY)
    }
  }, [session])

  // O interceptor de resposta dispara estes eventos ao renovar tokens ou ao falhar o refresh.
  useEffect(() => {
    function handleForcedLogout() {
      setSession(null)
    }
    function handleRefresh(event) {
      setSession(event.detail)
    }
    window.addEventListener('auth:logout', handleForcedLogout)
    window.addEventListener('auth:refresh', handleRefresh)
    return () => {
      window.removeEventListener('auth:logout', handleForcedLogout)
      window.removeEventListener('auth:refresh', handleRefresh)
    }
  }, [])

  const login = useCallback(async (email, password) => {
    const data = await authApi.login({ email, password })
    setSession(data)
    return data
  }, [])

  const register = useCallback(async (name, email, password) => {
    const data = await authApi.register({ name, email, password })
    setSession(data)
    return data
  }, [])

  const logout = useCallback(async () => {
    const current = session
    try {
      if (current) {
        await authApi.logout(current.accessToken, current.refreshToken)
      }
    } catch {
      // mesmo que o logout remoto falhe, limpamos a sessão local
    } finally {
      setSession(null)
    }
  }, [session])

  const updateUser = useCallback((user) => {
    setSession((prev) => (prev ? { ...prev, user } : prev))
  }, [])

  const value = useMemo(
    () => ({
      session,
      user: session?.user ?? null,
      isAuthenticated: Boolean(session?.accessToken),
      isAdmin: session?.user?.role === 'ADMIN',
      login,
      register,
      logout,
      updateUser,
      setSession,
    }),
    [session, login, register, logout, updateUser],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) {
    throw new Error('useAuth deve ser usado dentro de um AuthProvider')
  }
  return context
}
