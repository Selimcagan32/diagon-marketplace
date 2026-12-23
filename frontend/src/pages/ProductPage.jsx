import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router'
import { api } from '../api/client'
import { useResource } from '../api/useResource'
import { useCart } from '../cart/useCart'
import { useCategories } from '../catalog/useCategories'
import { Breadcrumbs } from '../components/Breadcrumbs'
import { CartToast } from '../components/CartToast'
import { ErrorState } from '../components/ErrorState'
import { CartIcon, MinusIcon, PlusIcon, ReturnIcon, TruckIcon } from '../components/Icons'
import { ImageSlot } from '../components/ImageSlot'
import { ProductGrid } from '../components/ProductGrid'
import { StoreMark } from '../components/StoreMark'
import { formatAttributeName, formatAttributeValue, formatPrice } from '../utils/format'
import { deliveryRange, formatDeliveryRange } from '../utils/delivery'
import { NotFoundPage } from './NotFoundPage'
import { useDocumentTitle } from '../utils/useDocumentTitle'

export function ProductPage() {
  const { id } = useParams()
  const [attempt, setAttempt] = useState(0)
  const [result, setResult] = useState({ key: null, status: 'loading', product: null, error: null })
  const key = `${id}|${attempt}`

  useEffect(() => {
    let active = true
    api
      .get(`/products/${id}`)
      .then((product) => active && setResult({ key, status: 'ready', product, error: null }))
      .catch(
        (err) =>
          active &&
          setResult({ key, status: err.status === 404 ? 'missing' : 'error', product: null, error: err.message }),
      )
    return () => {
      active = false
    }
  }, [key, id])

  const state = result.key === key ? result : { status: 'loading' }
  useDocumentTitle(state.status === 'ready' ? state.product.name : undefined)

  if (state.status === 'missing')
    return (
      <NotFoundPage
        title="Ürün bulunamadı"
        message="Bu ürün satıştan kaldırılmış ya da adresi değişmiş olabilir. Benzer ürünleri arayabilirsiniz."
      />
    )
  if (state.status === 'error') return <ErrorState message={state.error} onRetry={() => setAttempt((n) => n + 1)} />
  if (state.status === 'loading') return <ProductSkeleton />

  return <ProductDetail key={state.product.id} product={state.product} />
}

// Bir üründen sepete tek seferde en fazla bu kadar eklenir (sepet sayfasındaki sınırla aynı).
const MAX_QUANTITY = 10

// Seçenek kutusunun başlığı: varyantlar arasında değeri değişen özelliklerin adları ("Beden",
// "Depolama ve RAM"). Böyle bir özellik yoksa "Seçenek".
function variantLabel(variants) {
  const keys = [...new Set(variants.flatMap((v) => Object.keys(v.attributes ?? {})))]
  const differing = keys.filter((key) => new Set(variants.map((v) => String(v.attributes?.[key]))).size > 1)
  if (differing.length === 0) return 'Seçenek'
  const names = differing.map(formatAttributeName)
  return names.length === 1 ? names[0] : `${names.slice(0, -1).join(', ')} ve ${names.at(-1)}`
}

function cheapestVariant(variants) {
  return variants.reduce((min, v) => (Number(v.price) < Number(min.price) ? v : min), variants[0])
}

