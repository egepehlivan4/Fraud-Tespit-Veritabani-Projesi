package com.fraud.detector.service;

import com.fraud.detector.common.IsKuraliIhlaliException;
import com.fraud.detector.model.AlarmAciklama;
import com.fraud.detector.model.Isyeri;
import com.fraud.detector.model.Kart;
import com.fraud.detector.repository.IslemRepository;
import com.fraud.detector.repository.IsyeriRepository;
import com.fraud.detector.repository.KartRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Admin Islem Simulatoru: serbest form (kart, isyeri, tutar, bugun icin saat) ve
 * iki hazir senaryo (Hiz, Imkansiz seyahat). Islem yine normal INSERT'tir; kurallari
 * ve alarmi veritabanindaki trigger'lar calistirir.
 */
@Service
public class AdminSimulatorService {

    private static final int ANKARA_ISYERI_ID = 1;    // Kızılay Market
    private static final int IZMIR_ISYERI_ID = 7;     // Alsancak Elektronik

    private final IslemRepository islemRepository;
    private final KartRepository kartRepository;
    private final IsyeriRepository isyeriRepository;

    public AdminSimulatorService(IslemRepository islemRepository, KartRepository kartRepository,
                                  IsyeriRepository isyeriRepository) {
        this.islemRepository = islemRepository;
        this.kartRepository = kartRepository;
        this.isyeriRepository = isyeriRepository;
    }

    public List<Kart> kartSecenekleri() {
        return kartRepository.listele();
    }

    public List<Isyeri> isyeriSecenekleri() {
        return isyeriRepository.listele();
    }

    /** Saat bos ise su an; dolu ise bugunun o saati (gelecek saat kabul edilmez). */
    public String serbestIslem(int kartId, int isyeriId, BigDecimal tutar, LocalTime saat) {
        LocalDateTime zaman = LocalDateTime.now();
        if (saat != null) {
            zaman = LocalDate.now().atTime(saat);
            if (zaman.isAfter(LocalDateTime.now())) {
                throw new IsKuraliIhlaliException("Seçilen saat şu andan ileri olamaz.");
            }
        }
        long islemId = islemRepository.ekle(kartId, isyeriId, tutar, zaman);
        return sonucMesaji(islemId);
    }

    /** HIZ: ayni kart, ayni isyeri, 4 dakika icinde 3 islem; sonuncusu su an. */
    @Transactional
    public String hizSenaryosu(int kartId) {
        int isyeriId = islemRepository.sonIsyeri(kartId).orElse(ANKARA_ISYERI_ID);
        LocalDateTime simdi = LocalDateTime.now();
        islemRepository.ekle(kartId, isyeriId, new BigDecimal("50"), simdi.minusMinutes(4));
        islemRepository.ekle(kartId, isyeriId, new BigDecimal("60"), simdi.minusMinutes(2));
        long sonIslemId = islemRepository.ekle(kartId, isyeriId, new BigDecimal("70"), simdi);
        return sonucMesaji(sonIslemId);
    }

    /** IMKANSIZ_SEYAHAT: 10 dk once Ankara, simdi Izmir (~520 km). */
    @Transactional
    public String imkansizSeyahatSenaryosu(int kartId) {
        LocalDateTime simdi = LocalDateTime.now();
        islemRepository.ekle(kartId, ANKARA_ISYERI_ID, new BigDecimal("80"), simdi.minusMinutes(10));
        long sonIslemId = islemRepository.ekle(kartId, IZMIR_ISYERI_ID, new BigDecimal("90"), simdi);
        return sonucMesaji(sonIslemId);
    }

    /** Ekranda gosterilecek ozet: toplam puan, tetiklenen kurallar, alarm acildi mi. */
    private String sonucMesaji(long islemId) {
        List<AlarmAciklama> kurallar = islemRepository.kuralIhlalleri(islemId);
        int toplam = kurallar.stream().mapToInt(AlarmAciklama::puan).sum();

        StringBuilder mesaj = new StringBuilder("İşlem eklendi (id=" + islemId + "). Risk puanı: " + toplam + ".");
        if (!kurallar.isEmpty()) {
            mesaj.append(" Tetiklenen kurallar: ");
            for (int i = 0; i < kurallar.size(); i++) {
                if (i > 0) {
                    mesaj.append(", ");
                }
                mesaj.append(kurallar.get(i).kural()).append(" (+").append(kurallar.get(i).puan()).append(")");
            }
            mesaj.append(".");
        }
        mesaj.append(islemRepository.alarmVarMi(islemId) ? " Alarm açıldı." : " Alarm açılmadı.");
        return mesaj.toString();
    }
}
