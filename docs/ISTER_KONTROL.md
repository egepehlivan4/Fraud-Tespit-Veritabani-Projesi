# İster Kontrolü — BMT-311 Fraud Tespit Sistemi

Her ister için: nasıl sağlandığı ve kanıtı (dosya / ekran / test adı).
Testler: `src/test/java/com/fraud/detector/RegresyonSenaryoTest.java` (27 test) ve diğer 4 test sınıfı;
`scripts/demo-reset.sh` sonrası `mvn test` → 36 test, 0 hata.

## Özet tablo

| # | İster | Durum | Nasıl sağlanıyor | Kanıt |
|---|---|---|---|---|
| 1 | Oracle veya PostgreSQL | ✅ | PostgreSQL, `fraud` şeması | `db/fraud_db.sql`, `src/main/resources/application.yml` (jdbc:postgresql) |
| 2 | Java veya C# | ✅ | Java 21, Spring Boot 3, JdbcTemplate (JPA yok) | `pom.xml`, `src/main/java/com/fraud/detector/` |
| 3 | En az 3 nesne için tam CRUD | ✅ | Kullanıcı, İşyeri, Kural — her biri ekle/listele/güncelle/sil ekranlı | Aşağıdaki CRUD tablosu |
| 4 | Web veya masaüstü uygulama | ✅ | Web: Thymeleaf + Spring MVC, `http://localhost:8080` | `src/main/resources/templates/`, `docs/DEMO.md` |
| 5 | Stored procedure | ✅ | 4 procedure, Java'dan `CALL` ile | Aşağıdaki procedure tablosu |
| 6 | Trigger | ✅ | 10 trigger | Aşağıdaki trigger tablosu |
| 7 | Normalizasyon | ✅ | 1NF → 2NF → 3NF → BCNF → 4NF adımları ayrı şemada | `db/normalizasyon.sql` |
| 8 | Kullanıcı giriş paneli | ✅ | Spring Security form login, rolüne göre yönlendirme | `/login`, `config/SecurityConfig.java`, `security/RoleBasedSuccessHandler.java` |
| 9 | En az 2 kullanıcı tipi | ✅ | 3 rol: MUSTERI, ANALIST, ADMIN; URL bazlı yetki | `rol` tablosu, `SecurityConfig` (`/musteri/**`, `/analist/**`, `/admin/**`) |
| 10 | Sorgulara arayüzden erişim | ✅ | Rapor/sorgu fonksiyonları ekranlardan çağrılıyor | Aşağıdaki sorgu → ekran tablosu |

## 3) CRUD — gerçek silme / mantıksal silme

| Nesne | Ekle | Listele | Güncelle | Sil | Silme davranışı |
|---|---|---|---|---|---|
| Kullanıcı | Admin → Kullanıcılar → "Yeni kullanıcı" (`/admin/kullanicilar/yeni`) | `/admin/kullanicilar` (rol ve aktif/pasif filtresi) | "Düzenle" (`/admin/kullanicilar/{id}/duzenle`) | "Sil" | **Önce gerçek silme** (`DELETE`); kullanıcının işlem/alarm geçmişi varsa FK hatası alınır ve **mantıksal silmeye** (`aktif = false`) düşülür. Kendi hesabını silemez. (`KullaniciService.sil`) |
| İşyeri | `/admin/isyeriler/yeni` | `/admin/isyeriler` | `/admin/isyeriler/{id}/duzenle` | "Sil" | **Yalnızca gerçek silme.** İşlemi olan işyeri FK (23503) nedeniyle silinmez; kullanıcıya "Bu kayıt başka bir tabloda kullanıldığı için silinemiyor…" mesajı gösterilir. (`IsyeriService.sil`, `VeriHatasiCozumleyici`) |
| Kural | `/admin/kurallar/yeni` | `/admin/kurallar` | `/admin/kurallar/{id}/duzenle` (+ alarm eşiği formu) | "Sil" | **Önce gerçek silme**; kuralın `kural_ihlal` kaydı varsa **mantıksal silme** (`aktif = false`, kural artık puan vermez). (`KuralService.sil`) |

Ek: Kart için ekleme ve durum değiştirme (AKTIF/BLOKE/IPTAL) ekranı var (`/admin/kartlar`), kart silme yok.

## 5) Stored procedure'ler (4)

