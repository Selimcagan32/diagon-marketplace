const priceFormatter = new Intl.NumberFormat('tr-TR', {
  style: 'currency',
  currency: 'TRY',
  minimumFractionDigits: 2,
})

export function formatPrice(value) {
  return priceFormatter.format(Number(value))
}

// "kumas_turu" -> "Kumaş türü" gibi tam çeviri yapılamaz; anahtar okunur hale getirilir.
export function formatAttributeName(key) {
  const text = key.replaceAll('_', ' ')
  return text.charAt(0).toLocaleUpperCase('tr-TR') + text.slice(1)
}

export function formatAttributeValue(value) {
  if (Array.isArray(value)) return value.join(', ')
  if (typeof value === 'boolean') return value ? 'Var' : 'Yok'
  return String(value)
}
