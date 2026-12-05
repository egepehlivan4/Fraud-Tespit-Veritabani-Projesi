# Brutally Honest Review — sunum-hazirlik (round 1)

**Date:** 2026-12-05
**Target:** branch sunum-hazirlik vs main (db/fraud_db.sql, repository/*, templates/**, static/css/app.css, tests, docs/ISTER_KONTROL.md)
**Type:** code
**Verdict:** PASS
**Coverage:** checked 31 claims; not_checked: mvn/psql not re-run by reviewer (relied on observed 35/0), pages not rendered, chart.umd.min.js not read past header
**Open list:** none

## Findings

### MINOR / NIT
- **RegresyonSenaryoTest.harcamaGrafigi_gecmisAylarArtiBuAy** (MINOR) — expects exactly 7 rows; on the 1st of a month there is no current-month aylik_harcama row → 6. Fix: compute expected count.
- **docs/ISTER_KONTROL.md:59** (MINOR) — "procedure'ler de kendi içinde set eder" is wrong for sp_profil_yeniden_egit. Fix: name the three that do.
- **docs/ISTER_KONTROL.md:98-100,113-114** (MINOR) — verification claims without a reproducible artifact. Fix: name the grep / drop the count.
- **docs/DEMO.md:33** (MINOR) — still promises 75; is 105 when step 1 was <10 min earlier.
- **analist/alarm-detay.html:65,69** (NIT) — leftover inline style="display:inline".
- **harcama-profilim.html, raporlar.html** (NIT) — chart colors hard-coded.
- **RegresyonSenaryoTest** (NIT) — no test for NULL p_onay fix.
- **fragments/layout.html** (NIT) — ADMIN menu lacks Fraud Halkası link.

## Summary
SQL refactor holds up: 10 triggers / 4 procedures, error-message set and DDL identical, each split rule function matches its old branch including NULL paths; NULL p_onay fix correct. Java simplifications keep behaviour and are tested. UI change is view-only; single CSS, no CDN. Weak points: date-dependent test, one overstated doc sentence, non-reproducible verification claims, stale demo expectation.