| Procedure | Ne yapar | Hangi ekrandan çağrılır | Java |
|---|---|---|---|
| `sp_alarm_karar` | Alarmı FRAUD/TEMIZ kapatır; FRAUD'da kartı bloklar, işlemi reddeder, parayı iade eder | Analist → Alarm detay → "FRAUD" / "TEMIZ" | `AlarmRepository.karar` |
| `sp_musteri_teyit` | Müşterinin "ben yaptım / yapmadım" cevabı; "yapmadım" → FRAUD + blok + iade | Müşteri → Bekleyen Onay | `AlarmRepository.teyitEt` |
| `sp_kart_aktif_et` | Yalnızca ADMIN, yalnızca BLOKE kartı AKTIF yapar | Admin → Kartlar → BLOKE kartı AKTIF'e çevir | `KartRepository.aktifEt` |
| `sp_profil_yeniden_egit` | Hesabın harcama modelini onaylı işlemlerden sıfırdan eğitir | Admin → Model → "Yeniden eğit" (ayrıca kurulumda) | `ProfilRepository.yenidenEgit` |

Testler: `musteriTeyidi_*` (NULL cevap dahil), `analistKarari_*`, `kapaliAlarmKarariDegistirilemez`, `kartAktifEt_*`, `profil_yenidenEgitimBitenAylariOgrenir`.

## 6) Trigger'lar (10)

| Trigger | Tablo / zaman | Ne yapar | Test |
|---|---|---|---|
| `trg_islem_on_kontrol` | `islem` BEFORE INSERT | Kart AKTIF değilse veya bakiye yetmiyorsa reddeder | `blokeKartlaIslemReddedilir`, `yetersizBakiyeReddedilir` |
| `trg_islem_risk` | `islem` AFTER INSERT | Bakiyeden düşer, kuralları (`fn_kural_*`) dener, `kural_ihlal`'e yazar, eşik aşılırsa alarm + teyit bildirimi | `imkansizSeyahat_puan115_*`, `hizVeGece_*`, `kademeliKural_*` |
| `trg_islem_profil` | `islem` AFTER INSERT | Biten ayları modele öğretir, aylık toplamı günceller, LIMIT_ASIMI / TEMPO bildirimi | `profil_limitAsimiBildirimi`, `profil_tempoBildirimi_ayda1Kez`, `profil_tempoAyin5indenOnce*` |
| `trg_islem_iade` | `islem` AFTER UPDATE OF durum (ONAYLANDI→REDDEDILDI) | Reddedilen tutarı aylık harcamadan düşer | `musteriTeyidi_benYapmadim_*` |
| `trg_denetim_kart` | `kart` AFTER INSERT/UPDATE/DELETE | Eski/yeni satırı ve `app.kullanici_id`'yi `denetim_log`'a yazar | `analistKarari_fraud_*DenetimLogAnalistId`, `kartAktifEt_admin_*` |
| `trg_denetim_kural` | `kural` AFTER INSERT/UPDATE/DELETE | Aynı | `denetimLog_setConfigIle*`, `KuralServiceTest` |
| `trg_denetim_kullanici` | `kullanici` AFTER INSERT/UPDATE/DELETE | Aynı | Ekran: Admin → Kullanıcı ekle/güncelle → Denetim Log (`tablo=kullanici`); otomatik test yok |
| `trg_alarm_kilit` | `alarm` BEFORE UPDATE | Kapanmış alarmın kararı değiştirilemez | `kapaliAlarmKarariDegistirilemez` |
| `trg_kart_iptal_kilit` | `kart` BEFORE UPDATE | IPTAL kartın durumu değiştirilemez | `iptalKartinDurumuDegistirilemez` |
| `trg_hesap_profil_ac` | `hesap` AFTER INSERT | Yeni hesaba boş harcama profili açar | Admin → yeni MUSTERI ekleme (hesap otomatik açılır) |

Aktif kullanıcı mekanizması (`app.kullanici_id`):
- **Java tarafı** her yazma işleminden önce `set_config('app.kullanici_id', ?, true)` çağırır
  (`common/AktifKullaniciBildirici.java`, repository'lerdeki `aktifKullanici.ayarla(...)`).
- **Kendi içinde `set_config` çağıran procedure'ler:** `sp_alarm_karar` (analist id),
  `sp_musteri_teyit` (müşteri id), `sp_kart_aktif_et` (admin id). Java bunlar için ayrıca set etmez.
- **`sp_profil_yeniden_egit` `set_config` çağırmaz;** değeri Java verir
  (`ProfilRepository.yenidenEgit` → `aktifKullanici.ayarla`, sonra `CALL`).

## 7) Normalizasyon

`db/normalizasyon.sql` kendi şemasında (`normalizasyon`) çalışır, asıl şemaya dokunmaz:
- 0) Normalize edilmemiş `alarm_raporu_eski` (çok değerli `tetiklenen_kurallar`)
- 1NF: `islem_1nf` + `islem_kural_1nf`
- 2NF: kısmi bağımlılık (`kural_kod → kural_adi`) → `kural`, `kural_ihlal`
- 3NF: geçişli bağımlılık zinciri `islem_id → kart_no → iban → email → ad_soyad, rol` → `rol, kullanici, hesap, kart, sehir, kategori, isyeri, islem, alarm`
- BCNF: her tablonun belirleyicileri tek tek gösterilip aday anahtar oldukları belirtilir
- 4NF: `hesap_kart_cihaz_eski` → `hesap_kart_4nf` + `hesap_cihaz_4nf`, kayıpsız birleşim kontrol sorgusu
- Bilinçli denormalizasyonlar (`alarm.toplam_puan`, `islem.risk_puani`, `aylik_harcama`, `hesap.bakiye`) gerekçesi ve onları güncel tutan trigger'lar yorumda.

