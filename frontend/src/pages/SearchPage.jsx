import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useResource } from '../api/useResource'
import { useCategories } from '../catalog/useCategories'
import { Breadcrumbs } from '../components/Breadcrumbs'
import { ErrorState } from '../components/ErrorState'
import { Pagination } from '../components/Pagination'
import { ProductGrid, ProductGridSkeleton } from '../components/ProductGrid'

const PAGE_SIZE = 12
const MAX_QUERY_LENGTH = 100

const DEFAULT_SORT = 'RELEVANCE'
const SORT_OPTIONS = [
  { value: 'RELEVANCE', label: 'Önerilen' },
  { value: 'PRICE_ASC', label: 'Fiyat: düşükten yükseğe' },
  { value: 'PRICE_DESC', label: 'Fiyat: yüksekten düşüğe' },
]

// Arama sonuçları: aranan metin, kategori, süzgeçler, sıralama ve sayfa adreste durur;
// sayfa yenilenince ya da paylaşılınca aynı sonuç gelir.
export function SearchPage() {
  const [params] = useSearchParams()
  const q = (params.get('q') ?? '').trim().slice(0, MAX_QUERY_LENGTH)
  const { status, error, reload, bySlug } = useCategories()

  const breadcrumbs = <Breadcrumbs items={[{ label: 'Ana sayfa', to: '/' }, { label: 'Arama' }]} />

  if (!q) {
    return (
      <>
        {breadcrumbs}
        <div className="state-box">
          <h1>Ne aramak istiyorsun?</h1>
          <p>Üstteki kutuya bir ürün adı ya da marka yaz; yazım hatası olsa da bulmaya çalışırız.</p>
          <Link to="/" className="button button-secondary">
            Kategorilere göz at
          </Link>
        </div>
      </>
    )
  }
  if (status === 'loading') return <ProductGridSkeleton />
  if (status === 'error') return <ErrorState message={error} onRetry={reload} />

  // Bilinmeyen kategori adı filtresiz aramaya döner.
  const category = bySlug.get(params.get('kategori')) ?? null

  return (
    <>
      {breadcrumbs}
      <SearchListing key={`${q}|${category?.id ?? ''}`} q={q} category={category} />
    </>
  )
}

// Kategori süzgeci: ana kategoriler; seçili kategorinin ana kategorisi açılır ve alt kategorileri görünür.
// Kategori değişince marka ve fiyat süzgeçleri sıfırlanır (markalar kategoriye göre değişir), sıralama kalır.
function CategoryFilter({ q, selected, sort }) {
  const { tree, byId } = useCategories()
  let selectedRoot = selected
  while (selectedRoot?.parentId) selectedRoot = byId.get(selectedRoot.parentId)

  const linkTo = (slug) => {
    const next = new URLSearchParams({ q })
    if (slug) next.set('kategori', slug)
    if (sort !== DEFAULT_SORT) next.set('sirala', sort)
    return `/arama?${next}`
  }
  const current = (node) => (node?.id === selected?.id ? 'page' : undefined)

  return (
    <div className="side-group">
      <h2 className="side-title">Kategori</h2>
      <ul>
        <li>
          <Link to={linkTo(null)} aria-current={selected ? undefined : 'page'}>
            Tüm kategoriler
          </Link>
        </li>
        {tree.map((root) => (
          <li key={root.id}>
            <Link to={linkTo(root.slug)} aria-current={current(root)}>
              {root.name}
            </Link>
            {root.id === selectedRoot?.id && root.children.length > 0 && (
              <ul className="side-sublist">
                {root.children.map((child) => (
                  <li key={child.id}>
                    <Link to={linkTo(child.slug)} aria-current={current(child)}>
                      {child.name}
                    </Link>
                  </li>
                ))}
              </ul>
            )}
          </li>
        ))}
      </ul>
    </div>
  )
}

// Marka süzgeci: aranan metne ve kategoriye uyan markalar, yanlarında ürün sayısı.
// Birden fazla marka seçilebilir; seçilen markalardan herhangi birinin ürünleri listelenir.
function BrandFilter({ brands, selected, onChange }) {
  if (brands.length === 0) return null

  const toggle = (name) =>
    onChange(selected.includes(name) ? selected.filter((b) => b !== name) : [...selected, name])

  return (
    <fieldset className="side-group">
      <legend className="side-title">Marka</legend>
      <ul className="filter-options">
        {brands.map((brand) => (
          <li key={brand.name}>
            <label className="filter-option">
              <input type="checkbox" checked={selected.includes(brand.name)} onChange={() => toggle(brand.name)} />
              <span>{brand.name}</span>
              <span className="filter-count">{brand.count}</span>
            </label>
          </li>
        ))}
      </ul>
    </fieldset>
  )
}

// Fiyat aralığı: iki kutu ve "Uygula"; boş bırakılan sınır uygulanmaz.
function PriceFilter({ min, max, onApply }) {
  const [values, setValues] = useState({ min: min ?? '', max: max ?? '' })

  const submit = (e) => {
    e.preventDefault()
    onApply(parsePrice(values.min), parsePrice(values.max))
  }

  return (
    <form className="side-group" onSubmit={submit} aria-labelledby="price-filter-title">
      <h2 id="price-filter-title" className="side-title">
        Fiyat (₺)
      </h2>
      <div className="price-range">
        <label>
          <span className="visually-hidden">En az</span>
          <input
            type="number"
            inputMode="decimal"
            min="0"
            step="any"
            placeholder="En az"
            value={values.min}
            onChange={(e) => setValues((v) => ({ ...v, min: e.target.value }))}
          />
        </label>
        <span aria-hidden="true">–</span>
        <label>
          <span className="visually-hidden">En çok</span>
          <input
            type="number"
            inputMode="decimal"
            min="0"
            step="any"
            placeholder="En çok"
            value={values.max}
            onChange={(e) => setValues((v) => ({ ...v, max: e.target.value }))}
          />
        </label>
      </div>
      <button type="submit" className="button button-secondary price-apply">
        Uygula
      </button>
    </form>
  )
}

