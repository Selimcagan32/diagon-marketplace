// Alt bilgideki bağlantıların açtığı bilgi sayfaları. Metinler sitenin gerçekte yaptığını anlatır;
// Diagon bir portföy projesi olduğu için gerçek satış, ödeme ve kargo yoktur ve bu her sayfada söylenir.
export const INFO_PAGES = {
  hakkimizda: {
    title: 'Hakkımızda',
    intro: 'Diagon, birçok mağazanın ürünlerini tek sepette toplayan bir pazar yeridir.',
    sections: [
      {
        heading: 'Nasıl çalışır?',
        paragraphs: [
          'Markalar ve mağazalar ürünlerini Diagon’da listeler. Siz farklı mağazalardan ürünleri aynı sepete ekleyip tek seferde ödersiniz; siparişiniz her mağazaya ayrı bir alt sipariş olarak iletilir ve her mağaza kendi kargosunu hazırlar.',
          'Mağazaların bir kısmı markaların kendi resmî mağazasıdır. Ürün sayfasındaki satıcı kutusundan mağazanın sayfasına geçip bütün ürünlerini görebilirsiniz.',
        ],
      },
      {
        heading: 'Bu site hakkında',
        paragraphs: [
          'Diagon bir yazılım portföy projesidir. Mağaza adları ve ürünler gerçek markalardan örnek alınmıştır, ancak satış yapılmaz, ödemeler test kartlarıyla çalışan bir simülatörden geçer ve kargo gönderilmez.',
        ],
      },
    ],
  },
  iletisim: {
    title: 'İletişim',
    intro: 'Siparişinizle ilgili bir sorunuz varsa önce Yardım sayfasına bakın.',
    sections: [
      {
        heading: 'Sipariş ve iade',
        paragraphs: [
          'Siparişinizin durumunu Hesabım › Siparişlerim sayfasından izleyebilirsiniz. Ürünle ilgili sorular için ürünü satan mağaza sorumludur; mağaza bilgisi ürün sayfasındaki satıcı kutusundadır.',
        ],
      },
      {
        heading: 'Proje',
        paragraphs: [
          'Diagon bir portföy projesidir; müşteri hizmetleri hattı ya da e-posta desteği yoktur.',
        ],
      },
    ],
  },
  yardim: {
    title: 'Yardım',
    intro: 'Sık sorulan sorular, kargo ve iade.',
    sections: [
      {
        heading: 'Sık sorulan sorular',
        faq: [
          {
            q: 'Farklı mağazalardan aldığım ürünler tek siparişte mi gelir?',
            a: 'Tek seferde ödersiniz; sipariş mağazalara göre alt siparişlere bölünür ve her mağaza kendi paketini ayrı gönderir. Siparişlerim sayfasında her alt siparişin durumunu ayrı görürsünüz.',
          },
          {
            q: 'Siparişi verdikten sonra ödemeyi ne kadar sürede yapmalıyım?',
            a: 'Sipariş verildiğinde ürünler stoktan 15 dakikalığına sizin için ayrılır. Bu sürede ödenmeyen sipariş kendiliğinden iptal edilir ve ürünler yeniden satışa açılır.',
          },
          {
            q: 'Siparişimi iptal edebilir miyim?',
            a: 'Ödemesi yapılmamış siparişi sipariş detayından iptal edebilirsiniz. Ödenmiş siparişler mağaza tarafından hazırlanmaya başlar.',
          },
          {
            q: 'Ödeme yaparken kart bilgim saklanıyor mu?',
            a: 'Hayır. Kart numarası yalnızca ödeme için kullanılır; siparişte kartın son 4 hanesi tutulur.',
          },
        ],
      },
      {
        id: 'kargo',
        heading: 'Kargo',
        paragraphs: [
          'Siparişiniz ödendikten sonra mağaza siparişi hazırlar ve kargoya verir. Durum sırasıyla Hazırlanıyor, Kargoda ve Teslim edildi olarak güncellenir; her adımı Siparişlerim sayfasında görürsünüz.',
        ],
      },
      {
        id: 'iade',
        heading: 'İade',
        paragraphs: [
          'Mesafeli satışta teslimattan sonra 14 gün içinde cayma hakkınız vardır. İade talebi ürünü satan mağazaya iletilir. Diagon bir portföy projesi olduğundan sitede iade talebi akışı bulunmaz.',
        ],
      },
    ],
  },
  'satici-ol': {
    title: 'Diagon’da satış yapın',
    intro: 'Mağazanızı açın, ürünlerinizi Diagon müşterilerine sunun.',
    sections: [
      {
        heading: 'Nasıl başvurulur?',
        steps: [
          'Diagon hesabınızla giriş yapın; hesabınız yoksa kayıt olun.',
          'Hesabım sayfasındaki Satıcı başvurusu bölümünden mağaza adınızı, açıklamanızı ve telefonunuzu gönderin.',
          'Başvurunuz incelenir. Onaylanınca üst barda Satıcı paneli açılır; ürün, varyant ve stok ekleyip siparişlerinizi oradan yönetirsiniz.',
        ],
      },
      {
        heading: 'Komisyon',
        paragraphs: ['Her satışta alt sipariş tutarının yüzde 10’u komisyon olarak kesilir; kalan tutar satıcı payıdır.'],
      },
    ],
    action: { label: 'Başvuru yap', to: '/hesabim/satici-basvurusu' },
  },
  kvkk: {
    title: 'Kişisel verilerin korunması',
    intro: 'Hangi bilgileri neden tuttuğumuzu açıklar.',
    sections: [
      {
        heading: 'Toplanan bilgiler',
        paragraphs: [
          'Hesap için ad, soyad ve e-posta; teslimat için adres ve telefon; sipariş için alınan ürünler ve tutarlar saklanır. Kart numarası saklanmaz, yalnızca son 4 hane tutulur.',
        ],
      },
      {
        heading: 'Kullanım amacı',
        paragraphs: [
          'Bilgiler siparişin hazırlanması ve teslimi için kullanılır. Teslimat adresi ve ad yalnızca siparişteki ürünü satan mağazayla paylaşılır.',
        ],
      },
      {
        heading: 'Bu site hakkında',
        paragraphs: ['Diagon bir portföy projesidir; bu metin gerçek bir aydınlatma metni değildir.'],
      },
    ],
  },
  'on-bilgilendirme': {
    title: 'Ön bilgilendirme formu',
    intro: 'Sipariş onaylanmadan önce alıcıya verilen bilgiler.',
    sections: [
      {
        heading: 'Satıcı ve ürünler',
        paragraphs: [
          'Ürünleri, sepette "Gönderen" olarak adı yazan mağazalar satar ve gönderir. Ürünlerin adı, seçeneği, adedi ve fiyatı sipariş özetinde yer alır.',
        ],
      },
      {
        heading: 'Fiyat, kargo ve ödeme',
        paragraphs: [
          'Fiyatlara KDV dahildir; kargo ücretsizdir. Ödeme kartla, sipariş onaylandıktan sonraki 15 dakika içinde yapılır; bu sürede ürünler alıcı için ayrılır.',
        ],
      },
      {
        heading: 'Teslimat',
        paragraphs: [
          'Ürünler siparişte seçilen adrese, ödemeden sonraki 2–3 iş günü içinde teslim edilir. Birden fazla mağazadan alınan ürünler ayrı paketlerle gelir.',
        ],
      },
      {
        heading: 'Cayma hakkı',
        paragraphs: [
          'Alıcı, teslimattan sonraki 14 gün içinde gerekçe göstermeden sözleşmeden cayabilir ve ürünü ücretsiz iade edebilir.',
        ],
      },
      {
        heading: 'Bu site hakkında',
        paragraphs: ['Diagon bir portföy projesidir; bu metin gerçek bir bilgilendirme formu değildir ve satış yapılmaz.'],
      },
    ],
  },
  'mesafeli-satis': {
    title: 'Mesafeli satış sözleşmesi',
    intro: 'Siparişte alıcı ile ürünü satan mağaza arasında kurulan sözleşmenin özeti.',
    sections: [
      {
        heading: 'Taraflar',
        paragraphs: [
          'Satıcı, ürün sayfasında adı yazan mağazadır. Diagon, alıcı ile satıcıyı buluşturan aracı hizmet sağlayıcıdır.',
        ],
      },
      {
        heading: 'Teslimat ve cayma hakkı',
        paragraphs: [
          'Ürün, siparişte seçilen adrese satıcı tarafından gönderilir. Alıcı, teslimattan sonraki 14 gün içinde gerekçe göstermeden sözleşmeden cayabilir.',
        ],
      },
      {
        heading: 'Bu site hakkında',
        paragraphs: ['Diagon bir portföy projesidir; bu metin gerçek bir sözleşme değildir ve satış yapılmaz.'],
      },
    ],
  },
}
