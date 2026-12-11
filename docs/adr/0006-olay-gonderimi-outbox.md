# ADR-006: Olay gönderiminde outbox deseni

**Durum:** Kabul edildi (11 Aralık 2026)

## Bağlam
Sipariş oluşunca, ödenince ya da iptal edilince ve ürün değişince diğer servislerin (arama, öneri) haberi olmalı; bunun için Kafka'ya olay gönderilir. Veritabanına yazmak ve Kafka'ya göndermek iki ayrı sistemdir, ortak bir transaction'ları yoktur. Önce veritabanı yazılıp sonra olay gönderilirse ve Kafka o an kapalıysa olay kaybolur. Önce olay gönderilip sonra veritabanı geri alınırsa da hiç olmamış bir sipariş için olay gitmiş olur (çift yazma sorunu).

## Karar
Olay Kafka'ya doğrudan gönderilmez. Onu doğuran değişiklikle (sipariş, ödeme sonucu, ürün) aynı transaction'da `outbox.events` tablosuna yazılır (`OutboxWriter`; transaction yoksa hata verir). Ayrı bir zamanlanmış görev (`OutboxPublisher`) her saniye gönderilmemiş satırları yazılma sırasıyla okur, Kafka'ya gönderir, Kafka onaylayınca satırı gönderildi olarak işaretler. Birden fazla backend kopyasında görevi ShedLock ile aynı anda tek kopya çalıştırır.

## Neden
- Değişiklik ve olay ya birlikte kalır ya birlikte geri alınır; olay kaybolmaz, hayalet olay oluşmaz.
- Kafka kapalıyken sipariş almak durmaz; olaylar tabloda bekler, Kafka açılınca gönderilir.
- Yeni bir altyapı gerekmez; mevcut PostgreSQL ve zamanlanmış görev yeter.

## Sonuçlar
- Teslim "en az bir kez"dir: olay gönderilip satır işaretlenemeden uygulama çökerse olay tekrar gider. Her mesaj `eventId` başlığı taşır; tüketiciler tekrar gelen olayı tanımalıdır (idempotent tüketici).
- Olaylar en fazla yaklaşık bir saniye gecikmeyle Kafka'ya ulaşır.
- Sıra korunur: olaylar `position` sırasıyla tek tek gönderilir, biri gönderilemezse tur durur. Aynı siparişin olayları aynı anahtarla aynı bölüme (partition) düşer.
- Gönderilmiş satırlar tabloda kalır; tablo büyüdükçe eski satırların silinmesi gerekir.
