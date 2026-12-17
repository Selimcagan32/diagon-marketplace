import { Link } from 'react-router'
import { useResource } from '../api/useResource'
import { ErrorState } from '../components/ErrorState'
import { TableSkeleton } from '../components/Skeletons'
import { formatPrice } from '../utils/format'
import { useDocumentTitle } from '../utils/useDocumentTitle'

// Onaylı mağazalar; ürün sayısı, ödenmiş sipariş ve ciroyla. Ciroya göre sıralı gelir.
export function AdminStoresPage() {
  useDocumentTitle('Mağazalar · Yönetim')
  const { status, data, error, retry } = useResource('/admin/stores')

  return (
    <section aria-labelledby="admin-stores-title">
      <header className="listing-head">
        <div>
          <h1 id="admin-stores-title" className="page-title">
            Mağazalar
          </h1>
          <p className="listing-count" aria-live="polite">
            {status === 'ready' ? `${data.length} onaylı mağaza, ciroya göre` : ' '}
          </p>
        </div>
      </header>

      {status === 'loading' && <TableSkeleton rows={6} columns={4} />}
      {status === 'error' && <ErrorState message={error} onRetry={retry} />}
      {status === 'ready' && data.length === 0 && (
        <div className="state-box">
          <h2>Onaylı mağaza yok</h2>
          <p>Satıcı başvurusu onaylanınca mağaza burada görünür.</p>
        </div>
      )}
      {status === 'ready' && data.length > 0 && (
        <div className="admin-table-wrap">
          <table className="admin-table">
            <thead>
              <tr>
                <th scope="col">Mağaza</th>
                <th scope="col">Şehir</th>
                <th scope="col" className="numeric">
                  Ürün
                </th>
                <th scope="col" className="numeric">
                  Sipariş
                </th>
                <th scope="col" className="numeric">
                  Ciro
                </th>
              </tr>
            </thead>
            <tbody>
              {data.map((store) => (
                <tr key={store.id}>
                  <td>
                    <Link to={`/magaza/${store.slug}`} className="admin-table-link">
                      {store.storeName}
                    </Link>
                    {store.official && <span className="admin-tag">Resmî</span>}
                  </td>
                  <td>{store.city ?? '—'}</td>
                  <td className="numeric">{store.activeProducts}</td>
                  <td className="numeric">{store.paidOrders}</td>
                  <td className="numeric">{formatPrice(store.revenue)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
