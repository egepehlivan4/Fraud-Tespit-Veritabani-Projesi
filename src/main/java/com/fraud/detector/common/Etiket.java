package com.fraud.detector.common;

import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Veritabanindaki kodlarin (rol, durum) ekranda gorunen Turkce karsiligi: BEKLIYOR → Bekliyor.
 * Yalniz gosterim icindir; veritabanina ve formlara hep kodun kendisi gider.
 * Sablonda ${@etiket.ad(alarm.durum())} seklinde kullanilir.
 */
@Component("etiket")
public class Etiket {

    private static final Map<String, String> ADLAR = Map.of(
            "MUSTERI", "Müşteri",
            "ANALIST", "Analist",
            "ADMIN", "Admin",
            "BEKLIYOR", "Bekliyor",
            "FRAUD", "Fraud",
            "TEMIZ", "Temiz",
            "AKTIF", "Aktif",
            "BLOKE", "Bloke");

    /** Listede olmayan kod oldugu gibi gosterilir. */
    public String ad(String kod) {
        return ADLAR.getOrDefault(kod, kod);
    }
}
