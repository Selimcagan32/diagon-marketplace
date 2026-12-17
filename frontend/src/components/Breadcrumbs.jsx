import { Link } from 'react-router'
import { ChevronRight } from './Icons'

// items: [{ label, to }]; son öğe bulunulan sayfadır ve bağlantı değildir.
// Sade gri metin: sayfanın asıl başlığıyla yarışmaz.
export function Breadcrumbs({ items }) {
  return (
    <nav aria-label="Konum" className="breadcrumbs">
      <ol>
        {items.map((item, i) => {
          const last = i === items.length - 1
          return (
            <li key={item.to ?? item.label}>
              {last || !item.to ? (
                <span aria-current={last ? 'page' : undefined}>{item.label}</span>
              ) : (
                <Link to={item.to}>{item.label}</Link>
              )}
              {!last && <ChevronRight className="breadcrumbs-sep" />}
            </li>
          )
        })}
      </ol>
    </nav>
  )
}
