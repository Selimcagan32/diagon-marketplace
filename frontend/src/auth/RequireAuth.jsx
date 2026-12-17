import { useEffect } from 'react'
import { Link, useLocation } from 'react-router'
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
    return <AccessDenied role={role} hasRole={hasRole} />
  }

  return children
}

// Yetkisiz sayfa: kullanıcıyı rolüne uygun yere yönlendiren düğmelerle.
function AccessDenied({ role, hasRole }) {
  const wantsSeller = role === 'seller'
  return (
    <section className="state-box access-denied" aria-labelledby="access-denied-title">
      <h1 id="access-denied-title">Erişim yok</h1>
      <p>
        {wantsSeller
          ? 'Satıcı paneli yalnızca onaylı satıcılara açık.'
          : 'Bu sayfayı görmek için gerekli yetkiniz yok.'}
      </p>
      <div className="state-box-actions">
        {hasRole('admin') && (
          <Link to="/admin" className="button button-primary">
            Yönetim paneline dön
          </Link>
        )}
        {!hasRole('admin') && hasRole('seller') && (
          <Link to="/satici" className="button button-primary">
            Satıcı paneline git
          </Link>
        )}
        {wantsSeller && !hasRole('admin') && (
          <Link to="/hesabim/satici-basvurusu" className="button button-primary">
            Satıcı başvurusu yap
          </Link>
        )}
        <Link to="/" className="button button-secondary">
          Ana sayfaya dön
        </Link>
      </div>
    </section>
  )
}
