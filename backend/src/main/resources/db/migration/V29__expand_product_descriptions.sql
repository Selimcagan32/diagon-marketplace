-- Ürün açıklamaları 3-4 cümleye genişletilir, özellik tablolarına ürün adından, kategoriden ve
-- mevcut özelliklerden çıkan bilgiler eklenir (cinsiyet, yaka, kullanım alanı, garanti gibi).
-- Kesin bilinmeyen teknik değerler (ISBN, sayfa sayısı, ölçü) eklenmez.
-- Sonda her aktif ürün için product.changed olayı yazılır: arama indeksi yeni açıklamaları alır.
-- Ürün önbelleği en geç 10 dakikada yenilenir.

-- 1969 Vintage Baskılı Unisex Tişört Siyah
UPDATE catalog.products
SET description = 'Göğsünde "1969 Vintage" baskısı bulunan, %100 pamuk siyah tişört. Doğum yılı temalı baskısı doğum günü hediyesi olarak da tercih edilir. Normal kesimi kadın ve erkeğe uygundur. Baskının uzun ömürlü olması için ters çevrilerek yıkanması önerilir.',
    attributes = attributes || '{"cinsiyet": "Unisex", "yaka": "Bisiklet yaka", "kol": "Kısa kol", "desen": "Baskılı"}'::jsonb,
    updated_at = now()
WHERE id = '3af4cf11-12d0-5e86-b0f1-58e64cf9df76';

-- 9 Parça Rendeli Saklama ve Karıştırma Seti
UPDATE catalog.products
SET description = 'Kapaklı paslanmaz çelik kaplar ve kaplara takılan rende başlıklarından oluşan 9 parçalı set. Sebzeyi doğrudan kabın içine rendeleyip karıştırabilir, artanı kapağını kapatıp saklayabilirsiniz. İç içe geçen kaplar dolapta az yer kaplar. Paslanmaz çelik yapısı kokuyu ve lekeyi tutmaz.',
    attributes = attributes || '{"rende": "Rende başlıklı", "tur": "Saklama ve karıştırma seti", "kapakli": true}'::jsonb,
    updated_at = now()
WHERE id = '21ce9943-b4a1-5aa3-8368-445416e8f5e6';

-- Alacakaranlık
UPDATE catalog.products
SET description = 'Babasının yanına, küçük ve yağmurlu Forks kasabasına taşınan Bella Swan''ın gizemli Edward Cullen ile tanışmasını anlatan roman. Edward''ın sırrı ortaya çıktıkça Bella hem aşkla hem tehlikeyle yüz yüze gelir. Stephenie Meyer''in milyonlarca okura ulaşan serisinin ilk kitabıdır. Fantastik aşk hikâyelerini sevenler için.',
    attributes = attributes || '{"tur": "Fantastik", "seri": "Alacakaranlık (1. kitap)"}'::jsonb,
    updated_at = now()
WHERE id = '5865423e-dc1c-5e39-af7a-212427549b55';

-- Apple Mac Studio M4 Max
UPDATE catalog.products
SET description = 'M4 Max çipli ve 36 GB birleşik bellekli, küçük bir kutuya sığan güçlü masaüstü bilgisayar. Video kurgu, 3B modelleme ve müzik prodüksiyonu gibi ağır iş yükleri için tasarlanmıştır. Masada az yer kaplar; monitör, klavye ve fare ayrı satılır. macOS ile gelir.',
    attributes = attributes || '{"bellek": "36 GB", "tur": "Masaüstü bilgisayar", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = '96715734-b112-5684-8d59-f332547a5d1e';

-- Apple MacBook Pro M6 14 inç Uzay Siyahı
UPDATE catalog.products
SET description = 'Apple''ın M6 çipiyle çalışan, 14 inç Liquid Retina XDR ekranlı dizüstü bilgisayar. Yazılım geliştirme, fotoğraf ve video düzenleme gibi yoğun işler için tasarlanmıştır. Uzay Siyahı kasası taşınabilir ve sağlam bir alüminyum gövdeye sahiptir. macOS ile gelir ve Apple cihazlarıyla birlikte sorunsuz çalışır.',
    attributes = attributes || '{"renk": "Uzay Siyahı", "tur": "Dizüstü bilgisayar", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = '25a7a9f5-c3ab-51ed-8f15-abe800b0875a';

-- Apple iPhone 17 Pro Max Kozmik Turuncu
UPDATE catalog.products
SET description = '6,9 inç Super Retina XDR ekranlı, A19 Pro çipli akıllı telefon. Pro kamera sistemi fotoğraf ve videoda yüksek ayrıntı sunar. Kozmik Turuncu rengi bu modele özeldir. iOS ile gelir ve Apple cihazlarıyla birlikte çalışır.',
    attributes = attributes || '{"islemci": "A19 Pro", "tur": "Akıllı telefon", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = '411ea8b4-1958-5772-bcb5-21d4ef21cb89';

-- Apple iPhone 18 Pro Max Burgonya
UPDATE catalog.products
SET description = '6,9 inç ekranlı, A20 Pro çipli akıllı telefon. Güçlü işlemcisi oyun, fotoğraf düzenleme ve çoklu görevde akıcı performans sunar. Burgonya rengi şık ve dikkat çekici bir görünüm verir. iOS ile gelir.',
    attributes = attributes || '{"islemci": "A20 Pro", "tur": "Akıllı telefon", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = '901e05f7-8fff-5085-a5c5-53cabd2d376c';

-- Asus ProArt P16 H7607BA
UPDATE catalog.products
SET description = 'İçerik üreticileri için tasarlanmış, NVIDIA RTX Spark N1X işlemcili ve 16 inç UHD+ ekranlı dizüstü bilgisayar. Yüksek çözünürlüklü ekranı fotoğraf ve video düzenlemede ayrıntıları net gösterir. ProArt serisi renk doğruluğu ve yaratıcı uygulamalarla uyum üzerine kuruludur. Windows 11 Home yüklü gelir.',
    attributes = attributes || '{"tur": "Dizüstü bilgisayar", "kullanimAlani": "İçerik üretimi", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = '746f9b5e-68ad-58f5-8197-cc06f02b715d';

