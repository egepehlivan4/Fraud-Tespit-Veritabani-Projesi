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
 * Veritabani mantigi testleri: 5 fraud kurali, alarm acilmasi, iki procedure,
 * trg_alarm_kilit ve trg_islem_on_kontrol (bloke kart, yetersiz bakiye).
 *
 * @Transactional: her test bitince tum degisiklikler ROLLBACK edilir.
 * Testler temiz demo veri bekler — once scripts/demo-reset.sh calistirin.
 * Seed kimlikleri: kart 1 = Ayse (hesap 1, kullanici 3, Ankara), kart 2 = Mehmet
 * (kullanici 4, Istanbul), kart 3 = Zeynep; kullanici 1 = admin, 2 = analist.
 */
@SpringBootTest
@Transactional
class RegresyonSenaryoTest {

    @Autowired
    private JdbcTemplate jdbc;

    // ---------- yardimcilar ----------

    /** Bugunun gece yarisina gore saat ofsetiyle islem ekler, yeni islem id'sini doner. */
    private long islemEkle(int kartId, int isyeriId, String tutar, String bugundenOfset) {
        return jdbc.queryForObject("""
                INSERT INTO islem(kart_id, isyeri_id, tutar, tarih)
                VALUES (?, ?, ?::numeric, DATE_TRUNC('day', NOW()) + ?::interval)
                RETURNING id""", Long.class, kartId, isyeriId, tutar, bugundenOfset);
    }

