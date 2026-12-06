# BHR — tasarim-v2, Round 2 fix log (commit 0d30aa3, dal tasarim-v2-duzeltme)

## Applied
- M1 arayuz.js: aria-invalid + aria-describedby (benzersiz id), gönderimde ilk hatalı alana odak, ValidityState'ten Türkçe mesaj; kart-form `son4`'e `title="4 rakam girin."`.
- M2 harcama-profilim: Beklenen `borderDash` kaldırıldı; not "Gerçek çizgisinin kesikli son parçası".
- M3 iki grafik: `Chart.defaults.locale='tr-TR'`; profil y ekseni ve tooltip `toLocaleString('tr-TR')` + ₺; rapor tooltip `%4,26`.
- M4 JetBrains Mono 400 woff2 (latin + latin-ext, unicode-range) + OFL lisansı `css/fonts/`; `--mono` ilk sırada; 12px.
- M5 `.badge`: `--vurgu-zemin` zemin, `--vurgu` yazı, `--r-k` köşe (sınıf adı aynı, e2e regex'i geçer).
- M6 td 12px, ozellik th 12px, buton gap 8, input margin 8, ipucu/alan-hata 4, rozet 0 8, badge 0 4 / margin 8, senaryo p 4, marka ikon 12.
- M7 IBAN `replaceAll` kart-form ve harcama-profilim seçimlerinde; kural-liste eşik `formatDecimal` (kural-duzenle input değeri değişmedi).
- M8 Üç ana sayfadan link listesi kaldırıldı; müşteri: yalnız okunmamış bildirim satırı (badge) / "yok" metni + kısa açıklama; analist/admin: kısa iş akışı metni.
- M9 Alarm listesinde `tr data-href` (aynı URL) + JS ile tüm satır tıklanabilir; DEMO.md 71 artık doğru. DEMO.md 73 "Sağ üstteki".
- N1 Menü = h1 = sekme adı (Kullanıcılar, İşyerleri, Kartlar, Kurallar, Model, Raporlar, Fraud Halkası, İşlem Geçmişim, Bildirimlerim, Ayarlarım); DEMO.md 78/95 eşlendi; giriş "E-posta"; kart maskesi `•••• 1111`.
- N2 `strong, b { font-weight: 600 }`.
- N3 Alarm detay başlığında "müşteri · işyeri · tutar"; BEKLIYOR iken karar formları (değişmeden) `.sayfa-baslik .aksiyon` içinde; açıklama notu altta.
- N4 Sprite'tan arrow-left, circle-alert, inbox çıkarıldı (19 sembol).

## Adjusted
- M9: İşlem tablolarında (islemlerim, alarm detay son işlemler) satır tıklaması yok — işlem detay adresi yok, yeni URL kural dışı. ELESTIRI.md Tur 4'te yazıldı.

## Declined / Deferred
- none

## Doğrulama (ölçülen)
- demo-reset + `mvn package` → 36 test, 0 hata.
- Temiz: sayfa-kontrol 37/37; ALARM_ID=1 37/39 (belgelenen iki 302). demo-e2e 28/28 (rozet 1). Sonra ALARM_ID=1 39/39.
- Playwright (en-US tarayıcı, `scratchpad/pw/dogrula.js`): y ekseni `14.000 ₺`; Beklenen düz; tooltip `Gerçek: 12.485,55 ₺ | …`; Müşteri hücresine tıklama → `/analist/alarmlar/1`; boş form → odak ilk alanda, aria-invalid, describedby "Bu alan zorunlu.".
- Dış kaynak grep: 0 satır.
