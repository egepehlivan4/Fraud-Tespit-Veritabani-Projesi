package com.fraud.detector.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

public record IslemOzet(
        long id,
        LocalDateTime tarih,
        String isyeriAdi,
        String kategoriAdi,
        BigDecimal tutar,
        String durum,
        String kartSon4
) {

    /** Islem satirindaki yuvarlak icin isyerinin ilk iki kelimesinin bas harfleri: "Kızılay Market" → "KM". */
    public String basHarfler() {
        return Arrays.stream(isyeriAdi.strip().split("\\s+"))
                .limit(2)
                .map(kelime -> kelime.substring(0, 1))
                .collect(Collectors.joining())
                .toUpperCase(Locale.of("tr"));
    }
}
