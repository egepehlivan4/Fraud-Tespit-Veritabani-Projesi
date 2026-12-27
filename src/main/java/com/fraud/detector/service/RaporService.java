package com.fraud.detector.service;

import com.fraud.detector.model.AdSayi;
import com.fraud.detector.model.AlarmSayilari;
import com.fraud.detector.model.GunlukIslem;
import com.fraud.detector.model.SehirKategoriRaporSatiri;
import com.fraud.detector.model.SistemSayilari;
import com.fraud.detector.repository.RaporRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class RaporService {

    private final RaporRepository raporRepository;

    public RaporService(RaporRepository raporRepository) {
        this.raporRepository = raporRepository;
    }

    public List<SehirKategoriRaporSatiri> sehirKategoriRaporu(LocalDate bas, LocalDate bit) {
        return raporRepository.sehirKategori(bas, bit);
    }

    public AlarmSayilari alarmSayilari() {
        return raporRepository.alarmSayilari();
    }

    public List<GunlukIslem> sonOtuzGun() {
        return raporRepository.sonOtuzGun();
    }

    public List<AdSayi> kuralDagilimi() {
        return raporRepository.kuralDagilimi();
    }

    public SistemSayilari sistemSayilari() {
        return raporRepository.sistemSayilari();
    }

    public List<AdSayi> sehirDagilimi() {
        return raporRepository.sehirDagilimi();
    }
}
