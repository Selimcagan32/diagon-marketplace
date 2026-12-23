import { useRef, useState } from 'react'
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router'
import { api } from '../api/client'
import { useResource } from '../api/useResource'
import { useCart } from '../cart/useCart'
import { AddressForm, MAX_ADDRESSES } from '../components/AddressForm'
import { CheckoutAgreement } from '../components/CheckoutAgreement'
import { CheckoutSteps } from '../components/CheckoutSteps'
import { ErrorState } from '../components/ErrorState'
import { AddressText, OrderLines } from '../components/OrderLines'
import { PanelSkeleton } from '../components/Skeletons'
import { formatPrice } from '../utils/format'
import { useDocumentTitle } from '../utils/useDocumentTitle'

// Ödemenin ilk iki adımı: teslimat adresi seçimi ve sipariş özeti.
// Özet adımı adreste ?adim=ozet olarak durur: tarayıcının geri tuşu ödemeden çıkmaz, adres adımına döner.
// Sipariş onaylanınca stok 15 dakikalığına ayrılır ve ödeme sayfasına geçilir.
export function CheckoutPage() {
  useDocumentTitle('Ödeme')
  const { status: cartStatus, cart, error: cartError, reload } = useCart()
  const saved = useResource('/addresses')
  // Bu sayfada yeni eklenen adresler; listeyi yeniden yüklemeden seçilebilsinler.
  const [added, setAdded] = useState([])
  const [chosenId, setChosenId] = useState(null)
  const [params, setParams] = useSearchParams()
  const step = params.get('adim') === 'ozet' ? 'ozet' : 'adres'
  // Özete geçiş yeni bir geçmiş kaydı açar; "Değiştir" geri tuşu gibi adres adımına döner.
  const goToSummary = () => setParams({ adim: 'ozet' })
  const goToAddress = () => setParams({})

  if (cartStatus === 'error') return <ErrorState message={cartError} onRetry={reload} />
  if (saved.status === 'error') return <ErrorState message={saved.error} onRetry={saved.retry} />

  const loading = cartStatus === 'loading' || saved.status === 'loading'
  if (!loading && cart.items.length === 0) return <EmptyCheckout />

  const addresses = loading ? [] : [...saved.data, ...added]
  // Seçim yapılmadıysa ilk adres seçili gelir.
  const selectedId = chosenId ?? addresses[0]?.id ?? null
  const selected = addresses.find((a) => a.id === selectedId)

  // Kayıtlı adres yokken özet adımı doğrudan açılırsa adres adımına dönülür.
  if (!loading && step === 'ozet' && !selected) return <Navigate to="/odeme" replace />

  const addressSaved = (address) => {
    setAdded((list) => [...list, address])
    setChosenId(address.id)
  }

  return (
    <>
      <CheckoutSteps current={step} />
      <h1 className="page-title">{step === 'adres' ? 'Teslimat adresi' : 'Sipariş özeti'}</h1>
      {loading ? (
        <PanelSkeleton />
      ) : step === 'adres' ? (
        <AddressStep
          addresses={addresses}
          selectedId={selectedId}
          onSelect={setChosenId}
          onSaved={addressSaved}
          cart={cart}
          onNext={goToSummary}
        />
      ) : (
        <SummaryStep cart={cart} address={selected} onBack={goToAddress} />
      )}
    </>
  )
}

function AddressStep({ addresses, selectedId, onSelect, onSaved, cart, onNext }) {
  // Hiç adres yoksa form doğrudan açılır.
  const [formOpen, setFormOpen] = useState(addresses.length === 0)

  const saved = (address) => {
    onSaved(address)
    setFormOpen(false)
  }

  return (
    <div className="checkout">
      <section aria-label="Adresler" className="checkout-main">
        {addresses.length > 0 && (
          <fieldset className="address-picker">
            <legend className="visually-hidden">Teslimat adresi seçin</legend>
            {addresses.map((address) => (
              <label key={address.id} className="address-option">
                <input
                  type="radio"
                  name="address"
                  value={address.id}
                  checked={address.id === selectedId}
                  onChange={() => onSelect(address.id)}
                />
                <span className="address-option-title">{address.title}</span>
                <AddressText address={address} />
              </label>
            ))}
          </fieldset>
        )}

        {formOpen ? (
          <div className="checkout-panel">
            <h2>Yeni adres</h2>
            <AddressForm onSaved={saved} onCancel={addresses.length > 0 ? () => setFormOpen(false) : undefined} />
          </div>
        ) : (
          addresses.length < MAX_ADDRESSES && (
            <button type="button" className="button button-secondary" onClick={() => setFormOpen(true)}>
              Yeni adres ekle
            </button>
          )
        )}
      </section>

      <CheckoutAside cart={cart}>
        <button type="button" className="button button-primary checkout-action" disabled={!selectedId} onClick={onNext}>
          Devam et
        </button>
        {!selectedId && <p className="cart-summary-note">Devam etmek için bir adres seçin ya da ekleyin.</p>}
      </CheckoutAside>
    </div>
  )
}

