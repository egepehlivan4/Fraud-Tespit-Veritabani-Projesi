package com.fraud.detector.service;

import com.fraud.detector.model.Kural;
import com.fraud.detector.repository.KuralRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Service
public class KuralService {

    /** Trigger'in (fn_islem_risk) tanidigi 5 sabit tip — formda dropdown olarak sunulur. */
    private static final List<String> TIPLER =
            List.of("GECE", "YUKSEK_TUTAR", "YENI_ISYERI", "HIZ", "IMKANSIZ_SEYAHAT");

    private final KuralRepository kuralRepository;

    public KuralService(KuralRepository kuralRepository) {
        this.kuralRepository = kuralRepository;
    }

    public List<String> tipler() {
        return TIPLER;
    }

    public List<Kural> listele() {
        return kuralRepository.listele();
    }

    public Optional<Kural> bul(int id) {
        return kuralRepository.bul(id);
    }

    public void ekle(String kod, String ad, int puan, BigDecimal esik) {
        kuralRepository.ekle(kod, ad, puan, esik);
    }

    public void guncelle(int id, String ad, int puan, BigDecimal esik, boolean aktif) {
        kuralRepository.guncelle(id, ad, puan, esik, aktif);
    }

    /**
     * Once kalici silme denenir; kural_ihlal kaydi varsa FK hatasi gelir ve
     * kural pasif yapilir (KullaniciService.sil ile ayni mantik).
     *
     * @return true: tamamen silindi, false: FK nedeniyle pasife alindi
     */
    public boolean sil(int id) {
        try {
            kuralRepository.kalicaSil(id);
            return true;
        } catch (DataIntegrityViolationException e) {
            kuralRepository.pasifYap(id);
            return false;
        }
    }

    public BigDecimal alarmEsikGetir() {
        return kuralRepository.alarmEsikGetir();
    }

    public void alarmEsikGuncelle(BigDecimal deger) {
        kuralRepository.alarmEsikGuncelle(deger);
    }
}
