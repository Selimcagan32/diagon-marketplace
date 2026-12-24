import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { api } from '../api/client'
import { cardBrand, validateCard } from '../utils/card'
import { formatPrice } from '../utils/format'

// Ödeme simülatörünün tanıdığı test kartları.
const TEST_CARDS = [
  { number: '4242424242424242', label: 'Onaylanır' },
  { number: '4000000000000002', label: 'Reddedilir' },
  { number: '4000000000000101', label: '5 sn bekler, onaylanır' },
]

// Yavaş kartta sağlayıcı 5 sn bekler ve backend tekrar dener; varsayılan 10 sn yetmeyebilir.
const PAYMENT_TIMEOUT_MS = 20_000

// Sonuç belirsizse (PENDING) backend 30 saniye sonra sağlayıcıya sorar; bu süre boyunca sonuç beklenir.
const RESULT_CHECK_INTERVAL_MS = 3_000
const RESULT_WAIT_MS = 60_000

const EMPTY = { name: '', number: '', expiry: '', cvc: '' }

// busy üst bileşendedir: ödeme sürerken süre dolsa da sayfa formu kaldırmaz, sonuç kaybolmaz.
// onPending: ödeme başladı ama sonucu burada öğrenilemedi; sayfa siparişi yeniden okuyup bekleme ekranını gösterir.
export function CardForm({ order, busy, setBusy, onPending }) {
  const navigate = useNavigate()
  const [card, setCard] = useState(EMPTY)
  const [errors, setErrors] = useState({})
  const [waiting, setWaiting] = useState(false)
  const [error, setError] = useState(null)
  // Her ödeme denemesinin anahtarı. Cevap alınamazsa (ağ hatası, zaman aşımı) aynı anahtarla
  // tekrar denenir; sunucu ilk denemeyi tanır ve ikinci bir çekim yapmaz.
  const idempotencyKey = useRef(null)
  // Sayfadan çıkan kullanıcı, sonuç geç gelince ödeme sayfasına geri çekilmez.
  const mounted = useRef(false)
  useEffect(() => {
    mounted.current = true
    return () => {
      mounted.current = false
    }
  }, [])
  const brand = cardBrand(card.number)

  const update = (field, value) => {
    setCard((c) => ({ ...c, [field]: value }))
    setErrors((e) => ({ ...e, [field]: undefined }))
    // Farklı kartla aynı anahtar kullanılamaz; kart değişince yeni deneme başlar.
    if (field === 'number') idempotencyKey.current = null
  }

  const pickTestCard = (number) => {
    setCard((c) => ({ name: c.name || 'Deneme Müşteri', number, expiry: '12/30', cvc: '123' }))
    setErrors({})
    idempotencyKey.current = null
  }

  const showResult = (payment) => navigate(`/odeme/${order.id}/sonuc`, { replace: true, state: { payment } })

  const sendPayment = () =>
    api.post(
      `/orders/${order.id}/payments`,
      { cardNumber: card.number },
      { headers: { 'Idempotency-Key': idempotencyKey.current }, timeout: PAYMENT_TIMEOUT_MS },
    )

  // Ödemenin durumu sorulur, yeni ödeme isteği gönderilmez. Tek sorgunun hatası beklemeyi bitirmez;
  // sadece oturum kapandıysa ya da ödeme bulunamadıysa (4xx) durulur.
  const waitForResult = async (first) => {
    let payment = first
    const deadline = Date.now() + RESULT_WAIT_MS
    while (payment.status === 'PENDING' && mounted.current && Date.now() < deadline) {
      setWaiting(true)
      await new Promise((resolve) => setTimeout(resolve, RESULT_CHECK_INTERVAL_MS))
      if (!mounted.current) break
      try {
        payment = await api.get(`/orders/${order.id}/payments/${first.id}`)
      } catch (err) {
        if (err.status && err.status < 500) throw err
      }
    }
    return payment
  }

  // Cevap gelmediyse (ağ hatası, zaman aşımı, 5xx) ödeme yine de başlamış, hatta sonuçlanmış olabilir.
  const startedWithoutAnswer = async (err) => {
    if (err.status && err.status < 500) return false
    try {
      const latest = await api.get(`/orders/${order.id}`)
      return latest.paymentInProgress || latest.status !== 'CREATED'
    } catch {
      return false
    }
  }

  const pay = async (e) => {
    e.preventDefault()
    const found = validateCard(card)
    setErrors(found)
    if (Object.keys(found).length > 0) return

    idempotencyKey.current ??= crypto.randomUUID()
    setBusy(true)
    setError(null)
    try {
      const payment = await waitForResult(await sendPayment())
      if (!mounted.current) return
      if (payment.status === 'PENDING') {
        onPending()
        return
      }
      idempotencyKey.current = null
      if (payment.status === 'FAILED' && payment.failureReason === 'PROVIDER_ERROR') {
        // Sipariş hâlâ ödenebilir; kullanıcı yeni bir denemeyle tekrar dener.
        setError('Ödeme servisine şu an ulaşılamıyor; kartınızdan çekim yapılmadı. Biraz sonra tekrar deneyin.')
        return
      }
      showResult(payment)
    } catch (err) {
      if (!mounted.current) return
      // Sunucu denemeyi reddettiyse yeni deneme yeni anahtarla başlar. Cevap yoksa, oturum kapandıysa (401)
      // ya da istek sınırı dolduysa (429) aynı deneme tekrarlanabilsin diye anahtar saklanır.
      if (err.status && err.status < 500 && err.status !== 401 && err.status !== 429) idempotencyKey.current = null
      if (err.code === 'ORDER_NOT_PAYABLE') showResult(null)
      else if (err.code === 'PAYMENT_IN_PROGRESS' || (await startedWithoutAnswer(err))) onPending()
      else setError(err.message)
    } finally {
      setBusy(false)
      setWaiting(false)
    }
  }

  const field = (name, label, input) => (
    <div className={`form-field card-field-${name}`}>
      <label htmlFor={`card-${name}`}>{label}</label>
      {input({
        id: `card-${name}`,
        disabled: busy,
        'aria-invalid': errors[name] ? true : undefined,
        'aria-describedby': errors[name] ? `card-${name}-error` : undefined,
      })}
      {errors[name] && (
        <span id={`card-${name}-error`} className="field-error">
          {errors[name]}
        </span>
      )}
    </div>
  )

  return (
    <form className="card-form" onSubmit={pay} noValidate>
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}

      {field('name', 'Kart üzerindeki ad', (props) => (
        <input
          {...props}
          value={card.name}
          onChange={(e) => update('name', e.target.value)}
          autoComplete="cc-name"
          maxLength={60}
        />
      ))}

      {field('number', 'Kart numarası', (props) => (
        <div className="card-number-wrap">
          <input
            {...props}
            value={formatCardNumber(card.number)}
            onChange={(e) => update('number', e.target.value.replace(/\D/g, '').slice(0, 16))}
            inputMode="numeric"
            autoComplete="cc-number"
            placeholder="0000 0000 0000 0000"
            maxLength={19}
            className="card-number"
          />
          {brand && (
            <span className={`card-brand card-brand-${brand.toLowerCase()}`} aria-label={`Kart tipi: ${brand}`}>
              {brand}
            </span>
          )}
        </div>
      ))}

      <div className="card-form-row">
        {field('expiry', 'Son kullanma (AA/YY)', (props) => (
          <input
            {...props}
            value={card.expiry}
            onChange={(e) => update('expiry', formatExpiry(e.target.value))}
            inputMode="numeric"
            autoComplete="cc-exp"
            placeholder="AA/YY"
            maxLength={5}
          />
        ))}
        {field('cvc', 'CVC', (props) => (
          <input
            {...props}
            value={card.cvc}
            onChange={(e) => update('cvc', e.target.value.replace(/\D/g, '').slice(0, 3))}
            inputMode="numeric"
            autoComplete="cc-csc"
            placeholder="000"
            maxLength={3}
          />
        ))}
      </div>

      <details className="test-cards">
        <summary>Demo bilgisi</summary>
        <p>Bu bir demo; gerçek kart girmeyin. Bir test kartı seçince diğer alanlar da dolar:</p>
        <ul>
          {TEST_CARDS.map((testCard) => (
            <li key={testCard.number}>
              <button type="button" className="button-link" disabled={busy} onClick={() => pickTestCard(testCard.number)}>
                {formatCardNumber(testCard.number)}
              </button>{' '}
              <span>{testCard.label}</span>
            </li>
          ))}
        </ul>
      </details>

      <button type="submit" className="button button-primary checkout-action" disabled={busy}>
        {busy ? (waiting ? 'Ödemenin sonucu bekleniyor…' : 'Ödeme yapılıyor…') : `${formatPrice(order.totalAmount)} öde`}
      </button>
    </form>
  )
}

function formatCardNumber(digits) {
  return digits.replace(/(\d{4})(?=\d)/g, '$1 ')
}

// "1230" → "12/30"; silerken "/" kendiliğinden kalkar.
function formatExpiry(value) {
  const digits = value.replace(/\D/g, '').slice(0, 4)
  return digits.length > 2 ? `${digits.slice(0, 2)}/${digits.slice(2)}` : digits
}
