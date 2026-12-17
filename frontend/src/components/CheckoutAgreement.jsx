import { useState } from 'react'
import { INFO_PAGES } from '../info/pages'
import { ConfirmDialog } from './ConfirmDialog'

// Siparişi onaylamadan önce ön bilgilendirme formu ve mesafeli satış sözleşmesi onaylanır.
// Metinler sayfadan çıkmadan açılır pencerede okunur; onay kutusu işaretlenmeden sipariş verilemez.
export function CheckoutAgreement({ checked, onChange, disabled }) {
  const [openPage, setOpenPage] = useState(null)
  const content = openPage ? INFO_PAGES[openPage] : null

  const textLink = (page, label) => (
    <button type="button" className="button-link agreement-link" onClick={() => setOpenPage(page)}>
      {label}
    </button>
  )

  return (
    <>
      <div className="agreement">
        <input
          id="agreement"
          type="checkbox"
          checked={checked}
          disabled={disabled}
          onChange={(e) => onChange(e.target.checked)}
        />
        <p>
          {textLink('on-bilgilendirme', 'Ön bilgilendirme formunu')} ve{' '}
          {textLink('mesafeli-satis', 'Mesafeli satış sözleşmesini')}{' '}
          <label htmlFor="agreement">okudum, onaylıyorum.</label>
        </p>
      </div>

      <ConfirmDialog open={content !== null} title={content?.title} onCancel={() => setOpenPage(null)} wide>
        {content && (
          <div className="agreement-text">
            {content.sections.map((section) => (
              <section key={section.heading}>
                <h3>{section.heading}</h3>
                {section.paragraphs.map((text) => (
                  <p key={text}>{text}</p>
                ))}
              </section>
            ))}
          </div>
        )}
      </ConfirmDialog>
    </>
  )
}
