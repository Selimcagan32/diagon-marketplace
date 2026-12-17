import { Link } from 'react-router'
import { useResource } from '../api/useResource'
import { useCategories } from '../catalog/useCategories'
import { useProducts } from '../catalog/useProducts'
import { CampaignCarousel } from '../components/CampaignCarousel'
import { ErrorState } from '../components/ErrorState'
import { ProductGrid, ProductGridSkeleton } from '../components/ProductGrid'
import { storeInitials } from '../utils/store'
import { useDocumentTitle } from '../utils/useDocumentTitle'

const NEWEST_COUNT = 12
const SHELF_COUNT = 5
const BRAND_COUNT = 10

// Kategori kısayollarında her ana kategoriyi temsil eden ürün görseli.
const CATEGORY_IMAGES = {
  elektronik: '/images/products/galaxy-s26-ultra.webp',
  kitap: '/images/products/yuzuklerin-efendisi.webp',
  kadin: '/images/products/mavi-alpaka-ekru-kazak.webp',
  erkek: '/images/products/air-jordan-1-mid.webp',
  'ev-yasam': '/images/products/stanley-classic-termos.webp',
  'spor-outdoor': '/images/products/katlanir-kamp-sandalyesi.webp',
}

// Ana sayfadaki kategori rafları: her rafta kategorinin en yeni ürünleri ve "Tümünü gör".
const SHELVES = ['elektronik', 'kitap', 'kadin']

export function HomePage() {
  useDocumentTitle('')
  return (
    <>
      <h1 className="visually-hidden">Diagon pazar yeri</h1>
      <CampaignCarousel />
      <CategoryShortcuts />
      <BestSellers />
      <OfficialStores />
      {SHELVES.map((slug) => (
        <CategoryShelf key={slug} slug={slug} />
      ))}
      <PopularBrands />
      <NewestProducts />
    </>
  )
}

// Ödenmiş siparişlerde en çok satan ürünler. Yeterince satış yoksa liste boş gelir ve bölüm hiç görünmez;
// yüklenirken ya da hata olursa da gösterilmez, ana sayfanın geri kalanını bekletmez.
function BestSellers() {
  const { status, data } = useResource('/products/best-sellers')
  if (status !== 'ready' || data.length === 0) return null

  return (
    <section className="section" aria-labelledby="best-sellers-title">
      <h2 id="best-sellers-title" className="section-title">
        Çok satanlar
      </h2>
      <ProductGrid products={data} />
    </section>
  )
}

function NewestProducts() {
  const { status, data, error, retry } = useProducts({ sort: 'NEWEST', page: 0, size: NEWEST_COUNT })

  return (
    <section className="section" aria-labelledby="newest-title">
      <h2 id="newest-title" className="section-title">
        Yeni eklenenler
      </h2>
      {status === 'loading' && <ProductGridSkeleton count={NEWEST_COUNT} />}
      {status === 'error' && <ErrorState message={error} onRetry={retry} />}
      {status === 'ready' && <ProductGrid products={data.content} />}
    </section>
  )
}

function CategoryShortcuts() {
  const { status, tree } = useCategories()
  if (status !== 'ready') return null

  return (
    <nav className="section category-shortcuts" aria-label="Kategori kısayolları">
      <ul>
        {tree.map((category) => (
          <li key={category.id}>
            <Link to={`/kategori/${category.slug}`} className="category-shortcut">
              <span className="category-shortcut-image">
                {CATEGORY_IMAGES[category.slug] && <img src={CATEGORY_IMAGES[category.slug]} alt="" loading="lazy" />}
              </span>
              <span className="category-shortcut-name">{category.name}</span>
            </Link>
          </li>
        ))}
      </ul>
    </nav>
  )
}

function OfficialStores() {
  const { status, data } = useResource('/stores?official=true')
  if (status !== 'ready' || data.length === 0) return null

  return (
    <section className="section" aria-labelledby="official-stores-title">
      <h2 id="official-stores-title" className="section-title">
        Resmî mağazalar
      </h2>
      <ul className="store-cards">
        {data.map((store) => (
          <li key={store.id}>
            <Link to={`/magaza/${store.slug}`} className="store-card">
              <span className="store-mark store-mark-sm" aria-hidden="true">
                {storeInitials(store.storeName)}
              </span>
              <span className="store-card-text">
                <span className="store-card-name">{store.storeName}</span>
                <span className="store-card-meta">{store.city ? `${store.city} · Resmî mağaza` : 'Resmî mağaza'}</span>
              </span>
            </Link>
          </li>
        ))}
      </ul>
    </section>
  )
}

function CategoryShelf({ slug }) {
  const { status: categoriesStatus, bySlug } = useCategories()
  const category = categoriesStatus === 'ready' ? bySlug.get(slug) : null
  if (!category) return null
  return <Shelf category={category} />
}

function Shelf({ category }) {
  const { status, data } = useProducts({ categoryId: category.id, sort: 'NEWEST', page: 0, size: SHELF_COUNT })
  // Raf yardımcı bir bölüm: yüklenemezse ya da boşsa görünmez.
  if (status === 'error' || (status === 'ready' && data.content.length === 0)) return null
  const titleId = `shelf-${category.slug}`

  return (
    <section className="section" aria-labelledby={titleId}>
      <div className="section-head">
        <h2 id={titleId} className="section-title">
          {category.name}
        </h2>
        <Link to={`/kategori/${category.slug}`} className="section-link">
          Tümünü gör<span className="visually-hidden">: {category.name}</span>
        </Link>
      </div>
      {status === 'loading' ? <ProductGridSkeleton count={SHELF_COUNT} /> : <ProductGrid products={data.content} />}
    </section>
  )
}

function PopularBrands() {
  const { status, data } = useResource('/products/brands')
  if (status !== 'ready' || data.length === 0) return null

  return (
    <section className="section" aria-labelledby="brands-title">
      <h2 id="brands-title" className="section-title">
        Popüler markalar
      </h2>
      <ul className="brand-strip">
        {data.slice(0, BRAND_COUNT).map((brand) => (
          <li key={brand.name}>
            <Link to={`/arama?q=${encodeURIComponent(brand.name)}`} className="brand-chip">
              <span className="brand-chip-name">{brand.name}</span>
              <span className="brand-chip-count">{brand.count} ürün</span>
            </Link>
          </li>
        ))}
      </ul>
    </section>
  )
}
