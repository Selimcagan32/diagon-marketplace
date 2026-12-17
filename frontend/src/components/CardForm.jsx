import { useRef, useState } from 'react'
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

const EMPTY = { name: '', number: '', expiry: '', cvc: '' }

export function CardForm({ order }) {
  const navigate = useNavigate()
  const [card, setCard] = useState(EMPTY)
  const [errors, setErrors] = useState({})
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  // Her ödeme denemesinin anahtarı. Cevap alınamazsa (ağ hatası, zaman aşımı) aynı anahtarla
  // tekrar denenir; sunucu ilk denemeyi tanır ve ikinci bir çekim yapmaz.
  const idempotencyKey = useRef(null)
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

  const pay = (e) => {
    e.preventDefault()
    const found = validateCard(card)
    setErrors(found)
    if (Object.keys(found).length > 0) return

    idempotencyKey.current ??= crypto.randomUUID()
    setBusy(true)
    setError(null)
    api
      .post(
        `/orders/${order.id}/payments`,
        { cardNumber: card.number },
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
        {busy ? 'Ödeme yapılıyor…' : `${formatPrice(order.totalAmount)} öde`}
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
