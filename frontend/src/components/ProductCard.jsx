import { Link } from 'react-router'
import { useCategories } from '../catalog/useCategories'
import { formatPrice } from '../utils/format'
import { ImageSlot } from './ImageSlot'

// Ad markayla başlıyorsa marka kalın yazılır ve addan çıkarılır: "Samsung Galaxy S25" → **Samsung** Galaxy S25.
function splitBrand(name, brand) {
  if (!brand) {
    return { brand: null, rest: name }
  }
  const starts = name.toLocaleLowerCase('tr-TR').startsWith(`${brand.toLocaleLowerCase('tr-TR')} `)
  return { brand, rest: starts ? name.slice(brand.length + 1) : name }
}

export function ProductCard({ product }) {
  const { byId } = useCategories()
  const category = byId.get(product.categoryId)
  // Kitapta kategori yerine yazar gösterilir; liste yanıtında yazar yoksa kategoriye dönülür.
  const label = product.author ?? category?.name
  const { brand, rest } = splitBrand(product.name, product.brand)

  return (
    <article className="product-card">
      <Link to={`/urun/${product.id}`} className="product-card-link">
        <ImageSlot src={product.imageUrl} alt="" />
        <div className="product-card-body">
          {label && <p className="product-card-category">{label}</p>}
          <h3 className="product-card-name">
            {brand && <strong className="product-card-brand">{brand}</strong>} {rest}
          </h3>
          {product.storeName && <p className="product-card-store">Satıcı: {product.storeName}</p>}
          <div className="product-card-foot">
            <p className="product-card-price">{formatPrice(product.minPrice)}</p>
            {/* Sitede bütün siparişlerde kargo ücretsiz; rozet her kartta görünür. */}
            <span className="product-card-badge">Kargo bedava</span>
          </div>
        </div>
      </Link>
    </article>
  )
}
