package com.fraud.detector.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Para Gonder ekranindaki bir satir. giden = true: para benden cikti, false: bana geldi. */
public record Transfer(LocalDateTime tarih, boolean giden, String karsiTaraf, BigDecimal tutar, String aciklama) {
}
