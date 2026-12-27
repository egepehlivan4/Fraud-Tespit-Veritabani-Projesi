package com.fraud.detector.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Bir gunun islem sayisi ve toplam tutari (islem olmayan gun 0). */
public record GunlukIslem(LocalDate gun, int adet, BigDecimal toplam) {
}
