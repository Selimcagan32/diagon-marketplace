import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api } from '../api/client'
import { useResource } from '../api/useResource'
import { ConfirmDialog } from '../components/ConfirmDialog'
import { ErrorState } from '../components/ErrorState'
import { ImageSlot } from '../components/ImageSlot'
import { Pagination } from '../components/Pagination'
import { TableSkeleton } from '../components/Skeletons'
import { formatPrice } from '../utils/format'
import { pageFromParams } from '../utils/page'
import { useDocumentTitle } from '../utils/useDocumentTitle'

const PAGE_SIZE = 20

const STATUSES = [
  { value: '', label: 'Hepsi', query: '' },
  { value: 'satista', label: 'Satışta', query: '&active=true' },
  { value: 'satista-degil', label: 'Satışta olmayan', query: '&active=false' },
]

// Bütün mağazaların ürünleri; ?q= ad araması, ?durum= satışta/satışta olmayan, ?sayfa= sayfa.
export function AdminProductsPage() {
  useDocumentTitle('Ürünler · Yönetim')
  const [params, setParams] = useSearchParams()
  const query = params.get('q') ?? ''
  const status = STATUSES.find((s) => s.value === params.get('durum')) ?? STATUSES[0]
  const page = pageFromParams(params)
  const { status: loadStatus, data, error, retry } = useResource(
    `/admin/products?page=${page}&size=${PAGE_SIZE}${status.query}${query ? `&q=${encodeURIComponent(query)}` : ''}`,
  )

  // Süzgeç değişince ilk sayfaya dönülür; boş değerler adrese yazılmaz.
  const update = (changes) => {
    const next = { q: query, durum: status.value, ...changes }
    setParams(Object.fromEntries(Object.entries(next).filter(([, value]) => value)))
  }

  const search = (e) => {
    e.preventDefault()
    update({ q: new FormData(e.currentTarget).get('q').trim(), sayfa: '' })
  }

  return (
    <section aria-labelledby="admin-products-title">
      <header className="listing-head">
        <div>
          <h1 id="admin-products-title" className="page-title">
            Ürünler
          </h1>
          <p className="listing-count" aria-live="polite">
            {loadStatus === 'ready' ? `${data.totalElements.toLocaleString('tr-TR')} ürün` : ' '}
          </p>
        </div>
        <label className="sort-control">
          <span>Durum</span>
          <select value={status.value} onChange={(e) => update({ durum: e.target.value, sayfa: '' })}>
            {STATUSES.map((s) => (
              <option key={s.value} value={s.value}>
                {s.label}
              </option>
            ))}
          </select>
        </label>
      </header>

      <form className="admin-search" role="search" onSubmit={search} key={query}>
        <label htmlFor="admin-product-search" className="visually-hidden">
          Ürün adı
        </label>
        <input id="admin-product-search" name="q" type="search" defaultValue={query} placeholder="Ürün adıyla ara" />
        <button type="submit" className="button button-secondary">
          Ara
        </button>
      </form>

      {loadStatus === 'loading' && <TableSkeleton rows={8} columns={5} />}
      {loadStatus === 'error' && <ErrorState message={error} onRetry={retry} />}
      {loadStatus === 'ready' && data.content.length === 0 && (
        <div className="state-box">
          <h2>Ürün bulunamadı</h2>
          <p>{query ? `"${query}" adında ürün yok.` : 'Bu durumda ürün yok.'}</p>
        </div>
      )}
      {loadStatus === 'ready' && data.content.length > 0 && (
        <>
          <div className="admin-table-wrap">
            <table className="admin-table">
              <thead>
                <tr>
                  <th scope="col">Ürün</th>
                  <th scope="col">Mağaza</th>
                  <th scope="col" className="numeric">
                    Fiyat
                  </th>
                  <th scope="col">Durum</th>
                  <th scope="col">
                    <span className="visually-hidden">İşlem</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((product) => (
                  <ProductRow key={product.id} product={product} />
                ))}
              </tbody>
            </table>
          </div>
          <Pagination
            page={page}
            totalPages={data.totalPages}
            onChange={(next) => {
              update({ sayfa: next === 0 ? '' : String(next + 1) })
              window.scrollTo({ top: 0 })
            }}
          />
        </>
      )}
    </section>
  )
}

// Tek ürün satırı; işlemin sonucu satırda tutulur, liste yeniden yüklenmez.
// Satışta olmayan ürünü ya yönetici kaldırmıştır (sadece yönetici açar) ya da satıcı kapatmıştır
// (satıcı istediğinde açar; yönetici isterse bunu da engeller).
function ProductRow({ product }) {
  const [{ active, blocked }, setState] = useState({ active: product.active, blocked: product.blockedByAdmin })
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const [confirming, setConfirming] = useState(false)

  const setActive = (next) => {
    setConfirming(false)
    setBusy(true)
    setError(null)
    api
      .put(`/admin/products/${product.id}/active`, { active: next })
      .then(() => setState({ active: next, blocked: !next }))
      .catch((err) => setError(err.message))
      .finally(() => setBusy(false))
  }

  return (
    <tr className={active ? undefined : 'is-inactive'}>
      <td>
        <span className="admin-product">
          <ImageSlot src={product.imageUrl} alt="" size="thumb" />
          {active ? (
            <Link to={`/urun/${product.id}`} className="admin-table-link">
              {product.name}
            </Link>
          ) : (
            <span>{product.name}</span>
          )}
        </span>
      </td>
      <td>{product.storeName ?? '—'}</td>
      <td className="numeric">{product.minPrice == null ? '—' : formatPrice(product.minPrice)}</td>
      <td>
        <span className={`admin-state ${active ? 'is-on' : 'is-off'}`}>
          {active ? 'Satışta' : blocked ? 'Kaldırıldı' : 'Satışta değil'}
        </span>
      </td>
      <td className="actions">
        <button
          type="button"
          className="button-link"
          onClick={() => (blocked ? setActive(true) : setConfirming(true))}
          disabled={busy}
        >
          {active ? 'Satıştan kaldır' : blocked ? 'Satışa aç' : 'Engelle'}
        </button>
        {error && (
          <span className="field-error" role="alert">
            {error}
          </span>
        )}
        <ConfirmDialog
          open={confirming}
          title={active ? 'Ürün satıştan kaldırılsın mı?' : 'Ürün engellensin mi?'}
          confirmLabel={active ? 'Satıştan kaldır' : 'Engelle'}
          danger
          onConfirm={() => setActive(false)}
          onCancel={() => setConfirming(false)}
        >
          <p>
            <strong>{product.name}</strong> mağazada ve aramada görünmez, sepete eklenemez. Satıcı yeniden satışa
            açamaz; istediğinde sen açabilirsin.
          </p>
        </ConfirmDialog>
      </td>
    </tr>
  )
}
