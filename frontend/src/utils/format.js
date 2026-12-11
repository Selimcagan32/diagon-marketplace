const priceFormatter = new Intl.NumberFormat('tr-TR', {
  style: 'currency',
  currency: 'TRY',
  minimumFractionDigits: 2,
})

export function formatPrice(value) {
  return priceFormatter.format(Number(value))
}

const timeFormatter = new Intl.DateTimeFormat('tr-TR', { hour: '2-digit', minute: '2-digit' })

// Saat ve dakika: "14:05".
export function formatTime(value) {
  return timeFormatter.format(new Date(value))
}

const dateTimeFormatter = new Intl.DateTimeFormat('tr-TR', { dateStyle: 'long', timeStyle: 'short' })

// Tarih ve saat: "11 Aralık 2026 14:05".
export function formatDateTime(value) {
  return dateTimeFormatter.format(new Date(value))
}

const ORDER_STATUS_LABELS = {
  CREATED: 'Ödeme bekleniyor',
  PAID: 'Ödendi',
  PREPARING: 'Hazırlanıyor',
  SHIPPED: 'Kargoda',
  DELIVERED: 'Teslim edildi',
  CANCELLED: 'İptal edildi',
}

export function formatOrderStatus(status) {
  return ORDER_STATUS_LABELS[status] ?? status
}

// Siparişin kısa numarası: kimliğin ilk 8 karakteri, büyük harfle.
export function formatOrderNumber(id) {
  return id.slice(0, 8).toUpperCase()
}

// Özellik anahtarları ASCII ve camelCase tutulur; bilinenler Türkçe etiketle gösterilir.
const ATTRIBUTE_LABELS = {
  adet: 'Adet',
  agirlik: 'Ağırlık',
  baglanti: 'Bağlantı',
  basSayisi: 'Baş sayısı',
  batarya: 'Batarya',
  beden: 'Beden',
  cap: 'Çap',
  depolama: 'Depolama',
  dil: 'Dil',
  direnc: 'Direnç',
  dpi: 'DPI',
  duy: 'Duy',
  ekran: 'Ekran (inç)',
  ekranKarti: 'Ekran kartı',
  guc: 'Güç',
  hacim: 'Hacim',
  hafiza: 'Hafıza',
  isik: 'Işık',
  islemci: 'İşlemci',
  isletimSistemi: 'İşletim sistemi',
  kalinlik: 'Kalınlık',
  kalip: 'Kalıp',
  kapak: 'Kapak',
  katlanabilir: 'Katlanabilir',
  katman: 'Katman',
  kisi: 'Kişi',
  kitapSayisi: 'Kitap sayısı',
  konforSicakligi: 'Konfor sıcaklığı',
  kumas: 'Kumaş',
  maksimumHiz: 'Maksimum hız',
  malzeme: 'Malzeme',
  marka: 'Marka',
  model: 'Model',
  montaj: 'Montaj',
  motor: 'Motor',
  numara: 'Numara',
  parca: 'Parça',
  ram: 'RAM',
  renk: 'Renk',
  sayfa: 'Sayfa',
  taban: 'Taban',
  tasimaKapasitesi: 'Taşıma kapasitesi',
  tur: 'Tür',
  uzunluk: 'Uzunluk',
  yakit: 'Yakıt',
  yayinevi: 'Yayınevi',
  yazar: 'Yazar',
  yukseklik: 'Yükseklik',
}

// Bilinmeyen anahtar okunur hale getirilir: "kumas_turu" / "kumasTuru" -> "Kumas turu".
export function formatAttributeName(key) {
  if (Object.hasOwn(ATTRIBUTE_LABELS, key)) return ATTRIBUTE_LABELS[key]
  const text = key
    .replaceAll('_', ' ')
    .replace(/([a-z])([A-Z])/g, '$1 $2')
    .toLocaleLowerCase('tr-TR')
  return text.charAt(0).toLocaleUpperCase('tr-TR') + text.slice(1)
}

export function formatAttributeValue(value) {
  if (Array.isArray(value)) return value.join(', ')
  if (typeof value === 'boolean') return value ? 'Var' : 'Yok'
  return String(value)
}
