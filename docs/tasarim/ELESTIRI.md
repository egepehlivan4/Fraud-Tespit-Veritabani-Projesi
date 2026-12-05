# Arayüz eleştirisi — tasarim-v2 öncesi

Kaynak: `docs/tasarim/once/` altındaki ekran görüntüleri (Playwright, 1440×900, demo verisi + `demo-e2e.sh` sonrası).

## "AI yapımı şablon" gibi duran noktalar

1. **Giriş sayfası bir pazarlama "hero"su.** Sol yarı lacivert gradyan panel; büyük serif slogan
   ("Şüpheli işlemleri *anında* yakalayın.") ve altın renkli vurgulu kelime, madde işaretli özellik
   listesi. Sağda büyük yumuşak gölgeli, yuvarlak köşeli bir kart. Bir iç araçta bunların hiçbiri gerekmez.
2. **İki vurgu rengi.** Lacivert ve altın birlikte kullanılmış: menünün altındaki altın şerit, her kartın
   üst kenarındaki altın çizgi, altın renkli logo noktası, altın "Çıkış" yazısı, altın alt çizgili linkler.
3. **İki font ailesi, ikisi de yerel değil.** Başlıklar serif (sistemin Georgia/Charter fontu), gövde
   sistem sans-serif. Görünüm makineye göre değişiyor; "editoryal" serif başlık finans paneline uymuyor.
4. **Ana sayfalar boş bir karşılama alanı ve kart ızgarası.** "Hoşgeldin, …" büyük başlığı,
   "Rolün: ADMIN" satırı, ardından menüdeki bağlantıları tekrarlayan 5'li kart ızgarası. Her kartın
   gölgesi ve altın üst kenarı var. Sayfanın yarısı boş.
5. **Her şey ayrı bir kartta.** Filtre çubuğu, her tablo, simülatördeki dört senaryo, serbest işlem
   formu: hepsi beyaz, yuvarlak köşeli, gölgeli kutular. Bej (#f3f2ef) zemin üstünde kutu kutu duruyor.
6. **Renkli rozet enflasyonu.** İşlem geçmişinde her satırda yeşil "Onaylandı" rozeti var; normal
   durum da renkli. Kırmızı/yeşil anlam taşımaktan çıkıp dekor oluyor.
7. **Rakamlar okunmuyor.** Tutarlar `49885.00 TL`, `90.00 TL`: binlik ayıracı yok, ondalık nokta, sola
   hizalı, sabit genişlikli rakam yok. IBAN 26 hane bitişik (`TR0000…0003`), kart sadece `1111`.
   Tarihler `05.12.2026 22:41`.
8. **Gezinme yatay ve kalabalık.** Admin menüsünde 10 bağlantı tek satırda; her sayfanın başında
   ayrıca "← Admin ana sayfa" geri linki var. Sayfa başlığında açıklama ve sağda ana aksiyon yok;
   "+ Yeni kullanıcı ekle" metin linki olarak tablonun üstünde kalmış.
9. **Tablo başlıkları büyük harf + harf aralığı.** `TARİH · İŞYERİ · KART` şablon kitlerinin tipik
   başlık stili; ayrıca başlık satırında gri zemin.
10. **Formlarda yardımcı metin etikete gömülü.** Simülatörde etiket iki satırlık bir cümle
    ("Saat — tarih her zaman bugün (05.12.2026), şu andan ileri bir saat seçilemez (boş bırakılırsa şimdi)");
    italik gri notlar. Hata mesajı alanın altında değil, tarayıcı balonunda.
11. **Boş durum yok.** Boş tablo sadece başlık satırı olarak kalıyor (ör. filtre sonucu boş alarm listesi).
12. **İkon yok ama ok karakterleri var.** `←`, `→`, `»` metin karakterleriyle gezinme; tutarsız.
13. **Grafikler varsayılan Chart.js görünümünde.** Altın dolu çubuklar ve yuvarlatılmış köşeler; profil
    grafiğinde lacivert + yeşil + kırmızı üç renk, belirgin ızgara çizgileri.

## Uygulanan tasarım sistemi (özet)

- Renk: nötr gri skala + tek vurgu (koyu lacivert `#1f3a68`). Kırmızı/yeşil/sarı yalnız durum rozetlerinde
  ve uyarılarda. Zemin beyaz, kenar menüsü çok açık gri.
- Tipografi: Inter (yerel woff2: 400/500/600, Türkçe karakterli). Boyutlar 12/14/16/20/24.
- Kenarlık 1px açık gri, yarıçap 4–6px, gölge yok.
- Rakam: `tabular-nums`, tutarlar sağa hizalı `12.345,67 ₺`; IBAN ve kart monospace, 4'erli grup;
  tarih `05 Ara 2026, 14:10`.
- Düzen: solda sabit kenar menü (rol bazlı, Lucide ikonları yerel SVG), sayfa başlığı + açıklama + sağda
  ana aksiyon.

## Kendi eleştirim — taslaktan sonra yapılan turlar

**Tur 1 (taslak):**
- İkonlar görünmüyordu: sprite üretilirken lisans yorumu yanlış ayrıştırılmıştı; düzeltildi.
- Kenar menü uzun sayfalarda aşağı uzanmıyordu; ızgara düzenine ve yapışkan iç sütuna geçildi.
- "Hızlı Senaryolar" başlığı alt metniyle çakışıyordu; düzeltildi.
- Grafikteki ay etiketleri eğikti; düzeltildi.

**Tur 2:**
- Rapor grafiğinde 10 çubuğun yalnızca 5'inin etiketi okunuyordu; yatay çubuk grafiğe geçildi.
- "Onaylandı" gibi normal durumlar hâlâ her satırda rozet olarak duruyordu; artık düz gri metin.
  Rozet yalnız anlam taşıyan durumlarda (BLOKE, FRAUD, İade edildi…).
- Denetim log'da tarih iki satıra bölünüyordu; düzeltildi.

**Tur 3:**
- Harcama grafiğinde ay etiketleri atlanıyordu; tüm aylar gösteriliyor.

## Bilerek bırakılanlar (yalnız görünüm değişikliği kuralı yüzünden)

- Bildirim metni ("05.12 22:50 tarihli 90.00 TL işlemi…") veritabanı fonksiyonunda üretiliyor;
  biçimini değiştirmek DB değişikliği gerektirir.
- Ana sayfalarda metrik yok, kısayol listesi var: controller'lar ana sayfaya veri göndermiyor.
- Alan altı hata mesajı tarayıcı doğrulamasından gelir (`js/arayuz.js`). Sunucu hataları
  (ör. yetersiz bakiye) formun üstünde gösterilir; controller alan bazlı hata üretmiyor.
