// Kart numarasının ilk hanelerinden kart tipi bulunur (IIN aralıkları).
export function cardBrand(digits) {
  if (/^4/.test(digits)) return 'Visa'
  if (/^(5[1-5]|2(2[2-9]|[3-6]\d|7[01]|720))/.test(digits)) return 'Mastercard'
  if (/^9792/.test(digits)) return 'Troy'
  return null
}

// Alanlar tarayıcıda denetlenir. Sağlayıcıya yalnızca kart numarası gider; ad, son kullanma ve CVC
// bu demoda sunucuya gönderilmez ve hiçbir yerde saklanmaz.
export function validateCard(card, now = new Date()) {
  const errors = {}
  if (card.name.trim().length < 3) errors.name = 'Kart üzerindeki adı yazın.'
  if (card.number.length !== 16) errors.number = 'Kart numarası 16 haneli olmalı.'

  const [, mm, yy] = card.expiry.match(/^(\d{2})\/(\d{2})$/) ?? []
  const month = Number(mm)
  if (!mm || month < 1 || month > 12) {
    errors.expiry = 'AA/YY biçiminde yazın.'
  } else {
    // Kart, yazan ayın son gününe kadar geçerlidir.
    const end = new Date(2000 + Number(yy), month, 1)
    if (end <= now) errors.expiry = 'Kartın süresi dolmuş.'
  }

  if (!/^\d{3}$/.test(card.cvc)) errors.cvc = 'CVC 3 haneli olmalı.'
  return errors
}
