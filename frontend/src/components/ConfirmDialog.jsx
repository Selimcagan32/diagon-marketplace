import { useEffect, useId, useRef } from 'react'

// Kısa onay penceresi. onConfirm verilmezse yalnızca bilgi verir ve tek "Tamam" düğmesi gösterir.
// wide: uzun metinler için geniş pencere.
// Tarayıcının kendi <dialog> öğesiyle açılır: arkadaki sayfa tıklanamaz,
// odak pencerenin içinde kalır, Esc ile kapanır. İlk odak "Vazgeç"tedir; yanlışlıkla Enter işi onaylamaz.
export function ConfirmDialog({ open, title, children, confirmLabel, danger = false, wide = false, onConfirm, onCancel }) {
  const ref = useRef(null)
  const titleId = useId()

  useEffect(() => {
    const dialog = ref.current
    if (open && !dialog.open) dialog.showModal()
    if (!open && dialog.open) dialog.close()
  }, [open])

  return (
    <dialog
      ref={ref}
      className={wide ? 'confirm-dialog confirm-dialog-wide' : 'confirm-dialog'}
      aria-labelledby={titleId}
      onCancel={(e) => {
        e.preventDefault()
        onCancel()
      }}
      onClick={(e) => e.target === ref.current && onCancel()}
    >
      <h2 id={titleId}>{title}</h2>
      <div className="confirm-dialog-body">{children}</div>
      <div className="confirm-dialog-actions">
        <button type="button" className="button button-secondary" onClick={onCancel} autoFocus>
          {onConfirm ? 'Vazgeç' : 'Tamam'}
        </button>
        {onConfirm && (
          <button type="button" className={`button ${danger ? 'button-danger' : 'button-primary'}`} onClick={onConfirm}>
            {confirmLabel}
          </button>
        )}
      </div>
    </dialog>
  )
}
