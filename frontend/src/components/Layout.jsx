import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigationType } from 'react-router'
import { useAuth } from '../auth/useAuth'
import { useCart } from '../cart/useCart'
import { useCategories } from '../catalog/useCategories'
import { api } from '../api/client'
import { CartIcon, ChevronDown, PinIcon, UserIcon } from './Icons'
import { SearchBox } from './SearchBox'

export function Layout() {
  return (
    <>
      <ScrollToTop />
      <a href="#icerik" className="skip-link">
        İçeriğe geç
      </a>
      {/* En üstte ince bağlantı satırı; ortada logo, arama ve hesap eylemleri; altta kategoriler. */}
      <header className="rail">
        <TopLinks />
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
        <AuthNotice />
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
// Yatay kayan listenin hangi uçlarında görünmeyen öğe kaldığını izler. Dar ekranda kategori şeridi
// kayar; devamı olan kenar soluklaşır ki kaydırılabildiği belli olsun.
function useScrollEdges() {
  // Liste kategoriler yüklenince çizilir; callback ref sayesinde öğe ekrana geldiğinde ölçülür.
  const [element, setElement] = useState(null)
  const [edges, setEdges] = useState({ start: false, end: false })

  const measure = useCallback((el) => {
    const start = el.scrollLeft > 1
    const end = el.scrollLeft + el.clientWidth < el.scrollWidth - 1
    setEdges((prev) => (prev.start === start && prev.end === end ? prev : { start, end }))
  }, [])

  useEffect(() => {
    if (!element) return undefined
    // Gözlemci başlarken bir kez, sonra her boyut değişiminde ölçer.
    const observer = new ResizeObserver(() => measure(element))
    observer.observe(element)
    return () => observer.disconnect()
  }, [element, measure])

  return { ref: setElement, edges, onScroll: (e) => measure(e.currentTarget) }
}

function CategoryNav() {
  const { status, tree, byId, bySlug } = useCategories()
  const { pathname } = useLocation()
  const [openId, setOpenId] = useState(null)
  const scroll = useScrollEdges()

  if (status !== 'ready') return <nav className="rail-nav" aria-label="Kategoriler" />
  const fade = [scroll.edges.start && 'fade-start', scroll.edges.end && 'fade-end'].filter(Boolean).join(' ')

  // Alt kategorideyken de üst kategorisinin bağlantısı seçili görünür.
  const slug = pathname.startsWith('/kategori/') ? decodeURIComponent(pathname.split('/')[2]) : null
  let activeRoot = slug ? bySlug.get(slug) : null
  while (activeRoot?.parentId) activeRoot = byId.get(activeRoot.parentId)

  const close = () => setOpenId(null)

  return (
    <nav className="rail-nav" aria-label="Kategoriler">
      <ul ref={scroll.ref} onScroll={scroll.onScroll} className={fade || undefined}>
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

// Üst barın üstündeki ince satır: girişliyken teslimat adresi, sağda sık kullanılan bağlantılar.
function TopLinks() {
  const { authenticated, hasRole } = useAuth()

  return (
    <div className="rail-top">
      <div className="rail-top-inner">
        {authenticated ? <DeliveryAddress /> : <span className="rail-top-tagline">Birçok mağaza, tek sepet</span>}
        <ul className="rail-top-links">
          {authenticated && (
            <li>
              <Link to="/hesabim/siparisler">Siparişlerim</Link>
            </li>
          )}
          {hasRole('admin') && (
            <li>
              <Link to="/admin">Yönetim paneli</Link>
            </li>
          )}
          {!hasRole('seller') && !hasRole('admin') && (
            <li>
              <Link to="/satici-ol">Diagon’da satış yap</Link>
            </li>
          )}
          <li>
            <Link to="/yardim">Yardım</Link>
          </li>
        </ul>
      </div>
    </div>
  )
}

// Teslimat adresi göstergesi: adres defterindeki ilk adresin ilçe ve ili. Adres hesap sayfasında
// değişebileceği için sayfa değiştikçe yeniden okunur; okunurken eski değer ekranda kalır.
function DeliveryAddress() {
  const { pathname } = useLocation()
  const [address, setAddress] = useState(undefined)

  useEffect(() => {
    let active = true
    api
      .get('/addresses')
      .then((list) => active && setAddress(list[0] ?? null))
      .catch(() => active && setAddress(undefined))
    return () => {
      active = false
    }
  }, [pathname])

  if (address === undefined) return <span />

  return (
    <Link to="/hesabim/adresler" className="rail-top-address">
      <PinIcon />
      {address ? (
        <span>
          Teslimat: <strong>{`${address.district} / ${address.city}`}</strong>
        </span>
      ) : (
        <span>Teslimat adresi ekle</span>
      )}
    </Link>
  )
}

// Giriş sunucusuna ulaşılamazsa site açık kalır; kullanıcıya neyin çalışmadığı söylenir.
function AuthNotice() {
  const { error } = useAuth()
  if (!error) return null
  return (
    <p className="auth-notice" role="status">
      Giriş şu an yapılamıyor. Ürünlere göz atabilir ve sepetinize ekleyebilirsiniz; sipariş için biraz sonra tekrar
      deneyin.
    </p>
  )
}

function AccountActions() {
  const { ready, error, authenticated, user, hasRole, login, register, logout } = useAuth()

  // Keycloak yanıt verene kadar giriş düğmelerinin yeri boş tutulur; "Giriş yap" görünüp hemen
  // kullanıcı adına dönmez. Giriş sunucusu kapalıysa düğmeler gizlenir, sayfanın üstünde not çıkar.
  if (!ready || error) {
    return (
      <div className="rail-actions">
        <CartLink />
        {!ready && <span className="rail-account-placeholder" aria-hidden="true" />}
      </div>
    )
  }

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
      <AccountMenu user={user} hasRole={hasRole} logout={logout} />
    </div>
  )
}

// Hesabım açılır menüsü. Dışarı tıklamak, Esc ya da bir bağlantıya gitmek menüyü kapatır.
function AccountMenu({ user, hasRole, logout }) {
  const [open, setOpen] = useState(false)
  const rootRef = useRef(null)
  const { pathname } = useLocation()
  const [openedAt, setOpenedAt] = useState(pathname)

  // Sayfa değişince menü kapanır (render sırasında, efekt gerekmeden).
  if (open && openedAt !== pathname) {
    setOpen(false)
  }

  useEffect(() => {
    if (!open) return
    const onPointerDown = (e) => {
      if (!rootRef.current?.contains(e.target)) setOpen(false)
    }
    const onKeyDown = (e) => {
      if (e.key !== 'Escape') return
      setOpen(false)
      rootRef.current?.querySelector('button')?.focus()
    }
    document.addEventListener('pointerdown', onPointerDown)
    document.addEventListener('keydown', onKeyDown)
    return () => {
      document.removeEventListener('pointerdown', onPointerDown)
      document.removeEventListener('keydown', onKeyDown)
    }
  }, [open])

  const toggle = () => {
    setOpenedAt(pathname)
    setOpen((value) => !value)
  }
  const firstName = user.name.split(' ')[0]

  return (
    <div className="account-menu" ref={rootRef}>
      <button
        type="button"
        className="rail-link account-menu-button"
        aria-label={`Hesabım, ${user.name}`}
        aria-expanded={open}
        aria-controls="account-menu-list"
        onClick={toggle}
      >
        <UserIcon />
        <span className="account-menu-name">{firstName}</span>
        <ChevronDown />
      </button>
      {open && (
        <div id="account-menu-list" className="account-menu-list">
          <p className="account-menu-user">{user.name}</p>
          <ul>
            <li>
              <Link to="/hesabim">Hesabım</Link>
            </li>
            <li>
              <Link to="/hesabim/siparisler">Siparişlerim</Link>
            </li>
            {hasRole('seller') && (
              <li>
                <Link to="/satici">Satıcı paneli</Link>
              </li>
            )}
            {hasRole('admin') && (
              <li>
                <Link to="/admin">Yönetim paneli</Link>
              </li>
            )}
          </ul>
          <button type="button" className="account-menu-logout" onClick={logout}>
            Çıkış yap
          </button>
        </div>
      )}
    </div>
  )
}
