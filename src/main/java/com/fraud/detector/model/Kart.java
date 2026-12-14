package com.fraud.detector.model;

/** Kart listelerinde gosterilen bilgiler: sahibi, son 4 hane, durum. */
public record Kart(
        int id,
        String sahip,
        String son4,
        String durum
) {
}
