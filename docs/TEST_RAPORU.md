# Test Raporu — Fraud Tespit Sistemi (v2.1 testi + v2.2 düzeltmeleri)

Tarih: 22.12.2026, 10:45–10:55 (gündüz; GECE kuralı yalnız elle verilen saatlerle test edildi).
Ortam: macOS, PostgreSQL 16.16, Maven 3.10.1 (JDK 27 ile derlendi, `java.version` 21), Spring Boot 3.3.5.
Yöntem: repo `/tmp/ft-test`'e yeniden klonlandı, boş `frauddb_test` veritabanı açıldı. Veritabanı testleri psql ile,
her senaryo kendi `BEGIN … ROLLBACK`'i içinde yapıldı. Arayüz testleri çalışan uygulamaya curl ile yapıldı:
her rol için ayrı çerez, CSRF token'ı ve `Accept: text/html` ile, yani tarayıcının gönderdiği isteklerin aynısı.
HTML5 form doğrulaması (`required`, `min`) curl'de çalışmaz. Bu yüzden "geçersiz giriş" satırları sunucu tarafını test eder.
Tarayıcının da engellemediği durumlar ayrıca belirtildi.

Kanıt türü: **ölçüldü** = bu oturumda komut çıktısıyla görüldü; **kodda okundu** = çalıştırılmadı, koddan çıkarıldı.


---

## 0. v2.2 sonrası durum (22.12.2026)

Bu raporun §1–§4'ü v2.1 (8d5f748) üzerinde yapılan testtir. Bulgular `v2.2-duzeltmeler` dalında
düzeltildi: `6bd1235` (kritik), `766f7f0` (küçükler), `b6ced6b` (belgeler), sonra iki inceleme turu (BHR + Codex):
`6ae1791` (procedure ile trigger mesajları ayrıldı) ve bunu izleyen commit (iade idempotent, bozuk tarih 400).
Aşağıdaki ölçümler bu son commit'in kodu üzerinde alındı: `scripts/demo-reset.sh` → `mvn test` →
`db/demo_test.sql` + `db/normalizasyon.sql`; ardından ikinci bir reset yapıldı ve DEMO.md 1–8 akışı, kritik senaryo ve bozuk
tarih arayüzden (curl, yukarıdaki yöntemle) yeniden oynandı. DEMO 9–12 ve küçük düzeltmelerin arayüz kontrolleri
`766f7f0` üzerinde yapıldı; sonraki commit'ler o kodlara dokunmadı.

| Kontrol | Sonuç |
|---|---|
| `mvn test` | **44 test, 0 hata** (Regresyon 18, Crud 14, RolYetki 5, VeriHatasiCozumleyici 3, MusteriIslem 2, AdminSimulator 2). Yeni 10 test |
| Yeni 3 çift iade testi eski şemada (8d5f748'in `fraud_db.sql`'i) | Üçü de **düştü**: testler hatayı gerçekten yakalıyor. `fraudSonucuIkiKezUygulansaBileParaBirKezIadeEdilir` da idempotent olmayan eski fonksiyonda düştü (beklenen 49750, gelen 58750) |
| `normalizasyon.sql`, `demo_test.sql` | İkisi de exit 0. demo_test adım 6 (doğrudan UPDATE, trigger): "Alarm 17 zaten FRAUD olarak kapatılmış"; adım 6b (procedure): "Alarm 17 için zaten karar verilmiş (FRAUD)" (alarm id'si sequence'e göre değişir) |
| DEMO.md 1–12 | Bütün mesajlar ve sayılar tuttu (105 / 49.885,00 ₺ / 75 / 30 / 16000→20000 / rapor 2 satır). 9–10. adımlarda yeni metinler DEMO.md ile birebir |
| Menü sayfaları (3 rol, form ve düzenle sayfaları, alarm detayı) | 20 sayfanın 20'si 200 |

