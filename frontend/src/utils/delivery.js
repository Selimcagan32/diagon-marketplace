// Tahmini teslimat aralığı: bugünden itibaren 2 ve 3 iş günü sonrası (hafta sonu sayılmaz).
export function deliveryRange(from = new Date()) {
  return [addBusinessDays(from, 2), addBusinessDays(from, 3)]
}

function addBusinessDays(date, days) {
  const result = new Date(date)
  let left = days
  while (left > 0) {
    result.setDate(result.getDate() + 1)
    const day = result.getDay()
    if (day !== 0 && day !== 6) left -= 1
  }
  return result
}

// "19–20 Aralık"; ay değişiyorsa "31 Aralık – 2 Ocak".
export function formatDeliveryRange([start, end]) {
  const dayMonth = new Intl.DateTimeFormat('tr-TR', { day: 'numeric', month: 'long' })
  if (start.getMonth() === end.getMonth()) {
    return `${start.getDate()}–${dayMonth.format(end)}`
  }
  return `${dayMonth.format(start)} – ${dayMonth.format(end)}`
}
