import { Link } from 'react-router'

// Panellerdeki tek bir sayı kartı; veri gelmeden önce değerin yerinde gri bir yer tutucu durur.
// to verilirse alttaki not o sayfaya bağlanır (örneğin bekleyen siparişlerin listesine).
export function Stat({ label, value, note, to }) {
  return (
    <div className="stat">
      <dt>{label}</dt>
      <dd>
        {value ?? <span className="stat-skeleton" aria-hidden="true" />}
        {to ? (
          <Link to={to} className="stat-note">
            {note}
          </Link>
        ) : (
          <span className="stat-note">{note}</span>
        )}
      </dd>
    </div>
  )
}
