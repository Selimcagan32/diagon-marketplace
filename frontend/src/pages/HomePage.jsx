import { useResource } from '../api/useResource'
import { useProducts } from '../catalog/useProducts'
import { CampaignCarousel } from '../components/CampaignCarousel'
import { ErrorState } from '../components/ErrorState'
import { ProductGrid, ProductGridSkeleton } from '../components/ProductGrid'
import { useDocumentTitle } from '../utils/useDocumentTitle'

const NEWEST_COUNT = 12

export function HomePage() {
  useDocumentTitle('')
  return (
    <>
      <h1 className="visually-hidden">Diagon pazar yeri</h1>
      <CampaignCarousel />
      <BestSellers />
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
