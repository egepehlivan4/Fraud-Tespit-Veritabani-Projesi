package com.fraud.detector.model;

/** Admin kullanici listesi ve duzenleme formunda gosterilen bilgiler. */
public record Kullanici(
        Integer id,
        String adSoyad,
        String email,
        int rolId,
        String rolAdi,
        boolean aktif
) {
}
