import { useEffect } from 'react'
import { Link, useLocation } from 'react-router'
import { PageState } from '../components/PageState'
import { PanelSkeleton } from '../components/Skeletons'
import { useAuth } from './useAuth'
import { useDocumentTitle } from '../utils/useDocumentTitle'

// Giriş yapılmamışsa Keycloak giriş sayfasına yönlendirir.
// role verilirse kullanıcının o role sahip olması da gerekir.
// Keycloak henüz hazır değilse beklenir; giriş sunucusuna ulaşılamıyorsa sayfa açılmaz, nedeni söylenir.
export function RequireAuth({ role, children }) {
  const { ready, error, authenticated, hasRole, login } = useAuth()
  const location = useLocation()
  const denied = authenticated && role && !hasRole(role)
  useDocumentTitle(error ? 'Giriş yapılamıyor' : denied ? 'Erişim yok' : undefined)

  useEffect(() => {
    if (ready && !error && !authenticated) login(location.pathname + location.search)
  }, [ready, error, authenticated, login, location.pathname, location.search])

  if (!ready) return <PanelSkeleton />

  if (error) {
    return (
      <PageState
        title="Giriş şu an yapılamıyor"
        message="Giriş sunucusuna ulaşılamadı. Biraz sonra tekrar deneyin; bu arada ürünlere göz atabilirsiniz."
      >
        <button type="button" className="button button-primary" onClick={() => window.location.reload()}>
          Tekrar dene
        </button>
        <Link to="/" className="button button-secondary">
          Ana sayfaya dön
        </Link>
      </PageState>
    )
  }

  if (!authenticated) {
    return <p className="notice">Giriş sayfasına yönlendiriliyorsunuz…</p>
  }

  if (denied) {
    return <AccessDenied role={role} hasRole={hasRole} />
  }

  return children
}

// Yetkisiz sayfa: kullanıcıyı rolüne uygun yere yönlendiren düğmelerle.
function AccessDenied({ role, hasRole }) {
  const wantsSeller = role === 'seller'
  return (
    <PageState
      title="Erişim yok"
      message={
        wantsSeller ? 'Satıcı paneli yalnızca onaylı satıcılara açık.' : 'Bu sayfayı görmek için gerekli yetkiniz yok.'
      }
    >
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
    </PageState>
  )
}
