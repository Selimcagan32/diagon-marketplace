// Adresteki fiyat süzgecini okur: virgül de kabul edilir.
// Geçerli, negatif olmayan sayı değilse süzgeç uygulanmaz.
export function parsePrice(value) {
  const text = String(value ?? '').trim().replace(',', '.')
  if (text === '') return null
  const number = Number(text)
  return Number.isFinite(number) && number >= 0 ? text : null
}
