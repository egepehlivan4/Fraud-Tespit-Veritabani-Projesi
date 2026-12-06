# BHR — tasarim-v2, Round 1

- Hedef: `tasarim-v2` @ d79837d (`git diff main..HEAD`, 59 dosya, Java değişikliği yok)
- Tür: code (şablon/CSS + belgeler)
- VERDICT: **PASS** (CRITICAL 0, MAJOR 0, MINOR 9, NIT 4)
- Open list: none

## Bulgular (ertelenen, özet)
MINOR:
1. `static/js/arayuz.js:32-35` — hata alana bağlı değil (aria), odak yok, mesaj tarayıcı dilinde.
2. `musteri/harcama-profilim.html:78-79,27` — Beklenen de kesikli; not belirsiz.
3. `harcama-profilim.html`, `analist/raporlar.html` — Chart.js sayıları tarayıcı diline bağlı, tooltip'te ₺ yok.
4. `css/app.css:16,78` — mono sistem fontu ve 13px.
5. `css/app.css:415-427` — okunmamış rozeti dolgulu lacivert hap.
6. `css/app.css` — 10px/6px boşluklar 4/8 ölçeği dışında.
7. `admin/kart-form.html:18`, `harcama-profilim.html:19`, `admin/kural-liste.html:24` — IBAN gruplu değil, eşik `5.00`.
8. Üç `home.html` — kenar menüyü tekrarlıyor.
9. `docs/DEMO.md:71` — "satıra tıkla" ama yalnız `#id` tıklanabilir.

NIT: menü/başlık adları tutarsız, "Email"; kart maskesi iki biçim; `strong` 700; alarm detay başlığında açıklama/aksiyon yok; sprite'ta kullanılmayan 3 ikon.

Bu bulgular kullanıcı isteğiyle tek seferde uygulandı → PASS düştü, Round 2 gerekir (fix log: `-r2-fix.md`).
