import { useState } from 'react'
import { Link } from 'react-router'
import { useResource } from '../api/useResource'
import { useAuth } from '../auth/useAuth'
import { useCart } from '../cart/useCart'
import { ErrorState } from '../components/ErrorState'
import { CartIcon, TruckIcon } from '../components/Icons'
import { ImageSlot } from '../components/ImageSlot'
import { ProductGrid } from '../components/ProductGrid'
import { formatPrice } from '../utils/format'
import { useDocumentTitle } from '../utils/useDocumentTitle'

// Backend'deki kalem sınırıyla aynı (CartService.MAX_QUANTITY_PER_ITEM).
const MAX_QUANTITY_PER_ITEM = 10

// Sepet kalemleri satıcıya göre gruplanır: her satıcı kendi paketini ayrı gönderir (sipariş de satıcı başına alt siparişe bölünür).
function groupBySeller(items) {
  const groups = new Map()
  for (const item of items) {
    const key = item.sellerId ?? 'diger'
    if (!groups.has(key)) groups.set(key, { sellerId: key, storeName: item.storeName, items: [] })
    groups.get(key).items.push(item)
  }
  return [...groups.values()]
}

export function CartPage() {
  useDocumentTitle('Sepetim')
  const { status, cart, error, reload } = useCart()

  if (status === 'error') return <ErrorState message={error} onRetry={reload} />

  return (
    <>
      <h1 className="page-title">Sepetim</h1>
      {status === 'loading' ? <CartSkeleton /> : cart.items.length === 0 ? <EmptyCart /> : <CartContents cart={cart} />}
    </>
  )
}

function CartContents({ cart }) {
  const { authenticated } = useAuth()
  const [actionError, setActionError] = useState(null)
  // Stoktan fazla adet varsa sipariş backend'de reddedilir; ödemeye geçilmez.
  const stockProblem = cart.items.some((item) => item.quantity > item.available)
  const groups = groupBySeller(cart.items)

  return (
    <div className="cart">
      <section aria-label="Sepetteki ürünler">
        {actionError && (
          <p className="cart-error" role="alert">
            {actionError}
          </p>
        )}
        {groups.map((group) => (
          <section key={group.sellerId} className="cart-group" aria-label={`Gönderen: ${group.storeName ?? 'Satıcı'}`}>
            <header className="cart-group-head">
              <span>
                Gönderen: <strong>{group.storeName ?? 'Satıcı'}</strong>
              </span>
              <span className="cart-group-shipping">
                <TruckIcon aria-hidden="true" />
                Kargo bedava
              </span>
            </header>
            <ul className="cart-items">
              {group.items.map((item) => (
                <CartItem key={item.variantId} item={item} onError={setActionError} />
              ))}
            </ul>
          </section>
        ))}
        <ClearCart onError={setActionError} />
      </section>

      <aside className="cart-summary" aria-labelledby="summary-title">
        <h2 id="summary-title">Sipariş özeti</h2>
        <dl>
          <div>
            <dt>Ürünler ({cart.totalQuantity} adet)</dt>
            <dd>{formatPrice(cart.totalPrice)}</dd>
          </div>
          <div>
            <dt>Kargo</dt>
            <dd className="cart-summary-free">Ücretsiz</dd>
          </div>
          <div className="cart-summary-total">
            <dt>Toplam</dt>
            <dd>{formatPrice(cart.totalPrice)}</dd>
          </div>
        </dl>
        {stockProblem ? (
          <span className="button button-primary checkout-action" aria-disabled="true">
            Ödemeye geç
          </span>
        ) : (
          <Link to="/odeme" className="button button-primary checkout-action">
            Ödemeye geç
          </Link>
        )}
        {groups.length > 1 && (
          <p className="cart-summary-note">Ürünler {groups.length} ayrı satıcıdan, ayrı paketlerle gönderilir.</p>
        )}
        {stockProblem && <p className="cart-summary-note">Stoğu yetersiz ürünlerin adedini güncelleyin.</p>}
        {!authenticated && (
          <p className="cart-summary-note">Giriş yaptığınızda sepetiniz hesabınıza aktarılır.</p>
        )}
      </aside>
    </div>
  )
}

