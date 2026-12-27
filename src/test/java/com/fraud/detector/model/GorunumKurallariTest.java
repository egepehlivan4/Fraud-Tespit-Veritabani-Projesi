package com.fraud.detector.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Kayitlardaki kucuk gosterim kurallari (veritabani gerekmez). */
class GorunumKurallariTest {

    @ParameterizedTest
    @CsvSource({"59,Düşük", "60,Orta", "99,Orta", "100,Yüksek", "115,Yüksek"})
    void riskSeviyesi_sinirDegerleri(int puan, String beklenen) {
        AlarmDetay alarm = new AlarmDetay(1, LocalDateTime.now(), "Kızılay Market", "1111", "Ayşe",
                BigDecimal.TEN, puan, "BEKLIYOR", null, 1, 3);
        assertThat(alarm.riskSeviyesi()).isEqualTo(beklenen);
    }

    @ParameterizedTest
    @CsvSource({"0,0", "75,75", "100,100", "165,100"})
    void halkaDolulugu_yuzdeTasmaz(int puan, int beklenen) {
        AlarmDetay alarm = new AlarmDetay(1, LocalDateTime.now(), "Kızılay Market", "1111", "Ayşe",
                BigDecimal.TEN, puan, "BEKLIYOR", null, 1, 3);
        assertThat(alarm.halkaDolulugu()).isEqualTo(beklenen);
    }

    @Test
    void basHarfler_ilkIkiKelimeVeTurkceBuyukHarf() {
        assertThat(islem("Eskişehir Yolu Petrol").basHarfler()).isEqualTo("EY");
        assertThat(islem("  izmir  Şarküteri ").basHarfler()).isEqualTo("İŞ");
        assertThat(islem("Kafe").basHarfler()).isEqualTo("K");
    }

    private static IslemOzet islem(String isyeri) {
        return new IslemOzet(1, LocalDateTime.now(), isyeri, "Market", BigDecimal.TEN, "ONAYLANDI", "1111");
    }
}
