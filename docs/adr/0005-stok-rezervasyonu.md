# ADR-005: Sipariş anında süreli stok rezervasyonu

**Durum:** Kabul edildi (9 Aralık 2026)

## Bağlam
Sipariş ile ödeme arasında zaman geçer. Stok ödemede düşerse, ödeme sayfasındaki müşteri ürünün tükendiğini son anda öğrenir. Stok siparişte kalıcı olarak düşerse, ödenmeyen siparişler ürünü sonsuza kadar satışa kapatır.

## Karar
Stok sipariş anında ayrılır (`reserve`): `reserved` artar, depodaki adet (`quantity`) değişmez ve rezervasyon 15 dakika geçerli olur. Ödeme gelince rezervasyon kesinleşir (`commit`) ve adet depodan düşer. Sipariş iptal edilir ya da süre dolarsa rezervasyon serbest kalır (`release`) ve adet tekrar satılabilir olur. Sipariş kaydı ile rezervasyon aynı transaction'da yazılır; biri başarısız olursa ikisi de geri alınır.

## Neden
- Ödeme sayfasına gelen müşterinin ürünü garanti altındadır.
- 15 dakika, ödemeyi tamamlamaya yeter ve ödenmeyen siparişin stoğu kısa sürede geri döner.
- Tek transaction sayesinde stoğu ayrılmamış sipariş ya da siparişi olmayan rezervasyon oluşmaz.

## Sonuçlar
- Satılabilir adet `quantity - reserved` olarak hesaplanır; satıcı stoğu ayrılmış adedin altına düşüremez.
- Bir siparişin rezervasyonu ya tamamen yapılır ya hiç yapılmaz; aynı sipariş ikinci kez rezervasyon açamaz.
- Kesinleştirme ve serbest bırakma tekrar çağrılırsa bir şey değişmez; serbest kalmış rezervasyon kesinleştirilemez, kesinleşmiş rezervasyon serbest bırakılamaz.
- Süresi dolan rezervasyonları serbest bırakan bir zamanlanmış görev gerekir (`ReservationExpiryJob`).
