import { Link, NavLink, Outlet } from 'react-router'
import { useAuth } from '../auth/useAuth'

export function Layout() {
  const { authenticated, user, hasRole, login, register, logout } = useAuth()

  return (
    <>
      <header className="site-header">
        <Link to="/" className="brand">
          Diagon
        </Link>
        <nav className="site-nav">
          {authenticated && <NavLink to="/hesabim">Hesabım</NavLink>}
          {hasRole('seller') && <NavLink to="/satici">Satıcı paneli</NavLink>}
        </nav>
        <div className="site-actions">
          {authenticated ? (
            <>
              <span className="user-name">{user.name}</span>
              <button type="button" onClick={logout}>
                Çıkış yap
              </button>
            </>
          ) : (
            <>
              <button type="button" onClick={() => login()}>
                Giriş yap
              </button>
              <button type="button" className="secondary" onClick={register}>
                Kayıt ol
              </button>
            </>
          )}
        </div>
      </header>
      <main className="site-main">
        <Outlet />
      </main>
    </>
  )
}