-- Asus ROG Strix Scar 18 Oyun Bilgisayarı
UPDATE catalog.products
SET description = 'Intel Core Ultra 9 290HX Plus işlemci ve 24 GB''lık RTX 5090 ekran kartıyla en yeni oyunları yüksek ayarlarda oynatan 18 inç oyun dizüstüsü. Büyük ekranı oyun ve yayın için geniş bir görüş alanı sunar. ROG Strix Scar serisi, Asus''un en üst seviye oyun bilgisayarı serisidir. Yoğun kullanımda soğutma için alt havalandırmanın açık bırakılması önerilir.',
    attributes = attributes || '{"tur": "Oyun bilgisayarı", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = '8dbcce8a-0641-5711-ac21-a7b3f718b909';

-- Açlık Oyunları
UPDATE catalog.products
SET description = 'Panem ülkesinde her yıl düzenlenen, gençlerin ölümüne yarıştığı Açlık Oyunları''na kız kardeşinin yerine gönüllü olan Katniss Everdeen''in hikâyesi. Hayatta kalma mücadelesi, otoriter bir düzene karşı başkaldırının da başlangıcı olur. Suzanne Collins''in dünya çapında sevilen üçlemesinin ilk kitabıdır. Gençler ve yetişkinler için sürükleyici bir distopya.',
    attributes = attributes || '{"tur": "Distopya", "seri": "Açlık Oyunları (1. kitap)"}'::jsonb,
    updated_at = now()
WHERE id = 'e0eec169-6627-5b27-9754-71885fd8db30';

-- Beyaz Zambaklar Ülkesinde
UPDATE catalog.products
SET description = 'Grigori Petrov''un, yoksul ve geri kalmış Finlandiya''nın eğitim ve çalışma yoluyla nasıl kalkındığını anlattığı eseri. Kitap, bir ülkeyi değiştirenin öğretmenler ve sıradan insanların emeği olduğunu vurgular. Eğitim ve toplum üzerine düşünenler için bir klasik.',
    attributes = attributes || '{"edebiyat": "Rus edebiyatı", "tur": "Klasik"}'::jsonb,
    updated_at = now()
WHERE id = '8bf0b6e5-2ab4-5e39-829d-39dc3c15355f';

-- Delta Grand Master Ayarlanabilir Bench
UPDATE catalog.products
SET description = 'Sırt eğimi ayarlanabilen, katlanabilir ağırlık ve mekik sehpası. Düz, eğimli ve ters eğimli pozisyonlarla göğüs, omuz ve karın egzersizleri yapılabilir. Kullanım sonrası katlanarak az yer kaplar. Ev tipi spor salonu kurmak isteyenler için temel bir ekipmandır.',
    attributes = attributes || '{"tur": "Ağırlık sehpası", "kullanimAlani": "Ev", "ayar": "Eğim ayarlı"}'::jsonb,
    updated_at = now()
WHERE id = 'c603d6f6-d451-5775-b6ff-a195b7574f82';

-- Direnç Bandı Seti 4'lü
UPDATE catalog.products
SET description = '5, 15, 25 ve 35 kg direnç seviyelerinde dört lastik banttan oluşan set. Isınma, esneme, kuvvet ve rehabilitasyon egzersizlerinde kullanılır. Hafif ve küçük olduğu için evde, parkta ve seyahatte yanınızda taşınabilir. Kullanmadan önce bantta çatlak ya da yırtık olup olmadığını kontrol etmek önerilir.',
    attributes = attributes || '{"tur": "Direnç bandı", "kullanimAlani": "Ev ve dış mekân", "tasinabilir": true}'::jsonb,
    updated_at = now()
WHERE id = 'b5c5136b-1ff3-514d-b031-098d90870629';

-- Fiskars Solid Çok Amaçlı Kürek
UPDATE catalog.products
SET description = 'Sivri uçlu çelik ağzı sayesinde sert topraklara kolayca giren çok amaçlı bahçe küreği. Toprak kazma, fide dikme ve malç taşıma gibi günlük bahçe işlerinde kullanılır. Hafif yapısı uzun süreli çalışmada yorgunluğu azaltır. Kullandıktan sonra temizleyip kuru yerde saklamak ömrünü uzatır.',
    attributes = attributes || '{"uc": "Sivri", "tur": "Kürek", "kullanimAlani": "Bahçe"}'::jsonb,
    updated_at = now()
WHERE id = 'd0fbeec5-0bec-5c6e-a3ae-b844ab95e4cc';

-- Fissler Vitaquick Düdüklü Tencere 6 L
UPDATE catalog.products
SET description = 'Paslanmaz çelik gövdeli, 6 litrelik düdüklü tencere. Basınçla pişirme sayesinde et, kuru baklagil ve çorbalar normal tencereye göre çok daha kısa sürede pişer. Tüm ocak tipleriyle uyumludur. Contanın ve emniyet valfinin düzenli kontrol edilmesi güvenli kullanım için önemlidir.',
    attributes = attributes || '{"malzeme": "Paslanmaz çelik", "ocakUyumu": "Tüm ocaklar", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = '7dfa0391-7a49-5ddc-b658-980962260295';

-- Gardena Classic Hortum Seti 20 m
UPDATE catalog.products
SET description = '20 metrelik, 13 mm çaplı bahçe hortumu; bağlantı parçaları ve sulama tabancasıyla birlikte hazır set olarak gelir. Gardena''nın tıkla-tak bağlantı sistemiyle musluğa ve tabancaya saniyeler içinde takılır. Bahçe sulama, araç ve teras yıkama için uygundur. Kış aylarında içindeki suyu boşaltıp kapalı alanda saklamak önerilir.',
    attributes = attributes || '{"tur": "Hortum seti", "icerik": "Hortum, bağlantı parçaları, sulama tabancası"}'::jsonb,
    updated_at = now()
WHERE id = '44004d2e-61a7-5b9e-9963-fdda29545175';

-- Gardena PremiumCut Budama Makası
UPDATE catalog.products
SET description = 'İki bıçağın makas gibi birbirinin yanından geçtiği bypass kesimle canlı dallarda temiz kesim yapan budama makası. 24 mm kalınlığa kadar dalları keser. Meyve ağaçları, gül ve çalıların bakımında kullanılır. Kesim sonrası bıçakları silip kuru saklamak paslanmayı önler.',
    attributes = attributes || '{"kullanimAlani": "Budama", "kesim": "Canlı dal"}'::jsonb,
    updated_at = now()
WHERE id = '3e7d9cd5-0184-57a9-bd13-c51b555fceab';

