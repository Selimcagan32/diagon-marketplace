import { useProducts } from '../catalog/useProducts'
import { CampaignCarousel } from '../components/CampaignCarousel'
import { ErrorState } from '../components/ErrorState'
import { ProductGrid, ProductGridSkeleton } from '../components/ProductGrid'

const NEWEST_COUNT = 8

export function HomePage() {
  return (
    <>
      <h1 className="visually-hidden">Diagon pazar yeri</h1>
      <CampaignCarousel />
      <NewestProducts />
    </>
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
