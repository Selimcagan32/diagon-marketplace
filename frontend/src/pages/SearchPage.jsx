import { useEffect } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useResource } from '../api/useResource'
import { useCategories } from '../catalog/useCategories'
import { Breadcrumbs } from '../components/Breadcrumbs'
import { ErrorState } from '../components/ErrorState'
import { Pagination } from '../components/Pagination'
import { ProductGrid, ProductGridSkeleton } from '../components/ProductGrid'

const PAGE_SIZE = 12
const MAX_QUERY_LENGTH = 100

// Arama sonuçları: /arama?q=termos&kategori=kamp&sayfa=2
// Aranan metin, kategori ve sayfa adreste durur; sayfa yenilenince ya da paylaşılınca aynı sonuç gelir.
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
      <div className="listing">
        <CategoryFilter q={q} selected={category} />
        <SearchResults key={`${q}|${category?.id ?? ''}`} q={q} category={category} />
      </div>
    </>
  )
}

// Kategori süzgeci: ana kategoriler; seçili kategorinin ana kategorisi açılır ve alt kategorileri görünür.
function CategoryFilter({ q, selected }) {
  const { tree, byId } = useCategories()
  let selectedRoot = selected
  while (selectedRoot?.parentId) selectedRoot = byId.get(selectedRoot.parentId)

  const linkTo = (slug) => `/arama?${new URLSearchParams(slug ? { q, kategori: slug } : { q })}`
  const current = (node) => (node?.id === selected?.id ? 'page' : undefined)

  return (
    <aside className="listing-side" aria-label="Kategoriye göre süz">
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
    </aside>
  )
}

function SearchResults({ q, category }) {
  const [params, setParams] = useSearchParams()
  const page = Math.max(0, Number.parseInt(params.get('sayfa') ?? '1', 10) - 1 || 0)

  const query = new URLSearchParams({ q, page: String(page), size: String(PAGE_SIZE) })
  if (category) query.set('categoryId', category.id)
  const { status, data, error, retry } = useResource(`/search/products?${query}`)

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

  const goToPage = (next) => {
    const updated = new URLSearchParams(params)
    if (next === 0) updated.delete('sayfa')
    else updated.set('sayfa', String(next + 1))
    setParams(updated)
    window.scrollTo({ top: 0 })
  }

  return (
    <section className="listing-main" aria-labelledby="listing-title">
      <header className="listing-head">
        <div>
          <h1 id="listing-title" className="page-title">
            “{q}” için sonuçlar
          </h1>
          <p className="listing-count" aria-live="polite">
            {status === 'ready' ? `${data.totalElements} ürün${category ? ` · ${category.name}` : ''}` : ' '}
          </p>
        </div>
      </header>

      {(status === 'loading' || pastLastPage) && <ProductGridSkeleton count={PAGE_SIZE} />}
      {status === 'error' && <ErrorState title="Arama yapılamadı" message={error} onRetry={retry} />}
      {status === 'ready' && data.totalElements === 0 && (
        <div className="state-box">
          <h2>“{q}” için sonuç bulunamadı</h2>
          {category ? (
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
      {status === 'ready' && data.content.length > 0 && (
        <>
          <ProductGrid products={data.content} />
          <Pagination page={page} totalPages={data.totalPages} onChange={goToPage} />
        </>
      )}
    </section>
  )
}
