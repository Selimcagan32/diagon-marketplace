import { Link, useSearchParams } from 'react-router'
import { useResource } from '../api/useResource'
import { Breadcrumbs } from '../components/Breadcrumbs'
import { ErrorState } from '../components/ErrorState'
import { ChevronLeft, ChevronRight } from '../components/Icons'
import { OrderStatusBadge } from '../components/OrderStatusBadge'
import { formatDateTime, formatOrderNumber, formatPrice } from '../utils/format'
import { useDocumentTitle } from '../utils/useDocumentTitle'

const PAGE_SIZE = 10

// Müşterinin siparişleri, en yeniden eskiye; sayfa adresi ?sayfa= ile taşınır.
export function OrdersPage() {
  useDocumentTitle('Siparişlerim')
  const [params, setParams] = useSearchParams()
  const page = Math.max(0, Number.parseInt(params.get('sayfa') ?? '1', 10) - 1 || 0)
  const { status, data, error, retry } = useResource(`/orders?page=${page}&size=${PAGE_SIZE}`)

  const goTo = (nextPage) => {
    setParams(nextPage === 0 ? {} : { sayfa: String(nextPage + 1) })
    window.scrollTo({ top: 0 })
  }

  return (
    <>
      <Breadcrumbs
        items={[
          { label: 'Hesabım', to: '/hesabim' },
          { label: 'Siparişlerim', to: '/hesabim/siparisler' },
        ]}
      />
      <h1 className="page-title">Siparişlerim</h1>

      {status === 'loading' && <OrdersSkeleton />}
      {status === 'error' && <ErrorState message={error} onRetry={retry} />}
      {status === 'ready' && data.totalElements === 0 && (
        <div className="state-box orders-empty">
          <h2>Henüz siparişiniz yok</h2>
          <p>Verdiğiniz siparişler burada listelenecek.</p>
          <Link to="/" className="button button-secondary">
            Alışverişe başla
          </Link>
        </div>
      )}
      {status === 'ready' && data.totalElements > 0 && data.content.length === 0 && (
        <div className="state-box orders-empty">
          <h2>Bu sayfada sipariş yok</h2>
          <button type="button" className="button button-secondary" onClick={() => goTo(0)}>
            İlk sayfaya dön
          </button>
        </div>
      )}
      {status === 'ready' && data.content.length > 0 && (
        <>
          <ul className="order-list">
            {data.content.map((order) => (
              <li key={order.id}>
                <Link to={`/hesabim/siparisler/${order.id}`} className="order-row">
                  <OrderImages urls={order.imageUrls} />
                  <span className="order-row-main">
                    <span className="order-row-number">
                      Sipariş <span>{formatOrderNumber(order.id)}</span>
                    </span>
                    <span className="order-row-date">
                      {formatDateTime(order.createdAt)} · {order.itemCount} ürün
                    </span>
                  </span>
                  <OrderStatusBadge status={order.status} />
                  <span className="order-row-total">{formatPrice(order.totalAmount)}</span>
                  <ChevronRight className="order-row-arrow" />
                </Link>
              </li>
            ))}
          </ul>
          {data.totalPages > 1 && (
            <nav className="pagination" aria-label="Sayfalar">
              <button
                type="button"
                className="button button-secondary"
                disabled={page === 0}
                onClick={() => goTo(page - 1)}
              >
                <ChevronLeft /> Önceki
              </button>
              <span className="pagination-status">
                Sayfa {page + 1} / {data.totalPages}
              </span>
              <button
                type="button"
                className="button button-secondary"
                disabled={page + 1 >= data.totalPages}
                onClick={() => goTo(page + 1)}
              >
                Sonraki <ChevronRight />
              </button>
            </nav>
          )}
        </>
      )}
    </>
  )
}

// Siparişteki ilk birkaç ürünün küçük görselleri, üst üste binerek dizilir.
function OrderImages({ urls }) {
  return (
    <span className="order-row-images" aria-hidden="true">
      {urls.map((url) => (
        <img key={url} src={url} alt="" loading="lazy" />
      ))}
    </span>
  )
}

function OrdersSkeleton() {
  return (
    <ul className="order-list" aria-hidden="true">
      {[0, 1, 2].map((n) => (
        <li key={n} className="order-row">
          <span className="order-row-images" />
          <span className="order-row-main">
            <span className="skeleton skeleton-line title" />
            <span className="skeleton skeleton-line short" />
          </span>
        </li>
      ))}
    </ul>
  )
}