| Bulgu | Durum | Arayüzde görülen (ölçüldü) |
|---|---|---|
| **H-1** çift iade | **DÜZELDİ** | 7. adımdan sonra aynı FRAUD tekrar → "Alarm 2 için zaten karar verilmiş (FRAUD)", Zeynep 20000 kaldı. Müşterinin kapattığı alarm 1'e analist FRAUD → "Alarm 1 için zaten karar verilmiş (FRAUD)", Ayşe'nin bakiyesi değişmedi, `karar_veren_id` 3 kaldı. Olmayan alarm (999) → ekranda "Alarm bulunamadı." (procedure "Alarm 999 bulunamadı" der, ama yönlendirilen detay sayfası kendi mesajını gösterir). Trigger ayrıca doğrudan UPDATE'i reddeder (test + demo_test adım 6). Kök neden de kapatıldı: `fn_fraud_sonucu_uygula` yalnız ONAYLANDI işlemi reddedip iade eder; doğrudan iki kez çağrılsa bile para bir kez iade edilir (test) |
| H-2 / B-2 reset uyarısı | DÜZELDİ | README Kurulum + Testler, DEMO.md sonu |
| H-3 eşikler | DÜZELDİ | Alarm eşiği 0 / −5 → "Girilen değer izin verilen aralığın/listenin dışında." (`CHECK (deger > 0)`). HIZ eşiği boş → "HIZ kuralı için 0'dan büyük bir eşik girilmeli."; yeni IMKANSIZ_SEYAHAT eşiksiz → aynı tür mesaj |
| H-4 boş değerler | DÜZELDİ | İşyeri / kural / kullanıcı adı "   " → "Ad boş bırakılamaz." (`CHECK (btrim(ad) <> '')` + form `pattern`). Boş şifre → "Şifre boş olamaz." "epostadegil" → "Geçerli bir e-posta adresi girin." |
| H-5 olmayan id | DÜZELDİ | İşyeri sil/güncelle, kural sil, kullanıcı sil/güncelle (id 999) → "… bulunamadı." |
| H-6 pasif kullanıcı | KISMEN | Giriş → `/login?pasif`, "Hesabınız pasif durumda. Yöneticiye başvurun." Açık oturumun sürmesi düzeltilmedi, DEMO.md 9'da yazılı. Not: Spring Security pasifliği şifreden önce kontrol eder; pasif hesapta şifre yanlış olsa da bu mesaj çıkar (hesabın pasif olduğu şifresiz öğrenilebilir; demo için bilinçli, `SecurityConfig` yorumunda yazılı) |
| H-7 Whitelabel | DÜZELDİ | Girişli `/` → rolün ana sayfası. `?bas=abc` (İşlemlerim ve Raporlar) → 400 "Sayfa bulunamadı veya istek geçersiz" (`@DateTimeFormat` ile bağlama; önceki koşuda 500'dü). `?sayfa=abc` ve `/yok` → aynı 4xx sayfası (`error/4xx.html`, `5xx.html`). Geçerli tarih filtresi ve sayfalama bağlantısı çalışıyor |
| H-8 mesajlar | DÜZELDİ | Kategori 99 ve Kızılay Market silme → "İşlem yapılamadı: bu kayıt başka bir tabloda kullanılıyor ya da seçilen bağlantılı kayıt yok." 150 karakter ad → "Girilen değer çok uzun." Karar vermiş analist → "…geçmiş kayıtları (işlem ya da alarm kararı)…" |
| H-9 e-posta büyük/küçük harf | DÜZELDİ (v2.3) | `UNIQUE(email)` kısıtı kaldırıldı, yerine `kullanici_email_uk` = `UNIQUE INDEX … (lower(email))` (tek benzersizlik kuralı). Giriş `lower(k.email) = lower(?)` arar. Ölçüldü: `Ayse@Demo.com` ekleme → "Bu değer zaten kullanılıyor, benzersiz olmalı."; `AYSE@DEMO.COM` ile giriş → /musteri (Ayşe Yılmaz). Test: `yalnizBuyukKucukHarfiFarkliEmailReddedilir` (v2.2 şemasında düşüyor). `mvn test` 45/45 |
| H-10 rol değişikliği | DÜZELDİ | Müşteri→analist ve analist→müşteri → "Müşteri rolü sonradan değiştirilemez; yeni kullanıcı ekleyin." ANALIST↔ADMIN serbest (kodda okundu, denenmedi) |
| D-3 DEMO 2. adım | DÜZELDİ | "0 dk / 10 dk" açıklaması eklendi |
| D-4 / D-7 kilit iddiası | DÜZELDİ | H-1 ile iddia doğru oldu. `fraud_db.sql` 3.3 ve 4.1 yorumları, ISTER_KONTROL güncellendi |
| D-5 BCNF isyeri | DÜZELDİ | `normalizasyon.sql`: ad'ın benzersizliği bu çalışmanın varsayımı; asıl şemada anahtar yalnız id. `fraud_db.sql` isyeri yorumu |
| D-6 toplam_puan gerekçesi | DÜZELDİ | Gerekçe artık "puana göre sıralama, her satırda JOIN + SUM yapmamak" (`normalizasyon.sql` + `fraud_db.sql`) |
| D-8 DEMO 9. adım | DÜZELDİ | "Yeni giriş denemesinde … açık oturumu çıkışa kadar sürer" |
| B-1 README | KISMEN | Ön koşullar (JDK 21, Maven 3.9+, PostgreSQL 16) eklendi. `DB_ADI` / `SPRING_DATASOURCE_URL` (başka adlı DB) hâlâ belgelenmedi (istenmedi) |

**Güncel ister durumu:** 10 isterin 10'u KARŞILANIYOR (§1'deki kanıtlar geçerli). §1'in "zayıf yan" sütunundaki maddelerden açık kalanlar yalnız şunlar: DB adının `application.yml`'de sabit olması ve README'de başka DB'nin nasıl verileceğinin yazmaması (B-1), pasif kullanıcının açık oturumu (H-6) ve aşağıdaki bilinçli olarak yapılmayan değişiklikler.

Kullanıcı kararıyla yapılmayanlar: ad CHECK'leri `btrim(ad) <> ''` olarak kalır (yalnız sekme/satır sonundan oluşan ad kabul edilir); `fn_fraud_sonucu_uygula`'ya "FRAUD kararı yoksa iade etme" koruması eklenmedi ("yalnız ONAYLANDI işlem iade edilir" kuralı yeterli görüldü). İsteğe bağlı olarak kural eşiği için DB
seviyesinde `CHECK (kod IN ('GECE','YENI_ISYERI') OR esik > 0)`; şu an yalnız uygulama ve form kontrol ediyor.

Not: `btrim` yalnız boşluk karakterini kırpar; yalnız sekme/satır sonundan oluşan bir ad DB CHECK'inden geçer. Tarayıcıdaki
`pattern=".*\S.*"` bunu engeller; curl ile gönderilirse kabul edilir.

---

## 1. İster tablosu (v2.1 testi — güncel durum için §0)