-- HP Omen 16 Oyun Bilgisayarı
UPDATE catalog.products
SET description = 'AMD Ryzen 9 8940HX işlemci ve RTX 5070 ekran kartıyla güçlü bir oyun deneyimi sunan 16 inç dizüstü. 240 Hz yenileme hızlı ekranı hızlı oyunlarda akıcı görüntü verir. Omen serisi HP''nin oyuncular için geliştirdiği seridir. Oyunun yanında video düzenleme gibi işlerde de kullanılabilir.',
    attributes = attributes || '{"yenilemeHizi": "240 Hz", "tur": "Oyun bilgisayarı", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = 'd7ddd6eb-4faa-5f40-aab7-482e77631892';

-- Harry Potter Kutulu Set (7 Kitap)
UPDATE catalog.products
SET description = 'Felsefe Taşı''ndan Ölüm Yadigârları''na, Harry Potter serisinin yedi kitabı tek kutuda. Hogwarts Cadılık ve Büyücülük Okulu''nda geçen, dostluk ve cesaret üzerine kurulu büyülü bir macera. J. K. Rowling''in dünyanın en çok okunan serilerinden biridir. Kutulu set, kitaplığa ve hediyeye uygundur.',
    attributes = attributes || '{"tur": "Fantastik", "seri": "Harry Potter (1–7)"}'::jsonb,
    updated_at = now()
WHERE id = '65b5cf5c-b0c4-5726-99bb-387ea319eafe';

-- Jack & Jones Connor 3'lü Boxer
UPDATE catalog.products
SET description = 'Renkli bel bantlı üç boxerdan oluşan paket. Esnek kumaşı vücuda oturur ve gün boyu rahat hareket sağlar. Bel bandı kaymadan yerinde durur. Renklerin canlı kalması için ters çevrilerek düşük ısıda yıkanması önerilir.',
    attributes = attributes || '{"cinsiyet": "Erkek", "tur": "Boxer"}'::jsonb,
    updated_at = now()
WHERE id = '300053db-26fe-5cd9-aacc-075770060a56';

-- Jack & Jones Milano Polo Yaka Triko Tişört Siyah
UPDATE catalog.products
SET description = 'Polo yakalı ve fermuarlı, kısa kollu siyah triko tişört. Triko dokusu sıradan bir tişörtten daha şık durur; gömlek yerine de giyilebilir. Normal kesimi rahat bir duruş sağlar. Kumaş pantolon ve loafer ile yazlık şık kombinler oluşturur.',
    attributes = attributes || '{"cinsiyet": "Erkek", "yaka": "Polo yaka", "kol": "Kısa kol", "kumas": "Triko"}'::jsonb,
    updated_at = now()
WHERE id = '12130a06-f58f-5d77-9dfd-398fa31c1f27';

-- Jack & Jones Ollie Bisiklet Yaka Kazak
UPDATE catalog.products
SET description = 'Yumuşak örgüsüyle soğuk günlerde sıcak tutan bej erkek kazak. Bisiklet yakası tek başına ya da gömlek üstünde giyilebilir. Nötr rengi kot ve kumaş pantolonla kolayca uyum sağlar. Örgünün formunu koruması için düz zeminde kurutulması önerilir.',
    attributes = attributes || '{"cinsiyet": "Erkek", "yaka": "Bisiklet yaka", "kol": "Uzun kol"}'::jsonb,
    updated_at = now()
WHERE id = '0302c45c-e97c-56b5-b350-06069d8c5636';

-- Kadın V Yaka Kısa Kollu Tişört Kırmızı
UPDATE catalog.products
SET description = 'V yakalı, kısa kollu ve dar kesimli kırmızı kadın tişört. V yaka boynu ince ve uzun gösterir. Canlı kırmızı rengi kot ve beyaz pantolonla iyi bir kontrast oluşturur. Rengini koruması için benzer renklerle ve düşük ısıda yıkanması önerilir.',
    attributes = attributes || '{"cinsiyet": "Kadın", "yaka": "V yaka", "kol": "Kısa kol"}'::jsonb,
    updated_at = now()
WHERE id = '242fb198-cefa-57b4-b613-fc1bd2b8b016';

-- Kamp Kutusu ve Masası 55 L Haki
UPDATE catalog.products
SET description = 'Kapağı katlanarak masaya dönüşen, 55 litrelik katlanır kamp kutusu. Kamp malzemelerini taşırken düzenli tutar, kampta ise yemek ve hazırlık masası olarak kullanılır. Boşken katlanarak bagajda az yer kaplar. Haki rengi doğa ortamıyla uyumludur.',
    attributes = attributes || '{"tur": "Kamp kutusu", "katlanabilir": true, "kullanimAlani": "Kamp"}'::jsonb,
    updated_at = now()
WHERE id = 'b084715f-7250-5b29-92fa-75e5f9891abd';

-- Kamp Ocağı Başlığı ve 450 g Kartuş
UPDATE catalog.products
SET description = 'Hafif kamp ocağı başlığı ve 450 g bütan gaz kartuşundan oluşan set. Kartuşa takılarak su kaynatmak ve basit yemekler pişirmek için kullanılır. Küçük boyutu sırt çantasında kolay taşınır. Yalnızca açık havada ve iyi havalanan alanlarda kullanılmalıdır.',
    attributes = attributes || '{"tasinabilir": true, "tur": "Kamp ocağı", "icerik": "Ocak başlığı, 450 g kartuş", "kullanimAlani": "Kamp"}'::jsonb,
    updated_at = now()
WHERE id = 'cdd40894-877f-58aa-9765-56936df1d58b';

-- Kapaklı Çelik Saklama Kabı Seti
UPDATE catalog.products
SET description = 'Üç farklı boyda, kapaklı paslanmaz çelik saklama kabı seti. Yemek, kuru gıda ve atıştırmalıkları saklamak için uygundur. Paslanmaz çelik kaplar plastiğe göre koku ve renk tutmaz. İç içe geçerek dolapta az yer kaplar.',
    attributes = attributes || '{"boy": "3 farklı boy", "tur": "Saklama kabı", "kapakli": true}'::jsonb,
    updated_at = now()
WHERE id = 'c180fa0b-cc12-51e8-b1db-02b2ae6a77f2';

-- Katlanır Kamp Sandalyesi
UPDATE catalog.products
SET description = 'Bardaklıklı ve taşıma çantalı katlanır kamp sandalyesi. Kamp, piknik, plaj ve balkon için uygundur. Katlandığında çantasına sığar ve bagajda az yer kaplar. Haki rengi doğa ortamıyla uyumludur.',
    attributes = attributes || '{"tur": "Kamp sandalyesi", "icerik": "Taşıma çantası", "kullanimAlani": "Kamp, piknik, plaj"}'::jsonb,
    updated_at = now()
