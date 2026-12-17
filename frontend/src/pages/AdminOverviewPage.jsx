import { Link } from 'react-router'
import { useResource } from '../api/useResource'
import { ErrorState } from '../components/ErrorState'
import { ImageSlot } from '../components/ImageSlot'
import { OrderStatusBadge } from '../components/OrderStatusBadge'
import { formatDateTime, formatOrderNumber, formatPrice } from '../utils/format'
import { useDocumentTitle } from '../utils/useDocumentTitle'

// Yönetim panelinin ilk sayfası: ciro ve sayılar, son siparişler, çok satanlar.
export function AdminOverviewPage() {
  useDocumentTitle('Genel bakış · Yönetim')
  const { status, data, error, retry } = useResource('/admin/overview')

  return (
    <section aria-labelledby="admin-overview-title">
      <h1 id="admin-overview-title" className="page-title">
        Genel bakış
      </h1>

      {status === 'error' && <ErrorState message={error} onRetry={retry} />}
      {status !== 'error' && (
        <>
          <dl className="stat-grid">
            <Stat label="Ciro" value={data && formatPrice(data.revenue)} note="Ödenmiş siparişler" />
            <Stat label="Komisyon geliri" value={data && formatPrice(data.commission)} note="Satışlardan kesilen" />
            <Stat label="Sipariş" value={data?.paidOrders.toLocaleString('tr-TR')} note="Ödenmiş" />
            <Stat label="Satıcı" value={data?.sellers.toLocaleString('tr-TR')} note="Onaylı mağaza" />
            <Stat label="Ürün" value={data?.activeProducts.toLocaleString('tr-TR')} note="Satışta" />
          </dl>

          {data && (
            <div className="overview-panels">
              <section className="overview-panel" aria-labelledby="recent-orders-title">
                <h2 id="recent-orders-title">Son siparişler</h2>
                {data.recentOrders.length === 0 ? (
                  <p className="overview-empty">Henüz sipariş yok.</p>
                ) : (
                  <table className="admin-table">
                    <thead>
                      <tr>
                        <th scope="col">Sipariş</th>
                        <th scope="col">Tarih</th>
                        <th scope="col">Durum</th>
                        <th scope="col" className="numeric">
                          Tutar
                        </th>
                      </tr>
                    </thead>
                    <tbody>
                      {data.recentOrders.map((order) => (
                        <tr key={order.id}>
                          <td className="mono">{formatOrderNumber(order.id)}</td>
                          <td>{formatDateTime(order.createdAt)}</td>
                          <td>
                            <OrderStatusBadge status={order.status} />
                          </td>
                          <td className="numeric">{formatPrice(order.totalAmount)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                )}
              </section>

              <section className="overview-panel" aria-labelledby="best-sellers-title">
                <h2 id="best-sellers-title">Çok satanlar</h2>
                {data.bestSellers.length === 0 ? (
                  <p className="overview-empty">Henüz satış yok.</p>
                ) : (
                  <ol className="best-seller-list">
                    {data.bestSellers.map((product) => (
                      <li key={product.productId}>
                        <ImageSlot src={product.imageUrl} alt="" size="thumb" />
                        <Link to={`/urun/${product.productId}`}>{product.name}</Link>
                        <span className="best-seller-quantity">{product.quantity} adet</span>
                      </li>
                    ))}
                  </ol>
                )}
              </section>
            </div>
          )}
        </>
      )}
    </section>
  )
}

// Tek bir sayı kartı; veri gelmeden önce değerin yerinde gri bir yer tutucu durur.
function Stat({ label, value, note }) {
  return (
    <div className="stat">
      <dt>{label}</dt>
      <dd>
        {value ?? <span className="stat-skeleton" aria-hidden="true" />}
        <span className="stat-note">{note}</span>
      </dd>
    </div>
  )
}
