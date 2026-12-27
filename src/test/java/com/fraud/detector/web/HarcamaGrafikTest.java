package com.fraud.detector.web;

import com.fraud.detector.model.AylikHarcama;
import com.fraud.detector.model.KategoriHarcama;
import com.fraud.detector.repository.IslemRepository;
import com.fraud.detector.security.AppUserDetailsService;
import com.fraud.detector.service.MusteriIslemService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ana sayfa grafiklerinin ay ve kategori kirilimi, bilinen islemlerle.
 * Ornek veriden bagimsiz olsun diye islemi olmayan yeni bir musteri acilir. Tarihler "bugun"e degil
 * ayin 1'ine gore verilir; bu yuzden test ayin her gunu (1'i dahil) ayni sonucu bekler.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class HarcamaGrafikTest {

    private static final String EMAIL = "grafik@test.local";
    private static final LocalDate BU_AY = LocalDate.now().withDayOfMonth(1);
    private static final LocalDate GECEN_AY = BU_AY.minusMonths(1);

    // Seed isyerleri: hepsi Ankara
    private static final int KIZILAY_MARKET = 1;
    private static final int ANKARA_TEKNOLOJI = 2;
    private static final int CANKAYA_DONER = 3;

    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mvc;
    @Autowired private IslemRepository islemRepository;
    @Autowired private MusteriIslemService musteriIslemService;
    @Autowired private AppUserDetailsService kullanicilar;

    private int kullaniciId;
    private int kartId;

    @BeforeEach
    void musteriVeIslemleriHazirla() {
        kullaniciId = jdbc.queryForObject("INSERT INTO kullanici(ad_soyad, email, sifre_hash, rol_id) "
                + "VALUES ('Grafik Test', ?, '{noop}1234', 1) RETURNING id", Integer.class, EMAIL);
        int hesapId = jdbc.queryForObject("INSERT INTO hesap(kullanici_id, iban, bakiye) "
                + "VALUES (?, 'TR999999999999999999999999', 10000) RETURNING id", Integer.class, kullaniciId);
        kartId = jdbc.queryForObject("INSERT INTO kart(hesap_id, son4) VALUES (?, '9999') RETURNING id",
                Integer.class, hesapId);

        islem(KIZILAY_MARKET, "100.00", GECEN_AY.atTime(12, 0), "ONAYLANDI");
        islem(ANKARA_TEKNOLOJI, "400.00", GECEN_AY.plusDays(27).atTime(23, 59), "ONAYLANDI");
        islem(KIZILAY_MARKET, "50.25", BU_AY.atStartOfDay(), "ONAYLANDI");          // ay siniri: 1'i 00:00
        islem(KIZILAY_MARKET, "60.00", BU_AY.atTime(10, 0), "ONAYLANDI");
        islem(CANKAYA_DONER, "200.50", BU_AY.atTime(12, 0), "ONAYLANDI");
        islem(CANKAYA_DONER, "999.00", BU_AY.atTime(14, 0), "REDDEDILDI");          // hicbir toplama girmez
    }

    private void islem(int isyeriId, String tutar, LocalDateTime tarih, String durum) {
        jdbc.update("INSERT INTO islem(kart_id, isyeri_id, tutar, tarih, durum) VALUES (?, ?, ?, ?, ?)",
                kartId, isyeriId, new BigDecimal(tutar), Timestamp.valueOf(tarih), durum);
    }

    @Test
    void aylikKirilim_herAyinToplamiVeSayisi() {
        assertThat(islemRepository.aylikHarcama(kullaniciId)).containsExactly(
                new AylikHarcama(GECEN_AY, new BigDecimal("500.00"), 2),
                new AylikHarcama(BU_AY, new BigDecimal("310.75"), 3));
    }

    @Test
    void kategoriKirilimi_buyuktenKucuge() {
        assertThat(islemRepository.kategoriDagilimi(kullaniciId)).containsExactly(
                new KategoriHarcama("Elektronik", new BigDecimal("400.00")),
                new KategoriHarcama("Market", new BigDecimal("210.25")),
                new KategoriHarcama("Restoran", new BigDecimal("200.50")));
    }

    @Test
    void buAy_yalnizIcindeBulunulanAy() {
        List<AylikHarcama> aylar = islemRepository.aylikHarcama(kullaniciId);
        assertThat(musteriIslemService.buAy(aylar))
                .isEqualTo(new AylikHarcama(BU_AY, new BigDecimal("310.75"), 3));
    }

    @Test
    void anaSayfa_kartlarVeGrafikVerisiAyniDegerleriGosterir() throws Exception {
        mvc.perform(get("/musteri").with(user(kullanicilar.loadUserByUsername(EMAIL))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<p class=\"tutar buyuk\">310,75 ₺</p>")))
                .andExpect(content().string(containsString("<p class=\"tutar buyuk\">3</p>")))
                .andExpect(content().string(containsString("data-deger=\"500.00\"")))
                .andExpect(content().string(containsString("data-ad=\"Elektronik\" data-deger=\"400.00\"")))
                .andExpect(content().string(containsString("<strong>Çankaya Döner</strong>")));
    }
}
