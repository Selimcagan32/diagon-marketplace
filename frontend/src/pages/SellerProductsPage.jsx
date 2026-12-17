import { Link } from 'react-router'
import { useResource } from '../api/useResource'
import { useCategories } from '../catalog/useCategories'
import { ErrorState } from '../components/ErrorState'
import { ImageSlot } from '../components/ImageSlot'
import { formatPrice } from '../utils/format'
import { useDocumentTitle } from '../utils/useDocumentTitle'

// Satıcının bütün ürünleri (satışta olmayanlar dahil).
export function SellerProductsPage() {
  useDocumentTitle('Ürünler · Satıcı paneli')
  const { status, data: products, error, retry } = useResource('/seller/products')
  const { byId } = useCategories()

  return (
    <section aria-labelledby="seller-products-title">
      <header className="listing-head">
        <div>
          <h1 id="seller-products-title" className="page-title">
            Ürünler
          </h1>
          <p className="listing-count" aria-live="polite">
            {status === 'ready' ? `${products.length} ürün` : ' '}
          </p>
        </div>
        <Link to="/satici/urunler/yeni" className="button button-primary">
          Yeni ürün
        </Link>
      </header>

      {status === 'loading' && <p className="notice">Yükleniyor…</p>}
      {status === 'error' && <ErrorState message={error} onRetry={retry} />}
      {status === 'ready' && products.length === 0 && (
        <div className="state-box">
          <h2>Henüz ürününüz yok</h2>
          <p>İlk ürününüzü ekleyin; stoğunu girdiğinizde mağazada satışa çıkar.</p>
        </div>
      )}
      {status === 'ready' && products.length > 0 && (
        <ul className="order-list">
          {products.map((product) => {
            const prices = product.variants.map((v) => Number(v.price))
            return (
              <li key={product.id}>
                <Link to={`/satici/urunler/${product.id}`} className="seller-product-row">
                  <ImageSlot src={product.imageUrl} alt="" size="thumb" />
                  <span className="order-row-main">
                    <span className="order-row-number">{product.name}</span>
                    <span className="order-row-date">
                      {byId.get(product.categoryId)?.name ?? 'Kategori yok'} · {product.variants.length} varyant
                    </span>
                  </span>
                  <span className={product.active ? 'status-badge' : 'status-badge status-cancelled'}>
                    {product.active ? 'Satışta' : 'Satışta değil'}
                  </span>
                  <span className="order-row-total">{prices.length > 0 ? formatPrice(Math.min(...prices)) : '-'}</span>
                </Link>
              </li>
            )
          })}
        </ul>
      )}
    </section>
  )
}
