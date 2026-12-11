import http from './http.js'

export async function getCart() {
  const { data } = await http.get('/api/cart')
  return data
}

export async function addItem(productId, quantity = 1) {
  const { data } = await http.post('/api/cart/items', { productId, quantity })
  return data
}

export async function updateItem(itemId, quantity) {
  const { data } = await http.put(`/api/cart/items/${itemId}`, { quantity })
  return data
}

export async function removeItem(itemId) {
  const { data } = await http.delete(`/api/cart/items/${itemId}`)
  return data
}

export async function clearCart() {
  const { data } = await http.delete('/api/cart')
  return data
}
