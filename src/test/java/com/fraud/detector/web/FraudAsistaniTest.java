package com.fraud.detector.web;

import com.fraud.detector.model.AlarmGecmisi;
import com.fraud.detector.model.AylikHarcama;
import com.fraud.detector.model.KategoriHarcama;
import com.fraud.detector.repository.AlarmRepository;
import com.fraud.detector.repository.IslemRepository;
import com.fraud.detector.service.MusteriIslemService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * v3 arayuzu: musteri ana sayfasinin grafik sorgulari ve Fraud Asistani (musteri penceresi, analist karti).
 * Temiz demo veri bekler (scripts/demo-reset.sh); her test ROLLBACK edilir.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FraudAsistaniTest {

    private static final int AYSE = 3;
    private static final int MEHMET = 4;
    private static final String PENCERE = "id=\"asistan\"";
    private static final List<String> MUSTERI_SAYFALARI = List.of(
            "/musteri", "/musteri/harcama-yap", "/musteri/islemlerim", "/musteri/para-gonder",
            "/musteri/bekleyen-onay");

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private IslemRepository islemRepository;
    @Autowired private AlarmRepository alarmRepository;
    @Autowired private MusteriIslemService musteriIslemService;

    /** Ankara'da 250 TL, 10 dk sonra Izmir'de 9000 TL → 115 puanlik alarm; alarm id'si doner. */
    private int alarmAc(int kartId) {
        islemEkle(kartId, 1, 250, "14 hours");
        return alarmIdsi(islemEkle(kartId, 7, 9000, "14 hours 10 minutes"));
    }

    private long islemEkle(int kartId, int isyeriId, int tutar, String ofset) {
        return jdbc.queryForObject("INSERT INTO islem(kart_id, isyeri_id, tutar, tarih) "
                + "VALUES (?, ?, ?, DATE_TRUNC('day', NOW()) + ?::interval) RETURNING id",
                Long.class, kartId, isyeriId, tutar, ofset);
    }

    private int alarmIdsi(long islemId) {
        return jdbc.queryForObject("SELECT id FROM alarm WHERE islem_id = ?", Integer.class, islemId);
    }

    private BigDecimal kategoriToplami(int kullaniciId) {
        return islemRepository.kategoriDagilimi(kullaniciId).stream()
                .map(KategoriHarcama::toplam).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal aylikToplam(int kullaniciId) {
        return islemRepository.aylikHarcama(kullaniciId).stream()
                .map(AylikHarcama::toplam).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // ---------- ana sayfa grafikleri ----------

    @Test
    void grafikSorgulari_yalnizKendiHesabi() {
        BigDecimal beklenen = jdbc.queryForObject("SELECT SUM(tutar) FROM islem WHERE kart_id = 1", BigDecimal.class);
        assertThat(aylikToplam(AYSE)).isEqualByComparingTo(beklenen);
        assertThat(kategoriToplami(AYSE)).isEqualByComparingTo(beklenen);

        islemEkle(2, 5, 100, "12 hours");      // Mehmet'in islemi Ayse'yi etkilemez
        assertThat(aylikToplam(AYSE)).isEqualByComparingTo(beklenen);
        assertThat(kategoriToplami(AYSE)).isEqualByComparingTo(beklenen);
    }

    @Test
    void grafikSorgulari_reddedilenIslemSayilmaz() {
        BigDecimal once = aylikToplam(AYSE);
        int alarm = alarmAc(1);
        jdbc.update("CALL sp_musteri_teyit(?, ?, false)", alarm, AYSE);

        BigDecimal beklenen = once.add(new BigDecimal("250"));   // 9000 iade edildi
        assertThat(aylikToplam(AYSE)).isEqualByComparingTo(beklenen);
        assertThat(kategoriToplami(AYSE)).isEqualByComparingTo(beklenen);
    }

    @Test
    void buAy_islemYoksaSifir() {
        AylikHarcama eski = new AylikHarcama(LocalDate.now().withDayOfMonth(1).minusMonths(1), BigDecimal.TEN, 3);
        assertThat(musteriIslemService.buAy(List.of(eski)).adet()).isZero();
        assertThat(musteriIslemService.buAy(List.of(eski)).toplam()).isZero();
    }

    // ---------- musteri penceresi ----------

    @Test
    @WithUserDetails("ayse@demo.com")
    void bekleyenAlarmYoksaPencereCikmaz() throws Exception {
        for (String sayfa : MUSTERI_SAYFALARI) {
            mvc.perform(get(sayfa)).andExpect(status().isOk())
                    .andExpect(content().string(not(containsString(PENCERE))));
        }
    }

    @Test
    @WithUserDetails("ayse@demo.com")
    void bekleyenAlarmVarsaHerMusteriSayfasindaPencereCikar() throws Exception {
        int alarm = alarmAc(1);
        for (String sayfa : MUSTERI_SAYFALARI) {
            mvc.perform(get(sayfa)).andExpect(status().isOk())
                    .andExpect(content().string(containsString(PENCERE)))
                    .andExpect(content().string(containsString("/musteri/bekleyen-onay/" + alarm + "/onayla")));
        }
    }

    @Test
    @WithUserDetails("mehmet@demo.com")
    void baskasininAlarmiPencereAcmaz() throws Exception {
        alarmAc(1);      // Ayse'nin alarmi
        mvc.perform(get("/musteri")).andExpect(content().string(not(containsString(PENCERE))));
    }

    @Test
    @WithUserDetails("ayse@demo.com")
    void ikiAlarmSiraylaSorulur() throws Exception {
        alarmAc(1);
        alarmIdsi(islemEkle(1, 9, 9500, "14 hours 20 minutes"));      // ikinci alarm: Trabzon
        int ilk = alarmRepository.bekleyenler(AYSE).get(0).alarmId();
        int ikinci = alarmRepository.bekleyenler(AYSE).get(1).alarmId();

        mvc.perform(get("/musteri"))
                .andExpect(content().string(containsString("2 işlem yanıt bekliyor")))
                .andExpect(content().string(containsString("/" + ilk + "/onayla")))
                .andExpect(content().string(not(containsString("/" + ikinci + "/onayla"))));
        mvc.perform(post("/musteri/bekleyen-onay/" + ilk + "/onayla").with(csrf()))
                .andExpect(redirectedUrl("/musteri/bekleyen-onay"));
        mvc.perform(get("/musteri"))
                .andExpect(content().string(containsString("/" + ikinci + "/onayla")))
                .andExpect(content().string(containsString("1 işlem yanıt bekliyor")));
    }

    // ---------- analist karti ----------

    @Test
    void digerAlarmlar_ayniMusterininEskiVeYeniTumAlarmlari() {
        int ilk = alarmAc(1);
        int mehmetinki = alarmAc(2);
        jdbc.update("CALL sp_alarm_karar(?, 2, 'FRAUD')", ilk);
        jdbc.update("UPDATE kart SET durum = 'AKTIF' WHERE id = 1");      // ikinci alarm icin karti ac
        int ikinci = alarmIdsi(islemEkle(1, 9, 9500, "14 hours 20 minutes"));

        assertThat(alarmRepository.digerAlarmlar(AYSE, ilk)).isEqualTo(new AlarmGecmisi(1, 0));
        assertThat(alarmRepository.digerAlarmlar(AYSE, ikinci)).isEqualTo(new AlarmGecmisi(1, 1));
        assertThat(alarmRepository.digerAlarmlar(MEHMET, mehmetinki)).isEqualTo(new AlarmGecmisi(0, 0));

        // yeni alarm FRAUD ile kapaninca eski alarmin kartinda da gorunur
        jdbc.update("CALL sp_alarm_karar(?, 2, 'FRAUD')", ikinci);
        assertThat(alarmRepository.digerAlarmlar(AYSE, ilk)).isEqualTo(new AlarmGecmisi(1, 1));
    }

    @Test
    @WithUserDetails("analist@demo.com")
    void alarmDetayindaAsistanKarti() throws Exception {
        mvc.perform(get("/analist/alarmlar/" + alarmAc(1))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Yüksek risk")))
                .andExpect(content().string(containsString("aria-label=\"Toplam risk puanı 115\"")))
                .andExpect(content().string(containsString("stroke-dasharray=\"100 100\"")))
                .andExpect(content().string(containsString("Diğer alarmları")))
                .andExpect(content().string(containsString("Bunlardan FRAUD")))
                .andExpect(content().string(containsString("İmkânsız seyahat")))
                .andExpect(content().string(containsString("Bu bir öneridir, kararı analist verir.")));
    }
}
