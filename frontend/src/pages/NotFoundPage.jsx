import { Link } from 'react-router'

export function NotFoundPage() {
  return (
    <div className="state-box">
      <h1>Sayfa bulunamadı</h1>
      <p>Aradığınız sayfa kaldırılmış ya da adresi değişmiş olabilir.</p>
      <Link to="/" className="button button-secondary">
        Ana sayfaya dön
      </Link>
    </div>
  )
}
