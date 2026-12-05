package com.fraud.detector;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Regresyon testleri: db/demo_test.sql senaryolarinin bugunku davranisini kaydeder.
 * Veritabani kodu sadelestirilirken (trigger/procedure bolme) bu testlerin HEPSI
 * degismeden gecmelidir.
 *
 * Seed veride tutarlar random() ile uretildigi icin testler yalnizca kurallardan
 * kesin cikan degerleri dogrular (puanlar, mesajlar, durumlar).
 *
 * @Transactional: her test bitince tum degisiklikler ROLLBACK edilir.
 * ONEMLI: testler temiz demo veri bekler — once scripts/demo-reset.sh calistirin.
 * Seed kimlikleri: kart 1 = Ayse (hesap 1, kullanici 3), kart 2 = Mehmet,
 * kart 3 = Zeynep (hesap 3, kullanici 5), kullanici 1 = admin, 2 = analist.
 */
@SpringBootTest
@Transactional
class RegresyonSenaryoTest {

    @Autowired
    private JdbcTemplate jdbc;

    // ---------- yardimcilar ----------

    /** Bugunun gece yarisina gore saat ofsetiyle islem ekler, yeni islem id'sini doner. */
    private long islemEkle(int kartId, int isyeriId, Integer cihazId, String tutar, String bugundenOfset) {
        return jdbc.queryForObject("""
                INSERT INTO islem(kart_id, isyeri_id, cihaz_id, tutar, tarih)
                VALUES (?, ?, ?, ?::numeric, DATE_TRUNC('day', NOW()) + ?::interval)
                RETURNING id""", Long.class, kartId, isyeriId, cihazId, tutar, bugundenOfset);
    }

    /** Bu ayin basina gore ofsetle islem ekler (profil/bildirim testleri icin). */
    private long islemEkleAyBasindan(int kartId, int isyeriId, String tutar, String aybasindanOfset) {
        return jdbc.queryForObject("""
                INSERT INTO islem(kart_id, isyeri_id, tutar, tarih)
                VALUES (?, ?, ?::numeric, DATE_TRUNC('month', NOW()) + ?::interval)
                RETURNING id""", Long.class, kartId, isyeriId, tutar, aybasindanOfset);
    }

    private int riskPuani(long islemId) {
        return jdbc.queryForObject("SELECT risk_puani FROM islem WHERE id = ?", Integer.class, islemId);
    }

    private Integer alarmId(long islemId) {
        List<Integer> l = jdbc.queryForList("SELECT id FROM alarm WHERE islem_id = ?", Integer.class, islemId);
        return l.isEmpty() ? null : l.get(0);
    }

    private BigDecimal bakiye(int hesapId) {
        return jdbc.queryForObject("SELECT bakiye FROM hesap WHERE id = ?", BigDecimal.class, hesapId);
    }

    private String kartDurum(int kartId) {
        return jdbc.queryForObject("SELECT durum FROM kart WHERE id = ?", String.class, kartId);
    }

    /** Demo senaryo 1-2: Ayse Ankara'da normal islem, 10 dk sonra Izmir'de 9000 TL. */
    private long imkansizSeyahatKur() {
        islemEkle(1, 1, 1, "250", "14 hours");
        return islemEkle(1, 7, 4, "9000", "14 hours 10 minutes");
    }

    // ---------- fraud kurallari ----------

