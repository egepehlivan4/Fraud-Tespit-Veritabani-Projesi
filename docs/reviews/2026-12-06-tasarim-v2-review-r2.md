# BHR — tasarim-v2, Round 2

- Hedef: `tasarim-v2-duzeltme` @ 0d30aa3 (`git diff d79837d..0d30aa3`, 34 dosya; Java değişikliği yok)
- Tür: code
- VERDICT: **PASS** (CRITICAL 0, MAJOR 0, MINOR 3, NIT 3)
- PRIOR: none (round 1'de CRITICAL/MAJOR yoktu). Round 1'in 13 bulgusu her örnekte kapalı.
- Open list: none
- not_checked: mvn/script/app çalıştırılmadı (ana iş parçacığının ölçümleri kullanıldı); JetBrains woff2 içindeki Türkçe glif kapsamı (araç yok); alarm detay başlığının dar ekran düzeni.

## Ertelenen bulgular
MINOR:
1. `static/js/arayuz.js:40-53` — `.alan-hata` label içinde: ekran okuyucu hata metnini iki kez okur. Düzeltme: span'a `aria-hidden="true"` ya da label'ın dışına ekle.
2. `docs/DEMO.md:49` — "Bildirimlerim rozetini göster"; rozet artık ana sayfadaki "Okunmamış bildirimleriniz var" satırında.
3. `docs/ISTER_KONTROL.md:81,97` — eski menü adları (İşlemlerim, Bildirimler, Ayarlar).

NIT: `app.css:145,286` 2px boşluklar; satır tıklamada orta tık/shift yok; "Hoşgeldin" → "Hoş geldin".

PASS sonrası değişiklik yapılmadı; bulgular ertelendi (kullanıcıya raporlandı).