function ClearCart({ onError }) {
  const { clear } = useCart()
  const [confirming, setConfirming] = useState(false)
  const [busy, setBusy] = useState(false)

  // Başarılı olursa sepet boşalır ve bu bileşen ekrandan kalkar; busy sadece hatada sıfırlanır.
  const run = () => {
    setBusy(true)
    onError(null)
    clear().catch((err) => {
      onError(err.message)
      setBusy(false)
      setConfirming(false)
    })
  }

  return (
    <div className="cart-clear">
      {confirming ? (
        <>
          <span>Sepetteki bütün ürünler kaldırılsın mı?</span>
          <button type="button" className="button-link" disabled={busy} onClick={run}>
            {busy ? 'Boşaltılıyor…' : 'Evet, boşalt'}
          </button>
          <button type="button" className="button-link" disabled={busy} onClick={() => setConfirming(false)}>
            Vazgeç
          </button>
        </>
      ) : (
        <button type="button" className="button-link" onClick={() => setConfirming(true)}>
          Sepeti boşalt
        </button>
      )}
    </div>
  )
}

function CartItem({ item, onError }) {
  const { updateQuantity, removeItem } = useCart()
  const [busy, setBusy] = useState(false)

  // Satılabilir adetten fazlası seçilemez; sepetteki adet stoktan fazlaysa yine de listede görünür.
  const maxQuantity = Math.max(Math.min(MAX_QUANTITY_PER_ITEM, item.available), item.quantity)
  const options = Array.from({ length: maxQuantity }, (_, i) => i + 1)
  const outOfStock = item.available === 0
  const overStock = !outOfStock && item.quantity > item.available

  const run = (action) => {
    setBusy(true)
    onError(null)
    action()
      .catch((err) => onError(err.message))
      .finally(() => setBusy(false))
  }

  return (
    <li className="cart-item" aria-busy={busy}>
      <Link to={`/urun/${item.productId}`} className="cart-item-image" tabIndex={-1} aria-hidden="true">
        <ImageSlot src={item.imageUrl} alt="" size="thumb" />
      </Link>

      <div className="cart-item-info">
        <Link to={`/urun/${item.productId}`} className="cart-item-name">
          {item.productName}
        </Link>
        <span className="cart-item-variant">{item.variantName}</span>
        <span className="cart-item-unit">{formatPrice(item.unitPrice)}</span>
        {outOfStock && <span className="text-error">Bu ürün şu an stokta yok.</span>}
        {overStock && <span className="text-error">Stokta {item.available} adet kaldı.</span>}
      </div>

      <div className="cart-item-actions">
        <label className="cart-item-quantity">
          <span>Adet</span>
          <select
            value={item.quantity}
            disabled={busy}
            onChange={(e) => run(() => updateQuantity(item.variantId, Number(e.target.value)))}
          >
            {options.map((n) => (
              <option key={n} value={n}>
                {n}
              </option>
            ))}
          </select>
        </label>
        <button
          type="button"
          className="button-link"
          disabled={busy}
          onClick={() => run(() => removeItem(item.variantId))}
        >
          Kaldır<span className="visually-hidden">: {item.productName}</span>
        </button>
      </div>

      <p className="cart-item-total">{formatPrice(item.lineTotal)}</p>
    </li>
  )
}

function EmptyCart() {
  return (
    <>
      <div className="cart-empty">
        <CartIcon aria-hidden="true" className="cart-empty-icon" />
        <h2>Sepetiniz boş</h2>
        <p>Beğendiğiniz ürünleri sepete ekleyin, burada görünsünler.</p>
        <Link to="/" className="button button-primary">
          Alışverişe başla
        </Link>
      </div>
      <CartBestSellers />
    </>
  )
}

// Boş sepette çok satanlar önerilir; liste boşsa ya da yüklenemezse bölüm görünmez.
function CartBestSellers() {
  const { status, data } = useResource('/products/best-sellers')
  if (status !== 'ready' || data.length === 0) return null

  return (
    <section className="section" aria-labelledby="cart-best-sellers-title">
      <h2 id="cart-best-sellers-title" className="section-title">
        Çok satanlar
      </h2>
      <ProductGrid products={data} />
    </section>
  )
}

function CartSkeleton() {
  return (
    <div className="cart" aria-hidden="true">
      <ul className="cart-items">
        {[0, 1].map((n) => (
          <li key={n} className="cart-item">
            <div className="image-slot image-slot-thumb skeleton" />
            <div className="cart-item-info">
              <span className="skeleton skeleton-line title" />
              <span className="skeleton skeleton-line short" />
            </div>
          </li>
        ))}
      </ul>
    </div>
  )
}
