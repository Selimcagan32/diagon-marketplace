import { useSearchParams } from 'react-router'
import { useResource } from '../api/useResource'
import { ErrorState } from '../components/ErrorState'
import { OrderStatusBadge } from '../components/OrderStatusBadge'
import { Pagination } from '../components/Pagination'
import { TableSkeleton } from '../components/Skeletons'
import { formatDateTime, formatOrderNumber, formatOrderStatus, formatPrice } from '../utils/format'
import { pageFromParams } from '../utils/page'
import { useDocumentTitle } from '../utils/useDocumentTitle'

const PAGE_SIZE = 20
const STATUSES = ['CREATED', 'PAID', 'PREPARING', 'SHIPPED', 'DELIVERED', 'CANCELLED']

// Bütün siparişler, en yeniden eskiye; ?durum= ile süzülür, ?sayfa= ile sayfalanır.
export function AdminOrdersPage() {
  useDocumentTitle('Siparişler · Yönetim')
  const [params, setParams] = useSearchParams()
  const status = STATUSES.includes(params.get('durum')) ? params.get('durum') : ''
  const page = pageFromParams(params)
  const { status: loadStatus, data, error, retry } = useResource(
    `/admin/orders?page=${page}&size=${PAGE_SIZE}${status ? `&status=${status}` : ''}`,
  )

  const goTo = (next) => {
    const values = { durum: status, sayfa: next === 0 ? '' : String(next + 1) }
    setParams(Object.fromEntries(Object.entries(values).filter(([, value]) => value)))
    window.scrollTo({ top: 0 })
  }

  return (
    <section aria-labelledby="admin-orders-title">
      <header className="listing-head">
        <div>
          <h1 id="admin-orders-title" className="page-title">
            Siparişler
          </h1>
          <p className="listing-count" aria-live="polite">
            {loadStatus === 'ready' ? `${data.totalElements.toLocaleString('tr-TR')} sipariş` : ' '}
          </p>
        </div>
        <label className="sort-control">
          <span>Durum</span>
          <select value={status} onChange={(e) => setParams(e.target.value ? { durum: e.target.value } : {})}>
            <option value="">Hepsi</option>
            {STATUSES.map((s) => (
              <option key={s} value={s}>
                {formatOrderStatus(s)}
              </option>
            ))}
          </select>
        </label>
      </header>

      {loadStatus === 'loading' && <TableSkeleton rows={8} columns={5} />}
      {loadStatus === 'error' && <ErrorState message={error} onRetry={retry} />}
      {loadStatus === 'ready' && data.content.length === 0 && (
        <div className="state-box">
          <h2>Sipariş yok</h2>
          <p>{status ? 'Bu durumda sipariş yok.' : 'Müşteriler sipariş verdiğinde burada görünür.'}</p>
        </div>
      )}
      {loadStatus === 'ready' && data.content.length > 0 && (
        <>
          <div className="admin-table-wrap">
            <table className="admin-table">
              <thead>
                <tr>
                  <th scope="col">Sipariş</th>
                  <th scope="col">Tarih</th>
                  <th scope="col">Mağaza</th>
                  <th scope="col">Teslimat</th>
                  <th scope="col">Durum</th>
                  <th scope="col" className="numeric">
                    Tutar
                  </th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((order) => (
                  <tr key={order.id}>
                    <td className="mono">{formatOrderNumber(order.id)}</td>
                    <td>{formatDateTime(order.createdAt)}</td>
                    <td>{order.stores.join(', ')}</td>
                    <td>{order.city}</td>
                    <td>
                      <OrderStatusBadge status={order.status} />
                    </td>
                    <td className="numeric">
                      {formatPrice(order.totalAmount)}
                      <span className="admin-table-sub">{order.itemCount} ürün</span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pagination page={page} totalPages={data.totalPages} onChange={goTo} />
        </>
      )}
    </section>
  )
}