## 8–9) Giriş paneli ve kullanıcı tipleri

| Rol | Demo kullanıcı | Görebildiği ekranlar |
|---|---|---|
| MUSTERI | ayse@demo.com, mehmet@demo.com, … | Ana sayfa, Kartlarım, Harcama Yap, İşlem Geçmişim, Harcama Profilim, Bekleyen Onay, Bildirimlerim, Ayarlarım |
| ANALIST | analist@demo.com | Ana sayfa, Alarmlar (+ alarm detayı ve karar), Raporlar, Fraud Halkası |
| ADMIN | admin@demo.com | Ana sayfa; Yönetim: Kullanıcılar, İşyerleri, Kartlar, Kurallar, İşlem Simülatörü, Model, Denetim Log; Analiz: Alarmlar, Raporlar, Fraud Halkası |

Yanlış rolle URL'e gidilirse Spring Security 403 döner. Şifreler 1234.

## 10) Sorgu → ekran eşlemesi

| Sorgu / fonksiyon | Ne döndürür | Ekran |
|---|---|---|
| `fn_rapor_sehir_kategori(bas, bit)` | Şehir × kategori: işlem, alarm, fraud sayısı, alarm oranı | Analist → Raporlar (tablo + grafik, tarih filtresi) |
| `fn_fraud_halkasi(hesap_id)` | Aynı cihazı paylaşan hesap zinciri (WITH RECURSIVE) | Analist → Fraud Halkası; Alarm detaydaki uyarı kutusu |
| `fn_alarm_aciklama(alarm_id)` | Alarmın kural kırılımı | Analist → Alarm detay → Kural Kırılımı |
| `fn_harcama_grafik(hesap_id)` | Aylık gerçek / beklenen / üst sınır | Müşteri → Harcama Profilim (grafik) |
| `fn_ust_sinir(hesap_id)` | Kişisel aylık harcama sınırı | Müşteri → Harcama Profilim |
| Alarm listesi (çoklu JOIN, durum filtresi) | Bekleyenler üstte, puana göre | Analist → Alarmlar |
| İşlem geçmişi (kart + tarih filtresi, sayfalama) | Müşterinin işlemleri | Müşteri → İşlem Geçmişim |
| Denetim log (tablo filtresi, sayfalama) | Kim neyi ne zaman değiştirdi (JSON eski/yeni) | Admin → Denetim Log |
| Model özeti (hesap + profil JOIN) | EWMA ortalama, varyans, eğitilen ay | Admin → Model |

## Uçtan uca doğrulama (tekrar üretilebilir)

Çalıştırma sırası önemlidir (uygulama açıkken):

```bash
scripts/demo-reset.sh                 # temiz veri; uygulamayı başlat
scripts/demo-e2e.sh                   # DEMO.md'yi oynatır, alarm 1 ve 2'yi oluşturur
ALARM_ID=1 scripts/sayfa-kontrol.sh   # alarm 1 artık var
scripts/demo-reset.sh                 # sunumdan önce veriyi tekrar temizle
```

| Komut | Ne kontrol eder | Bu sürümdeki sonuç |
|---|---|---|
| `scripts/demo-e2e.sh` | DEMO.md'deki 11 adımı HTTP istekleriyle (giriş + CSRF) oynatır ve her adımın ana mesajını arar; ayrıca şu sayıları: 2. adım 105 ve 5. adım 75 (kural adları ve puanlarıyla, mesajın tamamı), rozet 1–3 = okunmamış bildirim satırı sayısı ve aralarında FRAUD_TEYIT, alarm detayında toplam puan 75, denetim log'un ilk satırı (kural 2, UPDATE, Sistem Yöneticisi), İzmir/Elektronik alarm 2 / fraud 2, fraud halkası derinlikleri (Elif 1, Mehmet 2), harcama grafiğinde son ayın "(devam ediyor)" etiketi ve kesikli çizgi bayrağı. Kontrollerin 28 kontrolün 5'i yalnızca "sayfa açıldı" kontrolüdür (adında böyle yazar). 06:00–23:59 arasında çalıştırılmalı; gece script çalışmadan çıkar (çıkış kodu 2) | 28 kontrolün 28'i geçti |
| `ALARM_ID=1 scripts/sayfa-kontrol.sh` | 3 rolün sayfaları: HTTP 200, giriş/hata sayfasına düşmeme, ortak kenar menü ve CSS, sayfada dış (http/https) kaynak olmaması; girişsiz 6 adres: giriş sayfası ve yerel CSS, Chart.js, arayüz JS'i, font, ikon dosyası | `demo-e2e.sh` sonrası: 39 kontrolün 39'u (33 sayfa + 6 anonim). Temiz veride `ALARM_ID` olmadan: 37/37 |
| `grep -rnE '(src\|href)="https?://' src/main/resources/templates; grep -nE "@import\|url\(['\"]?https?:" src/main/resources/static/css/app.css` | Şablonlarda ve CSS'te internetten yüklenen hiçbir şey yok | 0 satır |

