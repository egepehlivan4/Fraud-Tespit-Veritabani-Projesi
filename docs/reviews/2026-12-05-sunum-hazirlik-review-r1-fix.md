# Fix log — sunum-hazirlik review round 1 (commit d780651)

## Applied
- MINOR RegresyonSenaryoTest.harcamaGrafigi_gecmisAylarArtiBuAy — expected rows = profil_gecmisi count + (current-month aylik_harcama row ? 1 : 0); also checks months sorted and unique.
- MINOR docs/ISTER_KONTROL.md set_config sentence — now lists sp_alarm_karar, sp_musteri_teyit, sp_kart_aktif_et as calling set_config themselves; sp_profil_yeniden_egit gets it from Java (ProfilRepository.yenidenEgit).
- MINOR docs/ISTER_KONTROL.md unreproducible claims — replaced with commands: scripts/demo-e2e.sh (28/28), ALARM_ID=1 scripts/sayfa-kontrol.sh (35/35), grep for external resources (0 lines); the 2 earlier failing checks are named and explained.
- MINOR docs/DEMO.md step 2 — expected 105 with the HIZ explanation (step 1's transaction falls in the 10-minute window); step 1 shop fixed to Kızılay Market — Ankara; steps 3, 5, 6, 9 numbers aligned with the screen.
- NIT analist/alarm-detay.html inline style — replaced by class="satir-form".
- NIT chart colors — read from CSS variables via getComputedStyle (raporlar.html, harcama-profilim.html).
- NIT NULL p_onay test — musteriTeyidi_nullCevap_benYapmadimGibiIslenir.
- NIT admin menu — Fraud Halkası link added to fragments/layout.html.

## Adjusted / Declined / Deferred
- none

## Verification after fixes
- demo-reset + mvn package: 36 tests, 0 failures.
- demo-reset + app start (login 200) + scripts/demo-e2e.sh: 28/28; ALARM_ID=1 scripts/sayfa-kontrol.sh: 35/35.
