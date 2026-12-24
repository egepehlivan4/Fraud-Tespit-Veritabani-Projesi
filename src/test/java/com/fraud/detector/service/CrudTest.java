package com.fraud.detector.service;

import com.fraud.detector.common.IsKuraliIhlaliException;
import com.fraud.detector.common.VeriHatasiCozumleyici;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Arayuzdeki 3 CRUD nesnesi (kullanici, isyeri, kural) servis katmani uzerinden.
 * Temiz demo veri bekler (scripts/demo-reset.sh); her test sonunda ROLLBACK.
 */
@SpringBootTest
@Transactional
class CrudTest {

    private static final int ADMIN_ID = 1;
    private static final int MUSTERI_ROL_ID = 1;
    private static final int ANALIST_ROL_ID = 2;

    @Autowired private KullaniciService kullaniciService;
    @Autowired private IsyeriService isyeriService;
    @Autowired private KuralService kuralService;
    @Autowired private JdbcTemplate jdbc;

    private int kullaniciId(String email) {
        return jdbc.queryForObject("SELECT id FROM kullanici WHERE email = ?", Integer.class, email);
    }

    // ---------- kullanici ----------

    @Test
    void yeniMusteri_hesapVeKartOtomatikAcilir() {
        kullaniciService.ekle("Test Müşteri", "test@demo.com", "1234", MUSTERI_ROL_ID, new BigDecimal("7500"));
        int id = kullaniciId("test@demo.com");

        Map<String, Object> hesapKart = jdbc.queryForMap("""
                SELECT h.bakiye, k.durum FROM hesap h JOIN kart k ON k.hesap_id = h.id
                WHERE h.kullanici_id = ?""", id);
        assertThat((BigDecimal) hesapKart.get("bakiye")).isEqualByComparingTo("7500");
        assertThat(hesapKart).containsEntry("durum", "AKTIF");
    }

    @Test
    void yeniAnalist_hesapAcilmaz() {
        kullaniciService.ekle("Test Analist", "analist2@demo.com", "1234", ANALIST_ROL_ID, null);
        int id = kullaniciId("analist2@demo.com");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM hesap WHERE kullanici_id = ?", Integer.class, id))
                .isZero();
    }

    @Test
    void kullaniciGuncelle_bosSifreEskiSifreyiKorur() {
        int id = kullaniciId("zeynep@demo.com");
        String eskiHash = jdbc.queryForObject("SELECT sifre_hash FROM kullanici WHERE id = ?", String.class, id);

        kullaniciService.guncelle(id, "Zeynep D.", "zeynep@demo.com", MUSTERI_ROL_ID, true, "", ADMIN_ID);

        assertThat(jdbc.queryForMap("SELECT ad_soyad, sifre_hash FROM kullanici WHERE id = ?", id))
                .containsEntry("ad_soyad", "Zeynep D.").containsEntry("sifre_hash", eskiHash);
    }

    /**
     * Uygulamada her SQL kendi transaction'inda (autocommit) calisir: DELETE FK hatasiyla
     * geri alinir, ardindan UPDATE ayri calisir. Test transaction'i bunu bozacagi icin
     * bu test transaction disinda calisir ve sonunda veriyi kendisi geri yukler.
     */
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void islemGecmisiOlanKullaniciSilinmez_pasifYapilir() {
        int ayse = kullaniciId("ayse@demo.com");
        try {
            assertThat(kullaniciService.sil(ayse, ADMIN_ID)).isFalse();
            assertThat(jdbc.queryForObject("SELECT aktif FROM kullanici WHERE id = ?", Boolean.class, ayse)).isFalse();
        } finally {
            jdbc.update("UPDATE kullanici SET aktif = true WHERE id = ?", ayse);
        }
    }

    @Test
    void islemGecmisiOlmayanKullaniciTamamenSilinir() {
        kullaniciService.ekle("Silinecek", "sil@demo.com", "1234", MUSTERI_ROL_ID, BigDecimal.ZERO);
        int id = kullaniciId("sil@demo.com");

        assertThat(kullaniciService.sil(id, ADMIN_ID)).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM kullanici WHERE id = ?", Integer.class, id)).isZero();
    }

    // ---------- isyeri ----------

    @Test
    void isyeriEkleGuncelleSil() {
        isyeriService.ekle("Test Büfe", 1, 1);
        int id = jdbc.queryForObject("SELECT id FROM isyeri WHERE ad = 'Test Büfe'", Integer.class);

        isyeriService.guncelle(id, "Test Büfe 2", 4, 2);
        assertThat(isyeriService.bul(id)).get()
                .satisfies(y -> assertThat(y.ad()).isEqualTo("Test Büfe 2"))
                .satisfies(y -> assertThat(y.sehirAdi()).isEqualTo("İstanbul"));

        isyeriService.sil(id);
        assertThat(isyeriService.bul(id)).isEmpty();
    }

