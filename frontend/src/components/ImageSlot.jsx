import { ImageIcon } from './Icons'

// Ürün görseli için sabit oranlı alan; görsel yoksa boş hali gösterilir.
// Ürün sayfasının ana görseli (detail) ekranın ilk bakışta görülen parçasıdır: hemen ve öncelikli yüklenir;
// listelerdeki görseller ekrana yaklaşınca yüklenir.
export function ImageSlot({ src, alt, label, size = 'card' }) {
  const main = size === 'detail'
  return (
    <div className={`image-slot image-slot-${size}`}>
      {src ? (
        <img src={src} alt={alt} loading={main ? 'eager' : 'lazy'} fetchPriority={main ? 'high' : undefined} />
      ) : (
        <div className="image-slot-empty">
          <ImageIcon />
          {label && <span>{label}</span>}
        </div>
      )}
    </div>
  )
}
