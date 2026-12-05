# İster Kontrolü — BMT-311 Fraud Tespit Sistemi

Her ister için: nasıl sağlandığı ve kanıtı (dosya / ekran / test adı).
Testler: `src/test/java/com/fraud/detector/RegresyonSenaryoTest.java` (26 test) ve diğer 4 test sınıfı;
`scripts/demo-reset.sh` sonrası `mvn test` → 35 test, 0 hata.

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
| Kullanıcı | Admin → Kullanıcılar → "+ Yeni kullanıcı" (`/admin/kullanicilar/yeni`) | `/admin/kullanicilar` (rol ve aktif/pasif filtresi) | "Düzenle" (`/admin/kullanicilar/{id}/duzenle`) | "Sil" | **Önce gerçek silme** (`DELETE`); kullanıcının işlem/alarm geçmişi varsa FK hatası alınır ve **mantıksal silmeye** (`aktif = false`) düşülür. Kendi hesabını silemez. (`KullaniciService.sil`) |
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

Testler: `musteriTeyidi_*`, `analistKarari_*`, `kapaliAlarmKarariDegistirilemez`, `kartAktifEt_*`, `profil_yenidenEgitimBitenAylariOgrenir`.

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

Aktif kullanıcı mekanizması: Java her yazmadan önce `set_config('app.kullanici_id', ?, true)` çağırır
(`common/AktifKullaniciBildirici.java`); procedure'ler de kendi içinde set eder.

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
| MUSTERI | ayse@demo.com, mehmet@demo.com, … | Kartlarım, Harcama Yap, İşlemlerim, Harcama Profilim, Bekleyen Onay, Bildirimler, Ayarlar |
| ANALIST | analist@demo.com | Alarmlar, Alarm detay/karar, Raporlar, Fraud Halkası |
| ADMIN | admin@demo.com | Kullanıcı/İşyeri/Kart/Kural yönetimi, Simülatör, Model, Denetim Log + analist ekranları |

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
| İşlem geçmişi (kart + tarih filtresi, sayfalama) | Müşterinin işlemleri | Müşteri → İşlemlerim |
| Denetim log (tablo filtresi, sayfalama) | Kim neyi ne zaman değiştirdi (JSON eski/yeni) | Admin → Denetim Log |
| Model özeti (hesap + profil JOIN) | EWMA ortalama, varyans, eğitilen ay | Admin → Model |

## Uçtan uca doğrulama (bu sürüm)

`scripts/demo-reset.sh` sonrası `docs/DEMO.md`'deki 11 adım arayüzün HTTP istekleriyle (giriş + CSRF)
oynatıldı; 23 kontrolün 21'i beklendiği gibi. Beklentiden sapan iki nokta aşağıda (ikisi de kod
değişikliğinden değil; aynı sıra eski şemada da aynı sonucu veriyor).

## Zayıf kalan / dikkat edilecek noktalar

1. **DEMO.md 2. adım puanı:** 1. adım (Ayşe'nin 35 TL'si) hemen ardından 2. adım yapılırsa, simülatörün
   iki işlemiyle birlikte son 10 dakikada 3 işlem olur ve HIZ kuralı da tetiklenir: puan **75 değil 105**
   (İmkânsız seyahat +60, Hız +30, Yeni işyeri +15). 1. ve 2. adım arasında 10 dakika yoksa 105 beklenmeli.
2. **DEMO.md 3. adım rozet sayısı:** Seed veride tutarlar `random()` ile üretildiği için, ayın 5'inden
   sonra Ayşe'ye ayrıca bir TEMPO bildirimi düşebilir; rozet **1 yerine 2** görünebilir.
3. **Testler geliştirme veritabanında çalışır:** ayrı test veritabanı yok; her test rollback edilir ama
   temiz demo verisi bekler. Önce `scripts/demo-reset.sh`.
4. **Seed şifreler düz metin** (`{noop}1234`); arayüzden eklenen/güncellenen şifreler BCrypt ile saklanır.
5. **İşyeri için mantıksal silme yok:** işlemi olan işyeri silinemez (anlaşılır hata mesajı ile).
6. **İnternetsiz çalışma:** tüm CSS/JS yerelde (`static/`), sayfalarda dış bağlantı olmadığı otomatik
   kontrol edildi; Wi-Fi kapalıyken son bir deneme sunumdan önce elle yapılmalı.
