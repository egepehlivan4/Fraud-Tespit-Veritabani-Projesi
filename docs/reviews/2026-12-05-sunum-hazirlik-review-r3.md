# Review r3 — sunum-hazirlik (HEAD e47af2f, diff cd96e08..e47af2f)

Reviewer contract, verbatim:

```
VERDICT: REVISE
PRIOR:
  - docs/ISTER_KONTROL.md:103,108 + scripts/sayfa-kontrol.sh:4 (r2 MAJOR, unreproducible precondition) | CLOSED — run order written out (ISTER:104-110), 34/36 on clean data explained (ISTER:122-125); counts verified against the page loops (analist 5, ayse 8, admin 18 → 31 + 3 anonymous = 34; with ALARM_ID +2 → 33 + 3 = 36); sayfa-kontrol.sh:4-6 consistent.
  - scripts/demo-e2e.sh:75 (r2 MAJOR, audit-log check that can never fail) | CLOSED for the audit-log check (now demo-e2e.sh:87-90): regex anchored on `<th>Yeni</th></tr><tr><td>…` so it can only match the first data row; with newlines/spaces stripped, admin/denetim-log.html:24-30 gives exactly that sequence; deliberately broken copy turned red (observed). The defect class is still OPEN elsewhere (finding 1).
COVERAGE: checked 34 claims (every line of git diff cd96e08..HEAD in demo-e2e.sh, sayfa-kontrol.sh, DEMO.md, ISTER_KONTROL.md; 28-check total 1+1+2+2+1+7+1+2+4+3+4; 31/33/34/36 from the page loops; audit-log first-row regex vs template; badge parsing: home.html:17 only class="badge", read rows render `<tr>` or class="" and cannot match `<trclass="okunmamis">`, rozet-[A-Z_]+ grep, BSD paste -sd+ -, perl; at most 3 unread via ux_bildirim_butce (hesap_id,tip,ay) + ON CONFLICT DO NOTHING + tip CHECK; TEMPO v_gun >= 5 so "5'inden itibaren" correct; LIMIT_ASIMI condition; GECE EXTRACT(HOUR) < 6 at +20 (fraud_db.sql:236,925); 125/95 at night incl. night Ankara/35 TL rows scoring only 20 or 35 < ALARM_ESIK 60; every not-checked item at ISTER:118-120; every remaining demo-e2e check against static parts of its template); not_checked: scripts/mvn/psql not run (relied on observed 28/28, 36/36, 34/36, 34/34 and the red run); Thymeleaf empty th:class output not rendered (both possible outputs harmless to the parser).
FINDINGS:
  - severity:  MAJOR
    location:  scripts/demo-e2e.sh:113
    class:     Script check that always passes (counted toward totals) — same class as r2 MAJOR
    instances: demo-e2e.sh:113 ("11 devam ediyor") primary; render-only checks that pass regardless of demo state: :95 (id="grafik", static canvas raporlar.html:17), :96 ("Alarm Oranı (%)", static <th> raporlar.html:20 and JS label :44), :98 (labelled "alarm 2, fraud 2" but only checks the seed row exists; numbers checked by :99), :112, :114, :115 (static whenever Ayşe has an account, harcama-profilim.html:21,28,37)
    origin:    missed-r2 (line 113 added in d780651)
    problem:   "devam ediyor" is always in the page via the inline tooltip string at musteri/harcama-profilim.html:77 whenever hesaplar is non-empty, so the check passes even if the current-month label is missing (1st of month, or regression in MusteriProfilController.java:53-54). DEMO.md:101-102 promises the label and dashed line; ISTER:114 says the script checks each step's main message; counted in 28/28 but cannot turn red. Static-render checks inflate the 28; :98's label claims numbers it doesn't check.
    fix:       In :113 check controller output after tr -d '\n ': grep `(devamediyor)"]` or `vardevamEdiyor=true;`; prove red once (expect false in a copy). Rename :98 or merge into :99. Relabel :95/:96/:112/:114/:115 as page-render checks in ISTER:114 (N of the 28) or drop them from the count. Until fixed, list the label/dashed line under ISTER:118-120.
  - severity:  MINOR
    location:  docs/ISTER_KONTROL.md:145-146 (also DEMO.md:43-44)
    origin:    fix-text
    problem:   Night note gives 125/95 but not that demo-e2e.sh then fails :35, :64 (whole message) and :72 (<td>75</td>) → 25/28 between 00:00 and 05:59, unexplained; same unstated-precondition shape as r2 MAJOR #1.
    fix:       Add to ISTER:146 and demo-e2e.sh:5 "06:00–23:59 arasında çalıştırılmalı; gece 3 kontrol FAIL verir", or have the script check date +%H and skip/exit when < 6.
  - severity:  MINOR
    location:  scripts/demo-e2e.sh:41-50
    origin:    fix-text
    problem:   Badge count and unread types never compared; ROZET=3 with TIPLER=FRAUD_TEYIT prints ok, so "rozet 2 because of TEMPO" is not proven; a markup change breaking bildirimlerim parsing still passes if FRAUD_TEYIT found.
    fix:       After :44 N=$(echo "$TIPLER" | tr + '\n' | grep -c .); in 1|2|3 require [ "$N" = "$ROZET" ], else FAIL "rozet $ROZET ama okunmamış satır $N".
  - severity:  NIT
    location:  docs/DEMO.md:43, docs/ISTER_KONTROL.md:146
    origin:    fix-text
    problem:   "00:00–06:00" includes 06:00; code is EXTRACT(HOUR FROM tarih) < 6 (fraud_db.sql:236; comment :232 says 00:00–05:59).
    fix:       Write "00:00–05:59".
  - severity:  NIT
    location:  docs/ISTER_KONTROL.md:122
    origin:    fix-text
    problem:   "(bu turdan önceki sayfa listesiyle 33/35)" is review-round jargon in an instructor-facing doc.
    fix:       Drop it or say "fraud-halkası admin sayfası eklenmeden önce 33/35".
  - severity:  NIT
    location:  docs/reviews/2026-12-05-sunum-hazirlik-review-r2.md:20
    origin:    fix-text
    problem:   Committed r2 report is a summary; drops COVERAGE/not_checked and per-finding fix fields kept in r1.md:5-7; audit trail lossy.
    fix:       Commit the full returned contract verbatim (also for r3), or add the missing COVERAGE and fix text.
BLOCKED:
  - none
SUMMARY: Both r2 MAJORs fixed as specified: audit-log check anchored to the first table row and shown to turn red; run order documented; 34/34, 34/36, 36/36 match the page loops. Badge parsing sound on macOS tools; ≤3 unread guaranteed by unique index + tip CHECK; read rows can't match. GECE/TEMPO/LIMIT_ASIMI notes match fn_kural_gece and fn_butce_bildirimi except 06:00 vs 05:59. But the hunt for the r2 class found another never-failing check: "11 devam ediyor" (demo-e2e.sh:113) is satisfied by a static tooltip at harcama-profilim.html:77, so the current-month label in DEMO.md:102 is never verified yet counted in 28/28; several others only confirm a page rendered. Verdict REVISE. Smaller: night note doesn't say demo-e2e fails 3 checks, badge count not compared with parsed unread types, committed r2 report is a summary.
```
