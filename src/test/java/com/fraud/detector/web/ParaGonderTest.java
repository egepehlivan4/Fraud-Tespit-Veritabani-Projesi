package com.fraud.detector.web;

import com.fraud.detector.common.VeriHatasiCozumleyici;
import com.fraud.detector.service.KullaniciService;
import com.fraud.detector.service.KuralService;
import com.fraud.detector.service.TransferService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;

/**
 * Para Gonder: sp_para_gonder kontrolleri ve ekrani. Ayse (hesap 1, 50000 TL) gonderir,
 * Mehmet (hesap 2, 30000 TL) alir. Temiz demo veri bekler; her test ROLLBACK edilir.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ParaGonderTest {

    private static final int AYSE = 3;
    private static final String AYSE_IBAN = "TR000000000000000000000003";
    private static final String MEHMET_IBAN = "TR000000000000000000000004";
    private static final String NEDEN_GIZLI = "Bu hesaba şu an para gönderilemiyor";

    @Autowired private TransferService transferService;
    @Autowired private KuralService kuralService;
    @Autowired private KullaniciService kullaniciService;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mvc;

    // ---------- yardimcilar ----------

    /** Ayse ve Mehmet'in bakiyesi. */
    private List<BigDecimal> bakiyeler() {
        return jdbc.queryForList("SELECT bakiye FROM hesap WHERE id IN (1, 2) ORDER BY id", BigDecimal.class);
    }

    private void bakiyelerOlmali(String ayse, String mehmet) {
        assertThat(bakiyeler()).containsExactly(new BigDecimal(ayse), new BigDecimal(mehmet));
    }

    private int transferSayisi() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM transfer", Integer.class);
    }

    /** Ayse'nin denemesi bu mesajla reddedilmeli; iki bakiye de transfer tablosu da degismemeli. */
    private void reddedilmeli(String iban, String tutar, String mesaj) {
        List<BigDecimal> once = bakiyeler();
        // SAVEPOINT: hata transaction'i "aborted" yapar; geri alip bakiyeyi okuyabilmek icin
        jdbc.execute("SAVEPOINT deneme");
        assertThatThrownBy(() -> transferService.gonder(AYSE, iban,
                tutar == null ? null : new BigDecimal(tutar), "deneme"))
                .isInstanceOfSatisfying(DataAccessException.class, e ->
                        assertThat(VeriHatasiCozumleyici.anlasilirMesaj(e)).isEqualTo(mesaj));
        jdbc.execute("ROLLBACK TO SAVEPOINT deneme");
        assertThat(bakiyeler()).isEqualTo(once);
        assertThat(transferSayisi()).isZero();
    }

    /** Gece, ilk kez kullanilan kuyumcuda yuksek tutar → 75 puan, BEKLIYOR alarm. */
    private void alarmAc(int kartId) {
        jdbc.update("INSERT INTO islem(kart_id, isyeri_id, tutar, tarih) "
                + "VALUES (?, 9, 5000, DATE_TRUNC('day', NOW()) + INTERVAL '3 hours')", kartId);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM alarm WHERE durum = 'BEKLIYOR'", Integer.class))
                .isEqualTo(1);
    }

    // ---------- basarili transfer ----------

    @Test
    void basariliTransfer_ikiBakiyeDeDegisirVeKaydedilir() {
        transferService.gonder(AYSE, MEHMET_IBAN, new BigDecimal("1250.50"), "Kira");

        bakiyelerOlmali("48749.50", "31250.50");
        assertThat(jdbc.queryForMap("SELECT gonderen_hesap_id, alici_hesap_id, tutar, aciklama FROM transfer"))
                .containsEntry("gonderen_hesap_id", 1).containsEntry("alici_hesap_id", 2)
                .containsEntry("tutar", new BigDecimal("1250.50")).containsEntry("aciklama", "Kira");
    }

    // ---------- tutar, limit, bakiye ----------

    @Test
    void sifirEksiVeBosTutarReddedilir() {
        reddedilmeli(MEHMET_IBAN, "0", "Tutar sıfırdan büyük olmalı");
        reddedilmeli(MEHMET_IBAN, "-100", "Tutar sıfırdan büyük olmalı");
        reddedilmeli(MEHMET_IBAN, null, "Tutar sıfırdan büyük olmalı");
    }

    @Test
    void kurustanKucukTutar_paraUretmez() {
        reddedilmeli(MEHMET_IBAN, "0.004", "Tutar sıfırdan büyük olmalı");
        transferService.gonder(AYSE, MEHMET_IBAN, new BigDecimal("0.005"), null);
        bakiyelerOlmali("49999.99", "30000.01");
    }

    @Test
    void tamLimitGecer() {
        transferService.gonder(AYSE, MEHMET_IBAN, new BigDecimal("20000.00"), null);
        bakiyelerOlmali("30000.00", "50000.00");
    }

    @Test
    void limitinBirKurusUstuReddedilir() {
        reddedilmeli(MEHMET_IBAN, "20000.01", "Tek seferde en fazla 20000.00 TL gönderebilirsiniz");
    }

    @Test
    void yetersizBakiyeReddedilir() {
        jdbc.update("UPDATE hesap SET bakiye = 100 WHERE id = 1");
        reddedilmeli(MEHMET_IBAN, "100.01", "Yetersiz bakiye (100.00 TL)");
    }

    // ---------- alici hesap ----------

    @Test
    void kendineGonderemez() {
        reddedilmeli(AYSE_IBAN, "100", "Kendi hesabınıza para gönderemezsiniz");
    }

    @Test
    void olmayanIbanReddedilir() {
        reddedilmeli("TR999999999999999999999999", "100", "Bu IBAN ile kayıtlı hesap bulunamadı");
    }

    // ---------- engelli gonderen: neden acik, engelli alici: neden gizli ----------

    @Test
    void blokeKartliGonderen_nedeniGorur() {
        jdbc.update("UPDATE kart SET durum = 'BLOKE' WHERE id = 1");
        reddedilmeli(MEHMET_IBAN, "100", "Kartınız bloke olduğu için para gönderemezsiniz");
    }

    @Test
    void bekleyenAlarmliGonderen_nedeniGorur() {
        alarmAc(1);
        reddedilmeli(MEHMET_IBAN, "100", "Yanıt bekleyen bir güvenlik alarmınız olduğu için para gönderemezsiniz");
    }

    @Test
    void blokeKartliAlici_nedenGizli() {
        jdbc.update("UPDATE kart SET durum = 'BLOKE' WHERE id = 2");
        reddedilmeli(MEHMET_IBAN, "100", NEDEN_GIZLI);
    }

    @Test
    void bekleyenAlarmliAlici_nedenGizli() {
        alarmAc(2);
        reddedilmeli(MEHMET_IBAN, "100", NEDEN_GIZLI);
    }

    @Test
    void pasifAlici_nedenGizli() {
        jdbc.update("UPDATE kullanici SET aktif = FALSE WHERE id = 4");
        reddedilmeli(MEHMET_IBAN, "100", NEDEN_GIZLI);
    }

    // ---------- silme ve ayar ----------

    @Test
    void transferiOlanKullaniciSilinemez() {
        kullaniciService.ekle("Deniz Ak", "deniz@demo.com", "1234", 1, new BigDecimal("1000"));
        int deniz = jdbc.queryForObject("SELECT id FROM kullanici WHERE email = 'deniz@demo.com'", Integer.class);
        transferService.gonder(deniz, MEHMET_IBAN, new BigDecimal("10"), null);

        // KullaniciService.sil bu hatayi yakalayip kullaniciyi pasif yapar
        assertThatThrownBy(() -> jdbc.update("DELETE FROM kullanici WHERE id = ?", deniz))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void adminLimitiDegistirince_yeniLimitUygulanir() {
        kuralService.transferLimitGuncelle(new BigDecimal("500"));
        assertThat(kuralService.transferLimitGetir()).isEqualByComparingTo("500");
        reddedilmeli(MEHMET_IBAN, "500.01", "Tek seferde en fazla 500.00 TL gönderebilirsiniz");
    }

    // ---------- ekran ----------

    @Test
    @WithUserDetails("ayse@demo.com")
    void ekran_boslukluIbanKabul_gonderenOturumdan_listedeEksi() throws Exception {
        // kullaniciId=4 (Mehmet) formdan gonderilse de para Ayse'den cikar
        mvc.perform(post("/musteri/para-gonder").with(csrf())
                        .param("iban", "TR00 0000 0000 0000 0000 0000 05").param("tutar", "100")
                        .param("aciklama", "Yemek").param("kullaniciId", "4"))
                .andExpect(flash().attribute("bilgi", "Para gönderildi."));

        bakiyelerOlmali("49900.00", "30000.00");
        mvc.perform(get("/musteri/para-gonder"))
                .andExpect(content().string(containsString("Zeynep Demir")))
                .andExpect(content().string(containsString("Yemek")))
                .andExpect(content().string(containsString("<span class=\"tutar giden\">−100,00 ₺</span>")));
    }

    @Test
    @WithUserDetails("mehmet@demo.com")
    void ekran_gelenTransferArtiGorunur() throws Exception {
        transferService.gonder(AYSE, MEHMET_IBAN, new BigDecimal("100"), null);
        mvc.perform(get("/musteri/para-gonder"))
                .andExpect(content().string(containsString("Ayşe Yılmaz")))
                .andExpect(content().string(containsString("<span class=\"tutar gelen\">+100,00 ₺</span>")));
    }
}
