package com.fraud.detector.service;

import com.fraud.detector.common.IsKuraliIhlaliException;
import com.fraud.detector.model.Isyeri;
import com.fraud.detector.model.Kategori;
import com.fraud.detector.model.Sehir;
import com.fraud.detector.repository.IsyeriRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class IsyeriService {

    private final IsyeriRepository isyeriRepository;

    public IsyeriService(IsyeriRepository isyeriRepository) {
        this.isyeriRepository = isyeriRepository;
    }

    public List<Isyeri> listele() {
        return isyeriRepository.listele();
    }

    /** Bos ya da yalniz bosluk ise tum liste; degilse kirpilmis kelimeyle arama. */
    public List<Isyeri> ara(String kelime) {
        if (kelime == null || kelime.isBlank()) {
            return isyeriRepository.listele();
        }
        return isyeriRepository.ara(kelime.strip());
    }

    public List<Kategori> kategoriler() {
        return isyeriRepository.kategoriler();
    }

    public List<Sehir> sehirler() {
        return isyeriRepository.sehirler();
    }

    public Optional<Isyeri> bul(int id) {
        return isyeriRepository.bul(id);
    }

    public void ekle(String ad, int kategoriId, int sehirId) {
        isyeriRepository.ekle(ad, kategoriId, sehirId);
    }

    public void guncelle(int id, String ad, int kategoriId, int sehirId) {
        if (isyeriRepository.guncelle(id, ad, kategoriId, sehirId) == 0) {
            throw new IsKuraliIhlaliException("İşyeri bulunamadı.");
        }
    }

    public void sil(int id) {
        if (isyeriRepository.sil(id) == 0) {
            throw new IsKuraliIhlaliException("İşyeri bulunamadı.");
        }
    }
}
