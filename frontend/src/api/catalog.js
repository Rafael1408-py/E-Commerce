import http from './http.js'

// Endpoints públicos do catálogo. Listagens paginadas não são cacheadas pelo backend;
// categorias, destaques e o detalhe de cada produto são servidos pelo cache Redis.

export async function listCategories() {
  const { data } = await http.get('/api/categories')
  return data
}

export async function listFeaturedProducts() {
  const { data } = await http.get('/api/products/featured')
  return data
}

export async function searchProducts(params) {
  const { data } = await http.get('/api/products', { params })
  return data
}

export async function getProduct(slug) {
  const { data } = await http.get(`/api/products/${encodeURIComponent(slug)}`)
  return data
}
