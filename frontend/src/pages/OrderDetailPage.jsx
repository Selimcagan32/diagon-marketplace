import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { api } from '../api/client'
import { useResource } from '../api/useResource'
import { Breadcrumbs } from '../components/Breadcrumbs'
import { ErrorState } from '../components/ErrorState'
import { AddressText, OrderLines } from '../components/OrderLines'
import { OrderStatusBadge } from '../components/OrderStatusBadge'
import { PendingPayment } from '../components/PendingPayment'
import { PanelSkeleton } from '../components/Skeletons'
import { formatDateTime, formatOrderNumber, formatOrderStatus, formatPrice } from '../utils/format'
import { NotFoundPage } from './NotFoundPage'
import { useDocumentTitle } from '../utils/useDocumentTitle'

// Satıcının alt siparişi bu sırayla ilerler (OrderStatus durum makinesi).
const SHIPPING_STEPS = ['PAID', 'PREPARING', 'SHIPPED', 'DELIVERED']

export function OrderDetailPage() {
  const { id } = useParams()
  const { status, data: order, error, errorStatus, retry } = useResource(`/orders/${id}`)
  useDocumentTitle(status === 'ready' ? `Sipariş ${formatOrderNumber(order.id)}` : undefined)

  // Başkasının siparişi de 404 döner; ikisi de "bulunamadı" sayfasıyla gösterilir.
  if (status === 'error' && errorStatus === 404)
    return <NotFoundPage title="Sipariş bulunamadı" message="Bu sipariş size ait değil ya da adresi yanlış." />
  if (status === 'error') return <ErrorState message={error} onRetry={retry} />

  return (
    <>
      <Breadcrumbs
        items={[
          { label: 'Hesabım', to: '/hesabim' },
          { label: 'Siparişlerim', to: '/hesabim/siparisler' },
          { label: status === 'ready' ? formatOrderNumber(order.id) : 'Sipariş', to: `/hesabim/siparisler/${id}` },
        ]}
      />
      {status === 'loading' ? <PanelSkeleton /> : <OrderDetail order={order} onChanged={retry} />}
    </>
  )
}

function OrderDetail({ order, onChanged }) {
  // Satıcı adı mağaza sayfasına bağlanır; mağaza listesi gelmezse ad düz yazı kalır.
  const stores = useResource('/stores')
  const storeSlug = (sellerId) =>
    stores.status === 'ready' ? stores.data.find((store) => store.id === sellerId)?.slug : undefined

  return (
    <>
      <header className="order-head">
        <div>
          <h1 className="page-title">Sipariş {formatOrderNumber(order.id)}</h1>
          <p className="order-head-date">{formatDateTime(order.createdAt)}</p>
        </div>
        <OrderStatusBadge status={order.status} />
      </header>

      <div className="checkout">
        <div className="checkout-main">
          {order.paymentInProgress ? (
            <PendingPayment orderId={order.id} onSettled={onChanged} heading="h2" />
          ) : (
            order.status === 'CREATED' && <UnpaidActions order={order} onChanged={onChanged} />
          )}

          {order.subOrders.map((subOrder) => (
            <section key={subOrder.id} className="checkout-panel" aria-label={`Satıcı: ${subOrder.sellerName}`}>
              <div className="checkout-panel-head">
                <h2>
                  <SellerName name={subOrder.sellerName} slug={storeSlug(subOrder.sellerId)} />
                </h2>
                <OrderStatusBadge status={subOrder.status} />
              </div>
              {SHIPPING_STEPS.includes(subOrder.status) && <ShippingProgress status={subOrder.status} />}
              <OrderLines items={subOrder.items} linked />
              <p className="sub-order-total">
                Ara toplam <span>{formatPrice(subOrder.subtotal)}</span>
              </p>
            </section>
          ))}
        </div>

        <aside className="cart-summary" aria-labelledby="total-title">
          <h2 id="total-title">{order.status === 'CREATED' ? 'Ödenecek tutar' : 'Sipariş tutarı'}</h2>
          <dl>
            <div className="cart-summary-total">
              <dt>Toplam</dt>
              <dd>{formatPrice(order.totalAmount)}</dd>
            </div>
          </dl>
          <h2 className="aside-subtitle">Teslimat adresi</h2>
          <AddressText address={order.shippingAddress} />
          {/* Ödenmemiş ya da ödenmeden iptal edilmiş siparişin ödemesi yoktur. */}
          {order.status !== 'CREATED' && order.status !== 'CANCELLED' && <PaymentInfo orderId={order.id} />}
        </aside>
      </div>
    </>
  )
}

function SellerName({ name, slug }) {
  return slug ? <Link to={`/magaza/${slug}`}>{name}</Link> : name
}

// Ödemede kullanılan kart; kart numarasının yalnızca son 4 hanesi saklanır.
function PaymentInfo({ orderId }) {
  const { status, data: payment } = useResource(`/orders/${orderId}/payment`)
  if (status !== 'ready') return null
  return (
    <>
      <h2 className="aside-subtitle">Ödeme</h2>
      <p className="payment-info">
        <span>Kart •••• {payment.cardLast4}</span>
        <span>{formatDateTime(payment.createdAt)}</span>
      </p>
    </>
  )
}

// Ödenmemiş sipariş ödenebilir ya da iptal edilebilir.
function UnpaidActions({ order, onChanged }) {
  const [confirming, setConfirming] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const cancel = () => {
    setBusy(true)
    setError(null)
    api
      .post(`/orders/${order.id}/cancel`)
      .then(onChanged)
      .catch((err) => {
        setError(err.message)
        setBusy(false)
      })
  }

  return (
    <div className="checkout-panel unpaid-actions">
      <p>Bu siparişin ödemesi bekleniyor. Ödenmezse 15 dakika içinde kendiliğinden iptal edilir.</p>
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      <div className="form-actions">
        <Link to={`/odeme/${order.id}`} className="button button-primary">
          Ödemeye git
        </Link>
        {confirming ? (
          <span className="cancel-confirm">
            Sipariş iptal edilsin mi?
            <button type="button" className="button button-secondary" disabled={busy} onClick={cancel}>
              {busy ? 'İptal ediliyor…' : 'Evet, iptal et'}
            </button>
            <button type="button" className="button-link" disabled={busy} onClick={() => setConfirming(false)}>
              Vazgeç
            </button>
          </span>
        ) : (
          <button type="button" className="button-link" onClick={() => setConfirming(true)}>
            Siparişi iptal et
          </button>
        )}
      </div>
    </div>
  )
}

// Ödendi → Hazırlanıyor → Kargoda → Teslim edildi; bulunulan adım işaretlenir.
function ShippingProgress({ status }) {
  const current = SHIPPING_STEPS.indexOf(status)
  return (
    <ol className="shipping-progress" aria-label="Kargo durumu">
      {SHIPPING_STEPS.map((step, i) => (
        <li
          key={step}
          className={i < current ? 'done' : i === current ? 'current' : undefined}
          aria-current={i === current ? 'step' : undefined}
        >
          {formatOrderStatus(step)}
        </li>
      ))}
    </ol>
  )
}