WHERE id = '50078788-c906-511f-9003-8996aa0a58d7';

-- Koton Bisiklet Yaka Basic Triko Kazak
UPDATE catalog.products
SET description = 'Uzun kollu, bisiklet yakalı, yumuşak dokulu ekru triko kazak. Sade tasarımı kot, etek ve kumaş pantolonla kolayca uyum sağlar. Ekru rengi kış kombinlerine aydınlık bir görünüm verir. Formunu koruması için düz zeminde kurutulması önerilir.',
    attributes = attributes || '{"cinsiyet": "Kadın", "yaka": "Bisiklet yaka", "kol": "Uzun kol"}'::jsonb,
    updated_at = now()
WHERE id = '0a204e1b-efe8-5743-a3d3-89d31fecfb67';

-- Koton Kısa Kollu Triko Kazak
UPDATE catalog.products
SET description = 'Yün karışımlı, bisiklet yakalı, kısa kollu antrasit triko kazak. Kısa kolları onu geçiş mevsimleri için uygun kılar; gömlek üzerine de giyilebilir. Antrasit rengi hem günlük hem ofis kombinlerine uyar. Yün karışımlı kumaşı hassas programda yıkamak önerilir.',
    attributes = attributes || '{"cinsiyet": "Kadın", "yaka": "Bisiklet yaka", "kol": "Kısa kol"}'::jsonb,
    updated_at = now()
WHERE id = '0a3c1cf4-7d81-5915-9ba4-e09d0d29fea7';

-- Koton Regular Fit Chino Pantolon
UPDATE catalog.products
SET description = 'Beli lastikli ve düğmeli, cepli kahverengi chino pantolon. Regular fit kesimi ne dar ne bol, rahat bir duruş sağlar. Gömlek, tişört ve kazakla hem günlük hem de iş ortamında giyilebilir. Ütü gerektirmeden toparlanan bir kumaşa sahiptir.',
    attributes = attributes || '{"cinsiyet": "Erkek", "tur": "Chino", "bel": "Lastikli"}'::jsonb,
    updated_at = now()
WHERE id = '9195f7b6-e2c8-5c1c-a381-88b4d0a0a7e2';

-- Koton Yüksek Bel Geniş Paça Kumaş Pantolon
UPDATE catalog.products
SET description = 'Yüksek belli ve geniş paçalı, viskon karışımlı siyah kumaş pantolon. Akışkan kumaşı rahat hareket ettirir ve şık bir duruş sağlar. Ofiste gömlek ve blazerla, hafta sonu tişört ve spor ayakkabıyla giyilebilir. Cepleri günlük kullanımda pratiklik sağlar.',
    attributes = attributes || '{"cinsiyet": "Kadın", "bel": "Yüksek bel"}'::jsonb,
    updated_at = now()
WHERE id = '09ff589a-4e6d-521b-b3e1-388c71779ac2';

-- Kuyucaklı Yusuf
UPDATE catalog.products
SET description = 'Anne ve babasını kaybeden Yusuf''un Edremit''e yerleşmesini, Muazzez''e olan aşkını ve kasabadaki adaletsizliğe karşı mücadelesini anlatan roman. Sabahattin Ali, taşra hayatını ve güç sahiplerinin baskısını sade ve etkileyici bir dille anlatır. Türk edebiyatının en sevilen romanlarındandır. Okul okuma listelerinde de sık yer alır.',
    attributes = attributes || '{"edebiyat": "Türk edebiyatı", "tur": "Roman"}'::jsonb,
    updated_at = now()
WHERE id = '0cada3da-c53e-5f5d-ad2d-9ff3ef4a364b';

-- Martin Eden
UPDATE catalog.products
SET description = 'Yoksul bir denizci olan Martin Eden''in, âşık olduğu kadına layık olmak için kendini eğitmesini ve yazar olma mücadelesini anlatan roman. Başarıya giden yol, Martin''e toplumun ve kendi hayallerinin gerçek yüzünü gösterir. Jack London''ın kendi hayatından izler taşıyan en güçlü eseridir. Hırs, sınıf ve kimlik üzerine düşündüren bir klasik.',
    attributes = attributes || '{"edebiyat": "Amerikan edebiyatı", "tur": "Roman"}'::jsonb,
    updated_at = now()
WHERE id = '18ef9643-7e61-55a4-a75d-b9c1c682d3b9';

-- Mavi 177 Comfort Siyah Jean Pantolon
UPDATE catalog.products
SET description = 'Esnek denim kumaşıyla gün boyu rahat hareket sağlayan siyah erkek jean. Comfort serisi oturup kalkarken kumaşın vücutla birlikte esnemesi için tasarlanmıştır. Siyah rengi günlük ve şık kombinlere uyar. Renginin korunması için ters çevrilerek soğuk suda yıkanması önerilir.',
    attributes = attributes || '{"cinsiyet": "Erkek", "tur": "Jean", "esneklik": "Esnek"}'::jsonb,
    updated_at = now()
WHERE id = '46646839-cd69-5b44-9146-4f40efc35049';

-- Mavi 2'li Basic Kadın Tişört
UPDATE catalog.products
SET description = 'Vücuda oturan kesimli, biri siyah biri beyaz iki basic kadın tişörtü. Gardırobun en çok kullanılan iki rengini bir arada sunar. Tek başına, gömlek ya da ceket altında giyilebilir. Paket fiyatıyla günlük ihtiyacı karşılar.',
    attributes = attributes || '{"cinsiyet": "Kadın", "kol": "Kısa kol"}'::jsonb,
    updated_at = now()
WHERE id = '875c4561-2773-5684-8726-430b73dc3249';

-- Mavi 2'li Bisiklet Yaka Basic Tişört
UPDATE catalog.products
SET description = 'İki farklı renkte, bisiklet yakalı pamuklu erkek tişörtlerinden oluşan paket. Basic tasarımı tek başına ya da gömlek ve ceket altında giyilebilir. Pamuklu kumaşı nefes alır ve gün boyu rahat ettirir. Paket fiyatıyla gardırobun temel parçalarını tamamlar.',
    attributes = attributes || '{"cinsiyet": "Erkek", "yaka": "Bisiklet yaka", "kol": "Kısa kol"}'::jsonb,
    updated_at = now()
WHERE id = 'fd1a402d-573c-50ed-af21-11998e7d182f';