    @Test
    void imkansizSeyahat_puan115_alarmVeKuralKirilimi() {
        BigDecimal onceBakiye = bakiye(1);
        long normal = islemEkle(1, 1, 1, "250", "14 hours");
        long supheli = islemEkle(1, 7, 4, "9000", "14 hours 10 minutes");

        assertThat(riskPuani(normal)).isZero();
        assertThat(alarmId(normal)).isNull();
        assertThat(riskPuani(supheli)).isEqualTo(115);

        Integer alarm = alarmId(supheli);
        assertThat(alarm).isNotNull();
        assertThat(jdbc.queryForMap("SELECT toplam_puan, durum FROM alarm WHERE id = ?", alarm))
                .containsEntry("toplam_puan", 115).containsEntry("durum", "BEKLIYOR");

        List<Map<String, Object>> kirilim = jdbc.queryForList("SELECT * FROM fn_alarm_aciklama(?)", alarm);
        assertThat(kirilim).hasSize(3);
        assertThat(kirilim.get(0)).containsEntry("kural", "İmkânsız seyahat").containsEntry("puan", 60)
                .containsEntry("aciklama", "Ankara → 520.5 km, 10 dk içinde");
        assertThat(kirilim.get(1)).containsEntry("kural", "Ortalamanın üzerinde tutar").containsEntry("puan", 40);
        assertThat((String) kirilim.get(1).get("aciklama")).startsWith("Tutar ortalamanın ").endsWith(" katı");
        assertThat(kirilim.get(2)).containsEntry("kural", "İlk kez kullanılan işyeri").containsEntry("puan", 15)
                .containsEntry("aciklama", "Kart bu işyerinde ilk kez kullanıldı");

        // bakiye iki islem kadar dustu, musteriye teyit bildirimi gitti
        assertThat(bakiye(1)).isEqualByComparingTo(onceBakiye.subtract(new BigDecimal("9250")));
        assertThat(jdbc.queryForList(
                "SELECT mesaj FROM bildirim WHERE kullanici_id = 3 AND tip = 'FRAUD_TEYIT'", String.class))
                .singleElement().asString().endsWith(" tarihli 9000.00 TL işlemi siz mi yaptınız?");
    }

    @Test
    void hizVeGece_ucuncuIslem90PuanlaAlarm() {
        long i1 = islemEkle(2, 5, null, "100", "3 hours");
        long i2 = islemEkle(2, 5, null, "120", "3 hours 1 minute");
        long i3 = islemEkle(2, 6, null, "2500", "3 hours 2 minutes");

        assertThat(riskPuani(i1)).isEqualTo(20);
        assertThat(riskPuani(i2)).isEqualTo(20);
        assertThat(riskPuani(i3)).isEqualTo(90);
        assertThat(alarmId(i1)).isNull();
        assertThat(alarmId(i2)).isNull();

        List<Map<String, Object>> kirilim = jdbc.queryForList("SELECT * FROM fn_alarm_aciklama(?)", alarmId(i3));
        assertThat(kirilim).extracting(m -> m.get("kural"))
                .containsExactly("Ortalamanın üzerinde tutar", "Kısa sürede çok işlem", "Gece saatinde işlem");
        assertThat(kirilim.get(1)).containsEntry("aciklama", "10 dakikada 3 işlem");
        assertThat(kirilim.get(2)).containsEntry("aciklama", "Gece saatinde işlem (03:02)");
    }

    @Test
    void kademeliKural_ayniTiptenIkiKuralAyriAyriPuanVerir() {
        jdbc.update("INSERT INTO kural(kod, ad, puan, esik) VALUES ('YUKSEK_TUTAR', 'Çok yüksek tutar', 60, 15)");
        long islem = islemEkle(1, 1, 1, "20000", "12 hours");

        assertThat(riskPuani(islem)).isEqualTo(100);
        assertThat(jdbc.queryForList("""
                SELECT k.ad FROM kural_ihlal ki JOIN kural k ON k.id = ki.kural_id
                WHERE ki.islem_id = ? ORDER BY ki.puan""", String.class, islem))
                .containsExactly("Ortalamanın üzerinde tutar", "Çok yüksek tutar");
        assertThat(alarmId(islem)).isNotNull();
    }

    // ---------- BEFORE INSERT kontrolleri ----------

    @Test
    void blokeKartlaIslemReddedilir() {
        jdbc.update("UPDATE kart SET durum = 'BLOKE' WHERE id = 1");
        assertThatThrownBy(() -> islemEkle(1, 1, null, "50", "12 hours"))
                .hasMessageContaining("Kart BLOKE durumda, işlem reddedildi");
    }

    @Test
    void yetersizBakiyeReddedilir() {
        assertThatThrownBy(() -> islemEkle(1, 1, null, "60000", "12 hours"))
                .hasMessageContaining("Yetersiz bakiye (50000.00 TL)");
    }

    // ---------- procedure'ler ----------

