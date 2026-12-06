# Demo Senaryosu (~5 dakika)

Hocaya göstermeden önce veriyi sıfırlayın:

```bash
scripts/demo-reset.sh
mvn spring-boot:run
```

Tarayıcıda `http://localhost:8080/login`. Üç farklı tarayıcı profili (ya da
gizli pencere) açarsanız aynı anda admin/analist/müşteri olarak giriş
yapabilirsiniz. Tüm şifreler **1234**.

| Kullanıcı | Rol |
|---|---|
| ayse@demo.com | MUSTERI (kart •••• 1111) |
| can@demo.com | MUSTERI (kart •••• 4444 — fraud halkasında) |
| analist@demo.com | ANALIST |
| admin@demo.com | ADMIN |

---

## 1) Müşteri — normal işlem (Ayşe)

- Giriş: **ayse@demo.com**
- **Harcama Yap** → Kart •••• 1111, işyeri **Kızılay Market — Ankara**, tutar **35**, "Harcama Yap"
  (Ankara'daki bir işyeri seçin: İzmir'deki bir işyeri seçilirse 2. adımdaki puan değişir.)
- Beklenen: **"İşlem onaylandı."** — risk puanı gösterilmez.

## 2) Admin — İmkânsız Seyahat simülasyonu (Ayşe'nin kartına)

