#!/usr/bin/env bash
# docs/DEMO.md'deki 11 adımı arayüzün HTTP istekleriyle (giriş + CSRF) oynatır ve
# her adımda DEMO.md'de yazan mesajı/sayıyı ekranda arar.
#
# Kullanım:  scripts/demo-reset.sh  &&  (uygulamayı başlat)  &&  scripts/demo-e2e.sh
# Temiz veri ister; çalıştıktan sonra veri değişir — sunumdan önce tekrar demo-reset.sh.
# Çıkış kodu: 0 = tüm kontroller geçti.
# 06:00–23:59 arasında çalıştırın: gece (saat < 6) GECE kuralı +20 ekler ve 2., 5., 6. adımın puanları değişir.
set -u
if [ "$(date +%H)" -lt 6 ]; then
    echo "Saat $(date +%H:%M): gece GECE kuralı puanları değiştirir (125 / 95). 06:00'dan sonra çalıştırın."; exit 2
fi
B=http://localhost:8080
D=$(mktemp -d)
HATA=0

giris() {
    local csrf
    csrf=$(curl -s -c "$D/$1" "$B/login" | grep -o 'name="_csrf" value="[^"]*"' | head -1 | sed 's/.*value="//;s/"$//')
    curl -s -b "$D/$1" -c "$D/$1" -o /dev/null -d "username=$1&password=1234&_csrf=$csrf" "$B/login"
}
csrf_al() { curl -s -b "$D/$1" -c "$D/$1" "$B$2" | grep -o 'name="_csrf" value="[^"]*"' | head -1 | sed 's/.*value="//;s/"$//'; }
# post <kullanici> <formu iceren sayfa> <post yolu> <form verisi>  -> yonlendirme sonrasi sayfa $D/son.html
post() { local t; t=$(csrf_al "$1" "$2"); curl -s -L -b "$D/$1" -c "$D/$1" -o "$D/son.html" --data "$4&_csrf=$t" "$B$3"; }
get()  { curl -s -b "$D/$1" -o "$D/son.html" "$B$2"; }
bekle() {  # $1=adim  $2=beklenen metin
    if grep -qF "$2" "$D/son.html"; then echo "ok   $1: \"$2\""; else echo "FAIL $1: \"$2\" bulunamadı"; HATA=1;
        grep -o 'class="\(bilgi\|hata\)">[^<]*' "$D/son.html" | sed 's/^/       /'; fi
}

giris ayse@demo.com; giris admin@demo.com; giris analist@demo.com

# 1) Ayşe normal işlem
post ayse@demo.com /musteri/harcama-yap /musteri/harcama-yap "kartId=1&isyeriId=1&tutar=35"
bekle "1 normal işlem" "İşlem onaylandı."

# 2) Admin imkânsız seyahat (Ayşe)
post admin@demo.com /admin/islem-simulatoru /admin/islem-simulatoru/senaryo/imkansiz-seyahat "kartId=1"
bekle "2 imkânsız seyahat" "Risk puanı: 105. Tetiklenen kurallar: İmkânsız seyahat (+60), Kısa sürede çok işlem (+30), İlk kez kullanılan işyeri (+15). Alarm açıldı."

# 3) Ayşe bildirim + "Ben yapmadım"
get ayse@demo.com /musteri
# Rozet = okunmamış bildirim sayısı. Her zaman 1 FRAUD_TEYIT var; seed tutarları rastgele olduğu için
# ek bütçe bildirimleri düşebilir: TEMPO (ayın 5'inden itibaren) ve/veya LIMIT_ASIMI → rozet 1, 2 veya 3.
ROZET=$(grep -oE 'class="badge">[0-9]+<' "$D/son.html" | grep -oE '[0-9]+')
get ayse@demo.com /musteri/bildirimlerim
tr -d '\n ' < "$D/son.html" > "$D/tek.html"
TIPLER=$(perl -pe 's#</tr>#</tr>\n#g' "$D/tek.html" | grep '<trclass="okunmamis">' | grep -oE 'rozet-[A-Z_]+' | sed 's/rozet-//' | sort | paste -sd+ -)
N=$(echo "$TIPLER" | tr + '\n' | grep -c .)
case "${ROZET:-0}" in
    1|2|3) if [ "$N" != "$ROZET" ]; then
               echo "FAIL 3 bildirim rozeti $ROZET ama okunmamış satır $N ($TIPLER)"; HATA=1
           elif echo "$TIPLER" | grep -q FRAUD_TEYIT; then
               echo "ok   3 bildirim rozeti: $ROZET (okunmamış: $TIPLER)"
           else echo "FAIL 3 bildirim rozeti $ROZET ama FRAUD_TEYIT yok (okunmamış: $TIPLER)"; HATA=1; fi ;;
    *)     echo "FAIL 3 bildirim rozeti: '${ROZET:-yok}' (okunmamış: $TIPLER)"; HATA=1 ;;
esac
get ayse@demo.com /musteri/bekleyen-onay
ALARM=$(grep -o 'bekleyen-onay/[0-9]*/reddet' "$D/son.html" | head -1 | grep -o '[0-9]*')
post ayse@demo.com /musteri/bekleyen-onay "/musteri/bekleyen-onay/$ALARM/reddet" "x=1"
bekle "3 ben yapmadım" "Kartınız bloke edildi, tutar hesabınıza iade edildi."

