package com.fraud.detector.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Bir ayin toplam harcamasi ve islem sayisi; ay = o ayin ilk gunu. */
public record AylikHarcama(LocalDate ay, BigDecimal toplam, int adet) {
}
