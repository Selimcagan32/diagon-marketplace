import http from 'k6/http'
import { fail } from 'k6'
import { Counter } from 'k6/metrics'
import { PASSWORD, TOKEN_URL } from './config.js'

export const tokenRefreshes = new Counter('token_refreshes')

// Süre dolmadan bu kadar önce yenilenir.
const RENEW_BEFORE_MS = 30_000

// Her sanal kullanıcının (VU) kendi belleği vardır: bu değişken kullanıcılar arasında paylaşılmaz.
let session = null

function requestToken(form) {
  return http.post(TOKEN_URL, { client_id: 'diagon-test', ...form }, { tags: { name: 'token', kind: 'auth' } })
}

function store(response) {
  const body = response.json()
  const now = Date.now()
  session = {
    accessToken: body.access_token,
    refreshToken: body.refresh_token,
    expiresAt: now + body.expires_in * 1000,
    refreshExpiresAt: now + body.refresh_expires_in * 1000,
  }
}

/** Kullanıcının access token'ı. İlk çağrıda giriş yapar, sonra sitedeki gibi refresh token'la yeniler. */
export function accessToken(userNumber) {
  const now = Date.now()
  if (session && now < session.expiresAt - RENEW_BEFORE_MS) return session.accessToken

  if (session && now < session.refreshExpiresAt) {
    const renewed = requestToken({ grant_type: 'refresh_token', refresh_token: session.refreshToken })
    if (renewed.status === 200) {
      tokenRefreshes.add(1)
      store(renewed)
      return session.accessToken
    }
  }
  const username = `yuk-${String(userNumber).padStart(4, '0')}@diagon.test`
  const login = requestToken({ grant_type: 'password', username, password: PASSWORD })
  if (login.status !== 200) fail(`Giriş yapılamadı: ${username}, durum ${login.status}`)
  store(login)
  return session.accessToken
}
