package com.fraud.detector.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Islem Simulatoru'nun iki hazir senaryosu (DEMO.md adim 2 ve 6).
 * Temiz demo veri bekler (scripts/demo-reset.sh); her test sonunda ROLLBACK.
 * Puanlar gece (00:00–05:59) GECE kuralinin +20'siyle artabilir; bu yuzden
 * yalnizca saatten bagimsiz kisimlar dogrulanir.
 */
@SpringBootTest
@Transactional
class AdminSimulatorServiceTest {

    @Autowired
    private AdminSimulatorService simulator;

    @Test
    void hizSenaryosu_hizKuraliPuanVerirAmaEsikAltindaKalir() {
        String mesaj = simulator.hizSenaryosu(2);          // Mehmet, bilinen isyeri
        assertThat(mesaj).contains("Kısa sürede çok işlem (+30)").contains("Alarm açılmadı.");
    }

    @Test
    void imkansizSeyahatSenaryosu_alarmAcar() {
        String mesaj = simulator.imkansizSeyahatSenaryosu(3);  // Zeynep: 10 dk once Ankara, simdi Izmir
        assertThat(mesaj).contains("İmkânsız seyahat (+60)").contains("Alarm açıldı.");
    }
}
