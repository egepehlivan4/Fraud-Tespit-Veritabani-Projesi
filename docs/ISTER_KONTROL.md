# İster Kontrolü — BMT-311 FraudGuard (Fraud Tespit Sistemi)

Her ister için: nasıl sağlandığı ve kanıtı (dosya / ekran / test).
`scripts/demo-reset.sh` sonrası `mvn test` → 11 test sınıfı, 98 test, 0 hata.

## Özet tablo

| # | İster | Nasıl sağlanıyor | Kanıt |
|---|---|---|---|
| 1 | PostgreSQL | `frauddb` veritabanı, `fraud` şeması | `db/fraud_db.sql`, `src/main/resources/application.yml` |
| 2 | Java | Java 21, Spring Boot 3, JdbcTemplate (JPA yok) | `pom.xml`, `src/main/java/com/fraud/detector/` |
| 3 | Web uygulaması | Thymeleaf + Spring MVC, `http://localhost:8080` | `src/main/resources/templates/`, `docs/DEMO.md` |
| 4 | En az 3 nesnede arayüzden tam CRUD | Kullanıcı, İşyeri, Kural | Aşağıdaki CRUD tablosu; `CrudTest` |
| 5 | Stored procedure | 3 procedure, Java'dan `CALL` | Aşağıdaki procedure tablosu |
| 6 | Trigger | 3 trigger | Aşağıdaki trigger tablosu |
| 7 | Normalizasyon | 1NF → 2NF → 3NF → BCNF → 4NF adımları ayrı şemada | `db/normalizasyon.sql` |
| 8 | Giriş paneli | Spring Security form login, role göre ana sayfaya yönlendirme | `/login`, `config/SecurityConfig.java`, `security/RoleBasedSuccessHandler.java` |
| 9 | En az 2 kullanıcı tipi | 3 rol: MUSTERI, ANALIST, ADMIN; URL bazlı yetki, 403 sayfası | `rol` tablosu, `SecurityConfig`, `templates/error/403.html`; `RolYetkiTest` |
| 10 | Sorgulara arayüzden erişim | Sorgu fonksiyonları ve listeler ekranlardan çağrılır | Aşağıdaki sorgu → ekran tablosu |

## 4) CRUD (Admin → Yönetim)

| Nesne | Ekle | Listele | Güncelle | Sil |
|---|---|---|---|---|
| Kullanıcı | Kullanıcılar → "Yeni kullanıcı" (`/admin/kullanicilar/yeni`). MUSTERI ise hesabı (formdaki başlangıç bakiyesiyle) ve bir kartı aynı transaction'da açılır (`KullaniciService.ekle`). E-posta büyük/küçük harf farkı gözetmeden benzersiz (`kullanici_email_uk`, `lower(email)`). | `/admin/kullanicilar` (rol ve aktif/pasif filtresi) | "Düzenle"; şifre boş bırakılırsa eskisi kalır; müşteri rolü sonradan değiştirilemez (hesap/kart yalnız eklenirken açılır) | "Sil": önce `DELETE`; işlem, transfer ya da alarm kararı kaydı varsa FK hatası yakalanır ve kullanıcı **pasif** yapılır (`KullaniciService.sil`). Kendi hesabını silemez. |
| İşyeri | `/admin/isyeriler/yeni` | `/admin/isyeriler` | "Düzenle" | "Sil": işlemi olan işyeri FK nedeniyle silinmez; "İşlem yapılamadı: bu kayıt başka bir tabloda kullanılıyor…" mesajı (`VeriHatasiCozumleyici`) |
| Kural | `/admin/kurallar/yeni` (5 kural tipinden biri) | `/admin/kurallar` (+ alarm eşiği ve transfer limiti formları, `ayar` tablosu) | "Düzenle": ad, puan, eşik, aktif | "Sil": `kural_ihlal` kaydı varsa **pasif** yapılır, yoksa silinir (`KuralService.sil`) |

**Arama:** İşyerleri listesinin üstündeki kutu (`/admin/isyeriler?ara=market`) işyeri adı, kategori adı ve şehir adında büyük/küçük harf duyarsız arar (`IsyeriRepository.ara`, `ILIKE ?` parametreli; boş kutu tüm listeyi getirir).

