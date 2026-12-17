import { useState } from 'react'
import { storeInitials } from '../utils/store'

// Mağazanın rozeti: logo varsa logo, yoksa ya da yüklenemezse mağaza adının baş harfleri.
// Ad hemen yanında yazdığı için ekran okuyuculara okunmaz.
export function StoreMark({ name, logoUrl, small = false }) {
  // Yüklenemeyen adres saklanır; adres değişince yeni logo yeniden denenir.
  const [failedUrl, setFailedUrl] = useState(null)
  const showLogo = logoUrl && logoUrl !== failedUrl
  const className = `store-mark${small ? ' store-mark-sm' : ''}${showLogo ? ' store-mark-logo' : ''}`
  return (
    <span className={className} aria-hidden="true">
      {showLogo ? <img src={logoUrl} alt="" onError={() => setFailedUrl(logoUrl)} /> : storeInitials(name)}
    </span>
  )
}