-- Mavi 3'lü Bol Kesim Basic Tişört
UPDATE catalog.products
SET description = 'Bol kesimli, üç farklı renkte pamuklu erkek tişörtlerinden oluşan paket. Oversize kalıbı rahat ve modern bir görünüm sağlar. Pamuklu kumaşı günlük kullanımda nefes alır. Kot, şort ve eşofmanla kolayca kombinlenir.',
    attributes = attributes || '{"cinsiyet": "Erkek", "yaka": "Bisiklet yaka", "kol": "Kısa kol"}'::jsonb,
    updated_at = now()
WHERE id = 'f3ac77aa-308e-5ef6-974c-7f7c3f7f6790';

-- Mavi Alpaka Karışımlı Ekru Kazak
UPDATE catalog.products
SET description = 'Alpaka karışımlı yumuşak kumaşı ve örgü deseniyle sıcak tutan ekru kadın kazak. Bisiklet yakası ve normal kesimi rahat bir duruş sağlar. Alpaka yünü hafif ama sıcak tutan bir liftir. Formunu korumak için elde ya da yün programında yıkanıp düz zeminde kurutulması önerilir.',
    attributes = attributes || '{"cinsiyet": "Kadın", "yaka": "Bisiklet yaka", "desen": "Örgü"}'::jsonb,
    updated_at = now()
WHERE id = 'eec20f2e-da08-5936-86d0-c8227c142441';

-- Mavi Ekru Basic Tişört
UPDATE catalog.products
SET description = 'Bisiklet yakalı, normal kesimli pamuklu ekru kadın tişört. Sade tasarımı hemen her kombine uyum sağlar. Pamuklu kumaşı nefes alır ve gün boyu rahat ettirir. Ekru rengi beyaza göre daha yumuşak ve sıcak bir ton verir.',
    attributes = attributes || '{"cinsiyet": "Kadın", "yaka": "Bisiklet yaka", "kol": "Kısa kol"}'::jsonb,
    updated_at = now()
WHERE id = '5c621412-52d4-5da8-87e8-bfa6909957d4';

-- Mavi Hunter 90'lar Jean Pantolon
UPDATE catalog.products
SET description = '90''ların rahat kesimli jean modasından esinlenen, koyu rinse yıkamalı erkek jean. Bol paçası ve rahat kalıbı spor ayakkabılarla iyi görünür. Rinse yıkama koyu ve düzgün bir renk verir. Mavi''nin denim uzmanlığıyla üretilmiştir.',
    attributes = attributes || '{"cinsiyet": "Erkek", "tur": "Jean", "yikama": "Rinse"}'::jsonb,
    updated_at = now()
WHERE id = '9649bb1e-89d3-56c1-b5cb-8344f3b305bc';

-- Mavi Jakarlı Bisiklet Yaka Kazak
UPDATE catalog.products
SET description = 'Lacivert zemin üzerine çizgili jakar desenli, normal kesim erkek kazak. Jakar örgü deseni kumaşın içine işlenmiştir, baskı gibi zamanla solmaz. Bisiklet yakası günlük ve yarı resmî kombinlere uyar. Kot ve chino pantolonla rahatça giyilir.',
    attributes = attributes || '{"cinsiyet": "Erkek", "yaka": "Bisiklet yaka", "desen": "Jakar"}'::jsonb,
    updated_at = now()
WHERE id = '3c5a43a3-1b97-5476-b19a-e2df6195b7b1';

-- Mavi Molly Everyday Jean Pantolon
UPDATE catalog.products
SET description = 'İspanyol paçalı, koyu vintage yıkamalı kadın jean. Paçası dizden aşağı genişleyerek bacağı uzun gösterir. Gündelik kullanım için tasarlanan Everyday serisindendir. Topuklu ve spor ayakkabıyla farklı stiller oluşturulabilir.',
    attributes = attributes || '{"cinsiyet": "Kadın", "paca": "İspanyol paça", "yikama": "Koyu vintage"}'::jsonb,
    updated_at = now()
WHERE id = '84e8400f-a8c5-53d0-a219-e4da69c1b5b1';

-- Mavi Star Jean Pantolon
UPDATE catalog.products
SET description = 'Yüksek belli, düz paçalı ve indigo yıkamalı kadın jean. Düz paçası zamansız bir görünüm verir ve her ayakkabıyla uyumludur. Yüksek beli tişört ve kazakları içine sokarak giymeye uygundur. Mavi''nin en sevilen kadın jean kalıplarındandır.',
    attributes = attributes || '{"cinsiyet": "Kadın", "bel": "Yüksek bel", "paca": "Düz paça"}'::jsonb,
    updated_at = now()
WHERE id = '028e1f96-a0aa-515c-af28-9b05c9b1dd00';

-- Mavi Yarım Fermuarlı Lacivert Kazak
UPDATE catalog.products
SET description = 'Yün karışımlı kumaşı ve bol kesimiyle rahat bir kış kazağı. Yarım fermuarlı yakası açılarak ya da kapatılarak farklı şekillerde giyilebilir. Lacivert rengi gündelik ve iş kombinlerinde kolay kullanılır. Yün karışımlı kumaşın yumuşak kalması için hassas programda yıkanması önerilir.',
    attributes = attributes || '{"cinsiyet": "Erkek", "yaka": "Yarım fermuarlı", "kol": "Uzun kol"}'::jsonb,
    updated_at = now()
WHERE id = 'bdc3fa46-b143-5225-8dce-b638cf7e6dad';

-- New Balance 530 Beyaz
UPDATE catalog.products
SET description = '2000''lerin koşu ayakkabılarından esinlenen, file ve deri karışımı üst yüzeyli unisex spor ayakkabı. Beyaz rengi kot, eşofman ve şortla kolayca kombinlenir. Gün boyu yürüyüşlerde rahat kullanım için yastıklamalı tabana sahiptir. Deri kısımları nemli bezle silerek temizlemek önerilir.',
    attributes = attributes || '{"cinsiyet": "Unisex", "tur": "Spor ayakkabı", "ustMalzeme": "File ve deri"}'::jsonb,
    updated_at = now()
WHERE id = 'e48bbd7f-27c1-536d-82b6-28dad0d81a2f';

-- Nike Air Jordan 1 Mid
UPDATE catalog.products
SET description = 'Basketbol sahalarından sokağa taşınan efsanevi Air Jordan 1 serisinin bilekli modeli. Hakiki deri üst yüzeyi uzun ömürlüdür ve zamanla ayağa uyum sağlar. Bilek boyu, hem görünüme hem de bileğe destek sağlar. Unisex kalıptadır; günlük kullanım için tasarlanmıştır.',
    attributes = attributes || '{"cinsiyet": "Unisex", "tur": "Sneaker", "bilek": "Orta (mid)"}'::jsonb,
    updated_at = now()