    @Test
    void musteriTeyidi_benYapmadim_kartBlokeParaIadeIslemReddedilir() {
        BigDecimal onceBakiye = bakiye(1);
        long supheli = imkansizSeyahatKur();
        Integer alarm = alarmId(supheli);
        BigDecimal ayToplamOnce = jdbc.queryForObject(
                "SELECT toplam FROM aylik_harcama WHERE hesap_id = 1 AND ay = date_trunc('month', NOW())::date",
                BigDecimal.class);

        jdbc.update("CALL sp_musteri_teyit(?, ?, ?)", alarm, 3, false);

        assertThat(kartDurum(1)).isEqualTo("BLOKE");
        assertThat(bakiye(1)).isEqualByComparingTo(onceBakiye.subtract(new BigDecimal("250")));
        assertThat(jdbc.queryForMap("SELECT durum, musteri_teyit, karar_veren_id FROM alarm WHERE id = ?", alarm))
                .containsEntry("durum", "FRAUD").containsEntry("musteri_teyit", false)
                .containsEntry("karar_veren_id", 3);
        assertThat(jdbc.queryForObject("SELECT durum FROM islem WHERE id = ?", String.class, supheli))
                .isEqualTo("REDDEDILDI");
        // trg_islem_iade: reddedilen islem aylik harcamadan dusulur
        assertThat(jdbc.queryForObject(
                "SELECT toplam FROM aylik_harcama WHERE hesap_id = 1 AND ay = date_trunc('month', NOW())::date",
                BigDecimal.class)).isEqualByComparingTo(ayToplamOnce.subtract(new BigDecimal("9000")));
    }

    @Test
    void musteriTeyidi_benYaptim_alarmTemizKartAktif() {
        BigDecimal onceBakiye = bakiye(1);
        Integer alarm = alarmId(imkansizSeyahatKur());

        jdbc.update("CALL sp_musteri_teyit(?, ?, ?)", alarm, 3, true);

        assertThat(kartDurum(1)).isEqualTo("AKTIF");
        assertThat(bakiye(1)).isEqualByComparingTo(onceBakiye.subtract(new BigDecimal("9250")));
        assertThat(jdbc.queryForMap("SELECT durum, musteri_teyit FROM alarm WHERE id = ?", alarm))
                .containsEntry("durum", "TEMIZ").containsEntry("musteri_teyit", true);
    }

    @Test
    void musteriTeyidi_nullCevap_benYapmadimGibiIslenir() {
        // Eski davranis: IF p_onay THEN ... ELSE ... → NULL cevap ELSE (FRAUD) dalina gider.
        Integer alarm = alarmId(imkansizSeyahatKur());

        jdbc.update("CALL sp_musteri_teyit(?, ?, NULL)", alarm, 3);

        assertThat(kartDurum(1)).isEqualTo("BLOKE");
        assertThat(jdbc.queryForMap("SELECT durum, musteri_teyit FROM alarm WHERE id = ?", alarm))
                .containsEntry("durum", "FRAUD").containsEntry("musteri_teyit", false);
    }

    @Test
    void musteriTeyidi_baskasininAlarmiReddedilir() {
        Integer alarm = alarmId(imkansizSeyahatKur());
        assertThatThrownBy(() -> jdbc.update("CALL sp_musteri_teyit(?, ?, ?)", alarm, 4, false))
                .hasMessageContaining("Bu alarm size ait değil veya zaten kapatılmış");
    }

    @Test
    void analistKarari_fraud_kartBlokeIadeVeDenetimLogAnalistId() {
        BigDecimal onceBakiye = bakiye(1);
        long supheli = imkansizSeyahatKur();
        Integer alarm = alarmId(supheli);

        jdbc.update("CALL sp_alarm_karar(?, ?, ?)", alarm, 2, "FRAUD");

        assertThat(kartDurum(1)).isEqualTo("BLOKE");
        assertThat(bakiye(1)).isEqualByComparingTo(onceBakiye.subtract(new BigDecimal("250")));
        assertThat(jdbc.queryForMap("SELECT durum, karar_veren_id FROM alarm WHERE id = ?", alarm))
                .containsEntry("durum", "FRAUD").containsEntry("karar_veren_id", 2);
        assertThat(jdbc.queryForObject("SELECT durum FROM islem WHERE id = ?", String.class, supheli))
                .isEqualTo("REDDEDILDI");
        assertThat(jdbc.queryForObject("""
                SELECT kullanici_id FROM denetim_log
                WHERE tablo = 'kart' AND kayit_id = 1 AND islem_tipi = 'UPDATE'
                ORDER BY id DESC LIMIT 1""", Integer.class)).isEqualTo(2);
    }

