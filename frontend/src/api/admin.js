import http from './http.js'

// Endpoints exclusivos de ROLE_ADMIN. O token é anexado pelo interceptor do http.

export async function getDashboard(days = 30) {
  const { data } = await http.get('/api/admin/dashboard', { params: { days } })
  return data
}

export async function listUsers(params) {
  const { data } = await http.get('/api/admin/users', { params })
  return data
}

export async function updateUser(id, payload) {
  const { data } = await http.patch(`/api/admin/users/${id}`, payload)
  return data
}

export async function listOrders(params) {
  const { data } = await http.get('/api/admin/orders', { params })
  return data
}

export async function getOrder(id) {
  const { data } = await http.get(`/api/admin/orders/${id}`)
  return data
}

export async function updateOrderStatus(id, status, reason) {
  const { data } = await http.patch(`/api/admin/orders/${id}/status`, { status, reason })
  return data
}

export async function listCategories() {
  const { data } = await http.get('/api/admin/categories')
  return data
}

export async function createCategory(payload) {
  const { data } = await http.post('/api/admin/categories', payload)
  return data
}

export async function updateCategory(id, payload) {
  const { data } = await http.put(`/api/admin/categories/${id}`, payload)
  return data
}

export async function deleteCategory(id) {
  await http.delete(`/api/admin/categories/${id}`)
}

export async function listProducts(params) {
  const { data } = await http.get('/api/admin/products', { params })
  return data
}

export async function getProduct(id) {
  const { data } = await http.get(`/api/admin/products/${id}`)
  return data
}

export async function createProduct(payload) {
  const { data } = await http.post('/api/admin/products', payload)
  return data
}

export async function updateProduct(id, payload) {
  const { data } = await http.put(`/api/admin/products/${id}`, payload)
  return data
}

export async function deleteProduct(id) {
  await http.delete(`/api/admin/products/${id}`)
}

export async function addProductImage(id, file, altText) {
  const form = new FormData()
  form.append('file', file)
  if (altText) {
    form.append('altText', altText)
  }
  const { data } = await http.post(`/api/admin/products/${id}/images`, form, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
  return data
}

export async function deleteProductImage(id, imageId) {
  await http.delete(`/api/admin/products/${id}/images/${imageId}`)
}