WHERE id = '6e8d1640-6e1b-542d-9170-fa46d86446ec';

-- Odysseia
UPDATE catalog.products
SET description = 'Troya Savaşı''ndan sonra evine, İthaka''ya dönmeye çalışan Odysseus''un on yıl süren yolculuğunu anlatan destan. Tepegöz''den Siren''lere, Odysseus''un zekâsıyla aştığı engeller Batı edebiyatının temel hikâyeleri arasındadır. Homeros''a atfedilen iki büyük destandan biridir. Antik dünyayı ve mitolojiyi merak edenler için.',
    attributes = attributes || '{"edebiyat": "Antik Yunan edebiyatı", "tur": "Destan"}'::jsonb,
    updated_at = now()
WHERE id = 'a6b5e012-ea02-52ca-867e-c264c80b0eb9';

-- Papatya Model LED Avize 50 cm
UPDATE catalog.products
SET description = 'Papatya yapraklarını andıran desenli kapağıyla salon ve yatak odalarına modern bir görünüm katan tavan avizesi. 50 cm çapı orta büyüklükteki odalara uygundur. Tavana doğrudan monte edilir, sarkıt gerektirmez. LED aydınlatma sayesinde ampul değiştirmek gerekmez.',
    attributes = attributes || '{"kullanimAlani": "Salon, yatak odası", "aydinlatma": "Entegre LED", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = '448687ff-1eb5-5eab-bd93-1107be9ccfa3';

-- Penti 3'lü Basic Tube Boxer
UPDATE catalog.products
SET description = 'Pamuklu kumaştan üretilen, siyah renkte üç boxerlık paket. Tube kesimi yan dikiş olmadan vücudu sarar ve rahat kullanım sağlar. Günlük kullanım için temel bir iç giyim parçasıdır. Penti''nin basic serisindendir.',
    attributes = attributes || '{"cinsiyet": "Erkek", "tur": "Boxer"}'::jsonb,
    updated_at = now()
WHERE id = '7da57e72-b3da-52ea-b05a-988bce2510d7';

-- Penti 5'li Basic Boxer
UPDATE catalog.products
SET description = 'Pamuklu kumaştan, siyah renkte beş boxerdan oluşan avantajlı paket. Yumuşak dokusu ve esnek bel bandıyla gün boyu rahat kullanılır. Haftanın büyük bölümünü karşılayan bir temel iç giyim setidir. Yıkamada benzer renklerle birlikte yıkanması önerilir.',
    attributes = attributes || '{"cinsiyet": "Erkek", "tur": "Boxer"}'::jsonb,
    updated_at = now()
WHERE id = 'b31f4a41-24e7-5e1d-8ccf-076cf8d1a1ec';

-- Penti Cover 3'lü Pamuklu Slip Külot
UPDATE catalog.products
SET description = 'Pamuklu kumaştan, siyah renkte üç slip külottan oluşan paket. Yumuşak dokusu ve esnek bel bandıyla gün boyu rahat kullanılır. Pamuk, nefes alarak cildin rahat etmesini sağlar. Günlük kullanım için temel bir iç giyim setidir.',
    attributes = attributes || '{"cinsiyet": "Kadın", "tur": "Slip külot"}'::jsonb,
    updated_at = now()
WHERE id = 'c3088fc8-509e-5fbf-a32d-c1ac13ad5ab1';

-- Penti Invisible Dikişsiz Sütyen
UPDATE catalog.products
SET description = 'Dikişsiz yapısıyla dar giysilerin altında iz bırakmayan, balensiz sütyen. Ten rengi açık renk kıyafetlerin altından görünmez. Balensiz tasarımı gün boyu baskı yapmadan rahat kullanım sağlar. Hassas programda ya da elde yıkanması önerilir.',
    attributes = attributes || '{"cinsiyet": "Kadın", "dikis": "Dikişsiz"}'::jsonb,
    updated_at = now()
WHERE id = '45e00f08-f851-5871-96e9-85f654257434';

-- Penti Pamuklu İnce Askılı Atlet
UPDATE catalog.products
SET description = 'Pamuklu kumaştan, ince askılı siyah atlet. Tek başına ya da gömlek, ceket ve hırka altında giyilebilir. Pamuklu dokusu nefes alır ve yazın serin tutar. Gardırobun her mevsim kullanılan temel parçalarındandır.',
    attributes = attributes || '{"cinsiyet": "Kadın", "tur": "Atlet", "aski": "İnce askılı"}'::jsonb,
    updated_at = now()
WHERE id = 'fdf86941-76de-5633-8986-658f9e07ef93';

-- Philips SFL3341 Şarjlı Kafa Lambası
UPDATE catalog.products
SET description = '650 lümen ışık veren, zoom özellikli ve 5 ışık modlu şarjlı kafa lambası. 3600 mAh bataryası uzun süre kullanım sağlar ve şarj edilerek yeniden kullanılır. Elleri serbest bıraktığı için kamp, yürüyüş, balık tutma ve tamir işlerinde pratiktir. Ayarlanabilir bandı başa rahatça oturur.',
    attributes = attributes || '{"tur": "Kafa lambası", "isikModu": 5, "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = '705a8f55-82e2-57a1-bb71-c9babd938fde';

-- Plastik Kettlebell
UPDATE catalog.products
SET description = 'Plastik kaplı gövdesi ve düz tabanıyla zemine zarar vermeyen kettlebell. Swing, squat ve press gibi tüm vücudu çalıştıran egzersizler için kullanılır. Geniş tutma yeri tek ve çift elle kavramaya uygundur. Ağırlık seçimi seçenek listesinden yapılır.',
    attributes = attributes || '{"tutus": "Geniş sap", "tur": "Kettlebell", "taban": "Düz", "kullanimAlani": "Ev"}'::jsonb,
    updated_at = now()
WHERE id = '790189a0-712f-52e3-932d-9615ea7901ce';

-- Proforce Optimum Koşu Bandı
UPDATE catalog.products
SET description = '2,5 HP motoru ve 14 km/sa''e kadar hız seçeneğiyle yürüyüşten koşuya her tempoya uyan koşu bandı. Eğim ayarı sayesinde aynı sürede daha yoğun bir antrenman yapılabilir. Ev kullanımı için tasarlanmıştır. Bandın ömrü için düzenli aralıklarla yağlanması ve gerginliğinin kontrol edilmesi önerilir.',
    attributes = attributes || '{"tur": "Koşu bandı", "egim": "Ayarlanabilir", "kullanimAlani": "Ev", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = '08eaf27f-1994-5882-98be-bfa44a73c106';