    @Test
    void analistKarari_temiz_kartDokunulmaz() {
        BigDecimal onceBakiye = bakiye(1);
        Integer alarm = alarmId(imkansizSeyahatKur());

        jdbc.update("CALL sp_alarm_karar(?, ?, ?)", alarm, 2, "TEMIZ");

        assertThat(kartDurum(1)).isEqualTo("AKTIF");
        assertThat(bakiye(1)).isEqualByComparingTo(onceBakiye.subtract(new BigDecimal("9250")));
        assertThat(jdbc.queryForObject("SELECT durum FROM alarm WHERE id = ?", String.class, alarm))
                .isEqualTo("TEMIZ");
    }

    // Not: Postgres'te hata transaction'i iptal eder; bu yuzden her testte tek beklenen hata var.
    @Test
    void analistKarari_musteriYetkisizdir() {
        Integer alarm = alarmId(imkansizSeyahatKur());
        assertThatThrownBy(() -> jdbc.update("CALL sp_alarm_karar(?, ?, ?)", alarm, 3, "FRAUD"))
                .hasMessageContaining("Bu işlem için analist yetkisi gerekli");
    }

    @Test
    void analistKarari_gecersizKararReddedilir() {
        Integer alarm = alarmId(imkansizSeyahatKur());
        assertThatThrownBy(() -> jdbc.update("CALL sp_alarm_karar(?, ?, ?)", alarm, 2, "BELKI"))
                .hasMessageContaining("Geçersiz karar: BELKI");
    }

    @Test
    void kapaliAlarmKarariDegistirilemez() {
        Integer alarm = alarmId(imkansizSeyahatKur());
        jdbc.update("CALL sp_musteri_teyit(?, ?, ?)", alarm, 3, false);

        assertThatThrownBy(() -> jdbc.update("CALL sp_alarm_karar(?, ?, ?)", alarm, 2, "TEMIZ"))
                .hasMessageContaining("Alarm " + alarm + " zaten FRAUD olarak kapatılmış");
    }

    @Test
    void kartAktifEt_blokeOlmayanKartReddedilir() {
        assertThatThrownBy(() -> jdbc.update("CALL sp_kart_aktif_et(?, ?)", 1, 1))
                .hasMessageContaining("Kart AKTIF durumda, sadece BLOKE kart AKTIF yapılabilir");
    }

    @Test
    void kartAktifEt_adminOlmayanReddedilir() {
        jdbc.update("UPDATE kart SET durum = 'BLOKE' WHERE id = 1");
        assertThatThrownBy(() -> jdbc.update("CALL sp_kart_aktif_et(?, ?)", 1, 2))
                .hasMessageContaining("Bu işlem için admin yetkisi gerekli");
    }

    @Test
    void kartAktifEt_admin_kartAktifVeDenetimLogAdminId() {
        jdbc.update("UPDATE kart SET durum = 'BLOKE' WHERE id = 1");
        jdbc.update("CALL sp_kart_aktif_et(?, ?)", 1, 1);
        assertThat(kartDurum(1)).isEqualTo("AKTIF");
        assertThat(jdbc.queryForObject("""
                SELECT kullanici_id FROM denetim_log
                WHERE tablo = 'kart' AND kayit_id = 1 ORDER BY id DESC LIMIT 1""", Integer.class)).isEqualTo(1);
    }

    @Test
    void iptalKartinDurumuDegistirilemez() {
        jdbc.update("UPDATE kart SET durum = 'IPTAL' WHERE id = 1");
        assertThatThrownBy(() -> jdbc.update("UPDATE kart SET durum = 'AKTIF' WHERE id = 1"))
                .hasMessageContaining("Kart 1 iptal edilmiş, durumu değiştirilemez");
    }

    // ---------- denetim log ----------

    @Test
    void denetimLog_setConfigIleGelenKullaniciyiVeEskiYeniDegeriYazar() {
        jdbc.queryForObject("SELECT set_config('app.kullanici_id', '1', true)", String.class);
        jdbc.update("UPDATE kural SET puan = 50 WHERE kod = 'GECE'");

        Map<String, Object> log = jdbc.queryForMap("""
                SELECT kullanici_id, islem_tipi, eski->>'puan' AS eski_puan, yeni->>'puan' AS yeni_puan
                FROM denetim_log WHERE tablo = 'kural' ORDER BY id DESC LIMIT 1""");
        assertThat(log).containsEntry("kullanici_id", 1).containsEntry("islem_tipi", "UPDATE")
                .containsEntry("eski_puan", "20").containsEntry("yeni_puan", "50");
    }