    /** kural_ihlal'deki puanlarin toplami (islemin risk puani). */
    private int puan(long islemId) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(puan), 0) FROM kural_ihlal WHERE islem_id = ?",
                Integer.class, islemId);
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

    /** Ayse Ankara'da 250 TL, 10 dk sonra Izmir'de 9000 TL → alarm; supheli islem id'si doner. */
    private long imkansizSeyahatKur() {
        islemEkle(1, 1, "250", "14 hours");
        return islemEkle(1, 7, "9000", "14 hours 10 minutes");
    }

    // ---------- fraud kurallari (5 kuralin hepsi) ----------

    @Test
    void imkansizSeyahatYuksekTutarYeniIsyeri_115PuanAlarm() {
        BigDecimal onceBakiye = bakiye(1);
        long normal = islemEkle(1, 1, "250", "14 hours");
        long supheli = islemEkle(1, 7, "9000", "14 hours 10 minutes");

        assertThat(puan(normal)).isZero();
        assertThat(alarmId(normal)).isNull();
        assertThat(puan(supheli)).isEqualTo(115);

        Integer alarm = alarmId(supheli);
        assertThat(jdbc.queryForMap("SELECT toplam_puan, durum FROM alarm WHERE id = ?", alarm))
                .containsEntry("toplam_puan", 115).containsEntry("durum", "BEKLIYOR");

        List<Map<String, Object>> kirilim = jdbc.queryForList("SELECT * FROM fn_alarm_aciklama(?)", alarm);
        assertThat(kirilim).extracting(m -> m.get("kural"))
                .containsExactly("İmkânsız seyahat", "Ortalamanın üzerinde tutar", "İlk kez kullanılan işyeri");
        assertThat(kirilim.get(0)).containsEntry("aciklama", "Ankara → 520.5 km, 10 dk içinde");

        // trg_islem_risk bakiyeden iki islemi de dustu
        assertThat(bakiye(1)).isEqualByComparingTo(onceBakiye.subtract(new BigDecimal("9250")));
    }

    @Test
    void hizVeGece_ucuncuIslem90PuanlaAlarm() {
        long i1 = islemEkle(2, 5, "100", "3 hours");
        long i2 = islemEkle(2, 5, "120", "3 hours 1 minute");
        long i3 = islemEkle(2, 6, "2500", "3 hours 2 minutes");

        assertThat(puan(i1)).isEqualTo(20);       // sadece GECE
        assertThat(puan(i2)).isEqualTo(20);
        assertThat(alarmId(i2)).isNull();         // 20 < esik 60
        assertThat(puan(i3)).isEqualTo(90);       // YUKSEK_TUTAR 40 + HIZ 30 + GECE 20

        List<Map<String, Object>> kirilim = jdbc.queryForList("SELECT * FROM fn_alarm_aciklama(?)", alarmId(i3));
        assertThat(kirilim).extracting(m -> m.get("aciklama"))
                .contains("10 dakikada 3 işlem", "Gece saatinde işlem (03:02)");
    }

    @Test
    void alarmEsigiAyarTablosundanOkunur() {
        jdbc.update("UPDATE ayar SET deger = 200 WHERE anahtar = 'ALARM_ESIK'");
        long supheli = imkansizSeyahatKur();
        assertThat(puan(supheli)).isEqualTo(115);
        assertThat(alarmId(supheli)).isNull();
    }

    // ---------- trg_islem_on_kontrol ----------

    @Test
    void blokeKartlaIslemReddedilir() {
        jdbc.update("UPDATE kart SET durum = 'BLOKE' WHERE id = 1");
        assertThatThrownBy(() -> islemEkle(1, 1, "50", "12 hours"))
                .hasMessageContaining("Kart BLOKE durumda, işlem reddedildi");
    }

    @Test
    void yetersizBakiyeReddedilir() {
        assertThatThrownBy(() -> islemEkle(1, 1, "60000", "12 hours"))
                .hasMessageContaining("Yetersiz bakiye (50000.00 TL)");
    }

    // ---------- sp_musteri_teyit ----------

    @Test
    void musteriTeyidi_benYapmadim_kartBlokeIslemReddedildiParaIade() {
        BigDecimal onceBakiye = bakiye(1);
        long supheli = imkansizSeyahatKur();
        Integer alarm = alarmId(supheli);

        jdbc.update("CALL sp_musteri_teyit(?, ?, ?)", alarm, 3, false);

        assertThat(kartDurum(1)).isEqualTo("BLOKE");
        assertThat(bakiye(1)).isEqualByComparingTo(onceBakiye.subtract(new BigDecimal("250")));
        assertThat(jdbc.queryForMap("SELECT durum, musteri_teyit, karar_veren_id FROM alarm WHERE id = ?", alarm))
                .containsEntry("durum", "FRAUD").containsEntry("musteri_teyit", false)
                .containsEntry("karar_veren_id", 3);
        assertThat(jdbc.queryForObject("SELECT durum FROM islem WHERE id = ?", String.class, supheli))
                .isEqualTo("REDDEDILDI");
    }

    @Test
    void musteriTeyidi_benYaptim_alarmTemizKartAktif() {
        BigDecimal onceBakiye = bakiye(1);
        Integer alarm = alarmId(imkansizSeyahatKur());

        jdbc.update("CALL sp_musteri_teyit(?, ?, ?)", alarm, 3, true);

        assertThat(kartDurum(1)).isEqualTo("AKTIF");
        assertThat(bakiye(1)).isEqualByComparingTo(onceBakiye.subtract(new BigDecimal("9250")));
        assertThat(jdbc.queryForObject("SELECT durum FROM alarm WHERE id = ?", String.class, alarm))
                .isEqualTo("TEMIZ");
    }

    @Test
    void musteriTeyidi_baskasininAlarmiReddedilir_IDOR() {
        Integer alarm = alarmId(imkansizSeyahatKur());
        assertThatThrownBy(() -> jdbc.update("CALL sp_musteri_teyit(?, ?, ?)", alarm, 4, false))
                .hasMessageContaining("Bu alarm size ait değil veya zaten kapatılmış");
    }

    // ---------- sp_alarm_karar ----------

    @Test
    void analistKarari_fraud_kartBlokeIslemReddedildiParaIade() {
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
    }

    @Test
    void analistKarari_temiz_kartVeBakiyeDokunulmaz() {
        BigDecimal onceBakiye = bakiye(1);
        Integer alarm = alarmId(imkansizSeyahatKur());

        jdbc.update("CALL sp_alarm_karar(?, ?, ?)", alarm, 2, "TEMIZ");

        assertThat(kartDurum(1)).isEqualTo("AKTIF");
        assertThat(bakiye(1)).isEqualByComparingTo(onceBakiye.subtract(new BigDecimal("9250")));
        assertThat(jdbc.queryForObject("SELECT durum FROM alarm WHERE id = ?", String.class, alarm))
                .isEqualTo("TEMIZ");
    }

    // Postgres'te hata transaction'i iptal eder; bu yuzden her testte tek beklenen hata var.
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

    // ---------- sp_alarm_karar: yalniz BEKLIYOR alarma karar ----------

    @Test
    void kapaliAlarmKarariDegistirilemez() {
        Integer alarm = alarmId(imkansizSeyahatKur());
        jdbc.update("CALL sp_musteri_teyit(?, ?, ?)", alarm, 3, false);

        assertThatThrownBy(() -> jdbc.update("CALL sp_alarm_karar(?, ?, ?)", alarm, 2, "TEMIZ"))
                .hasMessageContaining("Alarm " + alarm + " için zaten karar verilmiş (FRAUD)");
    }

    @Test
    void olmayanAlarmaKararVerilemez() {
        assertThatThrownBy(() -> jdbc.update("CALL sp_alarm_karar(?, ?, ?)", 99999, 2, "FRAUD"))
                .hasMessageContaining("Alarm 99999 bulunamadı");
    }

    // ---------- cift iade regresyonu (v2.2) ----------

    @Test
    void analistAyniFraudKarariniTekrarGonderir_paraBirKezIadeEdilir() {
        BigDecimal onceBakiye = bakiye(1);
        Integer alarm = alarmId(imkansizSeyahatKur());
        jdbc.update("CALL sp_alarm_karar(?, ?, ?)", alarm, 2, "FRAUD");

        // SAVEPOINT: hata transaction'i "aborted" yapar; geri alip bakiyeyi okuyabilmek icin
        jdbc.execute("SAVEPOINT tekrar");
        assertThatThrownBy(() -> jdbc.update("CALL sp_alarm_karar(?, ?, ?)", alarm, 2, "FRAUD"))
                .hasMessageContaining("Alarm " + alarm + " için zaten karar verilmiş (FRAUD)");
        jdbc.execute("ROLLBACK TO SAVEPOINT tekrar");
        // 250 + 9000 harcandi, yalniz supheli 9000 bir kez iade edildi
        assertThat(bakiye(1)).isEqualByComparingTo(onceBakiye.subtract(new BigDecimal("250")));
    }

    @Test
    void musteriBenYapmadimDedikSonraAnalistFraudDer_paraBirKezIadeEdilir() {
        BigDecimal onceBakiye = bakiye(1);
        Integer alarm = alarmId(imkansizSeyahatKur());
        jdbc.update("CALL sp_musteri_teyit(?, ?, ?)", alarm, 3, false);

        jdbc.execute("SAVEPOINT tekrar");
        assertThatThrownBy(() -> jdbc.update("CALL sp_alarm_karar(?, ?, ?)", alarm, 2, "FRAUD"))
                .hasMessageContaining("Alarm " + alarm + " için zaten karar verilmiş (FRAUD)");
        jdbc.execute("ROLLBACK TO SAVEPOINT tekrar");
        assertThat(bakiye(1)).isEqualByComparingTo(onceBakiye.subtract(new BigDecimal("250")));
        // karari veren musteri olarak kalir
        assertThat(jdbc.queryForObject("SELECT karar_veren_id FROM alarm WHERE id = ?", Integer.class, alarm))
                .isEqualTo(3);
    }

    @Test
    void fraudSonucuIkiKezUygulansaBileParaBirKezIadeEdilir() {
        BigDecimal onceBakiye = bakiye(1);
        long supheli = imkansizSeyahatKur();

        // procedure'leri atlayip yardimci fonksiyonu dogrudan iki kez cagir
        jdbc.queryForList("SELECT fn_fraud_sonucu_uygula(?)", supheli);
        jdbc.queryForList("SELECT fn_fraud_sonucu_uygula(?)", supheli);

        assertThat(bakiye(1)).isEqualByComparingTo(onceBakiye.subtract(new BigDecimal("250")));
        assertThat(kartDurum(1)).isEqualTo("BLOKE");
    }

    // ---------- trg_alarm_kilit (procedure'u atlayan dogrudan UPDATE) ----------

    @Test
    void kapaliAlarmDogrudanGuncellenemez_trgAlarmKilit() {
        Integer alarm = alarmId(imkansizSeyahatKur());
        jdbc.update("CALL sp_alarm_karar(?, ?, ?)", alarm, 2, "TEMIZ");

        assertThatThrownBy(() -> jdbc.update("UPDATE alarm SET karar_veren_id = 1 WHERE id = ?", alarm))
                .hasMessageContaining("Alarm " + alarm + " zaten TEMIZ olarak kapatılmış");
    }
}