-- Puma Speedcat OG Kırmızı
UPDATE catalog.products
SET description = 'Motor sporları pilot ayakkabılarından esinlenen, ince tabanlı ve düşük profilli spor ayakkabı. Kırmızı rengi kombinlere canlı bir vurgu katar. Hafif yapısı gün boyu rahat kullanım sağlar. Unisex kalıptadır.',
    attributes = attributes || '{"cinsiyet": "Unisex", "tur": "Spor ayakkabı", "taban": "İnce"}'::jsonb,
    updated_at = now()
WHERE id = 'efcdfe67-f35a-58fa-857b-0890bdaea25f';

-- Salomon X Ultra 360 W Bej
UPDATE catalog.products
SET description = 'Patika yürüyüşü ve hafif doğa aktiviteleri için tasarlanmış kadın outdoor ayakkabısı. Tırtıklı tabanı engebeli ve kaygan zeminlerde tutuş sağlar. Ayağı saran yapısı uzun yürüyüşlerde destek verir. Bej rengi doğa yürüyüşlerinde olduğu kadar şehirde de kullanılabilir.',
    attributes = attributes || '{"cinsiyet": "Kadın", "kullanimAlani": "Patika ve yürüyüş"}'::jsonb,
    updated_at = now()
WHERE id = '2acdbc56-02d1-55f1-8eb4-07376a78c536';

-- Samsung Galaxy S25 Ultra Gri Titanyum
UPDATE catalog.products
SET description = '6,9 inç Dynamic AMOLED ekranlı, gövdesine yerleşik S Pen kalemli akıllı telefon. S Pen ile not almak, çizim yapmak ve belgeleri imzalamak kolaylaşır. 12 GB RAM çoklu görevde akıcı performans sağlar. Samsung Türkiye garantilidir.',
    attributes = attributes || '{"tur": "Akıllı telefon", "kalem": "S Pen", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = 'b0b7b2ab-0bb3-5c43-9a4f-0a7a451b79b7';

-- Samsung Galaxy S26 Ultra Gök Mavisi
UPDATE catalog.products
SET description = '6,9 inç Dynamic AMOLED ekranlı, S Pen kalemli Galaxy S serisinin en üst modeli. S Pen ile not alma ve çizim gibi işleri telefonda yapabilirsiniz. 12 GB RAM ile uygulamalar arasında hızlı geçiş sağlar. Samsung Türkiye garantilidir.',
    attributes = attributes || '{"tur": "Akıllı telefon", "kalem": "S Pen", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = '3d72185a-3f51-5f8a-9d46-e5f66f7bf559';

-- Samsung Galaxy Z Fold8 Lavanta
UPDATE catalog.products
SET description = 'Açıldığında tablet boyutunda bir ekrana dönüşen katlanabilir akıllı telefon. Büyük ana ekranı çoklu pencereyle aynı anda birkaç uygulama kullanmaya uygundur. 16 GB RAM yoğun kullanımda akıcı performans sağlar. Samsung Türkiye garantilidir.',
    attributes = attributes || '{"tur": "Katlanabilir telefon", "ekranTipi": "Katlanabilir", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = 'dd6cb579-64db-565a-adde-70bfe0e838eb';

-- Stanley Classic Vakumlu Termos 1,9 L
UPDATE catalog.products
SET description = 'Çift cidarlı vakum yalıtımıyla içeceği saatlerce sıcak ya da soğuk tutan 1,9 litrelik çelik termos. Kapağı bardak olarak da kullanılır. Sağlam yapısı kamp, iş ve uzun yolculuklarda dayanıklıdır. Stanley''nin klasik yeşil rengiyle gelir.',
    attributes = attributes || '{"tur": "Termos", "malzeme": "Paslanmaz çelik", "yalitim": "Çift cidarlı vakum"}'::jsonb,
    updated_at = now()
WHERE id = 'd4cfbb58-ff5a-543a-9ba7-4ef295ea7519';

-- TP-Link Tapo L530E Akıllı LED Ampul
UPDATE catalog.products
SET description = 'Ev Wi-Fi ağına bağlanan ve Tapo uygulamasıyla telefondan yönetilen akıllı LED ampul. Rengi ve parlaklığı uygulamadan ayarlanır, açılıp kapanma saatleri programlanabilir. Standart E27 duya takıldığı için mevcut aydınlatmalarda ek bir cihaz gerektirmez. Evde olmadığınızda da uzaktan kontrol edilebilir.',
    attributes = attributes || '{"tur": "Akıllı ampul", "kontrol": "Mobil uygulama", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = '5930d96c-a512-53c1-ae6b-68105b5b2e99';

-- The Maze Runner
UPDATE catalog.products
SET description = 'Hafızası silinmiş olarak dev bir labirentin ortasındaki Glade''de uyanan Thomas''ın hikâyesi. Gençler her gün değişen labirentten çıkış yolu ararken Thomas''ın gelişi her şeyi değiştirir. James Dashner''ın Labirent serisinin ilk kitabıdır. İngilizce baskıdır; İngilizce okuma pratiği için de uygundur.',
    attributes = attributes || '{"tur": "Distopya", "seri": "The Maze Runner (1. kitap)"}'::jsonb,
    updated_at = now()
WHERE id = '019ce9ff-8cee-523a-89a1-9e61cdb0ebf9';

-- Uzun Hikâye
UPDATE catalog.products
SET description = 'Mustafa Kutlu''nun, Anadolu''nun küçük bir kasabasında geçen sade ve sıcak hikâyesi. Kahramanın hayatı üzerinden değişen zaman, kaybolan değerler ve insan ilişkileri anlatılır. Kitap sinemaya da uyarlanmıştır. Kısa ve akıcı yapısıyla bir oturuşta okunabilir.',
    attributes = attributes || '{"edebiyat": "Türk edebiyatı", "tur": "Hikâye"}'::jsonb,
    updated_at = now()
WHERE id = 'f47c59af-0008-597c-b2aa-bd477d08c6d1';

-- Vinil Kaplı Dambıl (Tek Adet)
UPDATE catalog.products
SET description = 'İçi döküm çelik, dışı vinil kaplı tek dambıl. Vinil kaplama tutuşu kolaylaştırır ve yere bırakıldığında zemini korur. Kol, omuz ve sırt egzersizleri için uygundur. Tek adet satılır; çift kullanım için iki adet sepete eklenmelidir.',
    attributes = attributes || '{"kaplama": "Vinil", "tur": "Dambıl", "adet": 1, "kullanimAlani": "Ev"}'::jsonb,
    updated_at = now()
