package com.fraud.detector.repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Sadelestirilen yazma sorgularinin (INSERT ... RETURNING id, sifre icin COALESCE,
 * tek islemEkle yardimcisi) eski davranisi korudugunu dogrular. Her test rollback edilir.
 */
@SpringBootTest
@Transactional
class RepositoryYazmaTest {

    @Autowired private KullaniciRepository kullaniciRepository;
    @Autowired private IsyeriRepository isyeriRepository;
    @Autowired private IslemRepository islemRepository;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void kullaniciEkle_idDonerVeGuncelleBosSifredeEskiSifreyiKorur() {
        int id = kullaniciRepository.ekle("Test Kişi", "test@demo.com", "{noop}eski", 1, 1);
        assertThat(jdbc.queryForObject("SELECT email FROM kullanici WHERE id = ?", String.class, id))
                .isEqualTo("test@demo.com");

        kullaniciRepository.guncelle(id, "Test Kişi 2", "test@demo.com", 1, true, null, 1);
        assertThat(jdbc.queryForObject("SELECT sifre_hash FROM kullanici WHERE id = ?", String.class, id))
                .isEqualTo("{noop}eski");

        kullaniciRepository.guncelle(id, "Test Kişi 2", "test@demo.com", 1, true, "{noop}yeni", 1);
        assertThat(jdbc.queryForObject("SELECT sifre_hash FROM kullanici WHERE id = ?", String.class, id))
                .isEqualTo("{noop}yeni");
    }

    @Test
    void isyeriEkle_idDoner() {
        int id = isyeriRepository.ekle("Test İşyeri", 1, 1, 1);
        assertThat(jdbc.queryForObject("SELECT ad FROM isyeri WHERE id = ?", String.class, id))
                .isEqualTo("Test İşyeri");
    }

    @Test
    void islemEkle_tarihVerilmezseSimdikiZaman_simulasyondaVerilenTarihVeBosCihaz() {
        long normal = islemRepository.ekle(1, 1, null, new BigDecimal("10.00"), 3);
        Boolean simdiMi = jdbc.queryForObject(
                "SELECT tarih = LOCALTIMESTAMP FROM islem WHERE id = ?", Boolean.class, normal);
        assertThat(simdiMi).isTrue();

        LocalDateTime tarih = LocalDateTime.now().withHour(3).withMinute(0).withSecond(0).withNano(0);
        long sim = islemRepository.ekleSimulasyon(2, 5, null, new BigDecimal("20.00"), tarih, 1);
        Map<String, Object> satir = jdbc.queryForMap("SELECT tarih, cihaz_id FROM islem WHERE id = ?", sim);
        assertThat(((java.sql.Timestamp) satir.get("tarih")).toLocalDateTime()).isEqualTo(tarih);
        assertThat(satir.get("cihaz_id")).isNull();
    }
}
