import { useEffect } from 'react'
import { useParams, useSearchParams } from 'react-router'
import { useResource } from '../api/useResource'
import { useProducts } from '../catalog/useProducts'
import { Breadcrumbs } from '../components/Breadcrumbs'
import { ErrorState } from '../components/ErrorState'
import { Pagination } from '../components/Pagination'
import { ProductGrid, ProductGridSkeleton } from '../components/ProductGrid'
import { useDocumentTitle } from '../utils/useDocumentTitle'
import { NotFoundPage } from './NotFoundPage'

const PAGE_SIZE = 20

const SORT_OPTIONS = [
  { value: 'NEWEST', label: 'En yeni' },
  { value: 'PRICE_ASC', label: 'Fiyat: düşükten yükseğe' },
  { value: 'PRICE_DESC', label: 'Fiyat: yüksekten düşüğe' },
  { value: 'NAME', label: 'Ada göre (A–Z)' },
]

// Mağaza sayfası: /magaza/:slug?sirala=PRICE_ASC&sayfa=2
// Mağaza bilgisi /stores/{slug}'dan, ürünleri ürün listesinden satıcı süzgeciyle gelir.
export function StorePage() {
  const { slug } = useParams()
  const { status, data: store, error, errorStatus, retry } = useResource(`/stores/${encodeURIComponent(slug)}`)
  useDocumentTitle(status === 'ready' ? `${store.storeName} mağazası` : undefined)

  if (status === 'error' && errorStatus === 404) return <NotFoundPage />
  if (status === 'error') return <ErrorState message={error} onRetry={retry} />
  if (status === 'loading') return <div className="store-hero store-hero-skeleton" aria-busy="true" />

  return (
    <>
      <Breadcrumbs
        items={[
          { label: 'Ana sayfa', to: '/' },
          { label: store.storeName, to: `/magaza/${store.slug}` },
        ]}
      />
      <StoreProducts key={store.id} store={store} />
    </>
  )
}

function StoreProducts({ store }) {
  const [params, setParams] = useSearchParams()
  const sort = SORT_OPTIONS.some((o) => o.value === params.get('sirala')) ? params.get('sirala') : 'NEWEST'
  const page = Math.max(0, Number.parseInt(params.get('sayfa') ?? '1', 10) - 1 || 0)
  const { status, data, error, retry } = useProducts({ sellerId: store.id, sort, page, size: PAGE_SIZE })
  // Son sayfadan ötesi istendiyse ilk sayfaya dönülür; geçmişe yeni kayıt eklenmez.
  const pastLastPage = status === 'ready' && data.content.length === 0 && data.totalElements > 0

  useEffect(() => {
    if (!pastLastPage) return
    setParams(
      (current) => {
        const next = new URLSearchParams(current)
        next.delete('sayfa')
        return next
      },
      { replace: true },
    )
  }, [pastLastPage, setParams])

  const update = (changes) => {
    const next = new URLSearchParams(params)
    Object.entries(changes).forEach(([key, value]) => (value == null ? next.delete(key) : next.set(key, value)))
    setParams(next)
    window.scrollTo({ top: 0 })
  }

  return (
    <>
      <StoreHero store={store} productCount={status === 'ready' ? data.totalElements : null} />

      <section className="section" aria-labelledby="store-products-title">
        <header className="listing-head">
          <h2 id="store-products-title" className="section-title">
            Mağazanın ürünleri
          </h2>
          <label className="sort-control">
            <span>Sırala</span>
            <select value={sort} onChange={(e) => update({ sirala: e.target.value, sayfa: null })}>
              {SORT_OPTIONS.map((option) => (
                <option key={option.value} value={option.value}>
                  {option.label}
                </option>
              ))}
            </select>
          </label>
        </header>

        {(status === 'loading' || pastLastPage) && <ProductGridSkeleton count={PAGE_SIZE} />}
        {status === 'error' && <ErrorState message={error} onRetry={retry} />}
        {status === 'ready' && data.totalElements === 0 && (
          <div className="state-box">
            <h2>Bu mağazada şu an ürün yok</h2>
            <p>Mağaza ürün ekledikçe burada listelenecek.</p>
          </div>
        )}
        {status === 'ready' && data.content.length > 0 && (
          <>
            <ProductGrid products={data.content} />
            <Pagination
              page={page}
              totalPages={data.totalPages}
              onChange={(next) => update({ sayfa: next === 0 ? null : String(next + 1) })}
            />
          </>
        )}
      </section>
    </>
  )
}

// Mağaza başlığı: harf rozeti, ad, resmî mağaza işareti, açıklama ve kısa bilgiler.
function StoreHero({ store, productCount }) {
  const joinedYear = new Date(store.joinedAt).getFullYear()
  const facts = [
    store.city,
    `${joinedYear}'${sinceSuffix(joinedYear)} beri Diagon'da`,
    productCount != null ? `${productCount} ürün` : null,
  ].filter(Boolean)

  return (
    <header className="store-hero">
      <span className="store-mark" aria-hidden="true">
        {storeInitials(store.storeName)}
      </span>
      <div className="store-hero-text">
        <div className="store-hero-title">
          <h1 className="page-title">{store.storeName}</h1>
          {store.official && <span className="store-badge">Resmî mağaza</span>}
        </div>
        {store.description && <p className="store-description">{store.description}</p>}
        <ul className="store-facts">
          {facts.map((fact) => (
            <li key={fact}>{fact}</li>
          ))}
        </ul>
      </div>
    </header>
  )
}

// "Samsung Türkiye" → "ST", "Koçtaş" → "K"; en fazla iki harf.
function storeInitials(name) {
  return name
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((word) => word[0].toLocaleUpperCase('tr-TR'))
    .join('')
}

// Yılın okunuşuna göre ayrılma eki: 2024'ten, 2026'dan, 2027'den.
function sinceSuffix(year) {
  return ['den', 'den', 'den', 'ten', 'ten', 'ten', 'dan', 'den', 'den', 'dan'][year % 10]
}