- Giriş: **admin@demo.com**
- **İşlem Simülatörü** → "İmkânsız seyahat" satırında kart olarak **Ayşe Yılmaz •••• 1111**'i seç → "İmkânsız Seyahat"
- Beklenen: *"İşlem eklendi (id=…). Risk puanı: 105. Tetiklenen kurallar: İmkânsız seyahat (+60), Kısa sürede çok işlem (+30), İlk kez kullanılan işyeri (+15). Alarm açıldı."*
- Neden bu kurallar? Simülatör Ayşe'nin kartına iki işlem yazar: Ankara'da (Kızılay Market) **10 dakika önce** 80 TL ve
  İzmir'de (Alsancak Elektronik) **şimdi** 90 TL. İzmir işlemi için:
  - **İmkânsız seyahat (+60):** kartın bir önceki işlemi Ankara'da (1. adımdaki 35 TL) — 520 km'yi dakikalar içinde gitmek imkânsız.
  - **İlk kez kullanılan işyeri (+15):** Ayşe Alsancak Elektronik'te daha önce hiç alışveriş yapmamış.
  - **Kısa sürede çok işlem (+30):** HIZ kuralı son 10 dakikadaki işlemleri (sınırlar dahil) sayar: 1. adımın 35 TL'si +
    simülatörün 80 TL'si + 90 TL = **3 işlem** ≥ eşik 3. Bu kural **adım sırasına bağlıdır**: 1. adımla 2. adım arasında
    10 dakikadan fazla geçerse yalnızca 2 işlem kalır, HIZ tetiklenmez ve puan **75** olur.
  - Ortalamanın üzerinde tutar tetiklenmez (90 TL, Ayşe'nin ortalamasının 5 katından küçük).
  - **Saat notu:** Demo 00:00–05:59 arasında yapılırsa GECE kuralı da tetiklenir (*Gece saatinde işlem* +20):
    bu adımda puan **125**, 5. adımda **95** olur.

## 3) Müşteri — bildirim + "Ben yapmadım" (Ayşe)

- Ayşe'nin sekmesine dön, sayfayı yenile
- Ana sayfadaki **"Okunmamış bildirimleriniz var"** satırındaki rozeti göster (okunmamış bildirim sayısı; satıra tıklayınca **Bildirimlerim** açılır, içinde "… işlemi siz mi yaptınız?" teyit bildirimi var).
  Rozet genelde **1**'dir (yalnızca FRAUD_TEYIT). Seed verideki tutarlar rastgele üretildiği için bütçe
  bildirimleri de düşebilir: **TEMPO** (ayın 5'inden itibaren, ay sonu tahmini üst sınırı aşarsa) ve/veya
  **LIMIT_ASIMI** (bu ayki toplam üst sınırı aşarsa). Bu durumda rozet **2** veya **3** görünür.
- **Bekleyen Onay** → işlemi gör → **"Ben yapmadım"** → onayı geçir
- Beklenen: *"Kartınız bloke edildi, tutar hesabınıza iade edildi."*

## 4) Bloke kartla işlem reddi (Ayşe)

- **Harcama Yap** → aynı kartla (•••• 1111) tekrar dene
- Beklenen: **"Kart BLOKE durumda, işlem reddedildi"** — trigger'dan gelen anlaşılır hata.
- **Kartlarım**'da kartın **BLOKE** göründüğünü de gösterebilirsiniz.

## 5) Admin — ikinci bir alarm (Can'ın kartına)

- Admin sekmesinde **İşlem Simülatörü** → "İmkânsız seyahat" satırında kart olarak **Can Öztürk •••• 4444**'ü seç → "İmkânsız Seyahat"
- Beklenen: *"İşlem eklendi (id=…). Risk puanı: 75. Tetiklenen kurallar: İmkânsız seyahat (+60), İlk kez kullanılan işyeri (+15). Alarm açıldı."*
  (Can'ın kartında son 10 dakikada yalnızca simülatörün 2 işlemi var; HIZ tetiklenmez.)

## 6) Analist — alarmı inceler ve FRAUD der

- Giriş: **analist@demo.com**
- **Alarmlar** → BEKLIYOR filtreli listede Can Öztürk'ü bul → satıra tıkla
- Detay sayfasında göster: **Kural Kırılımı** (İmkânsız seyahat 60, İlk kez kullanılan işyeri 15; toplam 75), **Müşterinin Son İşlemleri**, ve **Uyarı: cihaz paylaşan bağlı hesaplar** kutusu (Elif Şahin, Mehmet Kaya)
- Sağ üstteki **"FRAUD — kartı blokla"** butonuna bas
- Beklenen: *"Karar kaydedildi: FRAUD"*, Can'ın kartı artık BLOKE, parası iade edildi.

## 7) Admin — kural eşiğini değiştirir

- Admin sekmesinde **Kurallar** → YUKSEK_TUTAR satırında "Düzenle"
- Eşiği (örn. 5 → 6) değiştir, Kaydet
- Beklenen: *"Kural güncellendi."*

## 8) Denetim Log

- **Denetim Log** → tablo filtresinden **kural** seç
- Beklenen: En üstte, az önceki değişikliğin eski/yeni JSON'ı ve "Sistem Yöneticisi" kullanıcı adıyla göründüğünü göster.

## 9) Rapor

- Analist (veya admin) sekmesinde **Raporlar**
- Üstteki bar grafiği ve altındaki şehir/kategori tablosunu göster. İki alarm da İzmir'deki Alsancak Elektronik'te
  olduğu için **İzmir / Elektronik** satırı en üstte: Alarm Sayısı **2**, Fraud Sayısı **2**.

## 10) Fraud Halkası

- **Fraud Halkası** → Hesap Id olarak **4** (Can) gir → Sorgula
- Beklenen: Elif Şahin (derinlik 1), Mehmet Kaya (derinlik 2) — aynı cihazı paylaşan zincir.

## 11) Harcama Grafiği (Ayşe)

- Ayşe sekmesine dön → **Harcama Profilim**
- Beklenen: 3 çizgili grafik (gerçek/beklenen/üst sınır); içinde bulunulan ay kesikli çizgi ve
  "(devam ediyor)" etiketiyle ayrı gösteriliyor. Altındaki "Bu grafik nasıl çalışır?" bölümünde EWMA formülünün sade açıklaması.

---

Demo bitince (tekrar sunmadan önce) veriyi tekrar sıfırlayın: `scripts/demo-reset.sh`.
