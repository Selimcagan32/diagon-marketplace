import { useEffect } from 'react'
import { useLocation } from 'react-router'
import { useAuth } from './useAuth'
import { useDocumentTitle } from '../utils/useDocumentTitle'

// Giriş yapılmamışsa Keycloak giriş sayfasına yönlendirir.
// role verilirse kullanıcının o role sahip olması da gerekir.
export function RequireAuth({ role, children }) {
  const { authenticated, hasRole, login } = useAuth()
  const location = useLocation()
  useDocumentTitle(authenticated && role && !hasRole(role) ? 'Erişim yok' : undefined)

  useEffect(() => {
    if (!authenticated) login(location.pathname + location.search)
  }, [authenticated, login, location.pathname, location.search])

  if (!authenticated) {
    return <p className="notice">Giriş sayfasına yönlendiriliyorsunuz…</p>
  }

  if (role && !hasRole(role)) {
    return (
      <section>
        <h1>Erişim yok</h1>
        <p>Bu sayfayı görmek için gerekli yetkiniz yok.</p>
      </section>
    )
  }

  return children
}
