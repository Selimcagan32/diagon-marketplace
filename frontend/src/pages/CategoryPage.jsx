import { useEffect } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { useCategories } from '../catalog/useCategories'
import { useProducts } from '../catalog/useProducts'
import { Breadcrumbs } from '../components/Breadcrumbs'
import { ErrorState } from '../components/ErrorState'
import { ChevronLeft, ChevronRight } from '../components/Icons'
import { ProductGrid, ProductGridSkeleton } from '../components/ProductGrid'
import { NotFoundPage } from './NotFoundPage'

const PAGE_SIZE = 12

const SORT_OPTIONS = [
  { value: 'NEWEST', label: 'En yeni' },
  { value: 'PRICE_ASC', label: 'Fiyat: düşükten yükseğe' },
  { value: 'PRICE_DESC', label: 'Fiyat: yüksekten düşüğe' },
  { value: 'NAME', label: 'Ada göre (A–Z)' },
]

export function CategoryPage() {
  const { slug } = useParams()
  const { status, error, reload, bySlug, byId, pathOf } = useCategories()

  if (status === 'loading') return <ProductGridSkeleton />
  if (status === 'error') return <ErrorState message={error} onRetry={reload} />

  const category = bySlug.get(slug)
  if (!category) return <NotFoundPage />

  const path = pathOf(category.id)
  const parent = category.parentId ? byId.get(category.parentId) : null
  // Alt kategorisi varsa onları, yoksa kardeşlerini göster.
  const sideLinks = category.children.length > 0 ? category.children : (parent?.children ?? [])

  return (
    <>
      <Breadcrumbs
        items={[
          { label: 'Ana sayfa', to: '/' },
          ...path.map((node) => ({ label: node.name, to: `/kategori/${node.slug}` })),
        ]}
      />
      <div className="listing">
        {sideLinks.length > 0 && (
          <aside className="listing-side" aria-label="Alt kategoriler">
            <h2 className="side-title">{category.children.length > 0 ? category.name : parent.name}</h2>
            <ul>
              {sideLinks.map((node) => (
                <li key={node.id}>
                  <Link
                    to={`/kategori/${node.slug}`}
                    aria-current={node.id === category.id ? 'page' : undefined}
                  >
                    {node.name}
                  </Link>
                </li>
              ))}
            </ul>
          </aside>
        )}
        <CategoryProducts key={category.id} category={category} />
      </div>
    </>
  )
}

function CategoryProducts({ category }) {
  const [params, setParams] = useSearchParams()
  const sort = SORT_OPTIONS.some((o) => o.value === params.get('sirala')) ? params.get('sirala') : 'NEWEST'
  const page = Math.max(0, Number.parseInt(params.get('sayfa') ?? '1', 10) - 1 || 0)

  const { status, data, error, retry } = useProducts({ categoryId: category.id, sort, page, size: PAGE_SIZE })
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

  const update = (changes) => {
    const next = new URLSearchParams(params)
    Object.entries(changes).forEach(([key, value]) => (value == null ? next.delete(key) : next.set(key, value)))
    setParams(next)
    window.scrollTo({ top: 0 })
  }

  return (
    <section className="listing-main" aria-labelledby="listing-title">
      <header className="listing-head">
        <div>
          <h1 id="listing-title" className="page-title">
            {category.name}
          </h1>
          <p className="listing-count" aria-live="polite">
            {status === 'ready' ? `${data.totalElements} ürün` : ' '}
          </p>
        </div>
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
          <h2>Bu kategoride henüz ürün yok</h2>
          <p>Satıcılar ürün ekledikçe burada listelenecek.</p>
          <Link to="/" className="button button-secondary">
            Diğer kategorilere bak
          </Link>
        </div>
      )}
      {status === 'ready' && data.content.length > 0 && (
        <>
          <ProductGrid products={data.content} />
          {data.totalPages > 1 && (
            <nav className="pagination" aria-label="Sayfalar">
              <button
                type="button"
                className="button button-secondary"
                disabled={page === 0}
                onClick={() => update({ sayfa: page === 1 ? null : String(page) })}
              >
                <ChevronLeft /> Önceki
              </button>
              <span className="pagination-status">
                Sayfa {page + 1} / {data.totalPages}
              </span>
              <button
                type="button"
                className="button button-secondary"
                disabled={page + 1 >= data.totalPages}
                onClick={() => update({ sayfa: String(page + 2) })}
              >
                Sonraki <ChevronRight />
              </button>
            </nav>
          )}
        </>
      )}
    </section>
  )
}
