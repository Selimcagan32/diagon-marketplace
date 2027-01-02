// Adresler ve hesaplar ortam değişkeninden gelir (k6 run -e API_URL=...).
function required(name) {
  const value = __ENV[name]
  if (!value) throw new Error(`${name} verilmedi (k6 run -e ${name}=...)`)
  return value
}

export const API_URL = `${required('API_URL').replace(/\/$/, '')}/api/v1`
export const TOKEN_URL = `${required('KEYCLOAK_URL').replace(/\/$/, '')}/realms/diagon/protocol/openid-connect/token`
export const PASSWORD = required('LOAD_PASSWORD')
export const APPROVED_CARD = '4242424242424242'
