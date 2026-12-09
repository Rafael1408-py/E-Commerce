import http from './http.js'

export async function register({ name, email, password }) {
  const { data } = await http.post('/api/auth/register', { name, email, password })
  return data
}

export async function login({ email, password }) {
  const { data } = await http.post('/api/auth/login', { email, password })
  return data
}

export async function refresh(refreshToken) {
  const { data } = await http.post('/api/auth/refresh', { refreshToken })
  return data
}

export async function logout(accessToken, refreshToken) {
  const headers = {}
  if (accessToken) headers.Authorization = `Bearer ${accessToken}`
  if (refreshToken) headers['X-Refresh-Token'] = refreshToken
  await http.post('/api/auth/logout', {}, { headers })
}
