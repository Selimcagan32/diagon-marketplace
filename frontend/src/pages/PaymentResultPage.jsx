import { Link, useLocation, useParams } from 'react-router'
import { useResource } from '../api/useResource'
import { CheckoutSteps } from '../components/CheckoutSteps'
import { ErrorState } from '../components/ErrorState'
import { CheckCircleIcon, TruckIcon } from '../components/Icons'
import { AddressText, OrderLines } from '../components/OrderLines'
import { PendingPayment } from '../components/PendingPayment'
import { PanelSkeleton } from '../components/Skeletons'
import { deliveryRange, formatDeliveryRange } from '../utils/delivery'
import { formatOrderNumber, formatPrice } from '../utils/format'
import { useDocumentTitle } from '../utils/useDocumentTitle'

const FAILURE_MESSAGES = {
  CARD_DECLINED: 'Kartınız bankanız tarafından reddedildi.',
  UNKNOWN_TEST_CARD: 'Bu kart numarası tanınmadı.',
}

// Ödemenin son adımı. Sonuç siparişin güncel durumundan okunur; ödeme sayfasından gelindiyse
// ödeme cevabı (ret nedeni, kartın son 4 hanesi) de gösterilir.
export function PaymentResultPage() {
  useDocumentTitle('Ödeme sonucu')
  const { orderId } = useParams()
  const payment = useLocation().state?.payment ?? null
  const { status, data: order, error, retry } = useResource(`/orders/${orderId}`)

  if (status === 'error') return <ErrorState message={error} onRetry={retry} />
  if (status === 'loading') return <PanelSkeleton panels={1} />

  return (
    <>
      <CheckoutSteps current="sonuc" />
      {order.paymentInProgress ? (
        <PendingPayment orderId={order.id} onSettled={retry} />
      ) : order.status === 'CREATED' ? (
        <div className="state-box">
          <h1>Ödeme bekleniyor</h1>
          <p>Bu siparişin ödemesi henüz yapılmadı.</p>
          <Link to={`/odeme/${order.id}`} className="button button-primary">
            Ödemeye git
          </Link>
        </div>
      ) : order.status === 'CANCELLED' ? (
        <div className="state-box" role="alert">
          <h1>Ödeme alınamadı</h1>
          <p>
            {FAILURE_MESSAGES[payment?.failureReason] ?? 'Sipariş iptal edildi.'} Kartınızdan çekim yapılmadı,
            ayrılan ürünler serbest bırakıldı.
          </p>
          <Link to="/" className="button button-secondary">
            Alışverişe devam et
          </Link>
        </div>
      ) : (
        <PaidOrder order={order} payment={payment} />
      )}
    </>
  )
}

function PaidOrder({ order, payment }) {
  // Ürün sayfasındaki tahminle aynı kural: siparişten 2–3 iş günü sonra.
  const delivery = formatDeliveryRange(deliveryRange(new Date(order.createdAt)))

  return (
    <div className="checkout">
      <div className="checkout-main">
        <div className="result-success">
          <CheckCircleIcon className="result-icon" />
          <h1>Siparişiniz alındı</h1>
          <p>
            Ödemeniz onaylandı
            {payment?.cardLast4 ? ` (kartın son 4 hanesi ${payment.cardLast4})` : ''}. Satıcılar siparişinizi
            hazırlamaya başlayacak.
          </p>
          <p className="order-number">
            Sipariş numarası <span>{formatOrderNumber(order.id)}</span>
          </p>
          <p className="result-delivery">
            <TruckIcon aria-hidden="true" />
            <span>
              Tahmini teslimat <strong>{delivery}</strong>
              {order.subOrders.length > 1 && ' · Ürünler satıcılardan ayrı paketlerle gelir'}
            </span>
          </p>
          <div className="form-actions">
            <Link to={`/hesabim/siparisler/${order.id}`} className="button button-secondary">
              Siparişi takip et
            </Link>
            <Link to="/" className="button-link">
              Alışverişe devam et
            </Link>
          </div>
        </div>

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
        <h2 id="total-title">Ödenen tutar</h2>
        <dl>
          <div className="cart-summary-total">
            <dt>Toplam</dt>
            <dd>{formatPrice(order.totalAmount)}</dd>
          </div>
        </dl>
        <h2 className="aside-subtitle">Teslimat adresi</h2>
        <AddressText address={order.shippingAddress} />
      </aside>
    </div>
  )
}
