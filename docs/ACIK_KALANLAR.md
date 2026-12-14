# Açık Kalanlar

v2.0 incelemesinden (1 tur BHR + Codex) ertelenen 6 MINOR ve 3 NIT, v2.1'de kapatıldı. Açık madde yok.

| # | Bulgu | v2.1'de yapılan |
|---|---|---|
| 1 | README, DB kullanıcısının varsayılanını `whoami` olarak anlatıyordu | README artık `application.yml` ile aynı şeyi söylüyor: kullanıcı `ege`, şifre boş. `demo-reset.sh`'ın `whoami` kullandığı ve ikisinin nasıl değiştirileceği de yazılı. |
| 2 | `hesapAc` / `kartAc`, `KullaniciRepository` içindeydi | Taşındı: `HesapRepository.ekle` ve `KartRepository.ekle`. Gerekçe: her repository yalnız kendi tablosuna yazıyor. "Hesap INSERT'i nerede?" sorusunun cevabı dosya adından belli. `KullaniciService.ekle` üç adımı tek `@Transactional` içinde sırayla çağırıyor. |
| 3 | `Kart` ve `Kullanici` kayıtlarında ekranda kullanılmayan alanlar vardı | `Kart` = (id, sahip, son4, durum), `Kullanici` = (id, adSoyad, email, rolId, rolAdi, aktif). Sorgulardan `iban`, `hesap_id`, `sifre_hash`, `olusturma` çıkarıldı. |
| 4 | `normalizasyon.sql`'de 2NF ve BCNF açıklamaları çelişiyordu (`kural_kod → kural_adi`) | 2NF adımına not eklendi: bağımlılık düz tablodaki veride geçerli; asıl şemada kural id ile tanımlanıyor. |
| 5 | Simülatör senaryolarının testi yoktu | `AdminSimulatorServiceTest` eklendi: Hız (+30, alarm açılmaz) ve İmkânsız seyahat (+60, alarm açılır). |
| 6 | Gece uyarısı yalnız DEMO 2. adımdaydı | DEMO.md'nin başına genel saat notu eklendi (2. adım 125, 6. adım 50), 6. adıma da not düşüldü. ISTER_KONTROL güncellendi. |
| 7 | `analist/home.html`'de fazla virgül | Düzeltildi. |
| 8 | Eskimiş yorumlar (`SecurityConfig`, `GlobalExceptionHandler`) | Düzeltildi. |
| 9 | `fraud_db.sql` başlığı "(3NF)" diyordu | "(BCNF, bkz. db/normalizasyon.sql)" yapıldı. |

Ayrıca DEMO.md'deki "gizli pencere" önerisi düzeltildi: aynı tarayıcının gizli pencereleri oturumu paylaşır. Artık üç rol için üç ayrı tarayıcı (Safari, Chrome, Firefox) öneriliyor.
