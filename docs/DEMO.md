# Demo Senaryosu (~10 dakika)

Göstermeden önce veriyi sıfırlayın (uygulama kapalıyken):

```bash
scripts/demo-reset.sh
mvn spring-boot:run
```

Tarayıcıda `http://localhost:8080/login`. Üç rol için **üç ayrı tarayıcı**
kullanın (ör. müşteri Safari'de, analist Chrome'da, admin Firefox'ta).
Aynı tarayıcının sekmeleri ve gizli pencereleri oturum çerezini paylaşır;
birinde giriş yapınca diğerindeki oturum değişir. Tüm şifreler **1234**.

**Saat notu:** Demo 00:00–05:59 arasında yapılırsa GECE kuralı her işleme
+20 ekler: aşağıdaki puanlar 20 artar (2. adım 125, 6. adım 50) ve normal
harcamalar da puan alır.

| Kullanıcı | Rol |
|---|---|
| ayse@demo.com | Müşteri (kart •••• 1111, Ankara) |
| mehmet@demo.com | Müşteri (kart •••• 2222, İstanbul) |
| zeynep@demo.com | Müşteri (kart •••• 3333, İzmir) |
| analist@demo.com | Analist |
| admin@demo.com | Admin |

Demo verisinde hiç alarm yoktur; her müşterinin son 90 günde, kendi
şehrinde, gündüz yapılmış günde bir işlemi vardır (kurallar bu geçmişe
bakar).

**Yazım notu:** Ekranda rol ve durumlar Türkçe yazar (Müşteri, Bekliyor, Temiz, Fraud, Bloke); veritabanındaki
kodlar MUSTERI, BEKLIYOR, TEMIZ, FRAUD, BLOKE olarak durur (`common/Etiket.java` yalnız gösterimi çevirir).
Trigger ve procedure'lerden gelen hata mesajlarında kodun kendisi görünür (ör. "Kart BLOKE durumda").

---

## 1) Müşteri — ana sayfa ve normal harcama (Ayşe)

- Giriş: **ayse@demo.com** → rolüne göre **Ana sayfa**'ya yönlenir.
- Ana sayfada: bakiye kartı **50.000,00 ₺**, banka kartı •••• 1111 **Aktif** (fare üstüne gelince hafifçe eğilir), bu ayki harcama ve işlem sayısı,
  **Aylık harcama** (çubuk) ve **Kategori dağılımı** (halka) grafikleri, son 5 işlem ve "Tümünü gör".
  Tutarlar demonun yapıldığı güne göre değişir (örnek veri bugünden geriye 90 gün; ilk ay eksik olabilir,
  ayın 1'inde "bu ay" 0'dır). Grafiklerde yalnız ONAYLANDI işlemler sayılır.
- **Harcama Yap** → kart •••• 1111, işyeri **Kızılay Market — Ankara**, tutar **35** → "Harcama Yap"
- Beklenen: **"İşlem onaylandı."**
- **İşlemlerim**: en üstte bu 35 ₺'lik işlem (müşterinin işlem geçmişi sorgusu).

## 2) Admin — İmkânsız seyahat senaryosu (Ayşe'nin kartı)

- Önce analist sekmesinde **analist@demo.com** ile girip ana sayfayı göster: sayılar 0, **"Henüz alarm yok"**.
  7. adımda aynı sayfa dolu görünecek.
- Giriş: **admin@demo.com** → ana sayfada kullanıcı **5**, işyeri **10**, aktif kural **5**, bugünkü işlem sayısı
  (1. adımdan sonra **1**) ve **Şehirlere göre işlemler** grafiği → **İşlem Simülatörü**
- "İmkânsız seyahat" kutusunda kart **Ayşe Yılmaz •••• 1111** → "İmkânsız Seyahat"
- Beklenen: *"İşlem eklendi (id=…). Risk puanı: 105. Tetiklenen kurallar: İmkânsız seyahat (+60),
  Kısa sürede çok işlem (+30), İlk kez kullanılan işyeri (+15). Alarm açıldı."*
- Neden? Simülatör iki işlem yazar: 10 dk önce Ankara'da 80 ₺, şimdi İzmir'de (Alsancak Elektronik) 90 ₺.
  - **İmkânsız seyahat (+60):** kartın bir önceki işlemi Ankara'da, İzmir 520 km uzakta; aradaki süre en fazla
    10 dakika, bu hızla gidilemez (eşik 900 km/saat). Önceki işlem hangisi daha yeniyse odur: 1. adım az önce
    yapıldıysa 35 ₺'lik işlem (detayda "Ankara → 520.5 km, 0 dk içinde" yazar), değilse simülatörün 80 ₺'si ("10 dk").
  - **İlk kez kullanılan işyeri (+15):** Ayşe bu işyerinde hiç alışveriş yapmamış.
  - **Kısa sürede çok işlem (+30):** son 10 dakikada 3 işlem var (1. adımdaki 35 ₺ + 80 ₺ + 90 ₺).
    1. adımdan bu yana 10 dakikadan fazla geçtiyse yalnız 2 işlem kalır, HIZ tetiklenmez, puan **75** olur.
  - Toplam puan alarm eşiğini (**60**, `ayar` tablosu) geçtiği için `trg_islem_risk` alarm açtı.

## 3) Müşteri — "Ben yapmadım" (Ayşe)

- Ayşe'nin sekmesinde ana sayfayı yenile: sağ altta **Fraud Asistanı** penceresi açılır (Alsancak Elektronik,
  90,00 ₺, saat, **"Bu işlemi siz mi yaptınız?"**). Kaynağı `alarm` tablosunda durumu BEKLIYOR olan alarmlar.
