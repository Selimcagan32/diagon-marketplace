// Ana sayfadaki kampanya tabelaları, gösterilme sırasıyla.
// Tabela fiyatı değiştirmez ve indirim vaat etmez; sadece bir kategoriyi tanıtır ve oraya götürür.
// category: kategori slug'ı. Kategori bulunamazsa (silindiyse ya da adı değiştiyse) tabela gösterilmez.
// image: public/images/products altındaki bir ürün görseli.
export const CAMPAIGNS = [
  {
    category: 'kadin',
    eyebrow: 'Kadın',
    title: 'Gardırobun temel parçaları',
    text: 'Tişört, pantolon, kazak ve iç giyim tek yerde.',
    cta: 'Kadın ürünlerine git',
    image: '/images/products/kadin-v-yaka-tisort.webp',
  },
  {
    category: 'erkek',
    eyebrow: 'Erkek',
    title: 'Her güne rahat parçalar',
    text: 'Basic tişörtlerden kazaklara, farklı satıcılardan seçenekler.',
    cta: 'Erkek ürünlerine git',
    image: '/images/products/mavi-3lu-bol-kesim-tisort.webp',
  },
  {
    category: 'erkek-ayakkabi',
    eyebrow: 'Erkek ayakkabı',
    title: 'Sokaktan sahaya',
    text: 'New Balance ve Nike; günlük ve spor ayakkabılar.',
    cta: 'Erkek ayakkabılarına git',
    image: '/images/products/new-balance-530.webp',
  },
  {
    category: 'kamp',
    eyebrow: 'Kamp',
    title: 'Doğaya çıkmadan önce',
    text: 'Termos, kamp lambası, ocak ve katlanır sandalye.',
    cta: 'Kamp ürünlerine git',
    image: '/images/products/stanley-classic-termos.webp',
  },
  {
    category: 'telefon',
    eyebrow: 'Telefon',
    title: 'Yeni telefonunu karşılaştır',
    text: 'Farklı markaların modelleri ve varyantları yan yana.',
    cta: 'Telefonlara git',
    image: '/images/products/iphone-17-pro-max.webp',
  },
  {
    category: 'kitap',
    eyebrow: 'Kitap',
    title: 'Kış için okuma listesi',
    text: 'Türk klasiklerinden fantastik serilere.',
    cta: 'Kitaplara git',
    image: '/images/products/yuzuklerin-efendisi.webp',
  },
]
