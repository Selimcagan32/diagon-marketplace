// Ön kontrol: 5 kullanıcı her adımı birer kez yapar. Ana ölçümden önce hepsi hatasız geçmeli.
import { sleep } from 'k6'
import {
  addToCart, browse, checkout, loadCatalog, search, viewCart, viewProduct,
} from '../lib/shop.js'

export const options = {
  scenarios: {
    smoke: { executor: 'per-vu-iterations', vus: 5, iterations: 1, maxDuration: '1m' },
  },
  thresholds: {
    checks: ['rate==1'],
    http_req_failed: ['rate==0'],
    orders_paid: ['count==5'],
  },
}

export function setup() {
  return loadCatalog()
}

export default function (catalog) {
  const user = __VU
  browse(catalog)
  viewProduct(catalog)
  for (let i = 0; i < 5; i += 1) search()
  addToCart(user, catalog)
  viewCart(user)
  checkout(user, catalog, () => sleep(1))
}
