import axios from 'axios'
import { keycloak } from '../auth/keycloak'

// Token süresi bundan az kaldıysa istekten önce yenilenir (saniye).
const MIN_TOKEN_VALIDITY_SECONDS = 30

export class ApiError extends Error {
  constructor(code, message, status, fieldErrors) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.status = status
    this.fieldErrors = fieldErrors ?? {}
  }
}

export const api = axios.create({
  baseURL: '/api/v1',
  timeout: 10_000,
})

// Her isteğe giriş yapılmışsa güncel access token eklenir.
api.interceptors.request.use(async (config) => {
  if (keycloak.authenticated) {
    try {
      await keycloak.updateToken(MIN_TOKEN_VALIDITY_SECONDS)
    } catch {
      // Oturum Keycloak tarafında sona ermiş; kullanıcı yeniden giriş yapmalı.
      keycloak.clearToken()
      throw new ApiError('UNAUTHORIZED', 'Oturumunuzun süresi doldu, lütfen tekrar giriş yapın.', 401)
    }
    config.headers.Authorization = `Bearer ${keycloak.token}`
  }
  return config
})

// Backend her cevabı { success, data, error } zarfında döner.
// Başarılı cevapta doğrudan "data", hatada ApiError verilir.
api.interceptors.response.use(
  (response) => response.data.data,
  (error) => {
    if (error instanceof ApiError) return Promise.reject(error)

    const status = error.response?.status
    const body = error.response?.data?.error

    if (status === 401 && keycloak.authenticated) {
      keycloak.clearToken()
    }

    return Promise.reject(
      new ApiError(
        body?.code ?? 'NETWORK_ERROR',
        body?.message ?? 'Sunucuya ulaşılamadı, lütfen tekrar deneyin.',
        status,
        body?.fieldErrors,
      ),
    )
  },
)
