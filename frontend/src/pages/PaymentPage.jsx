import { useEffect, useState } from 'react'
import { Link, Navigate, useParams } from 'react-router'
import { useResource } from '../api/useResource'
import { CardForm } from '../components/CardForm'
import { CheckoutSteps } from '../components/CheckoutSteps'
import { ErrorState } from '../components/ErrorState'
import { AddressText, OrderLines } from '../components/OrderLines'
import { PanelSkeleton } from '../components/Skeletons'
import { formatPrice, formatTime } from '../utils/format'
import { useDocumentTitle } from '../utils/useDocumentTitle'

// Backend'deki rezervasyon süresiyle aynı; ödeme en az 1 dakika kalmışsa başlar.
const RESERVATION_MINUTES = 15
const PAYMENT_MARGIN_MS = 60_000

export function PaymentPage() {
  useDocumentTitle('Ödeme')
  const { orderId } = useParams()
  const { status, data: order, error, retry } = useResource(`/orders/${orderId}`)

  if (status === 'error') return <ErrorState message={error} onRetry={retry} />
  if (status === 'loading') return <PanelSkeleton />

  // Ödenmiş ya da iptal edilmiş sipariş tekrar ödenmez; sonucu gösterilir.
  if (order.status !== 'CREATED') return <Navigate to={`/odeme/${orderId}/sonuc`} replace />

  return <PaymentContent order={order} />
}

function PaymentContent({ order }) {
  const deadline = new Date(order.createdAt).getTime() + RESERVATION_MINUTES * 60_000
  const now = useNow()
  const remaining = deadline - PAYMENT_MARGIN_MS - now
  const expired = remaining <= 0

  return (
    <>
      <CheckoutSteps current="odeme" />
      <h1 className="page-title">Ödeme</h1>
      <div className="checkout">
        <div className="checkout-main">
          <section className="checkout-panel" aria-labelledby="card-title">
            <h2 id="card-title">Kart bilgisi</h2>
            {expired ? (
              <div className="form-error" role="alert">
                <p>Ödeme süresi doldu; sipariş birazdan iptal edilecek ve ürünler serbest kalacak.</p>
                <Link to="/sepet">Sepete dön</Link>
              </div>
            ) : (
              <CardForm order={order} />
            )}
          </section>

          <section className="checkout-panel" aria-labelledby="address-title">
            <h2 id="address-title">Teslimat adresi</h2>
            <AddressText address={order.shippingAddress} />
          </section>

          <section className="checkout-panel" aria-labelledby="items-title">
            <h2 id="items-title">Ürünler</h2>
            {order.subOrders.map((subOrder) => (
              <div key={subOrder.id} className="seller-group">
                <p className="seller-group-name">Satıcı: {subOrder.sellerName}</p>
                <OrderLines items={subOrder.items} />
              </div>
            ))}
          </section>
        </div>

        <aside className="cart-summary" aria-labelledby="total-title">
          <h2 id="total-title">Ödenecek tutar</h2>
          <dl>
            <div className="cart-summary-total">
              <dt>Toplam</dt>
              <dd>{formatPrice(order.totalAmount)}</dd>
            </div>
          </dl>
          {!expired && (
            <p className="cart-summary-note">
              Ürünler sizin için ayrıldı. Son ödeme saati {formatTime(deadline - PAYMENT_MARGIN_MS)}.{' '}
              <span className="countdown">Kalan süre {formatRemaining(remaining)}</span>
            </p>
          )}
        </aside>
      </div>
    </>
  )
}

// Her saniye güncellenen şimdiki zaman (geri sayım için).
function useNow() {
  const [now, setNow] = useState(() => Date.now())
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 1000)
    return () => clearInterval(timer)
  }, [])
  return now
}

function formatRemaining(ms) {
  const totalSeconds = Math.max(0, Math.floor(ms / 1000))
  const minutes = Math.floor(totalSeconds / 60)
  const seconds = String(totalSeconds % 60).padStart(2, '0')
  return `${minutes}:${seconds}`
}
