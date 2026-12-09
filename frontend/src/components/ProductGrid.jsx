import { ProductCard } from './ProductCard'

export function ProductGrid({ products }) {
  return (
    <ul className="product-grid">
      {products.map((product) => (
        <li key={product.id}>
          <ProductCard product={product} />
        </li>
      ))}
    </ul>
  )
}

export function ProductGridSkeleton({ count = 8 }) {
  return (
    <ul className="product-grid" aria-hidden="true">
      {Array.from({ length: count }, (_, i) => (
        <li key={i}>
          <div className="product-card product-card-skeleton">
            <div className="image-slot image-slot-card skeleton" />
            <div className="product-card-body">
              <span className="skeleton skeleton-line short" />
              <span className="skeleton skeleton-line" />
              <span className="skeleton skeleton-line price" />
            </div>
          </div>
        </li>
      ))}
    </ul>
  )
}
