import { Link } from 'react-router'
import { useCategories } from '../catalog/useCategories'
import { useProducts } from '../catalog/useProducts'
import { ErrorState } from '../components/ErrorState'
import { Plate } from '../components/Plate'
import { ProductGrid, ProductGridSkeleton } from '../components/ProductGrid'

const NEWEST_COUNT = 8

export function HomePage() {
  return (
    <>
      <CategoryDirectory />
      <NewestProducts />
    </>
  )
}

function CategoryDirectory() {
  const { status, tree, error, reload } = useCategories()

  return (
    <section className="directory" aria-labelledby="directory-title">
      <h1 id="directory-title" className="section-title">
        Kategoriler
      </h1>
      {status === 'error' && <ErrorState message={error} onRetry={reload} />}
      {status === 'loading' && <div className="directory-grid skeleton-board" aria-hidden="true" />}
      {status === 'ready' && (
        <ul className="directory-grid">
          {tree.map((category) => (
            <li key={category.id} className="directory-sign">
              <Plate to={`/kategori/${category.slug}`} size="lg">
                {category.name}
              </Plate>
              {category.children.length > 0 && (
                <ul className="directory-streets">
                  {category.children.map((child) => (
                    <li key={child.id}>
                      <Link to={`/kategori/${child.slug}`}>{child.name}</Link>
                    </li>
                  ))}
                </ul>
              )}
            </li>
          ))}
        </ul>
      )}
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
