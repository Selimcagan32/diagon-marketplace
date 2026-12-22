import { useState } from 'react'
import { Link } from 'react-router'
import { useResource } from '../api/useResource'
import { useCategories } from '../catalog/useCategories'
import { ErrorState } from '../components/ErrorState'
import { ImageSlot } from '../components/ImageSlot'
import { TableSkeleton } from '../components/Skeletons'
import { formatPrice } from '../utils/format'
import { useDocumentTitle } from '../utils/useDocumentTitle'

// Ürün sayfasındaki "Son n ürün" sınırıyla aynı.
const LOW_STOCK_LIMIT = 5

const normalize = (text) => text.toLocaleLowerCase('tr-TR')

// Ad ya da varyantlardan birinin stok kodu aranan metni içeriyorsa ürün listede kalır.
function matches(product, query) {
  if (!query) return true
  return normalize(product.name).includes(query) || product.skus.some((sku) => normalize(sku).includes(query))
}

function priceRange(product) {
  if (product.minPrice == null) return '—'
  if (Number(product.minPrice) === Number(product.maxPrice)) return formatPrice(product.minPrice)
  return `${formatPrice(product.minPrice)} – ${formatPrice(product.maxPrice)}`
}

// Satıcının bütün ürünleri (satışta olmayanlar dahil); arama sayfada yapılır, liste tek seferde gelir.
export function SellerProductsPage() {
  useDocumentTitle('Ürünler · Satıcı paneli')
  const { status, data: products, error, retry } = useResource('/seller/products')
  const [query, setQuery] = useState('')
  const search = normalize(query.trim())
  const shown = status === 'ready' ? products.filter((product) => matches(product, search)) : []

  return (
    <section aria-labelledby="seller-products-title">
      <header className="listing-head">
        <div>
          <h1 id="seller-products-title" className="page-title">
            Ürünler
          </h1>
          <p className="listing-count" aria-live="polite">
            {status !== 'ready' ? ' ' : search ? `${shown.length} / ${products.length} ürün` : `${products.length} ürün`}
          </p>
        </div>
        <Link to="/satici/urunler/yeni" className="button button-primary">
          Yeni ürün
        </Link>
      </header>

      {status === 'ready' && products.length > 0 && (
        <div className="admin-search" role="search">
          <label htmlFor="seller-product-search" className="visually-hidden">
            Ürün adı ya da stok kodu
          </label>
          <input
            id="seller-product-search"
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Ürün adı ya da stok koduyla ara"
          />
        </div>
      )}

      {status === 'loading' && <TableSkeleton rows={6} columns={4} />}
      {status === 'error' && <ErrorState message={error} onRetry={retry} />}
      {status === 'ready' && products.length === 0 && (
        <div className="state-box">
          <h2>Henüz ürününüz yok</h2>
          <p>İlk ürününüzü ekleyin; stoğunu girdiğinizde mağazada satışa çıkar.</p>
        </div>
      )}
      {status === 'ready' && products.length > 0 && shown.length === 0 && (
        <div className="state-box">
          <h2>Ürün bulunamadı</h2>
          <p>"{query.trim()}" adında ya da stok kodunda ürün yok.</p>
        </div>
      )}
      {shown.length > 0 && (
        <div className="admin-table-wrap">
          <table className="admin-table seller-products-table">
            <thead>
              <tr>
                <th scope="col">Ürün</th>
                <th scope="col" className="numeric">
                  Fiyat
                </th>
                <th scope="col" className="numeric">
                  Stok
                </th>
                <th scope="col">Durum</th>
              </tr>
            </thead>
            <tbody>
              {shown.map((product) => (
                <ProductRow key={product.id} product={product} />
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}

function ProductRow({ product }) {
  const { byId } = useCategories()
  const category = byId.get(product.categoryId)?.name ?? 'Kategori yok'
  const stockClass = product.available === 0 ? 'is-out' : product.available <= LOW_STOCK_LIMIT ? 'is-low' : ''

  return (
    <tr className={product.active ? undefined : 'is-inactive'}>
      <td>
        <span className="admin-product">
          <ImageSlot src={product.imageUrl} alt="" size="thumb" />
          <span>
            <Link to={`/satici/urunler/${product.id}`} className="admin-table-link">
              {product.name}
            </Link>
            <span className="admin-table-sub">
              {category} · {product.variantCount} varyant
            </span>
          </span>
        </span>
      </td>
      <td className="numeric">{priceRange(product)}</td>
      <td className="numeric">
        <span className={`stock-count ${stockClass}`}>{product.available === 0 ? 'Tükendi' : product.available}</span>
        {product.soldOutVariants > 0 && product.available > 0 && (
          <span className="admin-table-sub">{product.soldOutVariants} varyant tükendi</span>
        )}
      </td>
      <td>
        <span className={`admin-state ${product.active ? 'is-on' : 'is-off'}`}>
          {product.active ? 'Satışta' : product.blockedByAdmin ? 'Kaldırıldı' : 'Satışta değil'}
        </span>
      </td>
    </tr>
  )
}
