import { useEffect, useRef } from 'react'
import { CloseIcon } from './Icons'

// Liste sayfalarının filtre paneli. Geniş ekranda solda sabit sütundur.
// Dar ekranda (900px ve altı) gizlidir; "Filtrele" düğmesiyle alttan açılan panel olur.
// Açıkken Esc ve arka plana tıklama paneli kapatır, odak kapatma düğmesine gider.
export function FilterSheet({ open, onClose, resultCount, children }) {
  const closeRef = useRef(null)
  // Sayfa her çizimde yeni bir onClose verebilir; etki yalnızca panel açılıp kapanınca çalışsın.
  const onCloseRef = useRef(onClose)
  useEffect(() => {
    onCloseRef.current = onClose
  })

  useEffect(() => {
    if (!open) return
    closeRef.current?.focus()
    const onKey = (e) => e.key === 'Escape' && onCloseRef.current()
    document.addEventListener('keydown', onKey)
    // Panel açıkken arkadaki sayfa kaymaz.
    document.body.classList.add('sheet-open')
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.classList.remove('sheet-open')
    }
  }, [open])

  return (
    <>
      {open && <div className="sheet-backdrop" onClick={onClose} aria-hidden="true" />}
      <aside id="listing-filters" className={open ? 'listing-side is-open' : 'listing-side'} aria-label="Filtreler">
        <div className="sheet-head">
          <h2>Filtrele</h2>
          <button ref={closeRef} type="button" className="sheet-close" onClick={onClose} aria-label="Filtreleri kapat">
            <CloseIcon />
          </button>
        </div>
        {children}
        <div className="sheet-foot">
          <button type="button" className="button button-primary" onClick={onClose}>
            {resultCount == null ? 'Sonuçları göster' : `${resultCount} ürünü göster`}
          </button>
        </div>
      </aside>
    </>
  )
}

// Dar ekranda sıralamanın yanında duran "Filtrele" düğmesi; seçili filtre sayısını gösterir.
export function FilterButton({ activeCount, open, onClick }) {
  return (
    <button
      type="button"
      className="button button-secondary filter-button"
      aria-expanded={open}
      aria-controls="listing-filters"
      onClick={onClick}
    >
      Filtrele
      {activeCount > 0 && <span className="filter-button-count">{activeCount}</span>}
    </button>
  )
}
