import { useEffect } from 'react'
import { api } from '../api/client'

const CHECK_INTERVAL_MS = 5_000

// Siparişin ödemesi başladı ama sonucu henüz belli değil (order.paymentInProgress). Bu sürede sipariş
// yeniden ödenemez ve iptal edilemez. Sipariş düzenli sorulur; sonuç gelince onSettled çağrılır.
export function PendingPayment({ orderId, onSettled, heading: Heading = 'h1' }) {
  useEffect(() => {
    let active = true
    let timer
    const check = async () => {
      let settled = false
      try {
        settled = !(await api.get(`/orders/${orderId}`)).paymentInProgress
      } catch (err) {
        // Geçici hatada (ağ, 5xx) beklemeye devam edilir; 4xx'te sayfa kendini yenileyip hatayı gösterir.
        settled = Boolean(err.status && err.status < 500)
      }
      if (!active) return
      if (settled) onSettled()
      else timer = setTimeout(check, CHECK_INTERVAL_MS)
    }
    timer = setTimeout(check, CHECK_INTERVAL_MS)
    return () => {
      active = false
      clearTimeout(timer)
    }
  }, [orderId, onSettled])

  return (
    <div className="state-box" role="status">
      <Heading>Ödemenizin sonucu bekleniyor</Heading>
      <p>
        Ödemeniz başladı, bankadan kesin sonuç henüz gelmedi. Yeniden ödeme yapmayın; sonuç gelince bu sayfa
        kendiliğinden güncellenir.
      </p>
    </div>
  )
}
