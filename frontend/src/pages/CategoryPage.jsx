import { useEffect, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { useResource } from '../api/useResource'
import { useCategories } from '../catalog/useCategories'
import { useProducts } from '../catalog/useProducts'
import { Breadcrumbs } from '../components/Breadcrumbs'
import { ErrorState } from '../components/ErrorState'
import { FilterButton, FilterSheet } from '../components/FilterSheet'
import { BrandFilter, FilterChips, PriceFilter } from '../components/ListingFilters'
import { Pagination } from '../components/Pagination'
import { ProductGrid, ProductGridSkeleton } from '../components/ProductGrid'
import { parsePrice } from '../utils/parsePrice'
import { NotFoundPage } from './NotFoundPage'
import { useDocumentTitle } from '../utils/useDocumentTitle'

const PAGE_SIZE = 20

const SORT_OPTIONS = [
  { value: 'NEWEST', label: 'En yeni' },
  { value: 'PRICE_ASC', label: 'Fiyat: düşükten yükseğe' },
  { value: 'PRICE_DESC', label: 'Fiyat: yüksekten düşüğe' },
  { value: 'NAME', label: 'Ada göre (A–Z)' },
]

export function CategoryPage() {
  const { slug } = useParams()
  const { status, error, reload, bySlug, byId, pathOf, childrenOf } = useCategories()
  useDocumentTitle(bySlug.get(slug)?.name)

  if (status === 'loading') return <ProductGridSkeleton />
  if (status === 'error') return <ErrorState message={error} onRetry={reload} />

  const category = bySlug.get(slug)
  if (!category)
    return (
      <NotFoundPage
        title="Kategori bulunamadı"
        message="Bu kategori kaldırılmış ya da adresi değişmiş olabilir. Aradığınız ürünü arama kutusundan bulabilirsiniz."
      />
    )

  const path = pathOf(category.id)
  const parent = category.parentId ? byId.get(category.parentId) : null
  // Alt kategorisi varsa onları, yoksa kardeşlerini göster.
  const ownLinks = childrenOf(category.id)
  const sideLinks = ownLinks.length > 0 ? ownLinks : parent ? childrenOf(parent.id) : []

  return (
    <>
      <Breadcrumbs
        items={[
          { label: 'Ana sayfa', to: '/' },
          ...path.map((node) => ({ label: node.name, to: `/kategori/${node.slug}` })),
        ]}
      />
      <CategoryListing
        key={category.id}
        category={category}
        sideTitle={ownLinks.length > 0 ? category.name : parent?.name}
        sideLinks={sideLinks}
      />
    </>
  )
}

// Alt kategori bağlantıları; seçili kategori işaretlenir.
function SubcategoryLinks({ title, links, currentId }) {
  if (links.length === 0) return null
  return (
    <div className="side-group">
      <h2 className="side-title">{title}</h2>
      <ul>
        {links.map((node) => (
          <li key={node.id}>
            <Link to={`/kategori/${node.slug}`} aria-current={node.id === currentId ? 'page' : undefined}>
              {node.name}
            </Link>
          </li>
        ))}
      </ul>
    </div>
  )
}

// Değer listeli süzgeçler: adresteki ad ve başlık.
// Kitapların markası yoktur, yazar ve yayınevi vardır; seçeneği olmayan süzgeç gösterilmez.
const FACETS = [
  { param: 'marka', title: 'Marka' },
  { param: 'yazar', title: 'Yazar' },
  { param: 'yayinevi', title: 'Yayınevi' },
]

// Kategorinin ürünleri, süzgeçleri ve sıralaması. Adres: /kategori/erkek?marka=Mavi&enaz=100&encok=500&sirala=PRICE_ASC&sayfa=2
// Başka kategoriye geçince süzgeçler sıfırlanır (markalar kategoriye göre değişir).
function CategoryListing({ category, sideTitle, sideLinks }) {
  const [params, setParams] = useSearchParams()
  const sort = SORT_OPTIONS.some((o) => o.value === params.get('sirala')) ? params.get('sirala') : 'NEWEST'
  const page = Math.max(0, Number.parseInt(params.get('sayfa') ?? '1', 10) - 1 || 0)
  const brands = params.getAll('marka')
  const authors = params.getAll('yazar')
  const publishers = params.getAll('yayinevi')
  const minPrice = parsePrice(params.get('enaz'))
  const maxPrice = parsePrice(params.get('encok'))
  const activeFilters =
    brands.length + authors.length + publishers.length + (minPrice != null ? 1 : 0) + (maxPrice != null ? 1 : 0)
  const filtered = activeFilters > 0
  // Dar ekranda alttan açılan filtre paneli.
  const [filtersOpen, setFiltersOpen] = useState(false)

  const { status, data, error, retry } = useProducts({
    categoryId: category.id,
    brands,
    authors,
    publishers,
    minPrice,
    maxPrice,
    sort,
    page,
    size: PAGE_SIZE,
  })
  // Seçenek listeleri seçimden ve fiyattan etkilenmez; kategori başına bir kez yüklenir.
  const facetOptions = {
    marka: useResource(`/products/facets?attribute=MARKA&categoryId=${category.id}`),
    yazar: useResource(`/products/facets?attribute=YAZAR&categoryId=${category.id}`),
    yayinevi: useResource(`/products/facets?attribute=YAYINEVI&categoryId=${category.id}`),
  }
  // Son sayfadan ötesi istendiyse (ör. ?sayfa=9) ilk sayfaya dönülür; geçmişe yeni kayıt eklenmez.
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

  // Süzgeç ya da sıralama değişince ilk sayfaya dönülür.
  const update = (changes, { keepPage = false } = {}) => {
    const next = new URLSearchParams(params)
    if (!keepPage) next.delete('sayfa')
    Object.entries(changes).forEach(([key, value]) => {
      next.delete(key)
      if (Array.isArray(value)) value.forEach((v) => next.append(key, v))
      else if (value != null) next.set(key, value)
    })
    setParams(next)
    window.scrollTo({ top: 0 })
  }

  const clearFilters = () => update({ marka: null, yazar: null, yayinevi: null, enaz: null, encok: null })

  return (
    <div className="listing">
      <FilterSheet open={filtersOpen} onClose={() => setFiltersOpen(false)} resultCount={status === 'ready' ? data.totalElements : null}>
        <SubcategoryLinks title={sideTitle} links={sideLinks} currentId={category.id} />
        {FACETS.map((facet) => (
          <BrandFilter
            key={facet.param}
            title={facet.title}
            brands={facetOptions[facet.param].status === 'ready' ? facetOptions[facet.param].data : []}
            selected={params.getAll(facet.param)}
            onChange={(next) => update({ [facet.param]: next })}
          />
        ))}
        <PriceFilter
          key={`${minPrice ?? ''}|${maxPrice ?? ''}`}
          min={minPrice}
          max={maxPrice}
          onApply={(min, max) => update({ enaz: min, encok: max })}
        />
        {filtered && (
          <button type="button" className="button-link side-clear" onClick={clearFilters}>
            Filtreleri temizle
          </button>
        )}
      </FilterSheet>

      <section className="listing-main" aria-labelledby="listing-title">
        <header className="listing-head">
          <div>
            <h1 id="listing-title" className="page-title">
              {category.name}
            </h1>
            <p className="listing-count" aria-live="polite">
              {status === 'ready' ? `${data.totalElements} ürün` : ' '}
            </p>
          </div>
          <div className="listing-tools">
            <FilterButton activeCount={activeFilters} open={filtersOpen} onClick={() => setFiltersOpen(true)} />
            <label className="sort-control">
              <span>Sırala</span>
              <select value={sort} onChange={(e) => update({ sirala: e.target.value })}>
                {SORT_OPTIONS.map((option) => (
                  <option key={option.value} value={option.value}>
                    {option.label}
                  </option>
                ))}
              </select>
            </label>
          </div>
        </header>

        <FilterChips params={params} onChange={update} onClear={clearFilters} />

        {(status === 'loading' || pastLastPage) && <ProductGridSkeleton count={PAGE_SIZE} />}
        {status === 'error' && <ErrorState message={error} onRetry={retry} />}
        {status === 'ready' && data.totalElements === 0 && (
          <div className="state-box">
            {filtered ? (
              <>
                <h2>Eşleşen ürün yok</h2>
                <p>Seçili filtrelerle bu kategoride ürün bulunamadı.</p>
                <button type="button" className="button button-secondary" onClick={clearFilters}>
                  Filtreleri temizle
                </button>
              </>
            ) : (
              <>
                <h2>Bu kategoride henüz ürün yok</h2>
                <p>Satıcılar ürün ekledikçe burada listelenecek.</p>
                <Link to="/" className="button button-secondary">
                  Diğer kategorilere bak
                </Link>
              </>
            )}
          </div>
        )}
        {status === 'ready' && data.content.length > 0 && (
          <>
            <ProductGrid products={data.content} />
            <Pagination
              page={page}
              totalPages={data.totalPages}
              onChange={(next) => update({ sayfa: next === 0 ? null : String(next + 1) }, { keepPage: true })}
            />
          </>
        )}
      </section>
    </div>
  )
}