    @Test
    void isyeriArama_adKategoriSehirVeHarfDuyarsiz() {
        assertThat(isyeriService.ara("kızılay")).extracting(y -> y.ad()).containsExactly("Kızılay Market");
        assertThat(isyeriService.ara("MARKET")).extracting(y -> y.ad())
                .containsExactlyInAnyOrder("Kızılay Market", "Kadıköy Market");      // ad + kategori
        assertThat(isyeriService.ara("kuyumcu")).hasSize(2);                         // kategori
        assertThat(isyeriService.ara("izmir")).extracting(y -> y.sehirAdi())          // sehir, i → İ
                .isNotEmpty().allMatch("İzmir"::equals);
    }

    @Test
    void isyeriArama_bosSonucsuzVeTekTirnak() {
        int toplam = isyeriService.listele().size();
        assertThat(isyeriService.ara(null)).hasSize(toplam);
        assertThat(isyeriService.ara("   ")).hasSize(toplam);
        assertThat(isyeriService.ara("olmayan-isyeri-xyz")).isEmpty();
        assertThat(isyeriService.ara("'")).isEmpty();
        assertThat(isyeriService.ara("' OR '1'='1")).isEmpty();
    }

    @Test
    void islemiOlanIsyeriSilinemez_FK() {
        assertThatThrownBy(() -> isyeriService.sil(1)).isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- kural ----------

    @Test
    void kuralEkleGuncelleSil() {
        kuralService.ekle("GECE", "Test gece", 10, null);
        int id = jdbc.queryForObject("SELECT id FROM kural WHERE ad = 'Test gece'", Integer.class);

        kuralService.guncelle(id, "Test gece 2", 25, null, false);
        assertThat(kuralService.bul(id)).get()
                .satisfies(k -> assertThat(k.puan()).isEqualTo(25))
                .satisfies(k -> assertThat(k.aktif()).isFalse());

        assertThat(kuralService.sil(id)).isTrue();
        assertThat(kuralService.bul(id)).isEmpty();
    }

    @Test
    void alarmEsigiGuncellenir() {
        kuralService.alarmEsikGuncelle(new BigDecimal("75"));
        assertThat(kuralService.alarmEsikGetir()).isEqualByComparingTo("75");
    }

    // ---------- gecersiz girisler (v2.2) ----------
    // Her test tek bir hata uretir; hata transaction'i "aborted" yapsa da test sonunda ROLLBACK olur.

    @Test
    void yalnizBosluktanOlusanIsyeriAdiReddedilir() {
        assertThatThrownBy(() -> isyeriService.ekle("   ", 1, 1))
                .isInstanceOfSatisfying(DataAccessException.class, e ->
                        assertThat(VeriHatasiCozumleyici.anlasilirMesaj(e)).isEqualTo("Ad boş bırakılamaz."));
    }

    @Test
    void yalnizBuyukKucukHarfiFarkliEmailReddedilir() {
        // ayse@demo.com demo verisinde var; kullanici_email_uk lower(email) uzerinde benzersiz
        assertThatThrownBy(() -> kullaniciService.ekle("Kopya", "AYSE@demo.com", "1234", ANALIST_ROL_ID, null))
                .isInstanceOfSatisfying(DataAccessException.class, e ->
                        assertThat(VeriHatasiCozumleyici.anlasilirMesaj(e))
                                .isEqualTo("Bu değer zaten kullanılıyor, benzersiz olmalı."));
    }

    @Test
    void alarmEsigiSifirOlamaz() {
        assertThatThrownBy(() -> kuralService.alarmEsikGuncelle(BigDecimal.ZERO))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void esikGerekenKuralinEsigiBosBirakilamaz() {
        int hizId = jdbc.queryForObject("SELECT id FROM kural WHERE kod = 'HIZ'", Integer.class);
        assertThatThrownBy(() -> kuralService.guncelle(hizId, "Kısa sürede çok işlem", 30, null, true))
                .isInstanceOf(IsKuraliIhlaliException.class).hasMessageContaining("eşik");
    }

    @Test
    void olmayanIsyeriSilinmekIstenirseBulunamadiDer() {
        assertThatThrownBy(() -> isyeriService.sil(99999))
                .isInstanceOf(IsKuraliIhlaliException.class).hasMessage("İşyeri bulunamadı.");
    }

    @Test
    void musteriRoluSonradanDegistirilemez() {
        int ayse = kullaniciId("ayse@demo.com");
        assertThatThrownBy(() -> kullaniciService.guncelle(ayse, "Ayşe Yılmaz", "ayse@demo.com",
                ANALIST_ROL_ID, true, null, ADMIN_ID))
                .isInstanceOf(IsKuraliIhlaliException.class).hasMessageContaining("Müşteri rolü");
    }
}