function SummaryStep({ cart, address, onBack }) {
  const navigate = useNavigate()
  const { reload } = useCart()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const [agreed, setAgreed] = useState(false)
  // Sipariş denemesinin anahtarı. Cevap alınamazsa aynı anahtarla tekrar denenir;
  // sunucu ilk siparişi tanır ve ikinci bir sipariş açmaz.
  const idempotencyKey = useRef(null)

  const placeOrder = () => {
    idempotencyKey.current ??= crypto.randomUUID()
    setBusy(true)
    setError(null)
    api
      .post('/orders', { addressId: address.id }, { headers: { 'Idempotency-Key': idempotencyKey.current } })
      .then((order) => {
        // Sunucu sepeti boşalttı; üst bardaki sayı da güncellensin.
        navigate(`/odeme/${order.id}`, { replace: true })
        reload()
      })
      .catch((err) => {
        setError(err)
        setBusy(false)
      })
  }

  const stockProblem = cart.items.some((item) => item.quantity > item.available)

  return (
    <div className="checkout">
      <div className="checkout-main">
        {error && (
          <div className="form-error" role="alert">
            <p>{error.message}</p>
            {['INSUFFICIENT_STOCK', 'CART_ITEM_UNAVAILABLE', 'CART_EMPTY'].includes(error.code) && (
              <Link to="/sepet">Sepete dön</Link>
            )}
            {error.code === 'TOO_MANY_OPEN_ORDERS' && <Link to="/hesabim/siparisler">Siparişlerime git</Link>}
          </div>
        )}

        <section className="checkout-panel" aria-labelledby="address-title">
          <div className="checkout-panel-head">
            <h2 id="address-title">Teslimat adresi</h2>
            <button type="button" className="button-link" onClick={onBack} disabled={busy}>
              Değiştir
            </button>
          </div>
          <AddressText address={address} />
        </section>

        <section className="checkout-panel" aria-labelledby="items-title">
          <div className="checkout-panel-head">
            <h2 id="items-title">Ürünler</h2>
            <Link to="/sepet" className="button-link">
              Sepeti düzenle
            </Link>
          </div>
          <OrderLines items={cart.items} />
          {stockProblem && (
            <p className="text-error">Bazı ürünlerin stoğu yetersiz; sepetten adetleri güncelleyin.</p>
          )}
        </section>
      </div>

      <CheckoutAside cart={cart}>
        <CheckoutAgreement checked={agreed} onChange={setAgreed} disabled={busy} />
        <button
          type="button"
          className="button button-primary checkout-action"
          disabled={busy || stockProblem || !agreed}
          onClick={placeOrder}
        >
          {busy ? 'Sipariş oluşturuluyor…' : 'Siparişi onayla'}
        </button>
        <p className="cart-summary-note">
          Onayladığınızda ürünler 15 dakika sizin için ayrılır; bu sürede ödemeyi tamamlayın.
        </p>
      </CheckoutAside>
    </div>
  )
}

function CheckoutAside({ cart, children }) {
  return (
    <aside className="cart-summary" aria-labelledby="checkout-total-title">
      <h2 id="checkout-total-title">Ödenecek tutar</h2>
      <dl>
        <div>
          <dt>Ürün adedi</dt>
          <dd>{cart.totalQuantity}</dd>
        </div>
        <div className="cart-summary-total">
          <dt>Toplam</dt>
          <dd>{formatPrice(cart.totalPrice)}</dd>
        </div>
      </dl>
      {children}
    </aside>
  )
}

function EmptyCheckout() {
  return (
    <div className="state-box">
      <h1>Sepetiniz boş</h1>
      <p>Ödemeye geçmek için önce sepete ürün ekleyin.</p>
      <Link to="/" className="button button-secondary">
        Alışverişe başla
      </Link>
    </div>
  )
}
