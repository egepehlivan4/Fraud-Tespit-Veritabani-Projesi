# Fix log — sunum-hazirlik review round 3

## Applied
- MAJOR demo-e2e.sh:113 — replaced "devam ediyor" (static tooltip) with two controller-output checks after whitespace strip: `(devamediyor)"]` (last label) and `vardevamEdiyor=true;` (dashed-line flag). Proven able to fail: copy expecting `vardevamEdiyor=false;` → `FAIL 11 kesikli çizgi açık`, exit 1.
- MAJOR same class, other instances — :98 removed (row-existence check whose label claimed numbers; numbers stay checked by the next line). :95, :96, :112, :114, :115 relabelled "(sayfa açıldı)"; ISTER_KONTROL.md table says 5 of the 28 are page-render checks.
- MINOR night — demo-e2e.sh exits with code 2 and a message when hour < 6; usage comment and ISTER table/weak point 2 say so.
- MINOR badge — N (unread rows) must equal ROZET, else FAIL "rozet X ama okunmamış satır N".
- NIT 00:00–06:00 → 00:00–05:59 (DEMO.md, ISTER).
- NIT ISTER:122 parenthetical removed.
- NIT r2 report — r3 report committed verbatim. r2 report stays a summary (the original r2 contract was not preserved in a file); noted here.

## Verification
- demo-reset + app (login 200): demo-e2e.sh 28/28 exit 0 (5 "sayfa açıldı"; badge "2 (okunmamış: FRAUD_TEYIT+TEMPO)"); ALARM_ID=1 sayfa-kontrol.sh 36/36 exit 0.
- demo-reset + mvn package: 36 tests, 0 failures; DB reset to clean demo data afterwards.
