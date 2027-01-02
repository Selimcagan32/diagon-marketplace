// Sitedeki bir kullanıcının adımları. Her adım, ilgili sayfanın backend'e attığı istekleri yapar.
import http from 'k6/http'
import { check, sleep } from 'k6'
import { Counter } from 'k6/metrics'
import { API_URL, APPROVED_CARD } from './config.js'
import { accessToken } from './session.js'

// Bu üçü normal kullanıcıda hiç görülmemeli; senaryolar sınır olarak 0 koyar.
export const rateLimited = new Counter('rate_limited')
export const unauthorized = new Counter('unauthorized')
export const outOfStock = new Counter('out_of_stock')
export const ordersPaid = new Counter('orders_paid')

// "termoss" → termos: yazım hatasına rağmen doğru ürün bulunmalı.
const SEARCHES = [
  { text: 'kazak', expected: 'kazak' },
  { text: 'pantolon', expected: 'pantolon' },
  { text: 'iphone', expected: 'iphone' },
  { text: 'samsung galaxy', expected: 'galaxy' },
  { text: 'termos', expected: 'termos' },
  { text: 'termoss', expected: 'termos' },
  { text: 'pantalon', expected: 'pantolon' },
]
const SORTS = ['NEWEST', 'PRICE_ASC', 'PRICE_DESC']

let addressId = null

export function pick(list) {
  return list[Math.floor(Math.random() * list.length)]
}

/** Çift sipariş ve çift ödeme korumasının istediği, her deneme için benzersiz anahtar. */
export function newKey() {
  return `k6-${__VU}-${Date.now()}-${Math.random().toString(36).slice(2)}`
}

function send(method, path, name, { user, body, headers } = {}) {
  const params = { headers: { ...headers }, tags: { name, kind: 'api' } }
  if (user) params.headers.Authorization = `Bearer ${accessToken(user)}`
  if (body) params.headers['Content-Type'] = 'application/json'
  const response = http.request(method, `${API_URL}${path}`, body ? JSON.stringify(body) : null, params)
  if (response.status === 429) rateLimited.add(1)
  if (response.status === 401) unauthorized.add(1)
  if (response.status === 409 && String(response.body).includes('INSUFFICIENT_STOCK')) outOfStock.add(1)
  return response
}

function data(response, status, label) {
  const ok = check(response, { [label]: (r) => r.status === status }, { kind: 'api' })
  return ok ? response.json('data') : null
}

/** Testin başında bir kez: kategori ve ürün kimlikleri okunur, bütün kullanıcılar paylaşır. */
export function loadCatalog() {
  const categories = []
  const collect = (nodes) => nodes.forEach((node) => {
    categories.push(node.id)
    collect(node.children || [])
  })
  collect(http.get(`${API_URL}/categories`).json('data'))

  const products = []
  for (let page = 0, pages = 1; page < pages; page += 1) {
    const result = http.get(`${API_URL}/products?size=50&page=${page}`).json('data')
    pages = result.totalPages
    result.content.forEach((product) => products.push(product.id))
  }
  if (products.length === 0) throw new Error('Katalogda ürün yok')
  return { categories, products }
}

export function browse(catalog) {
  const category = pick(catalog.categories)
  data(send('GET', '/categories', 'categories'), 200, 'kategori ağacı geldi')
  data(send('GET', `/products?categoryId=${category}&sort=${pick(SORTS)}`, 'product-list'), 200, 'liste geldi')
}

export function viewProduct(catalog) {
  const id = pick(catalog.products)
  const product = data(send('GET', `/products/${id}`, 'product'), 200, 'ürün geldi')
  data(send('GET', `/products/${id}/availability`, 'availability'), 200, 'stok durumu geldi')
  data(send('GET', `/products/${id}/recommendations`, 'recommendations'), 200, 'öneriler geldi')
  return product
}

export function search() {
  const { text, expected } = pick(SEARCHES)
  const result = data(send('GET', `/search/products?q=${encodeURIComponent(text)}`, 'search'), 200, 'arama cevap verdi')
  if (!result) return
  const names = result.results.content.map((hit) => hit.name.toLocaleLowerCase('tr'))
  check(names, { 'arama doğru ürünü buldu': (list) => list.length > 0 && list[0].includes(expected) }, { kind: 'api' })
}

export function addToCart(user, catalog) {
  const product = viewProduct(catalog)
  if (!product) return null
  const variantId = pick(product.variants).id
  return data(send('POST', '/cart/items', 'cart-add', { user, body: { variantId, quantity: 1 } }), 200, 'sepete eklendi')
}

export function viewCart(user) {
  return data(send('GET', '/cart', 'cart', { user }), 200, 'sepet geldi')
}

function address(user) {
  if (!addressId) {
    const list = data(send('GET', '/addresses', 'addresses', { user }), 200, 'adresler geldi')
    addressId = list && list.length > 0 ? list[0].id : null
  }
  return addressId
}

export function createOrder(user, key = newKey()) {
  const response = send('POST', '/orders', 'order-create',
    { user, body: { addressId: address(user) }, headers: { 'Idempotency-Key': key } })
  return data(response, 201, 'sipariş açıldı')
}

export function pay(user, order, key = newKey()) {
  const response = send('POST', `/orders/${order.id}/payments`, 'payment',
    { user, body: { cardNumber: APPROVED_CARD }, headers: { 'Idempotency-Key': key } })
  let payment = data(response, 201, 'ödeme alındı')
  // Sonuç belirsizse site gibi birkaç saniyede bir sorulur.
  for (let i = 0; payment && payment.status === 'PENDING' && i < 30; i += 1) {
    sleep(3)
    payment = data(send('GET', `/orders/${order.id}/payments/${payment.id}`, 'payment-status', { user }), 200,
      'ödeme durumu geldi')
  }
  const paid = check(payment, { 'ödeme onaylandı': (p) => p !== null && p.status === 'SUCCEEDED' }, { kind: 'api' })
  if (paid) {
    ordersPaid.add(1)
    // data.py check, bu satırlardaki siparişlerin veritabanında da ödenmiş olduğuna bakar.
    console.log(`PAID ${order.id}`)
  }
  return paid
}

export function checkout(user, catalog, think) {
  if (!addToCart(user, catalog)) return
  think()
  viewCart(user)
  think()
  const order = createOrder(user)
  if (!order) return
  think()
  pay(user, order)
}
