# ADR-004: Stokta eşzamanlılık için kötümser kilit

**Durum:** Kabul edildi (9 Aralık 2026)

## Bağlam
Aynı varyantı aynı anda birden fazla kişi sipariş edebilir. Kontrol olmadan iki istek aynı stok satırını okur, ikisi de "1 adet var" görür ve ürün iki kez satılır. Stokta bu çakışma, özellikle kampanyalarda ve son adetlerde sık yaşanır.

## Karar
Stoğu değiştiren her işlem önce stok satırını `SELECT ... FOR UPDATE` ile kilitler (JPA `PESSIMISTIC_WRITE`). Aynı satırı isteyen diğer transaction'lar ilki bitene kadar bekler. Birden fazla varyant kilitlenirken satırlar her zaman varyant kimliğine göre sıralı kilitlenir; kesinleştirme ve serbest bırakmada önce siparişin rezervasyonları, sonra stok satırları kilitlenir.

## Neden
- İyimser kilitte (`@Version`) çakışan istekler hata alıp yeniden denemek zorunda kalır; çakışma sık olduğunda bu boşa iş ve kötü kullanıcı deneyimidir. Satır kilidi istekleri sıraya sokar.
- Kural veritabanında uygulanır, bu yüzden backend birden fazla kopya çalışsa da geçerlidir.
- Sabit kilit sırası, iki siparişin birbirini beklediği kilitlenmeyi (deadlock) önler.

## Sonuçlar
- `StockConcurrencyTest`: stok 1 iken 10 eşzamanlı istekte tam 1 rezervasyon başarılı olur; kilit kaldırılınca 10'u da başarılı olur.
- Kilit transaction boyunca tutulur; stok işlemleri kısa tutulmalı, transaction içinde dış servis çağrılmamalıdır.
- Aynı varyanta gelen istekler sırayla işlenir; çok yoğun tek bir üründe bu bir darboğaz olabilir.