function ProductDetail({ product }) {
  const { pathOf } = useCategories()
  // Stok durumu ayrı istekle gelir; gelmezse (hata ya da yükleniyor) sayfa stok bilgisi olmadan çalışır.
  const availability = useResource(`/products/${product.id}/availability`)
  const stockOf = (variantId) =>
    availability.status === 'ready' ? availability.data.find((a) => a.variantId === variantId) : undefined
  // Kullanıcı seçmediyse stokta olan en ucuz seçenek seçili gelir; hepsi tükendiyse en ucuzu.
  const [chosenId, setChosenId] = useState(null)
  const inStock = product.variants.filter((v) => stockOf(v.id)?.status !== 'OUT_OF_STOCK')
  const selectedId = chosenId ?? cheapestVariant(inStock.length > 0 ? inStock : product.variants)?.id
  const variant = product.variants.find((v) => v.id === selectedId)
  const stock = stockOf(selectedId)
  const path = pathOf(product.categoryId)
  // Bütün seçeneklerin fiyatı aynıysa fiyat her kutuda tekrar edilmez.
  const samePrice = new Set(product.variants.map((v) => Number(v.price))).size === 1

  // Kitapta yazar ve yayınevi başlığın altında yazılır; özellik tablosunda tekrar edilmez.
  const { yazar: author, yayinevi: publisher } = product.attributes ?? {}
  const attributes = Object.entries({ ...product.attributes, ...(variant?.attributes ?? {}) }).filter(
    ([key]) => !(author && (key === 'yazar' || key === 'yayinevi')),
  )

  return (
    <>
      <Breadcrumbs
        items={[
          { label: 'Ana sayfa', to: '/' },
          ...path.map((node) => ({ label: node.name, to: `/kategori/${node.slug}` })),
          { label: product.name },
        ]}
      />
      <article className="product">
        <ImageSlot size="detail" src={product.imageUrl} alt={product.name} label={path.at(-1)?.name} />

        <div className="product-info">
          <h1 className="page-title">{product.name}</h1>
          {author && (
            <p className="product-byline">
              <span>{author}</span>
              {publisher && <span className="product-publisher">{publisher}</span>}
            </p>
          )}
          {product.storeName && (
            <p className="product-seller">
              Satıcı: <Link to={`/magaza/${product.storeSlug}`}>{product.storeName}</Link>
            </p>
          )}

          {variant ? (
            <>
              <p className="product-price">{formatPrice(variant.price)}</p>

              {product.variants.length > 1 && (
                <fieldset className="variant-picker">
                  <legend>{variantLabel(product.variants)}</legend>
                  <div className="variant-options">
                    {product.variants.map((v) => {
                      const optionStock = stockOf(v.id)
                      const soldOut = optionStock?.status === 'OUT_OF_STOCK'
                      return (
                        // Tükenen seçenek seçilebilir kalır; seçilince neden alınamadığı yazılır.
                        <label key={v.id} className={soldOut ? 'variant-option is-sold-out' : 'variant-option'}>
                          <input
                            type="radio"
                            name="variant"
                            value={v.id}
                            checked={v.id === selectedId}
                            onChange={() => setChosenId(v.id)}
                          />
                          <span className="variant-name">{v.name}</span>
                          {!samePrice && <span className="variant-price">{formatPrice(v.price)}</span>}
                          {soldOut && <span className="variant-stock">Tükendi</span>}
                          {optionStock?.status === 'LOW' && (
                            <span className="variant-stock is-low">Son {optionStock.remaining}</span>
                          )}
                        </label>
                      )
                    })}
                  </div>
                </fieldset>
              )}

              <AddToCart
                key={variant.id}
                variantId={variant.id}
                price={variant.price}
                toastItem={{ name: product.name, imageUrl: product.imageUrl, variantName: variant.name, price: Number(variant.price) }}
                soldOut={stock?.status === 'OUT_OF_STOCK'}
                maxQuantity={stock?.status === 'LOW' ? stock.remaining : MAX_QUANTITY}
              />
              <DeliveryBox stock={stock} />
              {product.storeName && <SellerBox product={product} />}
            </>
          ) : (
            <p className="product-unavailable">Bu ürün şu an satışta değil.</p>
          )}

          {product.description && (
            <section className="product-section" aria-labelledby="description-title">
              <h2 id="description-title">Açıklama</h2>
              <p>{product.description}</p>
            </section>
          )}

          {(attributes.length > 0 || variant) && (
            <section className="product-section" aria-labelledby="attributes-title">
              <h2 id="attributes-title">Özellikler</h2>
              <dl className="attributes">
                {attributes.map(([key, value]) => (
                  <div key={key}>
                    <dt>{formatAttributeName(key)}</dt>
                    <dd>{formatAttributeValue(value)}</dd>
                  </div>
                ))}
                {variant && (
                  <div>
                    <dt>Ürün kodu</dt>
                    <dd className="product-code">{variant.sku}</dd>
                  </div>
                )}
              </dl>
            </section>
          )}
        </div>
      </article>

      <Recommendations productId={product.id} />
      <RelatedProducts
        title="Benzer ürünler"
        query={`categoryId=${product.categoryId}`}
        excludeId={product.id}
        moreLink={path.length > 0 ? `/kategori/${path.at(-1).slug}` : null}
        moreLabel={path.length > 0 ? `Tüm ${path.at(-1).name} ürünleri` : null}
      />
      {product.storeName && (
        <RelatedProducts
          title={`${product.storeName} mağazasının diğer ürünleri`}
          query={`sellerId=${product.sellerId}`}
          excludeId={product.id}
          moreLink={`/magaza/${product.storeSlug}`}
          moreLabel="Mağazaya git"
        />
      )}
    </>
  )
}

// Teslimat kutusu: tahmini teslimat, kargo ve iade bilgisi; stok azsa ya da bittiyse uyarı.
function DeliveryBox({ stock }) {
  if (stock?.status === 'OUT_OF_STOCK') {
    return (
      <p className="stock-note is-out" role="status">
        Bu seçenek şu an stokta yok.
      </p>
    )
  }
  return (
    <section className="delivery-box" aria-label="Teslimat ve iade">
      {stock?.status === 'LOW' && <p className="stock-note">Son {stock.remaining} ürün</p>}
      <ul>
        <li>
          <TruckIcon />
          <span>
            Tahmini teslimat <strong>{formatDeliveryRange(deliveryRange())}</strong>
            <span className="delivery-sub">Kargo bedava</span>
          </span>
        </li>
        <li>
          <ReturnIcon />
          <span>
            14 gün içinde ücretsiz iade
            <span className="delivery-sub">
              <Link to="/yardim#iade">İade koşulları</Link>
            </span>
          </span>
        </li>
      </ul>
    </section>
  )
}

const RELATED_COUNT = 5