WHERE id = '9cbf1f7e-88c3-5fac-a3fc-caf05b719626';

-- Volemi Şarjlı Kamp Lambası ve El Feneri
UPDATE catalog.products
SET description = '1200 lümen güçlü ışık veren, uzun menzilli şarjlı LED el feneri. Kamp, gece yürüyüşü ve elektrik kesintilerinde güvenilir bir ışık kaynağıdır. Şarj edilebilir olduğu için pil masrafı yoktur. Hem el feneri hem kamp lambası olarak kullanılabilir.',
    attributes = attributes || '{"tur": "El feneri", "guc": "Şarjlı", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = 'ff0c8dea-4853-5df4-9c56-fdf7ef8228bc';

-- Yüzüklerin Efendisi Üçlemesi
UPDATE catalog.products
SET description = 'Yüzük Kardeşliği, İki Kule ve Kralın Dönüşü kitaplarını bir arada sunan set. Hobbit Frodo''nun Orta Dünya''yı karanlıktan kurtarmak için Tek Yüzük''ü yok etme yolculuğunu anlatır. J. R. R. Tolkien''in modern fantastik edebiyatın temelini atan başyapıtıdır. Kitaplığın vazgeçilmez eserlerinden biridir.',
    attributes = attributes || '{"tur": "Fantastik", "seri": "Yüzüklerin Efendisi (1–3)"}'::jsonb,
    updated_at = now()
WHERE id = '59e7d11f-79b3-519a-af7e-88d17e31a53f';

-- Zagori 60 Parça Çatal Kaşık Takımı
UPDATE catalog.products
SET description = '12 kişilik, 60 parçadan oluşan paslanmaz çelik çatal, kaşık ve bıçak takımı. Günlük kullanımda ve kalabalık sofralarda eksiksiz bir servis sunar. Paslanmaz çelik yapısı uzun yıllar parlaklığını korur. Bulaşık makinesinde yıkandıktan sonra kurulamak lekeleri önler.',
    attributes = attributes || '{"malzeme": "Paslanmaz çelik", "tur": "Çatal kaşık takımı"}'::jsonb,
    updated_at = now()
WHERE id = '9ebedb12-3104-5c8f-9de2-ca7f3251291d';

-- adidas Handball Spezial Kadın Pembe
UPDATE catalog.products
SET description = 'İlk olarak hentbol için tasarlanan, bugün sokak modasının sevilen klasiklerinden Handball Spezial''ın kadın modeli. Süet görünümlü pembe üst yüzeyi ve kauçuk tabanıyla retro bir görünüm sunar. Düşük profili kot ve eteklerle kolayca kombinlenir. Süet görünümlü yüzey için özel fırçayla temizlik önerilir.',
    attributes = attributes || '{"cinsiyet": "Kadın", "tur": "Spor ayakkabı"}'::jsonb,
    updated_at = now()
WHERE id = 'ef722b0e-13fb-557d-ae4b-56bb37993571';

-- Üç Ayaklı Lambader Bej
UPDATE catalog.products
SET description = 'Üç ahşap görünümlü ayak üzerinde duran, kumaş silindir başlıklı yer lambası. Bej başlık ışığı yumuşatarak oturma köşelerine sıcak bir aydınlık verir. Sade tasarımı İskandinav ve modern dekorasyonla uyumludur. Koltuk yanı ve okuma köşeleri için uygundur.',
    attributes = attributes || '{"tur": "Lambader", "basMalzemesi": "Kumaş", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = 'f606b32a-eff0-5f60-b7f9-be9c1fe8a9da';

-- İç Mekan Şerit LED 5 m Günışığı
UPDATE catalog.products
SET description = 'Arkasındaki yapışkan bant sayesinde dolap altı, raf ve tezgâh kenarlarına kolayca yapıştırılan 5 metrelik şerit LED. Günışığı rengi, odaya göz yormayan sıcak bir aydınlık verir. Şerit, ihtiyaca göre işaretli yerlerinden kısaltılabilir. Yalnızca iç mekânda ve kuru alanlarda kullanılmalıdır.',
    attributes = attributes || '{"tur": "Şerit LED", "kullanimAlani": "İç mekân", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = '7373fd06-fde3-5b9e-94e8-6ca163566b0b';

-- Şarjlı Sensörlü Kabin Lambası
UPDATE catalog.products
SET description = 'Hareket algılayınca kendiliğinden yanan, bir süre hareket olmayınca sönen şarjlı LED lamba. Mıknatıslı tabanı sayesinde gardırop, mutfak dolabı ve koridor gibi metal yüzeylere vida kullanmadan tutturulur. Şarjı bitince sökülüp kabloyla yeniden doldurulur. Elektrik tesisatı olmayan dar alanlar için pratik bir çözümdür.',
    attributes = attributes || '{"tur": "Kabin lambası", "sensor": "Hareket sensörlü", "garanti": "2 yıl"}'::jsonb,
    updated_at = now()
WHERE id = 'bc000156-f660-5286-a574-7c585074bc3b';

-- Arama indeksi için her aktif ürünün son hali outbox'a yazılır (V25'teki gibi).
INSERT INTO outbox.events (id, topic, message_key, payload, created_at)
SELECT gen_random_uuid(),
       'product.changed',
       p.id::text,
       jsonb_build_object(
           'productId', p.id,
           'sellerId', p.seller_id,
           'categoryId', p.category_id,
           'extraCategoryIds', COALESCE((SELECT jsonb_agg(e.category_id ORDER BY e.category_id)
                                         FROM catalog.product_extra_categories e WHERE e.product_id = p.id),
                                        '[]'::jsonb),
           'name', p.name,
           'description', p.description,
           'attributes', p.attributes,
           'imageUrl', p.image_url,
           'active', p.active,
           'variants', COALESCE((SELECT jsonb_agg(jsonb_build_object(
                                         'variantId', v.id, 'sku', v.sku, 'name', v.name, 'price', v.price)
                                     ORDER BY v.sku)
                                 FROM catalog.product_variants v WHERE v.product_id = p.id),
                                '[]'::jsonb),
           'createdAt', to_char(p.created_at AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"'),
           'occurredAt', to_char(now() AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"')),
       now()
FROM catalog.products p
WHERE p.active;
