import { NavLink, Outlet } from 'react-router'

// Satıcı panelinin iskeleti: solda bölümler, sağda seçili bölümün sayfası.
export function SellerPage() {
  return (
    <div className="listing seller-panel">
      <aside className="listing-side" aria-labelledby="seller-nav-title">
        <h2 id="seller-nav-title" className="side-title">
          Satıcı paneli
        </h2>
        <nav aria-labelledby="seller-nav-title">
          <ul>
            <li>
              <NavLink to="/satici" end>
                Siparişler
              </NavLink>
            </li>
            <li>
              <NavLink to="/satici/urunler">Ürünler</NavLink>
            </li>
          </ul>
        </nav>
      </aside>
      <div className="listing-main">
        <Outlet />
      </div>
    </div>
  )
}