- Göster: Esc ya da dışına tıklamak kapatmaz, arkadaki sayfa kullanılamaz; hangi müşteri sayfasına gidilse çıkar.
  Birden fazla alarm varsa sırayla sorar ("2 işlem yanıt bekliyor", her cevapta azalır).
- **"Hayır"** → onay kutusunu geç. (Aynı form Onay Bekleyenler ekranındaki "Ben yapmadım" ile aynı adrese gider.)
- Beklenen: *"Kartınız bloke edildi, tutar hesabınıza iade edildi."* (`sp_musteri_teyit`)
- Ana sayfa: kart •••• 1111 gri ve **Bloke**, bakiye **49.885,00 ₺**
  (50.000 − 35 − 80 − 90 + 90 iade; yalnız alarmlı işlem iade edilir).

## 4) Bloke kartla işlem reddi (Ayşe)

- **Harcama Yap** → aynı kartla tekrar dene (ör. 50 ₺).
- Beklenen: **"Kart BLOKE durumda, işlem reddedildi"** — `trg_islem_on_kontrol` trigger'ından gelen mesaj.

## 4b) Para Gönder — bloke hesap (Ayşe, sonra Mehmet)

- Ayşe'nin sekmesinde **Para Gönder** → IBAN **TR00 0000 0000 0000 0000 0000 04** (Mehmet), tutar **100** → "Gönder"
- Beklenen: *"Kartınız bloke olduğu için para gönderemezsiniz"*. Kendi hesabı olduğu için nedeni açıkça görür.
- Aynı tarayıcıda çıkış yap, **mehmet@demo.com** ile gir → ana sayfada **"Para gönder"** → IBAN **TR00 0000 0000 0000 0000 0000 05**
  (Zeynep; boşluklu yazılabilir), tutar **500**, açıklama **Kira** → *"Para gönderildi."* Altındaki listede kırmızı **−500,00 ₺**.
- Aynı ekrandan Ayşe'ye dene: IBAN **TR00 0000 0000 0000 0000 0000 03**, tutar **100** →
  *"Bu hesaba şu an para gönderilemiyor"*. Ayşe'nin kartının bloke olduğu Mehmet'e söylenmez.
- Ana sayfa: bakiye **29.500,00 ₺** (30.000 − 500); reddedilen deneme bakiyeyi değiştirmedi.
- Bütün kontroller `sp_para_gonder` içindedir. Transfer kart işlemi değildir: `islem` tablosuna yazılmaz, puanlanmaz,
  panolardaki işlem ve alarm sayıları değişmez.

