# FraudGuard — Fraud Tespit Sistemi

BMT-311 Veri Tabanı Yönetim Sistemleri dönem projesi. Kart işlemlerini
5 kurala göre puanlayıp şüpheli olanlar için alarm açan bir sistem.
Fraud mantığı (trigger/procedure/fonksiyon) PostgreSQL'de; Spring Boot +
Thymeleaf arayüzü bunları çağırır, mantığı tekrar yazmaz.

**Stack:** Java 21, Spring Boot 3, Thymeleaf, Spring Security, JdbcTemplate
(JPA yok), PostgreSQL.

## Kurulum

**Ön koşullar:** JDK 21 (veya üstü), Maven 3.9+, PostgreSQL 16.
Kontrol: `java -version`, `mvn -v`, `psql --version`.

```bash
# PostgreSQL (zaten kuruluysa atlayın)
brew install postgresql@16
brew services start postgresql@16

# Veritabanı
createdb frauddb

# Şemayı + seed veriyi yükle (trigger/procedure/fonksiyonlar dahil)
scripts/demo-reset.sh

# Uygulamayı çalıştır
mvn spring-boot:run
```

Tarayıcıda `http://localhost:8080/login`.

Varsayılan bağlantı `localhost:5432/frauddb`; kullanıcı adı **`ege`**, şifre
boş (`src/main/resources/application.yml`: `${DB_USERNAME:ege}`,
`${DB_PASSWORD:}`). `scripts/demo-reset.sh` ise `psql`'i işletim sistemi
kullanıcınızla (`whoami`) çalıştırır. Başka bir makinede veya kullanıcıyla
çalışırken ikisini de ortam değişkenleriyle verin:

```bash
DB_USERNAME=postgres DB_PASSWORD=sifre mvn spring-boot:run
DB_KULLANICI=postgres scripts/demo-reset.sh
```

> **Önemli:** `mvn test`'ten ve demodan önce her zaman `scripts/demo-reset.sh`
> çalıştırın. Testler ve DEMO.md'deki sayılar temiz demo verisini bekler; demo
> oynandıktan sonra reset yapılmazsa (ör. Ayşe'nin kartı BLOKE kalır) testlerin
> bir kısmı düşer.

## Veriyi sıfırlama

Test ederken veri değişir (bakiye, alarm, kart durumu vb). Elle
UPDATE/DELETE yapmak yerine **her zaman** şu scripti çalıştırın:

```bash
scripts/demo-reset.sh
```

Bu script `db/fraud_db.sql`'i `frauddb`'ye yeniden yükler (şema
DROP/CREATE ile sıfırdan kurulur). Çalıştırmadan önce uygulamayı
durdurun (açık bağlantılar şemayı kilitleyebilir).

## Demo kullanıcıları

Tüm şifreler **1234**.

| Email | Rol | Not |
|---|---|---|
| admin@demo.com | ADMIN | Kullanıcı / işyeri / kural yönetimi (CRUD), işlem simülatörü; analist ekranlarına da erişir |
| analist@demo.com | ANALIST | Alarmları inceler, FRAUD/TEMIZ kararı verir, rapor görür |
| ayse@demo.com | MUSTERI | Kart •••• 1111 (Ankara) |
| mehmet@demo.com | MUSTERI | Kart •••• 2222 (İstanbul) |
| zeynep@demo.com | MUSTERI | Kart •••• 3333 (İzmir) |

Tam demo akışı için: [`docs/DEMO.md`](docs/DEMO.md).

## Veritabanı şeması

`db/fraud_db.sql` — tablolar, trigger'lar, stored procedure'ler, sorgu
fonksiyonları ve örnek veri tek dosyada:

- **12 tablo:** rol, kullanici, hesap, kart, sehir, kategori, isyeri, islem, kural, kural_ihlal, alarm, ayar
- **3 trigger:** `trg_islem_on_kontrol`, `trg_islem_risk`, `trg_alarm_kilit`
- **2 procedure:** `sp_alarm_karar`, `sp_musteri_teyit`
- **Arayüzdeki sorgu fonksiyonları:** `fn_alarm_aciklama`, `fn_rapor_sehir_kategori`

Diğer dosyalar: `db/normalizasyon.sql` (1NF → 4NF adımları),
`db/demo_test.sql` (demo akışının SQL hâli), `docs/ISTER_KONTROL.md`
(her ister → ekran/dosya). Şemayı değiştirmeden önce proje sahibine
danışın (bkz. `CLAUDE.md`).

## Testler

```bash
scripts/demo-reset.sh   # önce: testler temiz demo verisi bekler
mvn test
```

Testler gerçek `frauddb` veritabanına karşı çalışır, `@Transactional`
olduğu için her test sonunda otomatik rollback olur — demo verisini
etkilemez. Ama temiz veri **bekler**: demodan sonra reset yapmadan
çalıştırılırsa bir kısmı düşer.
