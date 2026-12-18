import { Link } from 'react-router'
import { PageState } from '../components/PageState'
import { useDocumentTitle } from '../utils/useDocumentTitle'

// Bulunamayan sayfa ya da kayıt. Ürün, mağaza gibi sayfalar kendi başlık ve açıklamasını verir.
export function NotFoundPage({
  title = 'Sayfa bulunamadı',
  message = 'Aradığınız sayfa kaldırılmış ya da adresi değişmiş olabilir. Aradığınızı arama kutusundan bulabilirsiniz.',
}) {
  useDocumentTitle(title)
  return (
    <PageState kicker="404" title={title} message={message} search>
      <Link to="/" className="button button-secondary">
        Ana sayfaya dön
      </Link>
    </PageState>
  )
}
