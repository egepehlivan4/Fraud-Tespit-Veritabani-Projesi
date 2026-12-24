package com.fraud.detector.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Rol yetkileri (SecurityConfig) ve HTTP uzerinden IDOR denemesi.
 * Kullanicilar demo veriden yuklenir (@WithUserDetails → AppUserDetailsService).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RolYetkiTest {

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @WithUserDetails("admin@demo.com")
    void isyeriArama_kelimeKutudaKalirVeSonucsuzMesaji() throws Exception {
        mvc.perform(get("/admin/isyeriler").param("ara", "yok'xyz"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"yok&#39;xyz\"")))
                .andExpect(content().string(containsString("Aramanızla eşleşen işyeri bulunamadı.")));
        mvc.perform(get("/admin/isyeriler").param("ara", "   "))
                .andExpect(content().string(containsString("Kızılay Market")));
    }

    @Test
    void girisYapmayanLogineYonlendirilir() throws Exception {
        mvc.perform(get("/musteri")).andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @WithUserDetails("ayse@demo.com")
    void musteri_adminVeAnalistSayfalarinaGiremez() throws Exception {
        mvc.perform(get("/musteri")).andExpect(status().isOk());
        mvc.perform(get("/admin/kullanicilar")).andExpect(status().isForbidden());
        mvc.perform(get("/analist/alarmlar")).andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails("analist@demo.com")
    void analist_adminVeMusteriSayfalarinaGiremez() throws Exception {
        mvc.perform(get("/analist/alarmlar")).andExpect(status().isOk());
        mvc.perform(get("/admin/islem-simulatoru")).andExpect(status().isForbidden());
        mvc.perform(get("/musteri")).andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails("admin@demo.com")
    void admin_analistEkranlarinaDaGirer() throws Exception {
        mvc.perform(get("/admin/kullanicilar")).andExpect(status().isOk());
        mvc.perform(get("/analist/alarmlar")).andExpect(status().isOk());
        mvc.perform(get("/analist/raporlar")).andExpect(status().isOk());
        mvc.perform(get("/musteri")).andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails("mehmet@demo.com")
    void musteri_baskasininAlarminiYanitlayamaz_IDOR() throws Exception {
        // Ayse'nin kartinda alarm olustur (imkansiz seyahat)
        jdbc.update("INSERT INTO islem(kart_id, isyeri_id, tutar, tarih) "
                + "VALUES (1, 1, 250, DATE_TRUNC('day', NOW()) + INTERVAL '14 hours')");
        jdbc.update("INSERT INTO islem(kart_id, isyeri_id, tutar, tarih) "
                + "VALUES (1, 7, 9000, DATE_TRUNC('day', NOW()) + INTERVAL '14 hours 10 minutes')");
        int alarmId = jdbc.queryForObject("SELECT max(id) FROM alarm", Integer.class);

        mvc.perform(post("/musteri/bekleyen-onay/" + alarmId + "/reddet").with(csrf()))
                .andExpect(flash().attribute("hata", "Bu alarm size ait değil veya zaten kapatılmış"));
        // sp_musteri_teyit RAISE EXCEPTION verdi → hicbir UPDATE uygulanmadi (Postgres
        // test transaction'ini iptal ettigi icin burada ek SELECT yapilamaz).
    }
}
