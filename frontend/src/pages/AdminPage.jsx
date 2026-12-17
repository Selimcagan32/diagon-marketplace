import { NavLink, Outlet } from 'react-router'

// Yönetim panelinin iskeleti: solda bölümler, sağda seçili bölümün sayfası.
export function AdminPage() {
  return (
    <div className="listing">
      <aside className="listing-side" aria-labelledby="admin-nav-title">
        <h2 id="admin-nav-title" className="side-title">
          Yönetim paneli
        </h2>
        <nav aria-labelledby="admin-nav-title">
          <ul>
            <li>
              <NavLink to="/admin" end>
                Genel bakış
              </NavLink>
            </li>
            <li>
              <NavLink to="/admin/magazalar">Mağazalar</NavLink>
            </li>
            <li>
              <NavLink to="/admin/urunler">Ürünler</NavLink>
            </li>
            <li>
              <NavLink to="/admin/siparisler">Siparişler</NavLink>
            </li>
            <li>
              <NavLink to="/admin/basvurular">Satıcı başvuruları</NavLink>
            </li>
            <li>
              <NavLink to="/admin/kategoriler">Kategoriler</NavLink>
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