Kart yönetim ekranı yoktur; kart, müşteri eklenince otomatik açılır ve fraud kararıyla BLOKE olur.

## 5) Stored procedure'ler (3)

| Procedure | Ne yapar | Ekran | Java | Test |
|---|---|---|---|---|
| `sp_alarm_karar(alarm, analist, karar)` | Yalnız ANALIST/ADMIN ve yalnız BEKLIYOR alarm (kapalıysa "Alarm N için zaten karar verilmiş (X)", yoksa "Alarm N bulunamadı"); alarmı FRAUD/TEMIZ kapatır. FRAUD: kart BLOKE, işlem REDDEDILDI, tutar bir kez iade (`fn_fraud_sonucu_uygula`) | Analist → Alarm detay → "Temiz — işlem geçerli" / "Fraud — kartı blokla" | `AlarmRepository.karar` | `analistKarari_*`, `kapaliAlarmKarariDegistirilemez`, `olmayanAlarmaKararVerilemez`, `fraudSonucuIkiKezUygulansaBileParaBirKezIadeEdilir`, `analistAyniFraudKarariniTekrarGonderir_*`, `musteriBenYapmadimDedikSonraAnalistFraudDer_*` |
| `sp_musteri_teyit(alarm, kullanici, onay)` | Yalnız kendi ve BEKLIYOR alarmı (IDOR koruması). "Ben yaptım" → TEMIZ; "Ben yapmadım" → FRAUD + blok + iade | Müşteri → Fraud Asistanı penceresi (Evet / Hayır) ve Onay Bekleyenler | `AlarmRepository.teyitEt` | `musteriTeyidi_*`, `RolYetkiTest.musteri_baskasininAlarminiYanitlayamaz_IDOR` |
| `sp_para_gonder(kullanici, alici_iban, tutar, aciklama)` | İki hesabı id sırasıyla kilitler; tutar, limit (TRANSFER_LIMIT), engel (`fn_hesap_engelli_mi`) ve bakiye kontrolü; gönderenden düşer, alıcıya ekler, `transfer` satırını yazar. Gönderen engelliyse nedeni söyler, alıcı engelli ya da pasifse söylemez | Müşteri → Para Gönder | `TransferRepository.gonder` | `ParaGonderTest` (17 test) |

## 6) Trigger'lar (3)

| Trigger | Tablo / zaman | Ne yapar | Test |
|---|---|---|---|
| `trg_islem_on_kontrol` | `islem` BEFORE INSERT | Kart AKTIF değilse veya bakiye yetmiyorsa işlemi reddeder | `blokeKartlaIslemReddedilir`, `yetersizBakiyeReddedilir` |
| `trg_islem_risk` | `islem` AFTER INSERT | Bakiyeden düşer, 5 kuralı (`fn_kural_*`) dener, ihlalleri `kural_ihlal`'e yazar, toplam ≥ ALARM_ESIK ise alarm açar | `imkansizSeyahatYuksekTutarYeniIsyeri_115PuanAlarm`, `hizVeGece_*`, `alarmEsigiAyarTablosundanOkunur` |
| `trg_alarm_kilit` | `alarm` BEFORE UPDATE | Kapanmış (FRAUD/TEMIZ) alarm hiçbir şekilde güncellenemez (aynı karar tekrarı dahil; procedure'ü atlayan doğrudan UPDATE'e ve yarışa karşı son güvence) | `kapaliAlarmDogrudanGuncellenemez_trgAlarmKilit`; `db/demo_test.sql` adım 6 |

5 fraud kuralı (`kural` tablosu, puan/eşik admin panelinden değişir):
GECE (00:00–05:59), YUKSEK_TUTAR (90 gün ortalamasının eşik katı), YENI_ISYERI (kartın ilk kez kullandığı işyeri),
HIZ (10 dakikada eşik kadar işlem), IMKANSIZ_SEYAHAT (önceki işlemin şehrinden gelmek için gereken hız > eşik km/saat).

## 7) Normalizasyon

