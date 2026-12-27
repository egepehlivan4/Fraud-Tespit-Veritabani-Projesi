package com.fraud.detector.model;

/** Musterinin incelenen alarm disindaki alarmlari: toplam sayi ve FRAUD ile kapananlar. */
public record AlarmGecmisi(int alarmSayisi, int fraudSayisi) {
}
