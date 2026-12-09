import axios from 'axios'

// Em desenvolvimento a baseURL é vazia: o proxy do Vite encaminha /api e /actuator para o backend.
// Em produção o Nginx faz o mesmo. Para apontar direto para outro host, defina VITE_API_BASE_URL.
const baseURL = import.meta.env.VITE_API_BASE_URL ?? ''
export const AUTH_STORAGE_KEY = 'ecommerce.auth'

function readSession() {
  try {
    const raw = localStorage.getItem(AUTH_STORAGE_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

function writeSession(session) {
  if (session) {
    localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(session))
  } else {
    localStorage.removeItem(AUTH_STORAGE_KEY)
  }
}

const http = axios.create({
  baseURL,
  timeout: 10000,
  headers: { 'Content-Type': 'application/json' },
})

// Instância sem interceptors, usada apenas para renovar o token (evita loop de refresh).
const raw = axios.create({ baseURL, timeout: 10000 })

http.interceptors.request.use((config) => {
  const session = readSession()
  if (session?.accessToken) {
    config.headers.Authorization = `Bearer ${session.accessToken}`
  }
  return config
})

let refreshInFlight = null

http.interceptors.response.use(
  (response) => response,
  async (error) => {
    const original = error.config
    const session = readSession()

    if (error.response?.status === 401 && original && !original._retry && session?.refreshToken) {
      original._retry = true
      try {
        if (!refreshInFlight) {
          refreshInFlight = raw
            .post('/api/auth/refresh', { refreshToken: session.refreshToken })
            .then(({ data }) => {
              writeSession(data)
              if (typeof window !== 'undefined') {
                window.dispatchEvent(new CustomEvent('auth:refresh', { detail: data }))
              }
              return data
            })
            .finally(() => {
              refreshInFlight = null
            })
        }
        const refreshed = await refreshInFlight
        original.headers = original.headers ?? {}
        original.headers.Authorization = `Bearer ${refreshed.accessToken}`
        if (refreshed.refreshToken) {
          original.headers['X-Refresh-Token'] = refreshed.refreshToken
        }
        return http(original)
      } catch {
        writeSession(null)
        if (typeof window !== 'undefined') {
          window.dispatchEvent(new Event('auth:logout'))
        }
      }
    }

    return Promise.reject(error)
  },
)

export default http
