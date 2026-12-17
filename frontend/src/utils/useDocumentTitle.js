import { useEffect } from 'react'

const HOME_TITLE = 'Diagon | Çok satıcılı pazar yeri'

// Tarayıcı sekmesinin başlığı: "<sayfa> | Diagon". Boş başlık ana sayfa başlığını verir.
// Başlık henüz belli değilse (veri yükleniyorsa) undefined verilir ve sekme başlığına dokunulmaz.
export function useDocumentTitle(title) {
  useEffect(() => {
    if (title === undefined) return
    document.title = title ? `${title} | Diagon` : HOME_TITLE
  }, [title])
}
