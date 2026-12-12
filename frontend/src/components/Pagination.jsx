import { ChevronLeft, ChevronRight } from './Icons'

// Önceki / sonraki sayfa düğmeleri. page 0'dan başlar; ekranda 1'den başlayarak gösterilir.
export function Pagination({ page, totalPages, onChange }) {
  if (totalPages <= 1) return null

  return (
    <nav className="pagination" aria-label="Sayfalar">
      <button
        type="button"
        className="button button-secondary"
        disabled={page === 0}
        onClick={() => onChange(page - 1)}
      >
        <ChevronLeft /> Önceki
      </button>
      <span className="pagination-status">
        Sayfa {page + 1} / {totalPages}
      </span>
      <button
        type="button"
        className="button button-secondary"
        disabled={page + 1 >= totalPages}
        onClick={() => onChange(page + 1)}
      >
        Sonraki <ChevronRight />
      </button>
    </nav>
  )
}
