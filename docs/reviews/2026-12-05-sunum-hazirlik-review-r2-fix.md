# Fix log — sunum-hazirlik review round 2

## Applied
- MAJOR ISTER_KONTROL.md:103,108 + sayfa-kontrol.sh:4 — run order written (reset → app → demo-e2e → ALARM_ID=1 sayfa-kontrol → reset); why clean data gives FAIL on /analist/alarmlar/1 (302, no alarms in seed); measured: clean+ALARM_ID 34/36, clean without ALARM_ID 34/34, after demo-e2e 36/36. Usage comment in sayfa-kontrol.sh updated.
- MAJOR demo-e2e.sh "8 log kullanıcı" — now matches the first data row of the audit table (`<td>kural</td><td>2</td><td>UPDATE</td><td>SistemYöneticisi</td>` right after the header). Proven able to fail: a copy with expected user `FraudAnalisti` → `FAIL 8 log ilk satır`, exit 1.
- MINOR DEMO.md GECE — step 2 note: 00:00–06:00 → GECE +20, scores 125 / 95; ISTER weak point 2 updated.
- MINOR badge — DEMO.md explains TEMPO (from the 5th) and LIMIT_ASIMI; script accepts 1–3, requires FRAUD_TEYIT among unread, prints unread types (observed runs: "1 (FRAUD_TEYIT)", "2 (FRAUD_TEYIT+TEMPO)").
- MINOR ISTER:107 overclaim — table now lists exactly what demo-e2e checks, plus a "kontrol ETMEDİKLERİ" paragraph (60/15 per rule, Can BLOKE/iade, old threshold 5, row order).
- NIT ISTER:125 alarm rate — reworded: changes with presentation date, not randomness.
- NIT sayfa-kontrol.sh — admin list includes /analist/raporlar/fraud-halkasi.

## Deferred
- NIT RegresyonSenaryoTest harcamaGrafigi pinning gecmisAy == 6 (not in this round's ask).

## Verification
- demo-reset + mvn package: 36 tests, 0 failures.
- demo-reset + app (login 200) + demo-e2e.sh 28/28 exit 0; ALARM_ID=1 sayfa-kontrol.sh 36/36 exit 0.
