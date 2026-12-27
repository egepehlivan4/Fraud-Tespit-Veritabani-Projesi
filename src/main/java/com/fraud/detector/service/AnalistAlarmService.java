package com.fraud.detector.service;

import com.fraud.detector.model.AlarmAciklama;
import com.fraud.detector.model.AlarmDetay;
import com.fraud.detector.model.AlarmGecmisi;
import com.fraud.detector.model.AlarmOzet;
import com.fraud.detector.model.IslemOzet;
import com.fraud.detector.repository.AlarmRepository;
import com.fraud.detector.repository.IslemRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class AnalistAlarmService {

    private static final int BAGLAM_ISLEM_SAYISI = 10;
    private static final int ANA_SAYFA_ALARM_SAYISI = 5;

    private final AlarmRepository alarmRepository;
    private final IslemRepository islemRepository;

    public AnalistAlarmService(AlarmRepository alarmRepository, IslemRepository islemRepository) {
        this.alarmRepository = alarmRepository;
        this.islemRepository = islemRepository;
    }

    public List<AlarmOzet> listele(String durumFiltre) {
        return alarmRepository.listele(durumFiltre);
    }

    /** Ana sayfa: en yuksek puanli 5 bekleyen alarm (liste sorgusu zaten puana gore sirali gelir). */
    public List<AlarmOzet> enRiskliBekleyenler() {
        return alarmRepository.listele("BEKLIYOR").stream().limit(ANA_SAYFA_ALARM_SAYISI).toList();
    }

    public Optional<AlarmDetay> detay(int alarmId) {
        return alarmRepository.bul(alarmId);
    }

    public List<AlarmAciklama> aciklama(int alarmId) {
        return alarmRepository.aciklama(alarmId);
    }

    /** Baglam icin musterinin (tum kartlari dahil) son islemleri. */
    public List<IslemOzet> sonIslemler(int kullaniciId) {
        return islemRepository.gecmis(kullaniciId, null, null, null, BAGLAM_ISLEM_SAYISI, 0);
    }

    public AlarmGecmisi digerAlarmlar(AlarmDetay alarm) {
        return alarmRepository.digerAlarmlar(alarm.kullaniciId(), alarm.id());
    }

    public void karar(int alarmId, int analistId, String karar) {
        alarmRepository.karar(alarmId, analistId, karar);
    }
}
