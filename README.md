<p align="center">
  <img src="src/main/resources/static/css/icons/favicon.svg" width="88" alt="FraudGuard logosu">
</p>

<h1 align="center">FraudGuard</h1>

<p align="center">Kart işlemlerini 5 kurala göre puanlayan, şüpheli olanlar için alarm açan fraud tespit sistemi.<br>
BMT-311 Veri Tabanı Yönetim Sistemleri dönem projesi</p>

Her işlem kaydedilirken PostgreSQL'deki trigger'lar onu puanlar. Toplam puan eşiğe ulaşırsa alarm açılır;
müşteri "bu işlemi ben yapmadım" diyebilir ya da analist karar verir. Fraud çıkan işlemde kart bloke olur,
tutar iade edilir. Bu mantığın tamamı veritabanındadır; Java arayüzü onu çağırır, tekrar yazmaz.

**Teknolojiler:** Java 21, Spring Boot 3, Thymeleaf, Spring Security, JdbcTemplate (JPA yok), PostgreSQL 16.
Font, ikon ve grafik kütüphanesi (Chart.js) projenin içindedir; CDN kullanılmaz.

| Giriş | Müşteri ana sayfası |
|---|---|
| ![Giriş sayfası](docs/ekran/giris.jpg) | ![Müşteri ana sayfası](docs/ekran/musteri-ana-sayfa.jpg) |
| **Analist panosu** | **Alarm detayı** |
| ![Analist panosu](docs/ekran/analist-panosu.jpg) | ![Alarm detayı](docs/ekran/alarm-detayi.jpg) |

## Özellikler

**Müşteri**
- Ana sayfa: bakiye, kart, bu ayki harcama; aylık harcama ve kategori dağılımı grafikleri, son 5 işlem
- Harcama Yap; kart ve tarih filtreli, sayfalı İşlemlerim listesi
- Para Gönder: IBAN ile başka müşteriye transfer, altında gelen (yeşil +) ve giden (kırmızı −) transferler
- Fraud Asistanı penceresi: bekleyen alarm varsa her sayfada "Bu işlemi siz mi yaptınız?" diye sorar
- Onay Bekleyenler: aynı soruların listesi ("Ben yaptım" / "Ben yapmadım")

**Analist**
- Pano: alarm sayıları, son 30 günün günlük işlem tutarı, kural dağılımı, en riskli 5 bekleyen alarm
- Alarmlar: durum filtresi; detayda risk göstergesi, tetiklenen kurallar ve müşterinin geçmişi
- Karar: "Temiz — işlem geçerli" ya da "Fraud — kartı blokla"; kapanmış alarmın kararı değiştirilemez
- Raporlar: tarih aralığına göre şehir × kategori raporu

**Admin**
- Pano: kullanıcı, işyeri, aktif kural ve bugünkü işlem sayısı; şehirlere göre işlemler
- Kullanıcı, işyeri ve kural için tam CRUD (ekle, listele, güncelle, sil)
- İşyerlerinde ad, kategori ya da şehre göre arama; kullanıcılarda rol ve durum filtresi
- Alarm eşiğini, transfer limitini ve kural puanlarını değiştirme
- İşlem Simülatörü: hazır "Hız" ve "İmkânsız seyahat" senaryoları, saati seçilebilen serbest işlem
- Analistin Alarmlar ve Raporlar ekranları

**Fraud Asistanı** kural tabanlıdır: puanları veritabanındaki trigger verir, asistan yalnız gösterir. Dış servis kullanmaz.

### Fraud kuralları

| Kural | Ne zaman tetiklenir | Puan |
|---|---|---|
| `GECE` | İşlem 00:00–05:59 arasında | 20 |
| `YUKSEK_TUTAR` | Tutar, kartın son 90 gün ortalamasının 5 katından fazla (en az 3 geçmiş işlem varsa) | 40 |
| `YENI_ISYERI` | Kart bu işyerinde ilk kez kullanılıyor | 15 |
| `HIZ` | 10 dakikada 3 veya daha fazla işlem | 30 |
| `IMKANSIZ_SEYAHAT` | Önceki işlemin şehrinden gelmek için 900 km/saatten fazla hız gerekiyor | 60 |

Toplam **60** ve üzeriyse alarm açılır. Tablodakiler başlangıç değerleridir; admin puanları ve eşikleri Kurallar ekranından değiştirir.
Kurallar yalnız kart işlemlerine uygulanır; para transferi puanlanmaz, ama bloke kartı ya da bekleyen alarmı olan
hesap para gönderemez ve alamaz.

## Mimari