# 4) Bloke kartla işlem
post ayse@demo.com /musteri/harcama-yap /musteri/harcama-yap "kartId=1&isyeriId=1&tutar=35"
bekle "4 bloke kart reddi" "Kart BLOKE durumda, işlem reddedildi"
get ayse@demo.com /musteri/kartlarim
bekle "4 kartlarım BLOKE" 'rozet rozet-BLOKE">BLOKE<'

# 5) Admin ikinci alarm (Can)
post admin@demo.com /admin/islem-simulatoru /admin/islem-simulatoru/senaryo/imkansiz-seyahat "kartId=4"
bekle "5 Can alarmı" "Risk puanı: 75. Tetiklenen kurallar: İmkânsız seyahat (+60), İlk kez kullanılan işyeri (+15). Alarm açıldı."

# 6) Analist alarmı inceler, FRAUD der
get analist@demo.com "/analist/alarmlar?durum=BEKLIYOR"
CAN=$(grep -B3 'Can Öztürk' "$D/son.html" | grep -o 'alarmlar/[0-9]*' | head -1 | grep -o '[0-9]*')
get analist@demo.com "/analist/alarmlar/$CAN"
bekle "6 kural kırılımı" "İmkânsız seyahat"
bekle "6 kural kırılımı" "İlk kez kullanılan işyeri"
bekle "6 toplam puan" "<td>75</td>"
bekle "6 bağlı hesap uyarısı" "Elif Şahin"
bekle "6 bağlı hesap uyarısı" "Mehmet Kaya"
post analist@demo.com "/analist/alarmlar/$CAN" "/analist/alarmlar/$CAN/karar" "karar=FRAUD"
bekle "6 karar" "Karar kaydedildi: FRAUD"
bekle "6 durum FRAUD" 'rozet-FRAUD">FRAUD<'

# 7) Admin YUKSEK_TUTAR eşiğini 6 yapar (kural id 2)
post admin@demo.com /admin/kurallar/2/duzenle /admin/kurallar/2 "ad=Ortalamanın üzerinde tutar&puan=40&esik=6&aktif=true"
bekle "7 kural güncellendi" "Kural güncellendi."

# 8) Denetim log
get admin@demo.com "/admin/denetim-log?tablo=kural"
# Menüde de admin adı yazdığı için sayfada değil, tablonun İLK veri satırında aranır (ORDER BY id DESC):
# kural 2'nin UPDATE kaydı, Kullanıcı hücresi = Sistem Yöneticisi (app.kullanici_id boşsa hücre "—" olur).
tr -d '\n ' < "$D/son.html" > "$D/tek.html"
grep -qE "<th>Yeni</th></tr><tr><td>[0-9]+</td><td>kural</td><td>2</td><td>UPDATE</td><td>SistemYöneticisi</td>" "$D/tek.html" \
    && echo "ok   8 log ilk satır: kural 2 UPDATE, kullanıcı SistemYöneticisi" \
    || { echo "FAIL 8 log ilk satır: kural 2 UPDATE / SistemYöneticisi bulunamadı"; HATA=1; }
bekle "8 log yeni eşik" '&quot;esik&quot;: 6'

# 9) Rapor
get analist@demo.com /analist/raporlar
bekle "9 rapor grafiği (sayfa açıldı)" 'id="grafik"'
bekle "9 rapor tablosu (sayfa açıldı)" "Alarm Oranı (%)"
tr -d '\n ' < "$D/son.html" > "$D/tek.html"; mv "$D/tek.html" "$D/son.html"
grep -oE '<td>İzmir</td><td>Elektronik</td><td[^>]*>[0-9]+</td><td[^>]*>2</td><td[^>]*>2</td>' "$D/son.html" >/dev/null \
    && echo "ok   9 İzmir/Elektronik: Alarm 2, Fraud 2" || { echo "FAIL 9 İzmir/Elektronik sayıları"; HATA=1; }

# 10) Fraud halkası
get analist@demo.com "/analist/raporlar/fraud-halkasi?hesapId=4"
bekle "10 halka Elif" "Elif Şahin"
bekle "10 halka Mehmet" "Mehmet Kaya"
tr -d '\n ' < "$D/son.html" > "$D/tek.html"
grep -qE '<td>5</td><td>ElifŞahin</td><td[^>]*>1</td>' "$D/tek.html" && grep -qE '<td>2</td><td>MehmetKaya</td><td[^>]*>2</td>' "$D/tek.html" \
    && echo "ok   10 derinlik: Elif 1, Mehmet 2" || { echo "FAIL 10 derinlik"; HATA=1; }

# 11) Harcama grafiği
get ayse@demo.com /musteri/harcama-profilim
bekle "11 grafik (sayfa açıldı)" 'id="grafik"'
bekle "11 açıklama (sayfa açıldı)" "Bu grafik nasıl çalışır?"
bekle "11 yerel Chart.js (sayfa açıldı)" '/js/chart.umd.min.js'
# Tooltip metni sayfada hep vardır; bu yüzden controller'ın verdiği değerler aranır:
# son etiket "... (devam ediyor)" ve kesikli çizgiyi açan devamEdiyor = true.
tr -d '\n ' < "$D/son.html" > "$D/tek.html"; mv "$D/tek.html" "$D/son.html"
bekle "11 son ay etiketi" '(devamediyor)"]'
bekle "11 kesikli çizgi açık" 'vardevamEdiyor=true;'

rm -rf "$D"
[ $HATA = 0 ] && echo "SONUÇ: tüm kontroller geçti" || echo "SONUÇ: başarısız kontrol var"
exit $HATA
