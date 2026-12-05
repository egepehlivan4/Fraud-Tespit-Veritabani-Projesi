#!/usr/bin/env bash
# Her rolün her sayfasını açar ve kontrol eder: HTTP 200, hata/giriş sayfasına düşmedi,
# ortak menü ve app.css var, sayfada dış (http/https) kaynak yok.
# Kullanım: uygulama çalışırken  scripts/sayfa-kontrol.sh  → 37 kontrol (31 sayfa + 6 anonim).
# ALARM_ID=1 verilirse alarm detayı analist ve admin için de açılır (39 kontrol). Temiz veride alarm
# YOKTUR (seed trigger kapalı yüklenir): alarm 1, ancak scripts/demo-e2e.sh çalıştıktan sonra vardır.
set -u
B=http://localhost:8080
D=$(mktemp -d)
HATA=0

giris() {  # $1=email  -> cookie jar $D/$1
    local jar="$D/$1"
    local csrf
    csrf=$(curl -s -c "$jar" "$B/login" | grep -o 'name="_csrf" value="[^"]*"' | sed 's/.*value="//;s/"$//')
    curl -s -b "$jar" -c "$jar" -o /dev/null -d "username=$1&password=1234&_csrf=$csrf" "$B/login"
}

kontrol() {  # $1=email $2=yol
    local out="$D/sayfa.html"
    local kod
    kod=$(curl -s -b "$D/$1" -o "$out" -w "%{http_code}" "$B$2")
    local sorun=""
    [ "$kod" = "200" ] || sorun="HTTP $kod"
    grep -q "İşlem gerçekleştirilemedi\|Whitelabel\|Exception" "$out" && sorun="$sorun hata-sayfasi"
    grep -q 'name="username"' "$out" && sorun="$sorun login-sayfasina-dondu"
    grep -q 'class="yan"' "$out" || sorun="$sorun menu-yok"
    grep -qE '(src|href)="https?://' "$out" && sorun="$sorun DIS-KAYNAK"
    grep -q 'app.css' "$out" || sorun="$sorun css-yok"
    if [ -n "$sorun" ]; then echo "FAIL $1 $2 :$sorun"; HATA=1; else echo "ok   $1 $2"; fi
}

for u in ayse@demo.com analist@demo.com admin@demo.com; do giris "$u"; done

for p in /musteri /musteri/kartlarim /musteri/harcama-yap /musteri/islemlerim /musteri/harcama-profilim \
         /musteri/bekleyen-onay /musteri/bildirimlerim /musteri/ayarlarim; do kontrol ayse@demo.com "$p"; done

for p in /analist /analist/alarmlar /analist/raporlar /analist/raporlar/fraud-halkasi "/analist/raporlar/fraud-halkasi?hesapId=4" \
         ${ALARM_ID:+/analist/alarmlar/$ALARM_ID}; do kontrol analist@demo.com "$p"; done

for p in /admin /admin/kullanicilar /admin/kullanicilar/yeni /admin/kullanicilar/1/duzenle \
         /admin/isyeriler /admin/isyeriler/yeni /admin/isyeriler/1/duzenle \
         /admin/kartlar /admin/kartlar/yeni /admin/kurallar /admin/kurallar/yeni /admin/kurallar/1/duzenle \
         /admin/islem-simulatoru /admin/model /admin/denetim-log /analist/alarmlar /analist/raporlar /analist/raporlar/fraud-halkasi \
         ${ALARM_ID:+/analist/alarmlar/$ALARM_ID}; do kontrol admin@demo.com "$p"; done

# statik dosyalar girişsiz erişilebilir olmalı (login sayfası stil alsın)
for s in /css/app.css /js/chart.umd.min.js /js/arayuz.js /css/fonts/Inter-Regular.woff2 /css/icons/lucide.svg; do
    kod=$(curl -s -o /dev/null -w "%{http_code}" "$B$s"); [ "$kod" = 200 ] && echo "ok   (anonim) $s" || { echo "FAIL $s $kod"; HATA=1; }
done
kod=$(curl -s -o "$D/l.html" -w "%{http_code}" "$B/login"); grep -q app.css "$D/l.html" && [ "$kod" = 200 ] && echo "ok   (anonim) /login" || { echo "FAIL /login"; HATA=1; }

rm -rf "$D"
[ $HATA = 0 ] && echo "SONUÇ: tüm sayfalar temiz" || echo "SONUÇ: sorunlu sayfa var"
exit $HATA
