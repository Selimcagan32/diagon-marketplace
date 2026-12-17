// Mağaza adının baş harfleri, harf rozeti için: "Samsung Türkiye" → "ST", "Koçtaş" → "K"; en fazla iki harf.
export function storeInitials(name) {
  return name
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((word) => word[0].toLocaleUpperCase('tr-TR'))
    .join('')
}
