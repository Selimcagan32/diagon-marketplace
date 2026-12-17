import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { api } from '../api/client'
import { useResource } from '../api/useResource'
import { ErrorState } from '../components/ErrorState'
import { ChevronLeft, ChevronRight } from '../components/Icons'
import { AddressText, OrderLines } from '../components/OrderLines'
import { OrderStatusBadge } from '../components/OrderStatusBadge'
import { formatDateTime, formatOrderNumber, formatOrderStatus, formatPrice } from '../utils/format'
import { useDocumentTitle } from '../utils/useDocumentTitle'

const PAGE_SIZE = 10
const FILTERS = ['PAID', 'PREPARING', 'SHIPPED', 'DELIVERED']

// Satıcının bir sonraki adımı; durum makinesinde adım atlanamaz.
const NEXT_STEP = {
  PAID: { status: 'PREPARING', label: 'Hazırlamaya başla' },
  PREPARING: { status: 'SHIPPED', label: 'Kargoya ver' },
  SHIPPED: { status: 'DELIVERED', label: 'Teslim edildi olarak işaretle' },
}

// Satıcının ödenmiş alt siparişleri; ?durum= ile süzülür, ?sayfa= ile sayfalanır.
export function SellerOrdersPage() {
  useDocumentTitle('Siparişler · Satıcı paneli')
  const [params, setParams] = useSearchParams()
  const filter = FILTERS.includes(params.get('durum')) ? params.get('durum') : ''
  const page = Math.max(0, Number.parseInt(params.get('sayfa') ?? '1', 10) - 1 || 0)
  const query = `page=${page}&size=${PAGE_SIZE}${filter ? `&status=${filter}` : ''}`
  const { status, data, error, retry } = useResource(`/seller/sub-orders?${query}`)

  const update = (changes) => {
    const next = new URLSearchParams(params)
    Object.entries(changes).forEach(([key, value]) => (value ? next.set(key, value) : next.delete(key)))
    setParams(next)
    window.scrollTo({ top: 0 })
  }

  return (
    <section aria-labelledby="seller-orders-title">
      <header className="listing-head">
        <div>
          <h1 id="seller-orders-title" className="page-title">
            Siparişler
          </h1>
          <p className="listing-count" aria-live="polite">
            {status === 'ready' ? `${data.totalElements} alt sipariş` : ' '}
          </p>
        </div>
        <label className="sort-control">
          <span>Durum</span>
          <select value={filter} onChange={(e) => update({ durum: e.target.value, sayfa: null })}>
            <option value="">Tümü</option>
            {FILTERS.map((value) => (
              <option key={value} value={value}>
                {formatOrderStatus(value)}
              </option>
            ))}
          </select>
        </label>
      </header>

      {status === 'loading' && <p className="notice">Yükleniyor…</p>}
      {status === 'error' && <ErrorState message={error} onRetry={retry} />}
      {status === 'ready' && data.content.length === 0 && (
        <div className="state-box">
          <h2>{filter ? 'Bu durumda sipariş yok' : 'Henüz ödenmiş siparişiniz yok'}</h2>
          <p>Müşteriler ürünlerinizi satın alıp ödediğinde siparişler burada görünür.</p>
        </div>
      )}
      {status === 'ready' && data.content.length > 0 && (
        <>
          <ul className="seller-orders">
            {data.content.map((subOrder) => (
              <SubOrderCard key={subOrder.id} subOrder={subOrder} onChanged={retry} />
            ))}
          </ul>
          {data.totalPages > 1 && (
            <nav className="pagination" aria-label="Sayfalar">
              <button
                type="button"
                className="button button-secondary"
                disabled={page === 0}
                onClick={() => update({ sayfa: page === 1 ? null : String(page) })}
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
                onClick={() => update({ sayfa: String(page + 2) })}
              >
                Sonraki <ChevronRight />
              </button>
            </nav>
          )}
        </>
      )}
    </section>
  )
}

function SubOrderCard({ subOrder, onChanged }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const next = NEXT_STEP[subOrder.status]

  const advance = () => {
    setBusy(true)
    setError(null)
    api
      .put(`/seller/sub-orders/${subOrder.id}/status`, { status: next.status })
      .then(onChanged)
      .catch((err) => {
        setError(err.message)
        setBusy(false)
      })
  }

  return (
    <li className="checkout-panel seller-order" aria-busy={busy}>
      <div className="checkout-panel-head">
        <h2>
          Sipariş <span className="tabular">{formatOrderNumber(subOrder.orderId)}</span>
        </h2>
        <OrderStatusBadge status={subOrder.status} />
      </div>
      <p className="order-head-date">{formatDateTime(subOrder.createdAt)}</p>

      <div className="seller-order-body">
        <OrderLines items={subOrder.items} />
        <div className="seller-order-side">
          <h3>Teslimat adresi</h3>
          <AddressText address={subOrder.shippingAddress} />
          <dl className="seller-order-money">
            <div>
              <dt>Satış tutarı</dt>
              <dd>{formatPrice(subOrder.subtotal)}</dd>
            </div>
            <div>
              <dt>Komisyon</dt>
              <dd>−{formatPrice(subOrder.commissionAmount)}</dd>
            </div>
            <div className="seller-order-payout">
              <dt>Size kalan</dt>
              <dd>{formatPrice(subOrder.sellerPayout)}</dd>
            </div>
          </dl>
        </div>
      </div>

      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      {next && (
        <button type="button" className="button button-secondary" disabled={busy} onClick={advance}>
          {busy ? 'Kaydediliyor…' : next.label}
        </button>
      )}
    </li>
  )
}