// Ürün listesinden süzülmüş birkaç ürün (aynı kategori ya da aynı mağaza); bakılan ürün çıkarılır.
// Öneriler gibi yardımcı bir alandır: yüklenirken, hata olursa ya da ürün yoksa hiç gösterilmez.
function RelatedProducts({ title, query, excludeId, moreLink, moreLabel }) {
  const { status, data } = useResource(`/products?${query}&size=${RELATED_COUNT + 1}`)
  const products =
    status === 'ready' ? data.content.filter((p) => p.id !== excludeId).slice(0, RELATED_COUNT) : []
  if (products.length === 0) return null

  const titleId = `related-${query.split('=')[0]}`
  return (
    <section className="section" aria-labelledby={titleId}>
      <div className="section-head">
        <h2 id={titleId} className="section-title">
          {title}
        </h2>
        {moreLink && (
          <Link to={moreLink} className="section-link">
            {moreLabel}
          </Link>
        )}
      </div>
      <ProductGrid products={products} />
    </section>
  )
}

// Ürünü satan mağaza: logo ya da harf rozeti, ad, resmî mağaza işareti ve mağaza sayfasına bağlantı.
function SellerBox({ product }) {
  const storeUrl = `/magaza/${product.storeSlug}`
  return (
    <section className="seller-box" aria-labelledby="seller-box-title">
      <StoreMark name={product.storeName} logoUrl={product.storeLogoUrl} small />
      <div className="seller-box-text">
        <h2 id="seller-box-title" className="seller-box-label">
          Satıcı
        </h2>
        <p className="seller-box-name">
          <Link to={storeUrl}>{product.storeName}</Link>
          {product.storeOfficial && <span className="store-badge">Resmî mağaza</span>}
        </p>
      </div>
      <Link to={storeUrl} className="button button-secondary seller-box-go">
        Mağazaya git
      </Link>
    </section>
  )
}

// "Bunu alanlar şunları da aldı": öneri yardımcı bir alandır. Yüklenirken, hata olursa ya da
// öneri yoksa hiç gösterilmez; sayfanın geri kalanı önerilerden bağımsız açılır.
function Recommendations({ productId }) {
  const { status, data } = useResource(`/products/${productId}/recommendations`)

  if (status !== 'ready' || data.length === 0) return null

  return (
    <section className="section" aria-labelledby="recommendations-title">
      <h2 id="recommendations-title" className="section-title">
        Bunu alanlar şunları da aldı
      </h2>
      <ProductGrid products={data} />
    </section>
  )
}

// Seçili varyantı seçilen adetle sepete ekler. Varyant değişince (key) durum sıfırlanır.
// Mobilde adet, fiyat ve düğme ekranın altına sabitlenen bir çubuğa dönüşür; düğme her zaman elin altındadır.
function AddToCart({ variantId, price, toastItem, soldOut, maxQuantity }) {
  const { addItem } = useCart()
  const [chosenQuantity, setChosenQuantity] = useState(1)
  const [state, setState] = useState({ status: 'idle', message: null })
  const [toast, setToast] = useState(null)
  const closeToast = useCallback(() => setToast(null), [])
  const max = Math.max(1, maxQuantity)
  // Stok bilgisi adet seçildikten sonra gelip sınırı düşürebilir; ekranda görünen adet neyse sepete o gider.
  const quantity = Math.min(chosenQuantity, max)

  const add = () => {
    setState({ status: 'saving', message: null })
    addItem(variantId, quantity)
      .then(() => {
        setState({ status: 'idle', message: null })
        setToast({ ...toastItem, quantity })
      })
      .catch((err) => setState({ status: 'error', message: err.message }))
  }

  return (
    <div className="add-to-cart">
      <div className="buy-bar">
        <span className="buy-bar-price">{formatPrice(price)}</span>
        {!soldOut && (
          <div className="quantity-stepper" role="group" aria-label="Adet">
            <button
              type="button"
              aria-label="Bir azalt"
              disabled={quantity <= 1}
              onClick={() => setChosenQuantity(quantity - 1)}
            >
              <MinusIcon />
            </button>
            <output aria-live="polite">{quantity}</output>
            <button
              type="button"
              aria-label="Bir artır"
              disabled={quantity >= max}
              onClick={() => setChosenQuantity(quantity + 1)}
            >
              <PlusIcon />
            </button>
          </div>
        )}
        <button
          type="button"
          className="button button-primary buy-button"
          onClick={add}
          disabled={soldOut || state.status === 'saving'}
        >
          <CartIcon />
          {soldOut ? 'Tükendi' : state.status === 'saving' ? 'Ekleniyor…' : 'Sepete ekle'}
        </button>
      </div>
      {state.status === 'error' && (
        <p className="add-to-cart-status text-error" role="alert">
          {state.message}
        </p>
      )}
      {toast && <CartToast item={toast} onClose={closeToast} />}
    </div>
  )
}

function ProductSkeleton() {
  return (
    <div className="product" aria-hidden="true">
      <div className="image-slot image-slot-detail skeleton" />
      <div className="product-info">
        <span className="skeleton skeleton-line title" />
        <span className="skeleton skeleton-line price" />
        <span className="skeleton skeleton-line" />
        <span className="skeleton skeleton-line" />
      </div>
    </div>
  )
}
