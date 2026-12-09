import { Link } from 'react-router'
import { useCategories } from '../catalog/useCategories'
import { formatPrice } from '../utils/format'
import { ImageSlot } from './ImageSlot'

export function ProductCard({ product }) {
  const { byId } = useCategories()
  const category = byId.get(product.categoryId)

  return (
    <article className="product-card">
      <Link to={`/urun/${product.id}`} className="product-card-link">
        <ImageSlot src={product.imageUrl} alt="" />
        <div className="product-card-body">
          {category && <p className="product-card-category">{category.name}</p>}
          <h3 className="product-card-name">{product.name}</h3>
          <p className="product-card-price">{formatPrice(product.minPrice)}</p>
        </div>
      </Link>
    </article>
  )
}
