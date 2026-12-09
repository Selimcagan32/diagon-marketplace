import { ImageIcon } from './Icons'

// Ürün görseli için sabit oranlı alan; görsel yoksa boş hali gösterilir.
export function ImageSlot({ src, alt, label, size = 'card' }) {
  return (
    <div className={`image-slot image-slot-${size}`}>
      {src ? (
        <img src={src} alt={alt} loading="lazy" />
      ) : (
        <div className="image-slot-empty">
          <ImageIcon />
          {label && <span>{label}</span>}
        </div>
      )}
    </div>
  )
}
