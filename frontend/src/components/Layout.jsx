import { useEffect, useState } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigationType } from 'react-router'
import { useAuth } from '../auth/useAuth'
import { useCart } from '../cart/useCart'
import { useCategories } from '../catalog/useCategories'
import { CartIcon } from './Icons'
import { SearchBox } from './SearchBox'

export function Layout() {
  return (
    <>
      <ScrollToTop />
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
      <SiteFooter />
    </>
  )
}

const COPYRIGHT_YEAR = new Date().getFullYear()

const FOOTER_COLUMNS = [
  {
    title: 'Diagon',
    links: [
      { label: 'Hakkımızda', to: '/hakkimizda' },
      { label: 'İletişim', to: '/iletisim' },
    ],
  },
  {
    title: 'Yardım',
    links: [
      { label: 'Sık sorulan sorular', to: '/yardim' },
      { label: 'Kargo', to: '/yardim#kargo' },
      { label: 'İade', to: '/yardim#iade' },
    ],
  },
  {
    title: 'Satıcı',
    links: [{ label: 'Diagon’da satış yap', to: '/satici-ol' }],
  },
  {
    title: 'Yasal',
    links: [
      { label: 'Kişisel verilerin korunması', to: '/kvkk' },
      { label: 'Mesafeli satış sözleşmesi', to: '/mesafeli-satis' },
    ],
  },
]

// Alt bilgi: logo ve tanıtım cümlesi, dört bağlantı sütunu, altta telif ve projenin ne olduğu.
function SiteFooter() {
  return (
    <footer className="site-footer">
      <div className="footer-inner">
        <div className="footer-brand">
          <img src="/logo/diagon-yatay-beyaz.svg" alt="Diagon" width="112" height="29" />
          <p>Birçok mağaza, tek sepet. Markaların resmî mağazaları ve seçili satıcılar bir arada.</p>
        </div>
        {FOOTER_COLUMNS.map((column) => (
          <nav key={column.title} className="footer-column" aria-label={column.title}>
            <h2>{column.title}</h2>
            <ul>
              {column.links.map((link) => (
                <li key={link.to}>
                  <Link to={link.to}>{link.label}</Link>
                </li>
              ))}
            </ul>
          </nav>
        ))}
      </div>
      <div className="footer-bottom">
        <p>© {COPYRIGHT_YEAR} Diagon</p>
        <p>Diagon bir portföy projesidir; satış yapılmaz, ödemeler test kartlarıyla çalışır.</p>
      </div>
    </footer>
  )
}

// Yeni bir sayfaya geçince en üstten başlanır; adreste #bolum varsa o bölüme gidilir ("Yardım › Kargo").
// Geri ve ileri tuşunda (POP) tarayıcı eski konumu kendisi geri getirir. Sadece sorgu değişince
// (süzgeç, sıralama) kaydırılmaz; sayfalama kendisi kaydırır.
function ScrollToTop() {
  const { pathname, hash } = useLocation()
  const navigationType = useNavigationType()

  useEffect(() => {
    if (navigationType === 'POP') return
    const target = hash ? document.getElementById(decodeURIComponent(hash.slice(1))) : null
    if (target) target.scrollIntoView()
    else window.scrollTo({ top: 0 })
  }, [pathname, hash, navigationType])

  return null
}

// Üst bardaki kategoriler. Fareyle ya da klavyeyle bir kategoriye gelince alt kategorileri açılır;
// Esc, menüden çıkmak ya da bir bağlantıya tıklamak menüyü kapatır. Dar ekranda menü açılmaz,
// kategori sayfasındaki yan liste aynı bağlantıları verir.
function CategoryNav() {
  const { status, tree, byId, bySlug } = useCategories()
  const { pathname } = useLocation()
  const [openId, setOpenId] = useState(null)

  if (status !== 'ready') return <nav className="rail-nav" aria-label="Kategoriler" />

  // Alt kategorideyken de üst kategorisinin bağlantısı seçili görünür.
  const slug = pathname.startsWith('/kategori/') ? decodeURIComponent(pathname.split('/')[2]) : null
  let activeRoot = slug ? bySlug.get(slug) : null
  while (activeRoot?.parentId) activeRoot = byId.get(activeRoot.parentId)

  const close = () => setOpenId(null)

  return (
    <nav className="rail-nav" aria-label="Kategoriler">
      <ul>
        {tree.map((category) => (
          <li
            key={category.id}
            onMouseEnter={() => setOpenId(category.id)}
            onMouseLeave={close}
            onFocus={() => setOpenId(category.id)}
            onBlur={(e) => {
              if (!e.currentTarget.contains(e.relatedTarget)) close()
            }}
            onKeyDown={(e) => {
              if (e.key !== 'Escape') return
              close()
              e.currentTarget.querySelector('a')?.focus()
            }}
          >
            <NavLink
              to={`/kategori/${category.slug}`}
              className={category.id === activeRoot?.id ? 'active' : undefined}
              onClick={close}
              end
            >
              {category.name}
            </NavLink>
            {openId === category.id && category.children.length > 0 && (
              <ul className="rail-submenu">
                {category.children.map((child) => (
                  <li key={child.id}>
                    <Link to={`/kategori/${child.slug}`} onClick={close}>
                      {child.name}
                    </Link>
                  </li>
                ))}
                <li className="rail-submenu-all">
                  <Link to={`/kategori/${category.slug}`} onClick={close}>
                    Tümünü gör
                  </Link>
                </li>
              </ul>
            )}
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
