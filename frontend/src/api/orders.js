import http from './http.js'

export async function createOrder(addressId, paymentToken, idempotencyKey) {
  const { data } = await http.post(
    '/api/orders',
    { addressId, paymentToken },
    { headers: { 'Idempotency-Key': idempotencyKey } },
  )
  return data
}

export async function listOrders(page = 0, size = 10) {
  const { data } = await http.get('/api/orders', { params: { page, size } })
  return data
}

export async function getOrder(orderId) {
  const { data } = await http.get(`/api/orders/${orderId}`)
  return data
}

export async function cancelOrder(orderId) {
  const { data } = await http.post(`/api/orders/${orderId}/cancel`)
  return data
}
