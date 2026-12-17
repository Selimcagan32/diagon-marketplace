import { useEffect, useRef } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router'

// Hesabım, satıcı ve yönetim panellerinin ortak iskeleti: solda bölümler, sağda seçili bölümün sayfası.
// Dar ekranda menü yana kayan sekmelere döner; seçili sekme görünür alana kaydırılır.
export function PanelLayout({ id, title, links }) {
  const listRef = useRef(null)
  const { pathname } = useLocation()

  useEffect(() => {
    const list = listRef.current
    const active = list?.querySelector('[aria-current="page"]')
    if (!active || list.scrollWidth <= list.clientWidth) return
    const left = active.offsetLeft - list.offsetLeft
    if (left < list.scrollLeft || left + active.offsetWidth > list.scrollLeft + list.clientWidth) {
      list.scrollTo({ left: left - 8 })
    }
  }, [pathname])

  return (
    <div className="listing">
      <aside className="listing-side panel-side" aria-labelledby={id}>
        <h2 id={id} className="side-title">
          {title}
        </h2>
        <nav aria-labelledby={id}>
          <ul ref={listRef}>
            {links.map((link) => (
              <li key={link.to}>
                <NavLink to={link.to} end={link.end}>
                  {link.label}
                </NavLink>
              </li>
            ))}
          </ul>
        </nav>
      </aside>
      <div className="listing-main">
        <Outlet />
      </div>
    </div>
  )
}
