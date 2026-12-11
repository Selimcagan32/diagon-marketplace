import { formatOrderStatus } from '../utils/format'

// Sipariş ya da alt sipariş durumunu küçük bir etiketle gösterir.
export function OrderStatusBadge({ status }) {
  return <span className={`status-badge status-${status.toLowerCase()}`}>{formatOrderStatus(status)}</span>
}
