// Senaryo 1: gerçekçi alışveriş. Ön kontroldeki 500 kullanıcılık kısa deneme de bu dosyayla yapılır.
//   USERS: kullanıcı sayısı (100, 500, 1000), HOLD_SECONDS: sabit yükün süresi
import exec from 'k6/execution'
import { sleep } from 'k6'
import {
  addToCart, browse, checkout, loadCatalog, search, viewCart, viewProduct,
} from '../lib/shop.js'
import { accessToken } from '../lib/session.js'

const USERS = Number(__ENV.USERS || 100)
const HOLD_SECONDS = Number(__ENV.HOLD_SECONDS || 240)
// Kullanıcılar bu süre içinde sırayla gelir ve giriş yapar; ölçüme katılmaz.
const RAMP_SECONDS = 60

const limits = USERS > 500 ? { p95: 800, p99: 2000 } : { p95: 500, p99: 1500 }

export const options = {
  scenarios: {
    shopping: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: `${RAMP_SECONDS}s`, target: USERS },
        { duration: `${HOLD_SECONDS}s`, target: USERS },
        { duration: '10s', target: 0 },
      ],
      gracefulRampDown: '30s',
    },
  },
  thresholds: {
    'http_req_duration{kind:api,phase:steady}': [`p(95)<${limits.p95}`, `p(99)<${limits.p99}`],
    'http_req_failed{kind:api,phase:steady}': ['rate<0.01'],
    'http_reqs{kind:api,phase:steady}': ['count>0'],
    rate_limited: ['count==0'],
    unauthorized: ['count==0'],
    out_of_stock: ['count==0'],
  },
  summaryTrendStats: ['avg', 'p(50)', 'p(95)', 'p(99)', 'max'],
}

/** Sayfalar arasında bekleme: 3-9 sn, ortalama 6. 1000 kullanıcı saniyede yaklaşık 350 istek eder. */
function think() {
  sleep(3 + Math.random() * 6)
}

export function setup() {
  return loadCatalog()
}

export default function (catalog) {
  const user = exec.vu.idInTest
  const elapsed = (Date.now() - exec.scenario.startTime) / 1000
  // Sadece bütün kullanıcılar içerideyken başlayan adımlar ölçülür; artış ve azalış ölçüme girmez.
  const steady = elapsed >= RAMP_SECONDS && elapsed < RAMP_SECONDS + HOLD_SECONDS
  exec.vu.metrics.tags.phase = steady ? 'steady' : 'ramp'
  accessToken(user)

  // Varsayılan karışım: %45 gezinme, %30 ürün, %15 arama, %7 sepet, %3 sipariş ve ödeme.
  const roll = Math.random() * 100
  if (roll < 45) browse(catalog)
  else if (roll < 75) viewProduct(catalog)
  else if (roll < 90) search()
  else if (roll < 97) {
    addToCart(user, catalog)
    viewCart(user)
  } else checkout(user, catalog, think)
  think()
}