// Geçerli, negatif olmayan sayı değilse süzgeç uygulanmaz.
function parsePrice(value) {
  const text = String(value ?? '').trim().replace(',', '.')
  if (text === '') return null
  const number = Number(text)
  return Number.isFinite(number) && number >= 0 ? text : null
}

// Sonuçlar ve süzgeçler. Adres: /arama?q=tisort&kategori=erkek&marka=Mavi&marka=Nike&enaz=100&encok=500&sirala=PRICE_ASC&sayfa=2
function SearchListing({ q, category }) {
  const [params, setParams] = useSearchParams()
  const page = Math.max(0, Number.parseInt(params.get('sayfa') ?? '1', 10) - 1 || 0)
  const sort = SORT_OPTIONS.some((o) => o.value === params.get('sirala')) ? params.get('sirala') : DEFAULT_SORT
  const brands = params.getAll('marka')
  const minPrice = parsePrice(params.get('enaz'))
  const maxPrice = parsePrice(params.get('encok'))
  const filtered = brands.length > 0 || minPrice != null || maxPrice != null

  const query = new URLSearchParams({ q, page: String(page), size: String(PAGE_SIZE) })
  if (category) query.set('categoryId', category.id)
  brands.forEach((brand) => query.append('brand', brand))
  if (minPrice != null) query.set('minPrice', minPrice)
  if (maxPrice != null) query.set('maxPrice', maxPrice)
  if (sort !== DEFAULT_SORT) query.set('sort', sort)
  const { status, data, error, retry } = useResource(`/search/products?${query}`)

  // Marka listesi seçili marka ve fiyattan etkilenmez; yeni sonuç gelene kadar son liste gösterilir,
  // böylece bir markaya tıklayınca süzgeç paneli kaybolup geri gelmez.
  const [lastBrands, setLastBrands] = useState([])
  if (status === 'ready' && data.brands !== lastBrands) setLastBrands(data.brands)
  const brandOptions = status === 'ready' ? data.brands : lastBrands

  const results = status === 'ready' ? data.results : null
  // Son sayfadan ötesi istendiyse (ör. ?sayfa=9) ilk sayfaya dönülür; geçmişe yeni kayıt eklenmez.
  const pastLastPage = results != null && results.content.length === 0 && results.totalElements > 0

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

  const clearFilters = () => update({ marka: null, enaz: null, encok: null })

  return (
    <div className="listing">
      <aside className="listing-side" aria-label="Süzgeçler">
        <CategoryFilter q={q} selected={category} sort={sort} />
        <BrandFilter brands={brandOptions} selected={brands} onChange={(next) => update({ marka: next })} />
        <PriceFilter
          key={`${minPrice ?? ''}|${maxPrice ?? ''}`}
          min={minPrice}
          max={maxPrice}
          onApply={(min, max) => update({ enaz: min, encok: max })}
        />
        {filtered && (
          <button type="button" className="button-link side-clear" onClick={clearFilters}>
            Süzgeçleri temizle
          </button>
        )}
      </aside>

      <section className="listing-main" aria-labelledby="listing-title">
        <header className="listing-head">
          <div>
            <h1 id="listing-title" className="page-title">
              “{q}” için sonuçlar
            </h1>
            <p className="listing-count" aria-live="polite">
              {results ? `${results.totalElements} ürün${category ? ` · ${category.name}` : ''}` : ' '}
            </p>
          </div>
          <label className="sort-control">
            <span>Sırala</span>
            <select value={sort} onChange={(e) => update({ sirala: e.target.value === DEFAULT_SORT ? null : e.target.value })}>
              {SORT_OPTIONS.map((option) => (
                <option key={option.value} value={option.value}>
                  {option.label}
                </option>
              ))}
            </select>
          </label>
        </header>

        {(status === 'loading' || pastLastPage) && <ProductGridSkeleton count={PAGE_SIZE} />}
        {status === 'error' && <ErrorState title="Arama yapılamadı" message={error} onRetry={retry} />}
        {results && results.totalElements === 0 && (
          <div className="state-box">
            <h2>“{q}” için sonuç bulunamadı</h2>
            {filtered ? (
              <>
                <p>Seçili marka ya da fiyat aralığında eşleşen ürün yok.</p>
                <button type="button" className="button button-secondary" onClick={clearFilters}>
                  Süzgeçleri temizle
                </button>
              </>
            ) : category ? (
              <>
                <p>{category.name} kategorisinde eşleşen ürün yok.</p>
                <Link to={`/arama?${new URLSearchParams({ q })}`} className="button button-secondary">
                  Bütün kategorilerde ara
                </Link>
              </>
            ) : (
              <>
                <p>Daha kısa ya da daha genel bir kelime dene; örneğin marka yerine ürün türü.</p>
                <Link to="/" className="button button-secondary">
                  Kategorilere göz at
                </Link>
              </>
            )}
          </div>
        )}
        {results && results.content.length > 0 && (
          <>
            <ProductGrid products={results.content} />
            <Pagination
              page={page}
              totalPages={results.totalPages}
              onChange={(next) => update({ sayfa: next === 0 ? null : String(next + 1) }, { keepPage: true })}
            />
          </>
        )}
      </section>
    </div>
  )
}
