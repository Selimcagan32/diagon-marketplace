import { useEffect, useRef, useState } from 'react'
import { Link, Navigate, useNavigate, useParams } from 'react-router'
import { api } from '../api/client'
import { useResource } from '../api/useResource'
import { CheckoutSteps } from '../components/CheckoutSteps'
import { ErrorState } from '../components/ErrorState'
import { AddressText, OrderLines } from '../components/OrderLines'
import { formatPrice, formatTime } from '../utils/format'
import { useDocumentTitle } from '../utils/useDocumentTitle'

// Backend'deki rezervasyon süresiyle aynı; ödeme en az 1 dakika kalmışsa başlar.
const RESERVATION_MINUTES = 15
const PAYMENT_MARGIN_MS = 60_000

// Ödeme simülatörünün tanıdığı test kartları.
const TEST_CARDS = [
  { number: '4242424242424242', label: 'Onaylanır' },
  { number: '4000000000000002', label: 'Reddedilir' },
  { number: '4000000000000101', label: '5 sn bekler, onaylanır' },
]

// Yavaş kartta sağlayıcı 5 sn bekler ve backend tekrar dener; varsayılan 10 sn yetmeyebilir.
const PAYMENT_TIMEOUT_MS = 20_000

export function PaymentPage() {
  useDocumentTitle('Ödeme')
  const { orderId } = useParams()
  const { status, data: order, error, retry } = useResource(`/orders/${orderId}`)

  if (status === 'error') return <ErrorState message={error} onRetry={retry} />
  if (status === 'loading') return <p className="notice">Yükleniyor…</p>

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

function CardForm({ order }) {
  const navigate = useNavigate()
  const [cardNumber, setCardNumber] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  // Her ödeme denemesinin anahtarı. Cevap alınamazsa (ağ hatası, zaman aşımı) aynı anahtarla
  // tekrar denenir; sunucu ilk denemeyi tanır ve ikinci bir çekim yapmaz.
  const idempotencyKey = useRef(null)

  const digits = cardNumber.replace(/\D/g, '')
  const valid = digits.length === 16

  const changeCard = (value) => {
    setCardNumber(value)
    // Farklı kartla aynı anahtar kullanılamaz; kart değişince yeni deneme başlar.
    idempotencyKey.current = null
  }

  const showResult = (payment) => navigate(`/odeme/${order.id}/sonuc`, { replace: true, state: { payment } })

  const pay = (e) => {
    e.preventDefault()
    if (!valid) {
      setError('Kart numarası 16 haneli olmalı.')
      return
    }
    idempotencyKey.current ??= crypto.randomUUID()
    setBusy(true)
    setError(null)
    api
      .post(
        `/orders/${order.id}/payments`,
        { cardNumber: digits },
        { headers: { 'Idempotency-Key': idempotencyKey.current }, timeout: PAYMENT_TIMEOUT_MS },
      )
      .then((payment) => {
        idempotencyKey.current = null
        if (payment.status === 'FAILED' && payment.failureReason === 'PROVIDER_ERROR') {
          // Sipariş hâlâ ödenebilir; kullanıcı yeni bir denemeyle tekrar dener.
          setError('Ödeme servisine şu an ulaşılamıyor; kartınızdan çekim yapılmadı. Biraz sonra tekrar deneyin.')
          setBusy(false)
          return
        }
        showResult(payment)
      })
      .catch((err) => {
        // Sunucu cevap verdiyse deneme sonuçlandı; cevap yoksa anahtar tekrar için saklanır.
        if (err.status && err.status < 500) idempotencyKey.current = null
        if (err.code === 'ORDER_NOT_PAYABLE') {
          showResult(null)
          return
        }
        setError(err.message)
        setBusy(false)
      })
  }

  return (
    <form className="card-form" onSubmit={pay} noValidate>
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      <div className="form-field">
        <label htmlFor="card-number">Kart numarası</label>
        <input
          id="card-number"
          value={formatCardNumber(cardNumber)}
          onChange={(e) => changeCard(e.target.value.replace(/\D/g, '').slice(0, 16))}
          inputMode="numeric"
          autoComplete="cc-number"
          placeholder="0000 0000 0000 0000"
          maxLength={19}
          disabled={busy}
          className="card-number"
        />
      </div>

      <div className="test-cards">
        <p>Bu bir demo; gerçek kart girmeyin. Test kartları:</p>
        <ul>
          {TEST_CARDS.map((card) => (
            <li key={card.number}>
              <button type="button" className="button-link" disabled={busy} onClick={() => changeCard(card.number)}>
                {formatCardNumber(card.number)}
              </button>{' '}
              <span>{card.label}</span>
            </li>
          ))}
        </ul>
      </div>

      <button type="submit" className="button button-primary checkout-action" disabled={busy}>
        {busy ? 'Ödeme yapılıyor…' : `${formatPrice(order.totalAmount)} öde`}
      </button>
    </form>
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

function formatCardNumber(digits) {
  return digits.replace(/(\d{4})(?=\d)/g, '$1 ')
}
