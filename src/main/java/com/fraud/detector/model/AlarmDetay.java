package com.fraud.detector.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AlarmDetay(
        int id,
        LocalDateTime tarih,
        String isyeriAdi,
        String kartSon4,
        String sahip,
        BigDecimal tutar,
        int toplamPuan,
        String durum,
        Boolean musteriTeyit,
        int hesapId,
        int kullaniciId
) {

    /** Asistan kartindaki seviye (yalniz gosterim): 100+ Yuksek, 60-99 Orta; esik 60'in altina cekilirse Dusuk. */
    public String riskSeviyesi() {
        if (toplamPuan >= 100) {
            return "Yüksek";
        }
        return toplamPuan >= 60 ? "Orta" : "Düşük";
    }

    /** Dairesel gostergenin dolulugu (0-100): 100 puanda (Yuksek risk) halka tam dolar, ustu tasmaz. */
    public int halkaDolulugu() {
        return Math.min(toplamPuan, 100);
    }
}