    // ---------- harcama profili / bildirim ----------

    /** Zeynep'in (hesap 3) modelini sabit degere ayarlar: ortalama 1000, %20 tolerans → sinir 1200. */
    private void zeynepProfiliniSabitle() {
        jdbc.update("UPDATE harcama_profili SET ortalama = 1000, varyans = 0 WHERE hesap_id = 3");
        jdbc.update("DELETE FROM aylik_harcama WHERE hesap_id = 3 AND ay = date_trunc('month', NOW())::date");
        assertThat(jdbc.queryForObject("SELECT fn_ust_sinir(3)", BigDecimal.class))
                .isEqualByComparingTo("1200.00");
    }

    private List<String> zeynepBildirimleri(String tip) {
        return jdbc.queryForList("SELECT mesaj FROM bildirim WHERE hesap_id = 3 AND tip = ?", String.class, tip);
    }

    @Test
    void profil_limitAsimiBildirimi() {
        zeynepProfiliniSabitle();
        islemEkleAyBasindan(3, 7, "1300", "9 days 13 hours");      // ayin 10'u

        assertThat(zeynepBildirimleri("LIMIT_ASIMI")).containsExactly(
                "Bu ay 1300.00 TL harcadınız. Size göre normal üst sınır 1200.00 TL idi.");
        assertThat(zeynepBildirimleri("TEMPO")).isEmpty();
        assertThat(jdbc.queryForMap(
                "SELECT toplam, islem_sayisi FROM aylik_harcama WHERE hesap_id = 3 AND ay = date_trunc('month', NOW())::date"))
                .containsEntry("islem_sayisi", 1);
    }

    @Test
    void profil_tempoBildirimi_ayda1Kez() {
        zeynepProfiliniSabitle();
        islemEkleAyBasindan(3, 7, "500", "9 days 13 hours");       // 500/10*31 = 1550 > 1200
        islemEkleAyBasindan(3, 7, "10", "9 days 14 hours");        // ayni ay: ikinci TEMPO yazilmaz

        assertThat(zeynepBildirimleri("TEMPO")).containsExactly(
                "Bu hızla ay sonunda yaklaşık 1550.00 TL harcayacaksınız (sınırınız 1200.00 TL).");
        assertThat(zeynepBildirimleri("LIMIT_ASIMI")).isEmpty();
    }

    @Test
    void profil_tempoAyin5indenOnceVeBildirimKapaliykenYazilmaz() {
        zeynepProfiliniSabitle();
        islemEkleAyBasindan(3, 7, "500", "2 days 13 hours");       // ayin 3'u: tahmin yapilmaz
        assertThat(zeynepBildirimleri("TEMPO")).isEmpty();

        jdbc.update("UPDATE musteri_ayar SET bildirim_aktif = FALSE WHERE kullanici_id = 5");
        islemEkleAyBasindan(3, 7, "5000", "9 days 13 hours");
        assertThat(zeynepBildirimleri("LIMIT_ASIMI")).isEmpty();
    }

    @Test
    void profil_toleransDegisinceSinirDegisir() {
        zeynepProfiliniSabitle();
        jdbc.update("UPDATE musteri_ayar SET tolerans_yuzde = 50 WHERE kullanici_id = 5");
        assertThat(jdbc.queryForObject("SELECT fn_ust_sinir(3)", BigDecimal.class)).isEqualByComparingTo("1500.00");

        jdbc.update("UPDATE harcama_profili SET varyans = 10000 WHERE hesap_id = 3");
        jdbc.update("UPDATE musteri_ayar SET otomatik_tolerans = TRUE WHERE kullanici_id = 5");
        assertThat(jdbc.queryForObject("SELECT fn_ust_sinir(3)", BigDecimal.class)).isEqualByComparingTo("1200.00");
    }