**`demo-e2e.sh`'ın kontrol ETMEDİKLERİ** (ekranda elle gösterilir): alarm detayındaki kural başına puanlar
(60 / 15; yalnızca kural adları ve toplam 75 kontrol edilir), 6. adımdan sonra Can'ın kartının BLOKE olması ve
iade, denetim log'daki eski eşik değeri (5), rapor tablosunda İzmir/Elektronik satırının en üstte olması.

**Neden temiz veride `ALARM_ID=1` ile 37/39?** `sayfa-kontrol.sh` `ALARM_ID=1` ile analist ve admin için `/analist/alarmlar/1`'i
de açar. Seed veri, risk trigger'ı kapalıyken yüklendiği için temiz veride hiç alarm yoktur; bu adres alarm
listesine yönlendirir (HTTP 302) ve bu iki kontrol FAIL olur. Alarm 1 ancak `demo-e2e.sh`'tan sonra vardır.
Ölçüm: temiz veride `ALARM_ID=1` → 37/39, iki FAIL `/analist/alarmlar/1 : HTTP 302`; `demo-e2e.sh` sonrası → 39/39.

**Denetim log kontrolünün kırmızıya dönebildiği gösterildi:** script'in bir kopyasında beklenen kullanıcı
bilerek `FraudAnalisti` yapıldığında `FAIL 8 log ilk satır` ve çıkış kodu 1 alındı (eski kontrol, admin adı
menüde de yazdığı için hiçbir zaman başarısız olamıyordu).

**Önceki sürümde geçmeyen 2 kontrol (23 kontrolün 2'si) ve çözümü:**
1. *2. adım puanı* — DEMO.md 75 yazıyordu, ekranda **105** çıktı. Sebep HIZ kuralı: simülatör Ankara işlemini
   tam 10 dakika öncesine, İzmir işlemini şimdiye yazar; 1. adımın 35 TL'si de son 10 dakikada olduğu için
   3 işlem ≥ eşik 3 → *Kısa sürede çok işlem* +30. Bu davranış kod değişikliğinden değildir (eski şemada aynı
   sırayla 105 ölçüldü). DEMO.md, adımlar yazılı sırayla oynandığında çıkan 105'e ve kural kırılımına göre
   düzeltildi; 1. adımın işyeri de (Kızılay Market — Ankara) sabitlendi.
2. *3. adım rozet sayısı* — DEMO.md "(1)" yazıyordu, bir denemede **2** çıktı (ek TEMPO bütçe bildirimi).
   DEMO.md artık bütçe bildirimlerini (TEMPO, LIMIT_ASIMI) açıklıyor; kontrol 1–3'ü kabul edip okunmamış
   bildirim tiplerini yazdırıyor.

## Zayıf kalan / dikkat edilecek noktalar

1. **Seed verisi rastgele:** `random()` tutarları yüzünden 3. adımdaki rozet sayısı (1–3) sıfırlamadan
   sıfırlamaya değişebilir. Rapordaki işlem sayısı/alarm oranı ise rastgelelikten değil, sunum gününden etkilenir.
2. **Puanlar sunum temposuna ve saatine bağlı:** 1. ve 2. adım arasında 10 dakikadan fazla geçerse HIZ
   tetiklenmez ve 2. adımın puanı 75 olur; demo 00:00–05:59 arasında yapılırsa GECE (+20) eklenir (125 / 95); `demo-e2e.sh` bu saatlerde çalışmayı reddeder.
3. **Testler geliştirme veritabanında çalışır:** ayrı test veritabanı yok; her test rollback edilir ama
   temiz demo verisi bekler. Önce `scripts/demo-reset.sh`.
4. **Seed şifreler düz metin** (`{noop}1234`); arayüzden eklenen/güncellenen şifreler BCrypt ile saklanır.
5. **İşyeri için mantıksal silme yok:** işlemi olan işyeri silinemez (anlaşılır hata mesajı ile).
6. **İnternetsiz çalışma:** yukarıdaki grep ve `sayfa-kontrol.sh` dış kaynak olmadığını gösterir; Wi-Fi
   kapalıyken son bir deneme sunumdan önce elle yapılmalı.
