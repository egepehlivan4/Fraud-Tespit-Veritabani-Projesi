package com.fraud.detector.model;

import java.math.BigDecimal;

/** Analist ana sayfasindaki dort sayi; incelenenTutar = karari verilmis alarmlarin islem tutari. */
public record AlarmSayilari(int bekleyen, int toplam, int fraud, BigDecimal incelenenTutar) {
}
