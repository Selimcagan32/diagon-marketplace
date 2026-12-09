import { ChevronRight } from './Icons'
import { Plate } from './Plate'

// items: [{ label, to }]; son öğe bulunulan sayfadır.
export function Breadcrumbs({ items }) {
  return (
    <nav aria-label="Konum" className="breadcrumbs">
      <ol>
        {items.map((item, i) => {
          const last = i === items.length - 1
          return (
            <li key={item.to ?? item.label}>
              <Plate to={item.to} size="sm" current={last}>
                {item.label}
              </Plate>
              {!last && <ChevronRight className="breadcrumbs-sep" />}
            </li>
          )
        })}
      </ol>
    </nav>
  )
}
