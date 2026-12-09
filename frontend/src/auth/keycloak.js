import Keycloak from 'keycloak-js'

export const keycloak = new Keycloak({
  url: import.meta.env.VITE_KEYCLOAK_URL ?? 'http://localhost:8081',
  realm: import.meta.env.VITE_KEYCLOAK_REALM ?? 'diagon',
  clientId: import.meta.env.VITE_KEYCLOAK_CLIENT_ID ?? 'diagon-frontend',
})

let initPromise

// Keycloak örneği yalnızca bir kez başlatılabilir; React StrictMode
// efektleri iki kez çalıştırdığı için aynı sözü paylaşıyoruz.
export function initKeycloak() {
  initPromise ??= keycloak.init({
    onLoad: 'check-sso',
    pkceMethod: 'S256',
    silentCheckSsoRedirectUri: `${window.location.origin}/silent-check-sso.html`,
    checkLoginIframe: false,
  })
  return initPromise
}
