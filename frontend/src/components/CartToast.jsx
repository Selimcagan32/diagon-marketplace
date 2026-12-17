import { useEffect } from 'react'
import { Link } from 'react-router'
import { formatPrice } from '../utils/format'
import { CheckCircleIcon, CloseIcon } from './Icons'
import { ImageSlot } from './ImageSlot'

const VISIBLE_MS = 6000

// Sepete eklenen ürünü görseliyle gösteren bildirim; birkaç saniye sonra kendiliğinden kapanır.
// Ekran okuyucu "status" bölgesinden duyurur; odak sayfada kalır, alışveriş kesilmez.
export function CartToast({ item, onClose }) {
  useEffect(() => {
    const timer = setTimeout(onClose, VISIBLE_MS)
    return () => clearTimeout(timer)
  }, [item, onClose])

  return (
    <div className="cart-toast" role="status">
      <p className="cart-toast-title">
        <CheckCircleIcon />
        Sepete eklendi
      </p>
      <button type="button" className="cart-toast-close" aria-label="Bildirimi kapat" onClick={onClose}>
        <CloseIcon />
      </button>
      <div className="cart-toast-item">
        <ImageSlot src={item.imageUrl} alt="" size="thumb" />
        <div>
          <p className="cart-toast-name">{item.name}</p>
          <p className="cart-toast-meta">
            {item.variantName} · {item.quantity} adet · {formatPrice(item.price * item.quantity)}
          </p>
        </div>
      </div>
      <Link to="/sepet" className="button button-primary cart-toast-go">
        Sepete git
      </Link>
    </div>
  )
}
