import { Link } from 'react-router'
import { ImageSlot } from './ImageSlot'
import { formatPhone, formatPrice } from '../utils/format'

// Sipariş ya da sepet kalemlerinin salt okunur listesi (ödeme adımlarında).
// linked: ürün adı ürün sayfasına bağlanır (sipariş detayında); ödeme adımlarında kullanıcı akıştan çıkmasın diye bağlanmaz.
export function OrderLines({ items, linked = false }) {
  return (
    <ul className="order-lines">
      {items.map((item) => (
        <li key={item.variantId} className="order-line">
          <ImageSlot src={item.imageUrl} alt="" size="thumb" />
          <div className="order-line-info">
            {linked ? (
              <Link to={`/urun/${item.productId}`} className="order-line-name">
                {item.productName}
              </Link>
            ) : (
              <span className="order-line-name">{item.productName}</span>
            )}
            <span className="order-line-meta">
              {item.variantName} · {item.quantity} × {formatPrice(item.unitPrice)}
            </span>
          </div>
          <span className="order-line-total">{formatPrice(item.lineTotal)}</span>
        </li>
      ))}
    </ul>
  )
}

// Teslimat adresi; sipariş adresi de kayıtlı adres de aynı alanları taşır.
export function AddressText({ address }) {
  return (
    <address className="address-text">
      <strong>{address.recipientName}</strong>
      <span>{address.addressLine}</span>
      <span>
        {address.district} / {address.city}
        {address.postalCode ? ` ${address.postalCode}` : ''}
      </span>
      <span>{formatPhone(address.phone)}</span>
    </address>
  )
}