    @Test
    void profil_yenidenEgitimBitenAylariOgrenir() {
        jdbc.update("CALL sp_profil_yeniden_egit(?)", 3);
        Map<String, Object> p = jdbc.queryForMap("""
                SELECT egitilen_ay_sayisi, son_ay = (date_trunc('month', NOW()) - INTERVAL '1 month')::date AS son_ay_gecen_ay
                FROM harcama_profili WHERE hesap_id = 3""");
        assertThat(p).containsEntry("egitilen_ay_sayisi", 6).containsEntry("son_ay_gecen_ay", true);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM profil_gecmisi WHERE hesap_id = 3", Integer.class))
                .isEqualTo(6);
    }

    // ---------- rapor fonksiyonlari ----------

    @Test
    void fraudHalkasi_canIleBaglantiliHesaplar() {
        List<Map<String, Object>> halka = jdbc.queryForList("SELECT * FROM fn_fraud_halkasi(4)");
        assertThat(halka).hasSize(2);
        assertThat(halka.get(0)).containsEntry("hesap_id", 5).containsEntry("sahibi", "Elif Şahin")
                .containsEntry("derinlik", 1);
        assertThat(halka.get(1)).containsEntry("hesap_id", 2).containsEntry("sahibi", "Mehmet Kaya")
                .containsEntry("derinlik", 2);
        assertThat(jdbc.queryForList("SELECT * FROM fn_fraud_halkasi(1)")).isEmpty();
    }

    @Test
    void raporSehirKategori_alarmVeFraudSayilari() {
        Integer alarm = alarmId(imkansizSeyahatKur());
        jdbc.update("CALL sp_alarm_karar(?, ?, ?)", alarm, 2, "FRAUD");

        List<Map<String, Object>> satirlar = jdbc.queryForList(
                "SELECT * FROM fn_rapor_sehir_kategori(CURRENT_DATE - 90, CURRENT_DATE)");
        // ilk satir en cok alarm olan: Izmir / Elektronik
        Map<String, Object> ilk = satirlar.get(0);
        assertThat(ilk).containsEntry("sehir", "İzmir").containsEntry("kategori", "Elektronik")
                .containsEntry("alarm_sayisi", 1L).containsEntry("fraud_sayisi", 1L);
        long islemSayisi = (Long) ilk.get("islem_sayisi");
        assertThat((BigDecimal) ilk.get("alarm_orani"))
                .isEqualByComparingTo(BigDecimal.valueOf(100.0 / islemSayisi).setScale(2, java.math.RoundingMode.HALF_UP));
        assertThat(satirlar.stream().mapToLong(m -> (Long) m.get("alarm_sayisi")).sum()).isEqualTo(1);

        long toplamIslem = jdbc.queryForObject(
                "SELECT count(*) FROM islem WHERE tarih::date BETWEEN CURRENT_DATE - 90 AND CURRENT_DATE", Long.class);
        assertThat(satirlar.stream().mapToLong(m -> (Long) m.get("islem_sayisi")).sum()).isEqualTo(toplamIslem);
    }

    @Test
    void harcamaGrafigi_gecmisAylarArtiBuAy() {
        // Beklenen satir sayisi takvimden bagimsiz hesaplanir: egitilmis aylar
        // (profil_gecmisi) + bu ay icin harcama varsa 1 satir. Ayin 1'inde
        // seed'de bu aya ait islem olmadigi icin "bu ay" satiri olmaz.
        int gecmisAy = jdbc.queryForObject(
                "SELECT count(*) FROM profil_gecmisi WHERE hesap_id = 3", Integer.class);
        int buAy = jdbc.queryForObject(
                "SELECT count(*) FROM aylik_harcama WHERE hesap_id = 3 AND ay = date_trunc('month', NOW())::date",
                Integer.class);

        List<Map<String, Object>> grafik = jdbc.queryForList("SELECT * FROM fn_harcama_grafik(3)");
        assertThat(gecmisAy).isPositive();
        assertThat(grafik).hasSize(gecmisAy + buAy);
        // aylar eskiden yeniye sirali ve tekrarsiz
        List<Object> aylar = grafik.stream().map(m -> m.get("ay")).toList();
        assertThat(aylar).doesNotHaveDuplicates();
        assertThat(aylar).isSortedAccordingTo((a, b) -> ((java.sql.Date) a).compareTo((java.sql.Date) b));
    }
}
