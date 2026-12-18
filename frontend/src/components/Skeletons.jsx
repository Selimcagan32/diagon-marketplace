// Yüklenirken sayfanın kabaca şeklini gösteren gri bloklar. Düz "Yükleniyor…" yazısı yerine kullanılır:
// içerik gelince sayfa zıplamaz. Ekran okuyucuya bloklar değil tek bir "Yükleniyor" okunur.

function Loading({ children }) {
  return (
    <div className="loading-skeleton" role="status">
      <span className="visually-hidden">Yükleniyor</span>
      <div aria-hidden="true">{children}</div>
    </div>
  )
}

// Tablo sayfaları (yönetim ve satıcı listeleri): başlık satırı ve birkaç satır.
export function TableSkeleton({ rows = 5, columns = 4 }) {
  const cells = Array.from({ length: columns }, (_, i) => i)
  return (
    <Loading>
      <div className="table-skeleton" style={{ '--columns': columns }}>
        {Array.from({ length: rows + 1 }, (_, row) => (
          <div key={row} className={row === 0 ? 'table-skeleton-row is-head' : 'table-skeleton-row'}>
            {cells.map((cell) => (
              <span key={cell} className="skeleton skeleton-line" />
            ))}
          </div>
        ))}
      </div>
    </Loading>
  )
}

// Form ve ayrıntı sayfaları (ödeme, sipariş, hesap): başlıklı panel kutuları.
export function PanelSkeleton({ panels = 2, lines = 3 }) {
  return (
    <Loading>
      <div className="panel-skeleton">
        {Array.from({ length: panels }, (_, panel) => (
          <div key={panel} className="checkout-panel">
            <span className="skeleton skeleton-line panel-skeleton-title" />
            {Array.from({ length: lines }, (_, line) => (
              <span key={line} className="skeleton skeleton-line" />
            ))}
          </div>
        ))}
      </div>
    </Loading>
  )
}
