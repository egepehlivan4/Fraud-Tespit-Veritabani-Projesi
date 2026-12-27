# Test Raporu — FraudGuard v3.1

**Tarih:** 27.12.2026, 10:38–10:45. **Sonuç:** bütün kontroller geçti.
**Ortam:** macOS, PostgreSQL 16.16, Maven 3.10.1, JDK 27 (hedef sürüm 21), Spring Boot 3.3.5, Google Chrome.

Buradaki her sonuç bu koşuda komut çıktısından ya da tarayıcıdan okundu.

## 1. Komutlar

Sırayla çalıştırıldı:

| Komut | Sonuç |
|---|---|
| `scripts/demo-reset.sh` | Hatasız |
| `mvn test` | 98 test: 0 hata, 0 başarısız, 0 atlanan |
| `psql -d frauddb -v ON_ERROR_STOP=1 -f db/demo_test.sql` | Hatasız, sonunda ROLLBACK |
| `psql -d frauddb -v ON_ERROR_STOP=1 -f db/normalizasyon.sql` | Hatasız; ikinci kez çalıştırınca da hatasız |

Bunlardan sonra veritabanında 270 işlem, 0 alarm, 0 transfer, üç kart AKTIF ve toplam 100.000 ₺ bakiye vardı:
testler ve betikler demo verisini değiştirmedi.

## 2. Otomatik testler

| Sınıf | Test | Neyi sınar |
|---|---|---|
| `RegresyonSenaryoTest` | 18 | Trigger ve procedure'ler: puanlar, alarm, karar, iade, kilit |
| `CrudTest` | 17 | Kullanıcı, işyeri, kural: ekle, güncelle, sil, geçersiz giriş |
| `ParaGonderTest` | 17 | Para gönderme: iki bakiye, tutar, limit, engelli ve pasif hesaplar, ekran |
| `AnaSayfaPanoTest` | 10 | Analist ve admin panolarının sayıları |
| `GorunumKurallariTest` | 10 | Risk seviyesi ve ekran metinleri |
| `FraudAsistaniTest` | 9 | Müşteri penceresi ve analist kartı |
| `RolYetkiTest` | 6 | Rol bazlı erişim, başkasının alarmına cevap verememe |
| `HarcamaGrafikTest` | 4 | Müşteri grafiklerinin sorguları |
| `VeriHatasiCozumleyiciTest` | 3 | Veritabanı hatasını anlaşılır mesaja çevirme |
| `MusteriIslemServiceTest` | 2 | Müşteri harcaması |
| `AdminSimulatorServiceTest` | 2 | Hız ve İmkânsız seyahat senaryoları |
| **Toplam** | **98** | |

## 3. Veritabanı

`information_schema` sayımı: 13 tablo, 3 trigger, 3 procedure, 14 fonksiyon.

**`demo_test.sql`:**