`db/normalizasyon.sql` kendi şemasında (`normalizasyon`) çalışır, asıl şemaya dokunmaz:
- 0) Normalize edilmemiş `alarm_raporu_eski` (çok değerli `tetiklenen_kurallar`)
- 1NF: `islem_1nf` + `islem_kural_1nf`
- 2NF: kısmi bağımlılık (`kural_kod → kural_adi`) → `kural`, `kural_ihlal`
- 3NF: geçişli bağımlılık zinciri `islem_id → kart_no → iban → email → ad_soyad, rol` → `rol, kullanici, hesap, kart, sehir, kategori, isyeri, islem, alarm`
- BCNF: her tablonun belirleyicileri aday anahtar
- 4NF: **varsayımsal örnek** (asıl şemada cihaz tablosu yok): `hesap_kart_cihaz_eski` → `hesap_kart_4nf` + `hesap_cihaz_4nf`, kayıpsız birleşim kontrol sorgusu
- Bilinçli denormalizasyon yalnız iki yerde: `alarm.toplam_puan` (alarm listesi puana göre sıralandığı için her satırda JOIN + SUM yapmamak; puanlar zaten `kural_ihlal.puan`'da sabit) ve `hesap.bakiye` (açılış bakiyesi işlemlerden türetilemez); ikisini de güncel tutan trigger/fonksiyon yorumda yazılı.

## 8–9) Giriş paneli ve kullanıcı tipleri

| Rol | Demo kullanıcı | Ekranlar |
|---|---|---|
| MUSTERI | ayse@, mehmet@, zeynep@demo.com | Ana sayfa (bakiye, kartlar, harcama grafikleri, son 5 işlem), her sayfada Fraud Asistanı penceresi (bekleyen alarm varsa), Harcama Yap, İşlemlerim, Para Gönder, Onay Bekleyenler |
| ANALIST | analist@demo.com | Ana sayfa (alarm sayıları, günlük işlem ve kural grafikleri, en riskli 5 bekleyen alarm), Alarmlar (+ detay ve karar), Raporlar |
| ADMIN | admin@demo.com | Ana sayfa (kullanıcı, işyeri, aktif kural, bugünkü işlem sayısı, şehir grafiği); Yönetim: Kullanıcılar, İşyerleri, Kurallar, İşlem Simülatörü; Analiz: Alarmlar, Raporlar |

Giriş sonrası `RoleBasedSuccessHandler` rolün ana sayfasına yönlendirir. Yanlış rolle URL'e gidilirse
"Bu sayfaya erişim yetkiniz yok (403)" sayfası gelir. Şifreler 1234.

## 10) Sorgu → ekran eşlemesi

| Sorgu / fonksiyon | Ne döndürür | Ekran |
|---|---|---|
| `fn_alarm_aciklama(alarm_id)` | Alarmın kural kırılımı (kural, puan, açıklama) | Analist → Alarm detay → Fraud Asistanı kartı (Tetiklenen kurallar) |
| `fn_rapor_sehir_kategori(bas, bit)` | Şehir × kategori: işlem, alarm, fraud sayısı, alarm oranı | Analist → Raporlar (tablo, tarih filtresi) |
| Alarm listesi (`AlarmRepository.listele`, çoklu JOIN, durum filtresi) | Bekleyenler üstte, puana göre | Analist → Alarmlar |
| En riskli bekleyenler (`AlarmRepository.enRiskliBekleyenler`, `ORDER BY` puan, `LIMIT`) | En yüksek puanlı 5 bekleyen alarm | Analist → Ana sayfa: tablo |
| Müşterinin işlem geçmişi (kart + tarih filtresi, sayfalama) | Müşterinin kendi işlemleri | Müşteri → İşlemlerim, Ana sayfa (son 5 işlem); Alarm detay → Müşterinin Son İşlemleri |
| Onay bekleyen alarmlar (`alarm` + `islem` + `kart` + `hesap`, durum = BEKLIYOR) | Müşterinin cevap bekleyen alarmları | Müşteri → her sayfada Fraud Asistanı penceresi (`MusteriAsistanAdvice`), Onay Bekleyenler |
| Transferler (`TransferRepository.listele`, `transfer` + iki kez `hesap` + `kullanici`) | Müşterinin gelen ve giden transferleri, karşı tarafın adıyla | Müşteri → Para Gönder: liste |
| Aylık harcama (`IslemRepository.aylikHarcama`, `GROUP BY` ay, yalnız ONAYLANDI) | Müşterinin ay ay harcaması ve işlem sayısı | Müşteri → Ana sayfa: çubuk grafik, "Bu ayki harcama" ve "Bu ayki işlem sayısı" kartları |
| Kategori dağılımı (`IslemRepository.kategoriDagilimi`, `GROUP BY` kategori, yalnız ONAYLANDI) | Müşterinin kategoriye göre harcaması | Müşteri → Ana sayfa: halka grafik |
| Diğer alarmlar (`AlarmRepository.digerAlarmlar`, `COUNT ... FILTER`) | Müşterinin incelenen alarm dışındaki tüm alarmları ve FRAUD sayısı | Analist → Alarm detay → Fraud Asistanı kartı |
| Alarm sayıları (`RaporRepository.alarmSayilari`, `COUNT/SUM ... FILTER`) | Bekleyen, toplam, FRAUD sayısı; kararı verilmiş alarmların işlem tutarı | Analist → Ana sayfa: sayı kartları |
| Son 30 gün (`RaporRepository.sonOtuzGun`, `generate_series` + `LEFT JOIN`) | Gün gün işlem sayısı ve tutarı (boş günler 0; reddedilenler dahil) | Analist → Ana sayfa: çizgi grafik |
| Kural dağılımı (`RaporRepository.kuralDagilimi`, `GROUP BY` kural) | Her kuralın tetiklenme sayısı (alarm açmayan işlemler dahil) | Analist → Ana sayfa: çubuk grafik |
| Sistem sayıları (`RaporRepository.sistemSayilari`) | Kullanıcı, işyeri, aktif kural, bugünkü işlem sayısı | Admin → Ana sayfa: sayı kartları |
| Şehir dağılımı (`RaporRepository.sehirDagilimi`, `GROUP BY` şehir) | İşyerinin şehrine göre işlem sayısı | Admin → Ana sayfa: çubuk grafik |

## Doğrulama

- `scripts/demo-reset.sh` → `mvn test`: 98 test geçer (`RegresyonSenaryoTest` 18, `CrudTest` 17, `ParaGonderTest` 17, `FraudAsistaniTest` 9, `AnaSayfaPanoTest` 10, `HarcamaGrafikTest` 4, `RolYetkiTest` 6, `GorunumKurallariTest` 10,
  `VeriHatasiCozumleyiciTest` 3, `MusteriIslemServiceTest` 2, `AdminSimulatorServiceTest` 2).
- `psql -d frauddb -f db/demo_test.sql`: arayüz akışının SQL hâli (sonunda ROLLBACK). Ayşe'nin kartı AKTIF olmalı:
  `scripts/demo-reset.sh`'tan sonra, arayüz demosundan önce çalıştırın.
- `docs/DEMO.md` adımları arayüzden baştan sona oynandı; her rolün menüdeki her sayfası HTTP 200 döndü (`docs/TEST_RAPORU.md`).

## Dikkat edilecek noktalar

1. **Puanlar sunum temposuna ve saatine bağlı:** DEMO 1. ve 2. adım arasında 10 dakikadan fazla geçerse HIZ
   tetiklenmez (105 yerine 75); demo 00:00–05:59 arasında yapılırsa GECE (+20) tüm işlemlere eklenir
   (2. adım 125, 6. adım 50).
2. **Testler geliştirme veritabanında çalışır:** her test rollback edilir ama temiz demo verisi bekler; önce `scripts/demo-reset.sh`.
3. **Fraud Asistanı penceresi arayüz önlemidir:** cevap verilene kadar sayfayı tarayıcıda kilitler; veritabanı bekleyen
   alarm varken yeni işlemi engellemez. Cevap verilmemiş şüpheli işlem ONAYLANDI durumunda olduğu için grafiklerde sayılır.
4. **Seed şifreler düz metin** (`{noop}1234`); arayüzden eklenen/güncellenen şifreler BCrypt ile saklanır.
