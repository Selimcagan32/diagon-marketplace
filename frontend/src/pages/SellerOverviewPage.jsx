import { Link } from 'react-router'
import { useResource } from '../api/useResource'
import { ErrorState } from '../components/ErrorState'
import { ImageSlot } from '../components/ImageSlot'
import { Stat } from '../components/Stat'
import { formatPrice } from '../utils/format'
import { useDocumentTitle } from '../utils/useDocumentTitle'

// Satıcı panelinin ilk sayfası: bekleyen işler, bu ayın satışı ve stoğu azalan ürünler.
export function SellerOverviewPage() {
  useDocumentTitle('Genel bakış · Satıcı paneli')
  const { status, data, error, retry } = useResource('/seller/overview')

  if (status === 'error') return <ErrorState message={error} onRetry={retry} />

  return (
    <section aria-labelledby="seller-overview-title">
      <h1 id="seller-overview-title" className="page-title">
        Genel bakış
      </h1>

      <dl className="stat-grid">
        <Stat
          label="Hazırlanacak"
          value={data?.awaitingPreparation.toLocaleString('tr-TR')}
          note="Siparişleri gör"
          to="/satici/siparisler?durum=PAID"
        />
        <Stat
          label="Kargoya verilecek"
          value={data?.awaitingShipment.toLocaleString('tr-TR')}
          note="Siparişleri gör"
          to="/satici/siparisler?durum=PREPARING"
        />
        <Stat
          label="Bu ayın satışı"
          value={data && formatPrice(data.monthSales)}
          note={data ? `${data.monthOrders.toLocaleString('tr-TR')} sipariş` : ' '}
        />
        <Stat label="Size kalan" value={data && formatPrice(data.monthPayout)} note="Komisyon düşülmüş" />
      </dl>

      {data && (
        <section className="overview-panel" aria-labelledby="low-stock-title">
          <h2 id="low-stock-title">Stoğu azalanlar</h2>
          {data.lowStock.length === 0 ? (
            <p className="overview-empty">Stoğu azalan ürün yok.</p>
          ) : (
            <ul className="low-stock-list">
              {data.lowStock.map((item) => (
                <li key={item.variantId}>
                  <ImageSlot src={item.imageUrl} alt="" size="thumb" />
                  <span className="low-stock-name">
                    <Link to={`/satici/urunler/${item.productId}`}>{item.productName}</Link>
                    <span>{item.variantName}</span>
                  </span>
                  {item.available === 0 ? (
                    <span className="status-badge status-cancelled">Tükendi</span>
                  ) : (
                    <span className="status-badge status-preparing">Son {item.available}</span>
                  )}
                </li>
              ))}
            </ul>
          )}
        </section>
      )}
    </section>
  )
}
