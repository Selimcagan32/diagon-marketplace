import { useCallback, useEffect, useMemo, useState } from 'react'
import { initKeycloak, keycloak } from './keycloak'
import { AuthContext } from './useAuth'

// Token süresi dolmadan en az bu kadar saniye önce yenilenir.
const MIN_TOKEN_VALIDITY_SECONDS = 30

function readUser() {
  const token = keycloak.tokenParsed
  if (!token) return null
  return {
    id: token.sub,
    name: token.name ?? token.preferred_username,
    email: token.email,
    roles: token.realm_access?.roles ?? [],
  }
}

export function AuthProvider({ children }) {
  const [state, setState] = useState({ ready: false, error: null, user: null })

  useEffect(() => {
    keycloak.onAuthSuccess = () => setState((s) => ({ ...s, user: readUser() }))
    keycloak.onAuthRefreshSuccess = () => setState((s) => ({ ...s, user: readUser() }))
    keycloak.onAuthLogout = () => setState((s) => ({ ...s, user: null }))
    keycloak.onTokenExpired = () => {
      keycloak.updateToken(MIN_TOKEN_VALIDITY_SECONDS).catch(() => keycloak.clearToken())
    }

    initKeycloak()
      .then(() => setState({ ready: true, error: null, user: readUser() }))
      .catch(() => setState({ ready: true, error: 'Giriş sunucusuna ulaşılamadı.', user: null }))
  }, [])

  const login = useCallback(
    (redirectPath) =>
      keycloak.login({
        redirectUri: redirectPath ? window.location.origin + redirectPath : window.location.href,
      }),
    [],
  )

  const register = useCallback(() => keycloak.register({ redirectUri: window.location.href }), [])

  const logout = useCallback(() => keycloak.logout({ redirectUri: window.location.origin }), [])

  // Token'ı süresini beklemeden yeniler; örneğin satıcı onayından sonra yeni rol gelsin diye.
  const refreshUser = useCallback(() => keycloak.updateToken(-1).catch(() => {}), [])

  const value = useMemo(
    () => ({
      ready: state.ready,
      error: state.error,
      user: state.user,
      authenticated: state.user !== null,
      hasRole: (role) => state.user?.roles.includes(role) ?? false,
      login,
      register,
      logout,
      refreshUser,
    }),
    [state, login, register, logout, refreshUser],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
