import { ATTRIBUTE_LABELS, formatAttributeName, formatAttributeValue } from './format'

// Başlıkta ve süzgeçlerde kullanılan özellikler formda ayrı alan olarak sorulur; kitapta marka yerine yazar ve yayınevi.
const MAIN_KEYS = ['marka', 'yazar', 'yayinevi']

// Ürünün özellikleri forma çevrilir: ana alanlar ayrı, kalanlar anahtar-değer satırı olarak.
export function attributesToForm(attributes = {}) {
  const text = (key) => (attributes[key] == null ? '' : formatAttributeValue(attributes[key]))
  return {
    marka: text('marka'),
    yazar: text('yazar'),
    yayinevi: text('yayinevi'),
    rows: Object.keys(attributes)
      .filter((key) => !MAIN_KEYS.includes(key))
      .map((key) => ({ key, value: text(key) })),
  }
}

// Form, backend'e gidecek özelliklere çevrilir. Boş satırlar atlanır; değişmeyen değer eski tipiyle
// (sayı, var/yok, liste) korunur, değişen değer metin olarak kaydedilir.
export function formToAttributes(form, isBook, original = {}) {
  const result = {}
  const put = (key, text) => {
    const value = text.trim()
    if (!key || !value) return
    const unchanged = original[key] != null && formatAttributeValue(original[key]) === value
    result[key] = unchanged ? original[key] : value
  }
  form.rows.forEach((row) => put(row.key, row.value))
  if (isBook) {
    put('yazar', form.yazar)
    put('yayinevi', form.yayinevi)
  } else {
    put('marka', form.marka)
  }
  return result
}

// Bir satırda seçilebilecek özellikler: bilinen özellikler Türkçe adına göre sıralı; başka satırda
// seçilmiş olanlar çıkar. Listede olmayan eski bir anahtar seçiliyse o da gösterilir.
export function attributeKeyOptions(current, usedKeys) {
  const keys = Object.keys(ATTRIBUTE_LABELS).filter((key) => !MAIN_KEYS.includes(key) && !usedKeys.includes(key))
  if (current && !keys.includes(current)) keys.push(current)
  return keys
    .map((key) => ({ key, label: formatAttributeName(key) }))
    .sort((a, b) => a.label.localeCompare(b.label, 'tr'))
}
