import http from './http.js'

export async function getProfile() {
  const { data } = await http.get('/api/users/me')
  return data
}

export async function updateProfile({ name, email }) {
  const { data } = await http.put('/api/users/me', { name, email })
  return data
}

export async function changePassword(currentPassword, newPassword) {
  await http.put('/api/users/me/password', { currentPassword, newPassword })
}

export async function listAddresses() {
  const { data } = await http.get('/api/users/me/addresses')
  return data
}

export async function addAddress(address) {
  const { data } = await http.post('/api/users/me/addresses', address)
  return data
}

export async function updateAddress(id, address) {
  const { data } = await http.put(`/api/users/me/addresses/${id}`, address)
  return data
}

export async function deleteAddress(id) {
  await http.delete(`/api/users/me/addresses/${id}`)
}

export async function setDefaultAddress(id) {
  await http.post(`/api/users/me/addresses/${id}/default`)
}