## 5) Admin — serbest form ile gece + yüksek tutar (Zeynep'in kartı)

- **İşlem Simülatörü** → **Serbest İşlem**: kart **Zeynep Demir •••• 3333**, işyeri **Trabzon Kuyumcu — Trabzon**,
  tutar **4000**, saat **03:00** → "İşlemi Ekle"
- Beklenen: *"… Risk puanı: 75. Tetiklenen kurallar: Ortalamanın üzerinde tutar (+40), Gece saatinde işlem (+20),
  İlk kez kullanılan işyeri (+15). Alarm açıldı."*
- (Saat şu andan ileri olamaz; demo 03:00'ten önceyse 00:00 ile şu an arasında bir saat seçin.)

## 6) Admin — Hız senaryosu, eşik altı (Mehmet'in kartı)

- "Hız" kutusunda kart **Mehmet Kaya •••• 2222** → "Hız (3 işlem)"
- Beklenen: *"… Risk puanı: 30. Tetiklenen kurallar: Kısa sürede çok işlem (+30). Alarm açılmadı."*
- Göster: kural puan verdi ama toplam (30) alarm eşiğinin (60) altında, alarm açılmadı.
  (Gece yapılırsa GECE +20 ile 50 olur; yine eşiğin altında.)

## 7) Analist — alarmı inceler ve FRAUD der

- Analist sekmesinde **Ana sayfa**'yı yenile: bekleyen alarm **1**, toplam alarm **2**, fraud kararı **1**
  (Ayşe'nin "Hayır" cevabı), incelenen tutar **90,00 ₺**; son 30 günün günlük işlem tutarı, kural dağılımı ve en yüksek
  puanlı bekleyen alarmlar (en çok 5). Kural dağılımı alarm açmayan işlemlerin kurallarını da sayar (6. adımdaki Hız).
- **Alarmlar** → Bekliyor filtresi → **Zeynep Demir / Trabzon Kuyumcu / 4.000,00 ₺ / 75** satırı
- Detayda solda alarm kartı, sağda **Fraud Asistanı** kartı: dairesel risk göstergesinde **75**, **Orta risk** (60–99 puan; 100 ve üstü **Yüksek risk**, halka 100 puanda tam dolar),
  tetiklenen kurallar (`fn_alarm_aciklama`): Ortalamanın üzerinde tutar +40, Gece saatinde işlem +20,
  İlk kez kullanılan işyeri +15; müşterinin diğer alarmları ve bunlardan FRAUD olanlar (0 / 0) ve
  "Bu bir öneridir, kararı analist verir." Altında müşterinin son işlemleri.
- Asistan kural tabanlıdır: puanları veritabanındaki trigger verir, ekran yalnız özetler.
- **"Fraud — kartı blokla"** → *"Karar kaydedildi: Fraud"* (`sp_alarm_karar`). Kart bloke, işlem reddedildi, 4000 ₺ iade.
- Karar butonları kaybolur. Kapanmış alarma yeniden karar verilemez — **aynı karar bile**: eski sayfadan
  ya da ikinci sekmeden tekrar "Fraud"a basılırsa *"Alarm N için zaten karar verilmiş (FRAUD)"* çıkar, para
  ikinci kez iade edilmez (`sp_alarm_karar` BEKLIYOR kontrolü). Procedure atlanıp alarm doğrudan UPDATE edilse
  bile `trg_alarm_kilit` engeller: *"Alarm N zaten FRAUD olarak kapatılmış"*. (SQL ile göstermek için: demoya
  başlamadan önce, `scripts/demo-reset.sh`'tan hemen sonra `psql -d frauddb -f db/demo_test.sql` — adım 6 trigger,
  adım 6b procedure; script sonunda ROLLBACK eder).

## 8) Analist — rapor

- **Raporlar** (`fn_rapor_sehir_kategori`, son 90 gün): en üstte **İzmir / Elektronik** (alarm 1, fraud 1) ve
  **Trabzon / Kuyumcu** (alarm 1, fraud 1). Tarih aralığı filtrelenebilir.
- Admin de **Alarmlar** ve **Raporlar** ekranlarına girebilir (menünün "Analiz" bölümü).

## 9) CRUD 1 — Kullanıcı (Admin)

- **Kullanıcılar** → "Yeni kullanıcı": Ad **Deniz Ak**, email **deniz@demo.com**, şifre **1234**, rol **Müşteri**,
  başlangıç bakiyesi **5000** → *"Kullanıcı eklendi."*
- Yeni pencerede **deniz@demo.com** ile giriş: ana sayfada bakiye **5.000,00 ₺** ve otomatik açılan kart **Aktif**
  (hesap ve kart aynı transaction'da açılır). Bir harcama yap (ör. Çankaya Döner, 120 ₺) → "İşlem onaylandı."
- Admin: Deniz satırında **Düzenle** → ad **Deniz Akın** → *"Kullanıcı güncellendi."*
- Admin: Deniz satırında **Sil** → *"Bu kullanıcının geçmiş kayıtları (işlem, transfer ya da alarm kararı) olduğu için silinemedi; pasif duruma alındı."*
  (FK hatası yakalanır, kullanıcı `aktif = false` olur. Yeni giriş denemesinde *"Hesabınız pasif durumda. Yöneticiye başvurun."*
  çıkar; o anda açık olan oturumu ise çıkış yapana kadar sürer.)
- İşlemi olmayan bir kullanıcı (ör. yeni eklenen bir analist) silinince: *"Kullanıcı tamamen silindi."*

## 10) CRUD 2 — İşyeri (Admin)

- **İşyerleri** → arama kutusuna **market** → "Ara": Kızılay Market ve Kadıköy Market listelenir (ad, kategori ya da şehirde geçer);
  **izmir** → İzmir'deki işyerleri; **xyz** → *"Aramanızla eşleşen işyeri bulunamadı."*; "Temizle" → tüm liste.
- **İşyerleri** → "Yeni işyeri": **Demo Kafe**, kategori Restoran, şehir Ankara → *"İşyeri eklendi."*
- **Düzenle** → ad **Demo Kafe Kızılay** → *"İşyeri güncellendi."*
- **Sil** → *"İşyeri silindi."*
- **Kızılay Market**'i silmeyi dene → *"İşlem yapılamadı: bu kayıt başka bir tabloda kullanılıyor ya da seçilen bağlantılı kayıt yok."*
  (işlemi olan işyeri FK nedeniyle silinmez; hata anlaşılır mesaja çevrilir).

## 11) CRUD 3 — Kural (Admin)

- **Kurallar** → GECE satırında **Düzenle** → puan **25** → *"Kural güncellendi."* (bir sonraki işlemden itibaren geçerli)
- "Yeni kural": tip **YUKSEK_TUTAR**, ad **Çok yüksek tutar**, puan **60**, eşik **15** → *"Kural eklendi."*
- Bu yeni kuralı **Sil** → *"Kural tamamen silindi."* Daha önce puan vermiş bir kural silinirse
  silinmez, pasif yapılır (kural_ihlal kaydı FK nedeniyle korunur).
- Aynı sayfadaki **Alarm eşiği** formu `ayar` tablosundaki ALARM_ESIK değerini, yanındaki **Transfer limiti** formu TRANSFER_LIMIT değerini
  (başlangıçta 20.000 ₺, tek transferin üst sınırı) değiştirir.

## 12) Yetki — 403

- Müşteri sekmesinde (4b'den sonra Mehmet) adres çubuğuna `http://localhost:8080/admin` yaz →
  **"Bu sayfaya erişim yetkiniz yok (403)"**. Analist de `/admin/**` ve `/musteri/**` sayfalarına giremez.

---

Demo bitince tekrar sunmadan önce: `scripts/demo-reset.sh`.

> **Önemli:** `mvn test`'ten ve demodan önce her zaman `scripts/demo-reset.sh` çalıştırın. Testler ve bu
> dosyadaki sayılar temiz demo verisini bekler; demodan sonra reset yapılmazsa (Ayşe'nin kartı BLOKE kalır)
> testlerin bir kısmı düşer. Sıra: `scripts/demo-reset.sh` → `mvn test` → `scripts/demo-reset.sh` → demo.