| # | İster | Durum | Kanıt | Zayıf yan |
|---|---|---|---|---|
| 1 | PostgreSQL | KARŞILANIYOR | `db/fraud_db.sql` boş DB'ye hatasız yüklendi (ölçüldü). `application.yml` → `jdbc:postgresql://…/frauddb` | DB adı `application.yml`'de sabit (bkz. B-1) |
| 2 | Java | KARŞILANIYOR | `pom.xml` (`java.version` 21, Spring Boot 3.3.5), `src/main/java/com/fraud/detector/` | — |
| 3 | Web veya masaüstü uygulama | KARŞILANIYOR | Thymeleaf + Spring MVC. Üç rolün menüsündeki 20 sayfa HTTP 200 döndü (ölçüldü) | Giriş yapmışken `/` → Whitelabel 404 (H-7) |
| 4 | En az 3 nesnede arayüzden tam CRUD | KARŞILANIYOR | Kullanıcı, İşyeri, Kural: ekle/listele/güncelle/sil arayüzden yapıldı. Hem gerçek silme hem FK nedeniyle pasif yapma çalıştı (ölçüldü, §2.3). `CrudTest` 9/9 | Sunucu tarafında doğrulama yok: yalnız boşluktan oluşan ad kabul ediliyor (H-4), olmayan id için "güncellendi/silindi" mesajı çıkıyor (H-5) |
| 5 | Stored procedure | KARŞILANIYOR | `sp_alarm_karar`, `sp_musteri_teyit`. Java'dan `CALL` (`AlarmRepository.karar`, `.teyitEt`). Ekranlar: Alarm detay, Onay Bekleyenler (ölçüldü) | **`sp_alarm_karar` kapalı alarma aynı kararı tekrar uygulayıp parayı ikinci kez iade ediyor (H-1, KRİTİK)** |
| 6 | Trigger | KARŞILANIYOR | `trg_islem_on_kontrol`, `trg_islem_risk`, `trg_alarm_kilit`. `information_schema.triggers` → 3 (ölçüldü). 5 kural ve eşik doğru çalışıyor (§2.2) | `trg_alarm_kilit` yalnız *farklı* duruma geçişi engelliyor (H-1'in kök nedeni) |
| 7 | Normalizasyon | KARŞILANIYOR | `db/normalizasyon.sql` 1NF→4NF. İki kez üst üste hatasız çalıştı. Kayıpsız birleşim kontrolü `birebir_ayni = t` (ölçüldü) | BCNF adımı `isyeri.ad`'ı aday anahtar sayıyor, ama asıl şemada UNIQUE değil. `toplam_puan` gerekçesi zayıf (D-5, D-6) |
| 8 | Kullanıcı giriş paneli | KARŞILANIYOR | `/login` (Spring Security form login), role göre yönlendirme: musteri→`/musteri`, analist→`/analist`, admin→`/admin` (ölçüldü). Yanlış şifre ve olmayan kullanıcı → "E-posta veya şifre hatalı." | Pasif kullanıcıya da "şifre hatalı" deniyor. Pasif yapılan kullanıcının açık oturumu çalışmaya devam ediyor (H-6) |
| 9 | En az 2 kullanıcı tipi | KARŞILANIYOR | 3 rol (`rol` tablosu). URL bazlı yetki: 13 yasak GET 403 sayfası döndü, 3 yetkisiz/CSRF'siz POST 403 döndü (ölçüldü). `RolYetkiTest` 5/5 | — |
| 10 | Sorgulara arayüzden erişim | KARŞILANIYOR | `fn_alarm_aciklama` → Alarm detay "Kural Kırılımı". `fn_rapor_sehir_kategori` → Raporlar. Alarm listesi (durum filtresi), İşlemlerim (kart/tarih filtresi, sayfalama), Onay Bekleyenler (ölçüldü) | Elle bozulmuş tarih parametresi Whitelabel 500 veriyor (H-7) |

---

## 2. Test edilen senaryolar (v2.1 testi)

### 2.1 Temiz kurulum

| Senaryo | Beklenen | Gerçekleşen | Sonuç |
|---|---|---|---|
| `git clone` → `/tmp/ft-test` | Yerel repo ile aynı | `diff -rq` fark yok, HEAD 8d5f748 | GEÇTİ |
| `createdb frauddb_test` + `DB_ADI=frauddb_test scripts/demo-reset.sh` | Hatasız yükleme | Tamamlandı (yalnız "schema fraud does not exist, skipping" NOTICE'ı) | GEÇTİ |
| `db/normalizasyon.sql` (2 kez) | Hatasız, tekrar çalıştırılabilir | İkisi de exit 0. 4NF kontrolü 6=6 `t` | GEÇTİ |
| `db/demo_test.sql` | Hatasız, sonda ROLLBACK | exit 0. Alarm 115 ve 90 puan, iki "Beklenen hata" NOTICE'ı, rapor 2 satır | GEÇTİ |
| `mvn spring-boot:run` (test DB'ye) | Açılır | Yalnız `SPRING_DATASOURCE_URL` ortam değişkeniyle mümkün oldu. README bunu anlatmıyor | GEÇTİ (README eksik, B-1) |

### 2.2 Veritabanı (psql, her satır ayrı transaction + ROLLBACK)

Nesne sayıları (`information_schema`, ölçüldü): **12 tablo, 3 trigger, 2 procedure** — README/CLAUDE.md ile aynı.
Fonksiyon sayısı 13: 3'ü trigger fonksiyonu, 5'i kural fonksiyonu, `fn_mesafe_km`, `fn_rol_var_mi`,
`fn_fraud_sonucu_uygula`, `fn_alarm_aciklama`, `fn_rapor_sehir_kategori`.

Bütün senaryolar kart 1 (Ayşe, Ankara) ile ve bugün yapılan işlemlerle denendi; farklı olanlar satırda belirtildi.

| Senaryo | Beklenen | Gerçekleşen | Sonuç |
|---|---|---|---|
| Taban: bilinen işyeri, 14:00, 100 TL | 0 puan, alarm yok | 0, alarm yok | GEÇTİ |
| GECE 05:59 | +20 | GECE:20 | GEÇTİ |
| GECE 06:00 (eşiğin hemen üstü) | 0 | 0 | GEÇTİ |
| GECE 00:00 | +20 | GECE:20 | GEÇTİ |
| YUKSEK_TUTAR: ortalama×5 + 0,01 (ortalama 298,90) | +40 | YUKSEK_TUTAR:40 | GEÇTİ |
| YUKSEK_TUTAR: ortalama×5'in hemen altı | 0 | 0 | GEÇTİ |
| YUKSEK_TUTAR: geçmişi 2 işlem olan yeni kart, ortalamanın 100 katı | 0 (en az 3 geçmiş gerekli) | 0 | GEÇTİ |
| YENI_ISYERI: kart 1, Kadıköy Market | +15 | YENI_ISYERI:15 | GEÇTİ |
| YENI_ISYERI: kart 1, Kızılay Market (bilinen) | 0 | 0 | GEÇTİ |
| HIZ: 13:50:00, 13:55, 14:00 (pencerenin tam sınırı) | 3. işlemde +30 | HIZ:30 | GEÇTİ |
| HIZ: 13:49:59, 13:55, 14:00 | 0 | 0 | GEÇTİ |
| IMKANSIZ_SEYAHAT: Ankara 13:00 → İzmir 13:34 (520,5 km, 918 km/sa) | +60 (+15 yeni işyeri) | 75, alarm | GEÇTİ |
| IMKANSIZ_SEYAHAT: Ankara 13:00 → İzmir 13:35 (892 km/sa) | 0 (+15 yeni işyeri) | 15, alarm yok | GEÇTİ |
| IMKANSIZ_SEYAHAT: Ankara → Ankara, 1 dk | 0 (50 km altı) | 0 | GEÇTİ |
| Alarm eşiği: GECE puanı 59 yapılıp gece işlemi | 59, alarm yok | 59, alarm yok | GEÇTİ |
| Alarm eşiği: GECE puanı 60 yapılıp gece işlemi | 60, alarm var | 60, alarm var | GEÇTİ |
| Alarm eşiği, puan değiştirmeden: Zeynep İzmir → Online Mağaza (İst.) 5 dk | 60 (IMKANSIZ), alarm | 60, alarm | GEÇTİ |
| on_kontrol: BLOKE kart | Red | "Kart BLOKE durumda, işlem reddedildi" | GEÇTİ |
| on_kontrol: bakiye + 0,01 TL | Red | "Yetersiz bakiye (50000.00 TL)" | GEÇTİ |
| on_kontrol: tam bakiye (50000) | Kabul, bakiye 0 | Kabul, kalan 0,00 | GEÇTİ |
| on_kontrol: olmayan kart (999) | Red | FK hatası 23503 | GEÇTİ |
| sp_alarm_karar FRAUD | Alarm FRAUD, kart BLOKE, işlem REDDEDILDI, 90 iade | FRAUD / BLOKE / REDDEDILDI, 49830 → 49920 | GEÇTİ |
| sp_alarm_karar TEMIZ | Alarm TEMIZ, kart AKTIF, iade yok | TEMIZ / AKTIF / ONAYLANDI, bakiye değişmedi | GEÇTİ |
| sp_alarm_karar: müşteri (id 3) karar verir | Red | "Bu işlem için analist yetkisi gerekli" | GEÇTİ |
| sp_alarm_karar: geçersiz karar "BELKI" | Red | "Geçersiz karar: BELKI" | GEÇTİ |
| sp_alarm_karar: FRAUD alarmına TEMIZ | trg_alarm_kilit reddeder | "Alarm 6 zaten FRAUD olarak kapatılmış" | GEÇTİ |
| sp_alarm_karar: TEMIZ alarmına FRAUD | Red | "Alarm 7 zaten TEMIZ olarak kapatılmış" | GEÇTİ |
| **sp_alarm_karar: FRAUD alarmına tekrar FRAUD** | Red | **Kabul edildi, 90 TL ikinci kez iade edildi (49920 → 50010)** | **KALDI** |
| **sp_musteri_teyit "ben yapmadım" sonrası analist FRAUD** | Red | **Kabul edildi, ikinci iade (49920 → 50010)** | **KALDI** |
| sp_alarm_karar: TEMIZ alarmına tekrar TEMIZ | Red | Kabul edildi, `karar_veren_id` 1 → 2 sessizce değişti | KALDI |
| sp_alarm_karar: olmayan alarm (99999) | Hata | Hatasız bitti (0 satır güncellendi) | KALDI (küçük) |
| sp_musteri_teyit "ben yaptım" | TEMIZ, teyit=t, kart AKTIF, iade yok | TEMIZ / t / AKTIF / ONAYLANDI | GEÇTİ |
| sp_musteri_teyit "ben yapmadım" | FRAUD, teyit=f, BLOKE, REDDEDILDI, 90 iade | FRAUD / f / BLOKE / REDDEDILDI, 49920 | GEÇTİ |
| sp_musteri_teyit: başkasının alarmı (Mehmet → Ayşe) | Red, alarm BEKLIYOR kalır | "Bu alarm size ait değil veya zaten kapatılmış", BEKLIYOR | GEÇTİ |
| sp_musteri_teyit: kapalı alarm | Red | Aynı mesaj | GEÇTİ |
| CHECK: tutar −5 / 0 | Red | 23514 `islem_tutar_check` (ikisi de) | GEÇTİ |
| CHECK: islem.durum, kart.durum, alarm.durum geçersiz | Red | 23514 (üçü de) | GEÇTİ |
| CHECK: kural kodu "BILINMEYEN", puan 101 | Red | 23514 (ikisi de) | GEÇTİ |
| CHECK: negatif bakiye | Red | 23514 `hesap_bakiye_check` | GEÇTİ |
| FK: işlemi olan işyeri / kart / kullanıcı silme | Red | 23503 (üçü de) | GEÇTİ |
| FK: işlemsiz işyeri (Konyaaltı Restoran) silme | Kabul | Kabul | GEÇTİ |
| UNIQUE: aynı email | Red | 23505 `kullanici_email_key` | GEÇTİ |
| UNIQUE: `AYSE@demo.com` (yalnız büyük harf farkı) | Red beklenirdi | Kabul edildi (H-9) | KALDI (küçük) |
| Admin GECE puanı 25 → sonraki gece işlemi | 25 | GECE:25 | GEÇTİ |
| Admin HIZ eşiği 2 → 2. işlem | +30 | HIZ:30 | GEÇTİ |
| Admin ALARM_ESIK 100 → 75 puanlık işlem | Alarm yok | Alarm yok | GEÇTİ |
| Admin GECE pasif → gece işlemi | 0 | 0 | GEÇTİ |
| Admin HIZ eşiği boş (NULL) → 3 işlem | Hata ya da uyarı beklenirdi | Kural sessizce hiç tetiklenmiyor, listede "aktif" görünüyor (H-3) | KALDI (küçük) |
| Admin ALARM_ESIK 0 → 0 puanlık normal işlem | Doğrulama beklenirdi | Her işlem alarm açıyor (H-3) | KALDI (küçük) |
| Senaryolardan sonra veri | Değişmemiş olmalı | 270 işlem, 0 alarm, bakiye toplamı 100000, 3 kart AKTIF | GEÇTİ |

### 2.3 Uygulama

| Senaryo | Beklenen | Gerçekleşen | Sonuç |
|---|---|---|---|
| `mvn test` (temiz test DB) | Hepsi geçer | 34 test (13 + 9 + 5 + 3 + 2 + 2), 0 hata, 0 atlanan | GEÇTİ |
| `mvn test` (demo oynandıktan sonra, reset yok) | — | 15 test başarısız (13 hata + 2 başarısız). Neden: Ayşe'nin kartı BLOKE | Bilgi (B-2) |
| Menü sayfaları: müşteri 4, analist 3, admin 13 (form ve düzenle sayfaları dahil) | 200, hata yok, tablo dolu | 20 sayfanın hepsi 200, Whitelabel ya da hata metni yok | GEÇTİ |
| Statik dosyalar (css, js, font, svg) girişsiz | 200 | 200 | GEÇTİ |
| Girişsiz 14 sayfa | `/login`'e yönlenir | 14'ü de 302 → `/login` | GEÇTİ |
| Müşteri → `/admin`, `/admin/kullanicilar`, `/admin/kurallar/1/duzenle`, `/analist`, `/analist/alarmlar`, `/analist/raporlar` | 403 sayfası | 6'sı da "Bu sayfaya erişim yetkiniz yok (403)" | GEÇTİ |
| Analist → `/admin`, `/admin/kurallar`, `/admin/islem-simulatoru`, `/musteri`, `/musteri/harcama-yap` | 403 | 5'i de 403 | GEÇTİ |
| Admin → `/musteri`, `/musteri/islemlerim` | 403 | İkisi de 403 | GEÇTİ |
| Müşteri POST `/admin/isyeriler/8/sil`; analist POST `/admin/kurallar/1/sil` | 403, veri değişmez | 403, işyeri duruyor, kural aktif | GEÇTİ |
| CSRF token'sız POST | 403 | 403 | GEÇTİ |
| IDOR: Mehmet, Zeynep'in kartıyla (kartId=3) harcama | Red, işlem eklenmez | "Bu kart size ait değil.", işlem sayısı 281 → 281 | GEÇTİ |
| IDOR: Mehmet `/musteri/islemlerim?kartId=3` | Boş | Zeynep'in işlemi görünmüyor | GEÇTİ |
| IDOR: Ayşe, Mehmet'in alarmına "Ben yaptım" | Red | "Bu alarm size ait değil veya zaten kapatılmış", BEKLIYOR | GEÇTİ |
| Yanlış şifre / olmayan email | Giriş yok | `/login?error`, "E-posta veya şifre hatalı." | GEÇTİ |
| Pasif kullanıcı (Deniz) girişi | Giriş yok | Giriş yok. Mesaj "şifre hatalı" (H-6) | GEÇTİ |
| Zeynep oturum açıkken pasif yapılıyor | Oturum kapanmalı | `/musteri` 200, harcama formu çalışıyor (H-6) | KALDI (küçük) |
| Harcama tutarı −5, 0, 0.001 | Anlaşılır hata | "Girilen değer izin verilen aralığın/listenin dışında." | GEÇTİ |
| Harcama tutarı 999999 | Anlaşılır hata | "Yetersiz bakiye (29640.00 TL)" | GEÇTİ |
| Harcama tutarı "abc" ya da boş | Anlaşılır hata | Whitelabel 400 (tarayıcıda `type=number` + `required` bunu engelliyor) | GEÇTİ (yalnız curl ile) |

**DEMO.md (arayüzden, 10:50–10:52):**

| Adım | DEMO.md'de yazan | Ekranda görülen | Sonuç |
|---|---|---|---|
| 1 | 50.000,00 ₺, •••• 1111 AKTIF, "Onayınızı bekleyen işlem yok." → 35 ₺ → "İşlem onaylandı.", İşlemlerim'de en üstte | Aynısı | GEÇTİ |
| 2 | "Risk puanı: 105 … İmkânsız seyahat (+60), Kısa sürede çok işlem (+30), İlk kez kullanılan işyeri (+15). Alarm açıldı." | Birebir aynı (id=273) | GEÇTİ |
| 3 | "Onayınızı bekleyen işlemler var [1]", onay kutusu, "Kartınız bloke edildi, tutar hesabınıza iade edildi.", BLOKE, 49.885,00 ₺ | Aynısı (`confirm(...)` var) | GEÇTİ |
| 4 | "Kart BLOKE durumda, işlem reddedildi" | Aynısı | GEÇTİ |
| 5 | "Risk puanı: 75 … Ortalamanın üzerinde tutar (+40), Gece saatinde işlem (+20), İlk kez kullanılan işyeri (+15). Alarm açıldı." | Birebir aynı. Gelecek saat (23:59) → "Seçilen saat şu andan ileri olamaz." | GEÇTİ |
| 6 | "Risk puanı: 30 … Kısa sürede çok işlem (+30). Alarm açılmadı." | Birebir aynı | GEÇTİ |
| 7 | BEKLIYOR filtresinde Zeynep / Trabzon Kuyumcu / 4.000,00 ₺ / 75; kırılım 40-20-15; "Karar kaydedildi: FRAUD"; butonlar kaybolur; 4000 iade | Aynısı. Bakiye 16000 → 20000, kart BLOKE, işlem REDDEDILDI | GEÇTİ |
| 8 | En üstte İzmir/Elektronik (1, 1) ve Trabzon/Kuyumcu (1, 1); admin Alarmlar ve Raporlar'a girer | Aynısı. Admin için ikisi de 200 | GEÇTİ |
| 9 | Deniz ekle → "Kullanıcı eklendi."; 5.000,00 ₺, kart AKTIF; 120 ₺ → "İşlem onaylandı."; Düzenle → "Kullanıcı güncellendi."; Sil → "…pasif duruma alındı."; yeni ANALIST sil → "Kullanıcı tamamen silindi." | Hepsi aynı. Şifre `{bcrypt}` ile saklandı, ANALIST'e hesap açılmadı | GEÇTİ |
| 10 | "İşyeri eklendi." / "İşyeri güncellendi." / "İşyeri silindi." / Kızılay Market → "Bu kayıt başka bir tabloda kullanıldığı için…" | Birebir aynı | GEÇTİ |
| 11 | GECE puanı 25 → "Kural güncellendi."; yeni kural → "Kural eklendi."; sil → "Kural tamamen silindi."; puan vermiş kural → pasif; eşik formu | Hepsi aynı. Sonraki gece işlemi GECE +25 aldı | GEÇTİ |
| 12 | Ayşe `/admin` → "Bu sayfaya erişim yetkiniz yok (403)" | Aynısı | GEÇTİ |
| Ek (7'den sonra) | Kapalı alarma, eski sayfadan tekrar "FRAUD" POST'u | **"Karar kaydedildi: FRAUD". Zeynep 20000 → 24000, Ayşe 49885 → 49975** (H-1) | **KALDI** |

**CRUD, geçersiz girişler (sunucu tarafı):**

| Senaryo | Gerçekleşen | Sonuç |
|---|---|---|
| Kullanıcı: aynı email (ekle ve güncelle) | "Bu değer zaten kullanılıyor, benzersiz olmalı." | GEÇTİ |
| Kullanıcı: negatif başlangıç bakiyesi | "Girilen değer izin verilen aralığın/listenin dışında." | GEÇTİ |
| Kullanıcı: rol 99 | "Geçersiz rol seçildi." | GEÇTİ |
| Kullanıcı: admin kendini siliyor / pasif yapıyor | "Kendi hesabınızı silemezsiniz." / "…pasif yapamazsınız." | GEÇTİ |
| Kullanıcı: karar vermiş analisti silme | Pasif yapıldı. Mesaj "işlem geçmişi olduğu için" diyor, analistin işlemi yok (H-8) | GEÇTİ (mesaj yanlış) |
| Kullanıcı: boş ad, boş şifre, "epostadegil" | Üçü de "Kullanıcı eklendi." (tarayıcı `required`/`type=email` ile engeller) | KALDI (küçük, H-4) |
| Kullanıcı: 150 karakter ad | "Veritabanı hatası: ERROR: value too long for type character varying(100)" (H-8) | KALDI (küçük) |
| Kullanıcı: rolId / bakiye "abc" | Whitelabel 400 (tarayıcıda seçim kutusu / `type=number` engeller) | GEÇTİ (yalnız curl ile) |
| İşyeri: ad yalnız boşluk ("   ") | "İşyeri eklendi.", DB'de `[   ]` (**tarayıcı `required` da engellemiyor**) | KALDI (küçük, H-4) |
| İşyeri: kategori 99 | Mesaj "…silinemiyor veya değiştirilemiyor", oysa işlem ekleme (H-8) | GEÇTİ (mesaj yanlış) |
| İşyeri: olmayan id 999 güncelle / sil | "İşyeri güncellendi." / "İşyeri silindi." (H-5) | KALDI (küçük) |
| İşyeri: olmayan id düzenle formu | "İşyeri bulunamadı." ile listeye döner | GEÇTİ |
| Kural: kod "YOK", puan 150 | "Girilen değer izin verilen aralığın/listenin dışında." | GEÇTİ |
| Kural: puan boş | Whitelabel 400 (tarayıcı `required` engeller) | GEÇTİ (yalnız curl ile) |
| Alarm eşiği −5 ve 0 | "Alarm eşiği güncellendi." (H-3) | KALDI (küçük) |
| Bozuk URL parametresi `?bas=abc` (İşlemlerim, Raporlar) | Whitelabel 500 (H-7) | KALDI (küçük) |
| `?sayfa=abc`, `/analist/alarmlar/abc` | Whitelabel 400 (H-7) | KALDI (küçük) |

**CDN taraması:** `templates/` ve `static/` altında dış URL yok. Bulunan tek URL SVG namespace'i
(`http://www.w3.org/2000/svg`). Bu bir ad alanı tanımı, ağdan bir şey indirilmiyor. `<link>`/`<script>`
etiketlerinin hepsi yerel (`/css/app.css`, `/js/arayuz.js`, `/css/fonts/*.woff2`). Font ve ikonlar repoda. **GEÇTİ.**

---

## 3. Bulunan hatalar (v2.1 testi; hangisinin düzeldiği §0'da)

### KRİTİK

**H-1 — Kapalı alarma aynı karar tekrar verilince para ikinci kez iade ediliyor**
- Ne oluyor: `fn_alarm_kilit` yalnız `NEW.durum <> OLD.durum` iken hata veriyor. FRAUD olmuş bir alarma tekrar
  `sp_alarm_karar(..., 'FRAUD')` çağrılınca UPDATE geçiyor ve `fn_fraud_sonucu_uygula` tutarı yeniden iade ediyor.
  `karar_veren_id` / `karar_tarihi` de sessizce değişiyor (TEMIZ→TEMIZ'de de aynısı oluyor).
- Nasıl tekrar edilir (arayüz, ölçüldü): DEMO 7'de FRAUD'a bas. Aynı formu tekrar gönder (tarayıcıda Geri + tekrar
  gönder, çift tıklama ya da ikinci analist sekmesi). Zeynep'in bakiyesi 20000 → 24000 oluyor.
  Daha olası bir yol: müşteri "Ben yapmadım" der (alarm FRAUD olur), analistin önceden açtığı detay sayfasında FRAUD'a basılır.
  Ayşe'nin bakiyesi 49885 → 49975 oluyor (DEMO'da üç tarayıcıyla bu sıra kolayca yaşanabilir).
- Neden kritik: para tutarlılığı bozuluyor (`hesap.bakiye` denormalizasyonunun "trigger ile tutarlı" iddiası çöküyor).
  Hocanın "aynı butona iki kez bas" denemesiyle canlı görülebilir. Testler bu durumu kapsamıyor:
  `kapaliAlarmKarariDegistirilemez` yalnız farklı kararı deniyor.
- Önerilen düzeltme (şema değişikliği, onay gerekir):
  `sp_alarm_karar` içinde `UPDATE … WHERE id = p_alarm_id AND durum = 'BEKLIYOR'` yap ve `IF NOT FOUND THEN RAISE`.
  Bu, `sp_musteri_teyit`'in zaten yaptığı kontrol; olmayan alarm durumunu da (H-5'in alarm kısmı) kapatır.
  İstenirse ayrıca `fn_alarm_kilit` `IF OLD.durum <> 'BEKLIYOR' THEN RAISE` olabilir.
  Buna "aynı kararı tekrar verme reddedilir ve bakiye değişmez" regresyon testi eklenmeli.

### ÖNEMLİ

**H-2 / B-2 — Demo oynandıktan sonra `mvn test` 34 testin 15'inde düşüyor**
- Tekrar: DEMO'yu oyna, reset yapmadan `mvn test` çalıştır → 13 hata + 2 başarısız ("Kart BLOKE durumda").
- Bu bir kod hatası değil, ama sunumda "testleri çalıştır" denirse kırmızı görünür. `ISTER_KONTROL.md` "Dikkat 2"
  bunu söylüyor, README'nin "Testler" bölümü söylemiyor.
- Düzeltme: README "Testler" bölümüne "önce `scripts/demo-reset.sh`" satırı. Sunumda sıra: reset → `mvn test` → demo.

### KÜÇÜK

| # | Hata | Nasıl tekrar edilir | Önerilen düzeltme |
|---|---|---|---|
| H-3 | Kural eşiği boş (NULL) bırakılabiliyor; HIZ/YUKSEK_TUTAR/IMKANSIZ o zaman hiç tetiklenmiyor ama "aktif" görünüyor. Alarm eşiği 0 ya da negatif kaydedilebiliyor (0 → her işlem alarm) | Kurallar → HIZ Düzenle → eşiği sil → Kaydet | Eşik gerektiren 3 kod için formda `required`, `ayar.deger` için `CHECK (deger > 0)` ya da formda `min="1"` |
| H-4 | Yalnız boşluktan oluşan ad kabul ediliyor (tarayıcı da engellemiyor); curl ile boş ad, boş şifre ve geçersiz email de kabul ediliyor | İşyerleri → Yeni → ad "   " | Controller'da `ad.isBlank()` kontrolü ya da `CHECK (btrim(ad) <> '')` |
| H-5 | Olmayan id'ye güncelle/sil isteği "güncellendi/silindi" diyor; olmayan alarm için `sp_alarm_karar` hata vermiyor | POST `/admin/isyeriler/999/sil` | `update()` dönüşü 0 ise "bulunamadı" mesajı; alarm kısmı H-1 düzeltmesiyle kapanır |
| H-6 | Pasif kullanıcıya "E-posta veya şifre hatalı" deniyor; pasif yapılanın açık oturumu çalışmaya devam ediyor | Zeynep açıkken admin onu pasif yapar → Zeynep `/musteri` 200 | Login sayfasında `DisabledException` için ayrı mesaj. Oturum kısmı demo kapsamı için kabul edilebilir, belgede belirtilmeli |
| H-7 | Bozuk URL parametresi Whitelabel 400/500 veriyor; giriş yapmışken `/` Whitelabel 404 | `/analist/raporlar?bas=abc`, `/` | `/` → role göre yönlendirme; `templates/error/404.html`, `500.html` (403 sayfası zaten var) |
| H-8 | Mesajlar bağlama uymuyor: FK ihlali eklemede de "silinemiyor" diyor; karar vermiş analist silinince "işlem geçmişi" deniyor; uzun ad İngilizce ham DB hatası gösteriyor (`22001`) | §2.3 tablosu | `VeriHatasiCozumleyici`'ye `22001` ("çok uzun"), FK mesajını "ilişkili kayıt nedeniyle" gibi nötr yapmak |
| H-9 | Email büyük/küçük harf duyarlı benzersiz | `AYSE@demo.com` eklenebiliyor | `UNIQUE (lower(email))` indeksi ve girişte `lower()` (şema değişikliği) |
| H-10 | (kodda okundu, çalıştırılmadı) Kullanıcının rolü ANALIST → MUSTERI yapılırsa hesap ve kart açılmıyor; müşteri ekranları boş kalır | Kullanıcılar → Düzenle → rol | Rol değişikliğini düzenle formunda kilitlemek ya da belgelemek |

---

## 4. Belgelerde kodla uyuşmayanlar (v2.1 testi; durumları §0'da)

| # | Belge | Yazan | Gerçek | Öneri |
|---|---|---|---|---|
| B-1 | README Kurulum | `brew install postgresql@16`, `createdb`, reset, `mvn spring-boot:run` | JDK 21+ ve Maven ön koşulu yazmıyor. DB adı `application.yml`'de sabit; `demo-reset.sh`'ın desteklediği `DB_ADI` belgelenmemiş. Başka adlı bir DB'ye bağlanmak için `SPRING_DATASOURCE_URL` gerekiyor | "Gereksinimler: JDK 21+, Maven 3.9+" satırı; `DB_ADI` ve `SPRING_DATASOURCE_URL` örneği |
| B-2 | README Testler | "@Transactional … demo verisini etkilemez" | Doğru, ama testler temiz veri **bekliyor**; demo sonrası 15 test düşüyor | "Önce `scripts/demo-reset.sh`" ekle |
| D-3 | DEMO.md adım 2 | "Ankara → İzmir 520 km, 10 dakikada gidilemez" | Alarm detayındaki açıklama "Ankara → 520.5 km, **0 dk** içinde". Önceki işlem 1. adımdaki 35 ₺, 80 ₺'lik simülatör işlemi değil. Puan aynı | "önceki işlemden (1. adımdaki 35 ₺) hemen sonra" diye düzelt |
| D-4 | DEMO.md adım 7, ISTER_KONTROL §6, `fraud_db.sql` 3.3 yorumu | "Kapanmış alarmın kararını değiştirme denemesini `trg_alarm_kilit` engeller", "verilmiş karar sonradan sessizce değiştirilemesin" | Aynı karar tekrar verilebiliyor, `karar_veren_id`/`karar_tarihi` sessizce değişiyor, FRAUD'da çift iade (H-1) | H-1 düzeltilince doğru olur |
| D-5 | `normalizasyon.sql` BCNF (satır 298) | "isyeri: id → *; ad → * (id, ad aday anahtar)" | `fraud_db.sql`'de `isyeri.ad` UNIQUE değil; aynı adla ikinci "Kızılay Market" eklendi (ölçüldü). Hoca "ad aday anahtarsa neden UNIQUE değil?" diye sorabilir | Ya `isyeri.ad` UNIQUE (şema değişikliği) ya da yorumda "ad aday anahtar değil, belirleyici yalnız id" |
| D-6 | `normalizasyon.sql` 3NF `toplam_puan` gerekçesi (satır 167–171) | "admin kural puanlarını sonradan değiştirebilir, geçmiş alarmın puanı etkilenmemeli" | `kural_ihlal.puan` zaten o anki puanı saklıyor (2NF yorumu, satır 119). Toplamı da değişmez, yani bu gerekçe `toplam_puan`'ı açıklamıyor. Geçerli gerekçe: liste/sıralama sorgularında her seferinde SUM+JOIN yapmamak (performans) | Gerekçeyi düzelt |
| D-7 | `normalizasyon.sql` hesap.bakiye (satır 279–285) | "fraud kararında `fn_fraud_sonucu_uygula` tutarı iade eder" (tutarlılık iddiası) | H-1 yüzünden iki kez iade edilebiliyor | H-1 ile kapanır |
| D-8 | DEMO.md adım 9 | "kullanıcı `aktif = false` olur ve artık giriş yapamaz" | Yeni giriş yapamaz (doğru), ama açık oturumu sürer (H-6) | "yeni giriş yapamaz" de |
| D-9 | ISTER_KONTROL §8–9 | "Yanlış rolle URL'e gidilirse 403 sayfası gelir" | Tarayıcıda doğru. `Accept: text/html` olmayan istemciye JSON 403 dönüyor | Gerek yok, bilgi |

Belgelerde **doğrulanan** iddialar (uyuşanlar): 12 tablo / 3 trigger / 2 procedure. 6 test sınıfı / 34 test
ve sınıf başına sayılar (13/9/5/3/2/2). ISTER_KONTROL'deki test adları, testlerde birebir var. Her rolün menü
sayfaları 200. Seed şifreler `{noop}`, arayüzden eklenenler `{bcrypt}`. DEMO 1–12'deki bütün mesajlar ve sayılar
gündüz koşusunda birebir tuttu. GECE notundaki "2. adım 125, 6. adım 50" mantıkla tutarlı (gece koşusu yapılmadı, gelecek saat girilemiyor).
CLAUDE.md'nin "her trigger/procedure başında 2-3 satır Türkçe yorum" kuralı `fraud_db.sql`'de sağlanıyor.

---

## 5. Temizlik

- `frauddb_test` silindi, `/tmp/ft-test` silindi, asıl `frauddb` `scripts/demo-reset.sh` ile sıfırlandı (bkz. özet).
- v2.1 testinde bu dosya commit edilmemişti; v2.2 sonuçlarıyla (§0) commit edildi.