```
Tarayıcı → controller → service → repository → PostgreSQL (trigger, procedure, fonksiyon)
```

- **controller** (`web/`): adresler ve ekranlar. **service**: iş akışı ve transaction. **repository**: her yöntem tek SQL.
- Yetki, `config/SecurityConfig.java` içinde adrese göre verilir; yanlış rol 403 sayfası görür.

`db/fraud_db.sql` içindekiler:

- **13 tablo:** rol, kullanici, hesap, kart, sehir, kategori, isyeri, islem, kural, kural_ihlal, alarm, ayar, transfer
- **3 trigger:** `trg_islem_on_kontrol`, `trg_islem_risk`, `trg_alarm_kilit`
- **3 procedure:** `sp_alarm_karar`, `sp_musteri_teyit`, `sp_para_gonder`
- **Ekrandan çağrılan sorgu fonksiyonları:** `fn_alarm_aciklama`, `fn_rapor_sehir_kategori`

### Klasör yapısı

```
db/
  fraud_db.sql          şema, trigger, procedure, fonksiyonlar ve örnek veri
  normalizasyon.sql     1NF → 4NF adımları (ayrı şemada çalışır)
  demo_test.sql         demo akışının SQL hâli (sonunda ROLLBACK)
scripts/demo-reset.sh   veritabanını temiz demo verisine döndürür
src/main/java/com/fraud/detector/
  web/  service/  repository/  model/  security/  config/  common/
src/main/resources/
  templates/            Thymeleaf sayfaları (musteri, analist, admin, fragments, error)
  static/               CSS, JS, font ve ikonlar
src/test/java/          testler
docs/                   DEMO, ISTER_KONTROL, TEST_RAPORU ve ekran görüntüleri
```

## Kurulum

**Ön koşullar:** JDK 21 (veya üstü), Maven 3.9+, PostgreSQL 16.
Kontrol: `java -version`, `mvn -v`, `psql --version`.

```bash
# PostgreSQL (zaten kuruluysa atlayın)
brew install postgresql@16
brew services start postgresql@16

# Veritabanı
createdb frauddb

# Şemayı ve örnek veriyi yükle
scripts/demo-reset.sh

# Uygulamayı çalıştır
mvn spring-boot:run
```

Tarayıcıda `http://localhost:8080/login`.

Varsayılan bağlantı `localhost:5432/frauddb`; kullanıcı adı **`ege`**, şifre boş
(`src/main/resources/application.yml`). `scripts/demo-reset.sh` ise `psql`'i işletim sistemi
kullanıcınızla (`whoami`) çalıştırır. Başka bir makinede ikisini de ortam değişkenleriyle verin:

```bash
DB_KULLANICI=postgres scripts/demo-reset.sh
DB_USERNAME=postgres DB_PASSWORD=sifre mvn spring-boot:run   # mvn test için de aynısı
```

## Demo kullanıcıları

Tüm şifreler **1234**.

| E-posta | Rol | Not |
|---|---|---|
| ayse@demo.com | Müşteri | Kart •••• 1111 (Ankara) |
| mehmet@demo.com | Müşteri | Kart •••• 2222 (İstanbul) |
| zeynep@demo.com | Müşteri | Kart •••• 3333 (İzmir) |
| analist@demo.com | Analist | Alarmları inceler, karar verir, rapor görür |
| admin@demo.com | Admin | Yönetim ekranları ve simülatör; analistin Alarmlar ve Raporlar ekranlarına da girer |

Adım adım demo: [`docs/DEMO.md`](docs/DEMO.md).

## Veriyi sıfırlama ve testler

```bash
scripts/demo-reset.sh   # önce: testler ve demo temiz veri bekler
mvn test                # 11 sınıf, 98 test
```

- `demo-reset.sh`, `fraud` şemasını silip `db/fraud_db.sql`'den yeniden kurar. Çalıştırmadan önce uygulamayı
  durdurun (açık bağlantılar şemayı kilitleyebilir).
- Testler gerçek `frauddb` veritabanında çalışır; her test sonunda geri alındığı (`@Transactional`) için demo
  verisi değişmez. Demo oynandıktan sonra sıfırlamadan çalıştırılırsa bir kısmı düşer (ör. Ayşe'nin kartı bloke kalır).

## Belgeler

- [`docs/ISTER_KONTROL.md`](docs/ISTER_KONTROL.md): her ister → ekran, dosya, test
- [`docs/TEST_RAPORU.md`](docs/TEST_RAPORU.md): son test sonuçları
- [`docs/DEMO.md`](docs/DEMO.md): sunum akışı