| Adım | Görülen |
|---|---|
| Ankara'dan 10 dk sonra İzmir'de 9.000 ₺ | 115 puan (60 + 40 + 15), alarm |
| Müşteri "ben yapmadım" | Kart BLOKE, bakiye 49.750 (yalnız 250 ₺'lik normal işlem düşmüş) |
| Bloke kartla işlem | "Kart BLOKE durumda, işlem reddedildi" |
| Kapalı alarma doğrudan UPDATE | `trg_alarm_kilit` reddetti: "Alarm N zaten FRAUD olarak kapatılmış" |
| Kapalı alarma procedure ile karar | `sp_alarm_karar` reddetti: "Alarm N için zaten karar verilmiş (FRAUD)" |
| Gece 3 dakikada 3 işlem, sonuncusu 2.500 ₺ | 90 puan (40 + 30 + 20), alarm; analist kararıyla FRAUD |
| Şehir / kategori raporu | 2 satır: İstanbul Kuyumcu ve İzmir Elektronik (alarm 1, fraud 1) |

**`normalizasyon.sql`:** 4NF ayrıştırması kayıpsız (6 satır = 6 satır, `birebir_ayni = t`). Normalize tablolardan
baştaki alarm raporunun 5 satırı geri üretildi; puanlar 0, 115, 20, 20, 90.

**`sp_para_gonder`, aynı anda çalışan bağlantılarla** (`mvn test` tek bağlantı kullandığı için ayrıca denendi):

| Deneme | Görülen |
|---|---|
| 8 bağlantı, Ayşe → Mehmet ve Mehmet → Ayşe toplam 4.000 transfer (`pgbench`) | Hepsi başarılı, 0 deadlock; toplam bakiye 100.000 ₺ kaldı, her bakiye transfer kayıtlarıyla tuttu |
| Aynı deneme, hesaplar id sırası yerine "önce gönderen, sonra alıcı" kilitlenince | Sürekli deadlock (deneme durdurulana kadar 200'den fazla) |
| Ayşe'nin alarm açan işlemi henüz commit edilmemişken transfer | Procedure kilitte bekledi, commit'ten sonra alarmı görüp reddetti |

## 4. DEMO.md akışı

12 adım ve 4b, temiz veriyle tarayıcıda baştan sona oynatıldı (Playwright betiği menü ve butonlara basıp ekrandaki metni okudu).

| Adım | Görülen | Kontrol |
|---|---|---|
| 1. Müşteri, normal harcama | 50.000,00 ₺; "İşlem onaylandı."; 35 ₺ İşlemlerim'de en üstte | 5/5 |
| 2. İmkânsız seyahat | "Henüz alarm yok"; admin panosu 5 / 10 / 5 / 1; 105 puan, alarm açıldı | 3/3 |
| 3. "Ben yapmadım" | Pencere beş müşteri sayfasında da açıldı, Esc ve dışına tıklama kapatmadı; "Hayır" → kart Bloke, 49.885,00 ₺ | 8/8 |
| 4. Bloke kartla harcama | "Kart BLOKE durumda, işlem reddedildi" | 1/1 |
| 4b. Para Gönder | Ayşe'ye (bloke) nedeni söylendi; Mehmet → Zeynep 500 ₺: 29.500,00 ₺ ve 20.500,00 ₺, listede −500 / +500; Mehmet → Ayşe: "Bu hesaba şu an para gönderilemiyor", bakiye değişmedi | 7/7 |
| 5. Gece + yüksek tutar | 75 puan, alarm açıldı | 1/1 |
| 6. Hız | 30 puan, alarm açılmadı | 1/1 |
| 7. Analist kararı | Pano 1 / 2 / 1 / 90,00 ₺; "Karar kaydedildi: Fraud"; Zeynep 16.500 → 20.500 ₺; ikinci sekmeden tekrar karar reddedildi, bakiye değişmedi | 7/7 |
| 8. Rapor | İlk iki satır İzmir / Elektronik ve Trabzon / Kuyumcu (alarm 1, fraud 1); admin de iki ekrana girdi | 3/3 |
| 9. Kullanıcı CRUD | Ekle, güncelle; işlemi olan kullanıcı pasif yapıldı, işlemsiz olan silindi; pasif girişte uyarı | 8/8 |
| 10. İşyeri CRUD | Arama (market, izmir, xyz), ekle, güncelle, sil; Kızılay Market silinemedi | 8/8 |
| 11. Kural CRUD | Güncelle, ekle, sil; puan vermiş kural pasif yapıldı; alarm eşiği ve transfer limiti değişti, yeni limit hemen uygulandı | 8/8 |
| 12. Yetki | Müşteri `/admin`'de, analist `/admin` ve `/musteri` sayfalarında 403 | 5/5 |
| Menü sayfaları | Müşteri 5, analist 3, admin 7: hepsi HTTP 200 | 3/3 |
| Genel | Konsol hatası yok (bilerek açılan 403'ler dışında); dışarıya istek yok | 2/2 |
| **Toplam** | | **70/70** |

## 5. Bu koşuda denenmeyenler

- Demonun 00:00–05:59 arasında oynanması ve 1. ile 2. adım arasında 10 dakikadan fazla beklenmesi
  (DEMO.md'deki 125, 50 ve 75 puanlık farklı sonuçlar).
- Safari ve Firefox, projeksiyon, JDK 21 ile çalıştırma, sıfırdan başka bir makineye kurulum.
