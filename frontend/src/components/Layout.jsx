import { Link, NavLink, Outlet, useLocation } from 'react-router'
import { useAuth } from '../auth/useAuth'
import { useCart } from '../cart/useCart'
import { useCategories } from '../catalog/useCategories'
import { CartIcon } from './Icons'
import { SearchBox } from './SearchBox'

export function Layout() {
  return (
    <>
      <a href="#icerik" className="skip-link">
        İçeriğe geç
      </a>
      {/* Üst satırda logo, arama ve hesap eylemleri; alt satırda kategoriler. */}
      <header className="rail">
        <div className="rail-inner">
          <Link to="/" className="wordmark">
            <img src="/logo/diagon-yatay-beyaz.svg" alt="Diagon ana sayfa" width="112" height="29" />
          </Link>
          <SearchBox />
          <AccountActions />
        </div>
        <div className="rail-inner rail-row">
          <CategoryNav />
        </div>
      </header>
      <main id="icerik" className="site-main">
        <Outlet />
      </main>
      <footer className="site-footer">
        <img src="/logo/diagon-yatay.svg" alt="Diagon" width="93" height="24" />
        <p>Çok satıcılı pazar yeri</p>
      </footer>
    </>
  )
}

function CategoryNav() {
  const { status, tree, byId, bySlug } = useCategories()
  const { pathname } = useLocation()

  if (status !== 'ready') return <nav className="rail-nav" aria-label="Kategoriler" />

  // Alt kategorideyken de üst kategorisinin bağlantısı seçili görünür.
  const slug = pathname.startsWith('/kategori/') ? decodeURIComponent(pathname.split('/')[2]) : null
  let activeRoot = slug ? bySlug.get(slug) : null
  while (activeRoot?.parentId) activeRoot = byId.get(activeRoot.parentId)

  return (
    <nav className="rail-nav" aria-label="Kategoriler">
      <ul>
        {tree.map((category) => (
          <li key={category.id}>
            <NavLink
              to={`/kategori/${category.slug}`}
              className={category.id === activeRoot?.id ? 'active' : undefined}
              end
            >
              {category.name}
            </NavLink>
          </li>
        ))}
      </ul>
    </nav>
  )
}

// Sepet bağlantısı misafire de görünür; sayı sepetteki toplam adettir.
function CartLink() {
  const { itemCount } = useCart()
  const label = itemCount > 0 ? `Sepet, ${itemCount} ürün` : 'Sepet, boş'

  return (
    <NavLink to="/sepet" className="rail-link rail-cart" aria-label={label}>
      <CartIcon />
      <span aria-hidden="true">Sepet</span>
      {itemCount > 0 && (
        <span className="rail-cart-count" aria-hidden="true">
          {itemCount}
        </span>
      )}
    </NavLink>
  )
}

function AccountActions() {
  const { authenticated, user, hasRole, login, register, logout } = useAuth()

  if (!authenticated) {
    return (
      <div className="rail-actions">
        <CartLink />
        <button type="button" className="rail-button" onClick={() => login()}>
          Giriş yap
        </button>
        <button type="button" className="rail-button rail-button-solid" onClick={register}>
          Kayıt ol
        </button>
      </div>
    )
  }

  return (
    <div className="rail-actions">
      <CartLink />
      {hasRole('seller') && (
        <NavLink to="/satici" className="rail-link">
          Satıcı paneli
        </NavLink>
      )}
      {hasRole('admin') && (
        <NavLink to="/admin" className="rail-link">
          Admin
        </NavLink>
      )}
      <NavLink to="/hesabim" className="rail-link">
        {user.name}
      </NavLink>
      <button type="button" className="rail-button" onClick={logout}>
        Çıkış
      </button>
    </div>
  )
}
