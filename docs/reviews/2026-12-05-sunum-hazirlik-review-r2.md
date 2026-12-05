# Review r2 — sunum-hazirlik (HEAD cd96e08, diff 498d793..HEAD)

VERDICT: REVISE (2 MAJOR, 3 MINOR, 3 NIT)
Open list: ISTER_KONTROL.md:103,108 (r2) · scripts/demo-e2e.sh:75 (r2)

## MAJOR
1. ISTER_KONTROL.md:103,108 + sayfa-kontrol.sh:4 — "veri temizken ALARM_ID=1 sayfa-kontrol.sh → 35/35" tekrar üretilemez: temiz veride alarm yok, /analist/alarmlar/1 → 302, sonuç 33/35. 35/35 yalnızca demo-e2e.sh sonrası. Fix: sırayı yaz (reset → app → demo-e2e → sayfa-kontrol) veya script ilk alarm id'sini kendisi bulsun.
2. demo-e2e.sh:75 "8 log kullanıcı" asla başarısız olamaz: "Sistem Yöneticisi" her admin sayfasının üst menüsünde var. Fix: tablo hücresini ara (`<td>kural</td><td>2</td><td>UPDATE</td><td>SistemYöneticisi</td>`, boşluklar silinmiş).

## MINOR
3. DEMO.md 105/75 saate bağlı: 00:00–05:59 arası GECE +20 → 125/95. Fix: not ekle.
4. DEMO.md rozet notu LIMIT_ASIMI'yi atlıyor; "5'inden sonra" yerine "5'inden itibaren"; rozet 3 olabilir, script (1|2) kırılır.
5. ISTER:107 script'in "her sayıyı" kontrol ettiğini abartıyor (60/15 puanları, "en üstte", Can BLOKE kontrol edilmiyor).

## NIT
6. ISTER:125 alarm oranı rastgelelikten değil tarihten değişir.
7. Grafik testi SQL'i tekrar ediyor; gecmisAy==6 sabitlenebilir.
8. sayfa-kontrol.sh admin listesinde yeni Fraud Halkası yolu yok.

Tam rapor: subagent çıktısı (bu oturum), özetlendi.
