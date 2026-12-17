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
  aski: 'Askı',
  ayar: 'Ayar',
  aydinlatma: 'Aydınlatma',
  baglanti: 'Bağlantı',
  basMalzemesi: 'Başlık malzemesi',
  basSayisi: 'Baş sayısı',
  batarya: 'Batarya',
  beden: 'Beden',
  bel: 'Bel',
  bellek: 'Bellek',
  bilek: 'Bilek',
  cap: 'Çap',
  cinsiyet: 'Cinsiyet',
  depolama: 'Depolama',
  desen: 'Desen',
  dikis: 'Dikiş',
  dil: 'Dil',
  direnc: 'Direnç',
  dpi: 'DPI',
  duy: 'Duy',
  egim: 'Eğim',
  ekran: 'Ekran (inç)',
  ekranKarti: 'Ekran kartı',
  ekranTipi: 'Ekran tipi',
  esneklik: 'Esneklik',
  garanti: 'Garanti',
  genislik: 'Genişlik',
  guc: 'Güç',
  hacim: 'Hacim',
  hafiza: 'Hafıza',
  icerik: 'Kutu içeriği',
  isik: 'Işık',
  isikModu: 'Işık modu',
  islemci: 'İşlemci',
  isletimSistemi: 'İşletim sistemi',
  kalem: 'Kalem',
  kalinlik: 'Kalınlık',
  kalip: 'Kalıp',
  kapak: 'Kapak',
  kapakli: 'Kapaklı',
  katlanabilir: 'Katlanabilir',
  katman: 'Katman',
  kesim: 'Kesim',
  kisi: 'Kişi',
  kitapSayisi: 'Kitap sayısı',
  kol: 'Kol',
  konforSicakligi: 'Konfor sıcaklığı',
  kontrol: 'Kontrol',
  kullanimAlani: 'Kullanım alanı',
  kumas: 'Kumaş',
  maksimumHiz: 'Maksimum hız',
  malzeme: 'Malzeme',
  marka: 'Marka',
  model: 'Model',
  montaj: 'Montaj',
  motor: 'Motor',
  numara: 'Numara',
  ocakUyumu: 'Ocak uyumu',
  paca: 'Paça',
  parca: 'Parça',
  ram: 'RAM',
  renk: 'Renk',
  sayfa: 'Sayfa',
  sensor: 'Sensör',
  seri: 'Seri',
  taban: 'Taban',
  tasimaKapasitesi: 'Taşıma kapasitesi',
  tasinabilir: 'Taşınabilir',
  tur: 'Tür',
  ustMalzeme: 'Üst malzeme',
  uzunluk: 'Uzunluk',
  yaka: 'Yaka',
  yakit: 'Yakıt',
  uc: 'Uç',
  tutus: 'Tutuş',
  kaplama: 'Kaplama',
  rende: 'Rende',
  boy: 'Boy',
  edebiyat: 'Edebiyat',
  yalitim: 'Yalıtım',
  yayinevi: 'Yayınevi',
  yazar: 'Yazar',
  yenilemeHizi: 'Yenileme hızı',
  yikama: 'Yıkama',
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

const numberFormatter = new Intl.NumberFormat('tr-TR', { maximumFractionDigits: 2 })

export function formatAttributeValue(value) {
  if (Array.isArray(value)) return value.map(formatAttributeValue).join(', ')
  if (typeof value === 'boolean') return value ? 'Var' : 'Yok'
  // Sayılar Türkçe yazılır: 6.9 → 6,9; 1200 → 1.200
  if (typeof value === 'number') return numberFormatter.format(value)
  return String(value)
}
