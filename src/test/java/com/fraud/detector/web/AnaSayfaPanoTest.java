package com.fraud.detector.web;

import com.fraud.detector.model.AdSayi;
import com.fraud.detector.model.AlarmOzet;
import com.fraud.detector.model.AlarmSayilari;
import com.fraud.detector.model.GunlukIslem;
import com.fraud.detector.model.SistemSayilari;
import com.fraud.detector.repository.RaporRepository;
import com.fraud.detector.service.AnalistAlarmService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Analist ve admin ana sayfasi sorgulari, bilinen kayitlarla; bir de ekrandaki Turkce etiketler.
 * Islem, risk puani hesaplanmadan eklenir (islemEkle), alarm ve ihlal elle yazilir: beklenen
 * sayilar gunun saatine (GECE kurali) bagli olmaz. Her test rollback edilir.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AnaSayfaPanoTest {

    private static final int KIZILAY_MARKET = 1;   // Ankara

    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mvc;
    @Autowired private RaporRepository raporRepository;
    @Autowired private AnalistAlarmService analistAlarmService;

    private long islemEkle(int gunOnce, String tutar) {
        jdbc.execute("ALTER TABLE islem DISABLE TRIGGER trg_islem_risk");
        long id = jdbc.queryForObject("INSERT INTO islem(kart_id, isyeri_id, tutar, tarih) "
                + "VALUES (1, ?, ?::numeric, CURRENT_DATE - ?::int) RETURNING id",
                Long.class, KIZILAY_MARKET, tutar, gunOnce);
        jdbc.execute("ALTER TABLE islem ENABLE TRIGGER trg_islem_risk");
        return id;
    }

    private void alarmEkle(String tutar, int puan, String durum) {
        jdbc.update("INSERT INTO alarm(islem_id, toplam_puan, durum) VALUES (?, ?, ?)",
                islemEkle(0, tutar), puan, durum);
    }

    // ---------- analist ----------

    @Test
    void alarmSayilari_alarmYokkenSifir() {
        assertThat(raporRepository.alarmSayilari()).isEqualTo(new AlarmSayilari(0, 0, 0, new BigDecimal("0")));
    }

    @Test
    void alarmSayilari_incelenenTutarBekleyeniSaymaz() {
        alarmEkle("100.00", 70, "BEKLIYOR");
        alarmEkle("200.50", 80, "FRAUD");
        alarmEkle("300.00", 90, "TEMIZ");
        assertThat(raporRepository.alarmSayilari())
                .isEqualTo(new AlarmSayilari(1, 3, 1, new BigDecimal("500.50")));
    }

    @Test
    void sonOtuzGun_bosGunlerDahilOtuzSatir() {
        List<GunlukIslem> once = raporRepository.sonOtuzGun();
        assertThat(once).hasSize(30);
        LocalDate bugun = jdbc.queryForObject("SELECT CURRENT_DATE", LocalDate.class);
        assertThat(once.getFirst().gun()).isEqualTo(bugun.minusDays(29));
        assertThat(once.getLast()).isEqualTo(new GunlukIslem(bugun, 0, new BigDecimal("0")));   // seed'de bugun islem yok

        islemEkle(0, "40.00");
        islemEkle(0, "60.25");
        islemEkle(30, "999.00");          // aralik disinda
        List<GunlukIslem> sonra = raporRepository.sonOtuzGun();
        assertThat(sonra.getLast()).isEqualTo(new GunlukIslem(bugun, 2, new BigDecimal("100.25")));
        assertThat(sonra.subList(0, 29)).isEqualTo(once.subList(0, 29));
    }

    @Test
    void kuralDagilimi_coktanAza() {
        assertThat(raporRepository.kuralDagilimi()).isEmpty();
        for (int kuralId : new int[]{1, 1, 5}) {
            jdbc.update("INSERT INTO kural_ihlal(islem_id, kural_id, puan) VALUES (?, ?, 20)", islemEkle(0, "10"), kuralId);
        }
        assertThat(raporRepository.kuralDagilimi()).containsExactly(
                new AdSayi("Gece saatinde işlem", 2), new AdSayi("İmkânsız seyahat", 1));
    }

    @Test
    void enRiskliBekleyenler_enFazlaBesVePuanaGore() {
        for (int puan : new int[]{61, 120, 75, 90, 62, 100}) {
            alarmEkle("10", puan, "BEKLIYOR");
        }
        alarmEkle("10", 150, "FRAUD");      // karari verilmis: listede yok
        assertThat(analistAlarmService.enRiskliBekleyenler())
                .extracting(AlarmOzet::toplamPuan).containsExactly(120, 100, 90, 75, 62);
    }

    @Test
    @WithUserDetails("analist@demo.com")
    void analistAnaSayfa_alarmYokGorunumuVeDoluGorunum() throws Exception {
        mvc.perform(get("/analist")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Henüz alarm yok")))
                .andExpect(content().string(containsString("Henüz tetiklenen kural yok.")));

        alarmEkle("1234.50", 80, "FRAUD");
        mvc.perform(get("/analist"))
                .andExpect(content().string(containsString("Bekleyen alarm yok")))
                .andExpect(content().string(containsString("1.234,50 ₺")));

        alarmEkle("77.00", 95, "BEKLIYOR");
        mvc.perform(get("/analist"))
                .andExpect(content().string(containsString("En riskli bekleyen alarmlar")))
                .andExpect(content().string(containsString("77,00 ₺")));
    }

    // ---------- admin ----------

    @Test
    void sistemSayilari_eklenenKayitlarlaArtar() {
        SistemSayilari once = raporRepository.sistemSayilari();
        jdbc.update("INSERT INTO kullanici(ad_soyad, email, sifre_hash, rol_id) VALUES ('Pano', 'pano@test.local', 'x', 2)");
        jdbc.update("INSERT INTO isyeri(ad, kategori_id, sehir_id) VALUES ('Pano Test', 1, 1)");
        jdbc.update("UPDATE kural SET aktif = false WHERE id = 1");
        islemEkle(0, "10");
        islemEkle(1, "10");                 // dun: bugunku sayiya girmez
        assertThat(raporRepository.sistemSayilari()).isEqualTo(new SistemSayilari(
                once.kullanici() + 1, once.isyeri() + 1, once.aktifKural() - 1, once.bugunkuIslem() + 1));
    }

    @Test
    void sehirDagilimi_coktanAzaVeToplamTumIslemler() {
        List<AdSayi> sehirler = raporRepository.sehirDagilimi();
        assertThat(sehirler).containsExactly(
                new AdSayi("İstanbul", 135), new AdSayi("Ankara", 90), new AdSayi("İzmir", 45));
    }

    @Test
    @WithUserDetails("admin@demo.com")
    void adminAnaSayfa_sayilarVeSehirGrafigi() throws Exception {
        mvc.perform(get("/admin")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Bugünkü işlem")))
                .andExpect(content().string(containsString("<span>İstanbul</span><strong>135</strong>")))
                .andExpect(content().string(containsString("width: 100%")));
    }

    // ---------- ekran etiketleri ----------

    @Test
    @WithUserDetails("admin@demo.com")
    void kodlarEkrandaTurkce_formDegerleriAyni() throws Exception {
        mvc.perform(get("/admin/kullanicilar"))
                .andExpect(content().string(containsString("<option value=\"MUSTERI\">Müşteri</option>")))
                .andExpect(content().string(not(containsString(">MUSTERI<"))));

        alarmEkle("10", 70, "BEKLIYOR");
        mvc.perform(get("/analist/alarmlar"))
                .andExpect(content().string(containsString("<option value=\"TEMIZ\">Temiz</option>")))
                .andExpect(content().string(containsString("<span class=\"rozet rozet-BEKLIYOR\">Bekliyor</span>")));
    }
}
