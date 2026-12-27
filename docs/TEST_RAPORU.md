# Test Raporu — FraudGuard v3

**Tarih:** 27.12.2026, 10:29–10:31. **Sonuç:** bütün kontroller geçti.
**Ortam:** macOS, PostgreSQL 16.16, Maven 3.10.1, JDK 27 (hedef sürüm 21), Spring Boot 3.3.5, Google Chrome.

Buradaki her sonuç bu koşuda komut çıktısından ya da tarayıcıdan okundu.

## 1. Komutlar

Sırayla çalıştırıldı:

| Komut | Sonuç |
|---|---|
| `scripts/demo-reset.sh` | Hatasız |
| `mvn test` | 81 test: 0 hata, 0 başarısız, 0 atlanan |
| `psql -d frauddb -v ON_ERROR_STOP=1 -f db/demo_test.sql` | Hatasız, sonunda ROLLBACK |
| `psql -d frauddb -v ON_ERROR_STOP=1 -f db/normalizasyon.sql` | Hatasız; ikinci kez çalıştırınca da hatasız |

Bunlardan sonra veritabanında 270 işlem, 0 alarm, üç kart AKTIF ve toplam 100.000 ₺ bakiye vardı:
testler ve betikler demo verisini değiştirmedi.

## 2. Otomatik testler

| Sınıf | Test | Neyi sınar |
|---|---|---|
| `RegresyonSenaryoTest` | 18 | Trigger ve procedure'ler: puanlar, alarm, karar, iade, kilit |
| `CrudTest` | 17 | Kullanıcı, işyeri, kural: ekle, güncelle, sil, geçersiz giriş |
| `AnaSayfaPanoTest` | 10 | Analist ve admin panolarının sayıları |
| `GorunumKurallariTest` | 10 | Risk seviyesi ve ekran metinleri |
| `FraudAsistaniTest` | 9 | Müşteri penceresi ve analist kartı |
| `RolYetkiTest` | 6 | Rol bazlı erişim, başkasının alarmına cevap verememe |
| `HarcamaGrafikTest` | 4 | Müşteri grafiklerinin sorguları |
| `VeriHatasiCozumleyiciTest` | 3 | Veritabanı hatasını anlaşılır mesaja çevirme |
| `MusteriIslemServiceTest` | 2 | Müşteri harcaması |
| `AdminSimulatorServiceTest` | 2 | Hız ve İmkânsız seyahat senaryoları |
| **Toplam** | **81** | |

## 3. Veritabanı

`information_schema` sayımı: 12 tablo, 3 trigger, 2 procedure, 13 fonksiyon.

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

## 4. DEMO.md akışı

12 adım, temiz veriyle tarayıcıda baştan sona oynatıldı (Playwright betiği menü ve butonlara basıp ekrandaki metni okudu).

| Adım | Görülen | Kontrol |
|---|---|---|
| 1. Müşteri, normal harcama | 50.000,00 ₺; "İşlem onaylandı."; 35 ₺ İşlemlerim'de en üstte | 5/5 |
| 2. İmkânsız seyahat | "Henüz alarm yok"; admin panosu 5 / 10 / 5 / 1; 105 puan, alarm açıldı | 3/3 |
| 3. "Ben yapmadım" | Pencere dört müşteri sayfasında da açıldı, Esc ve dışına tıklama kapatmadı; "Hayır" → kart Bloke, 49.885,00 ₺ | 7/7 |
| 4. Bloke kartla harcama | "Kart BLOKE durumda, işlem reddedildi" | 1/1 |
| 5. Gece + yüksek tutar | 75 puan, alarm açıldı | 1/1 |
| 6. Hız | 30 puan, alarm açılmadı | 1/1 |
| 7. Analist kararı | Pano 1 / 2 / 1 / 90,00 ₺; "Karar kaydedildi: Fraud"; bakiye 16.000 → 20.000 ₺; ikinci sekmeden tekrar karar reddedildi, bakiye değişmedi | 7/7 |
| 8. Rapor | İlk iki satır İzmir / Elektronik ve Trabzon / Kuyumcu (alarm 1, fraud 1); admin de iki ekrana girdi | 3/3 |
| 9. Kullanıcı CRUD | Ekle, güncelle; işlemi olan kullanıcı pasif yapıldı, işlemsiz olan silindi; pasif girişte uyarı | 8/8 |
| 10. İşyeri CRUD | Arama (market, izmir, xyz), ekle, güncelle, sil; Kızılay Market silinemedi | 8/8 |
| 11. Kural CRUD | Güncelle, ekle, sil; puan vermiş kural pasif yapıldı; alarm eşiği değişti | 5/5 |
| 12. Yetki | Ayşe `/admin`'de, analist `/admin` ve `/musteri` sayfalarında 403 | 5/5 |
| Menü sayfaları | Müşteri 4, analist 3, admin 7: hepsi HTTP 200 | 3/3 |
| Genel | Konsol hatası yok (bilerek açılan 403'ler dışında); dışarıya istek yok | 2/2 |
| **Toplam** | | **59/59** |

## 5. Bu koşuda denenmeyenler

- Demonun 00:00–05:59 arasında oynanması ve 1. ile 2. adım arasında 10 dakikadan fazla beklenmesi
  (DEMO.md'deki 125, 50 ve 75 puanlık farklı sonuçlar).
- Safari ve Firefox, projeksiyon, JDK 21 ile çalıştırma, sıfırdan başka bir makineye kurulum.
