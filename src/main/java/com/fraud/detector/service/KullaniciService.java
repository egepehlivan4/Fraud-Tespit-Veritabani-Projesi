package com.fraud.detector.service;

import com.fraud.detector.common.IsKuraliIhlaliException;
import com.fraud.detector.model.Kullanici;
import com.fraud.detector.model.Rol;
import com.fraud.detector.repository.HesapRepository;
import com.fraud.detector.repository.KartRepository;
import com.fraud.detector.repository.KullaniciRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Service
public class KullaniciService {

    private final KullaniciRepository kullaniciRepository;
    private final HesapRepository hesapRepository;
    private final KartRepository kartRepository;
    private final PasswordEncoder passwordEncoder;

    public KullaniciService(KullaniciRepository kullaniciRepository, HesapRepository hesapRepository,
                            KartRepository kartRepository, PasswordEncoder passwordEncoder) {
        this.kullaniciRepository = kullaniciRepository;
        this.hesapRepository = hesapRepository;
        this.kartRepository = kartRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<Kullanici> listele(String rolFiltre, Boolean aktifFiltre) {
        return kullaniciRepository.listele(rolFiltre, aktifFiltre);
    }

    public List<Rol> roller() {
        return kullaniciRepository.roller();
    }

    public Optional<Kullanici> bul(int id) {
        return kullaniciRepository.bul(id);
    }

    /**
     * Kullaniciyi ekler; MUSTERI ise hesabini (verilen bakiyeyle) ve bir kartini da acar.
     * @Transactional: uc INSERT tek transaction — biri basarisiz olursa hepsi geri alinir.
     */
    @Transactional
    public void ekle(String adSoyad, String email, String sifreDuz, int rolId, BigDecimal baslangicBakiye) {
        Rol rol = roller().stream().filter(r -> r.id() == rolId).findFirst()
                .orElseThrow(() -> new IsKuraliIhlaliException("Geçersiz rol seçildi."));
        int yeniId = kullaniciRepository.ekle(adSoyad, email, passwordEncoder.encode(sifreDuz), rolId);

        if ("MUSTERI".equals(rol.ad())) {
            BigDecimal bakiye = baslangicBakiye == null ? BigDecimal.ZERO : baslangicBakiye;
            int hesapId = hesapRepository.ekle(yeniId, bakiye);
            kartRepository.ekle(hesapId);
        }
    }

    public void guncelle(int id, String adSoyad, String email, int rolId, boolean aktif,
                          String yeniSifreDuzYaDaBos, int aktifKullaniciId) {
        if (id == aktifKullaniciId && !aktif) {
            throw new IsKuraliIhlaliException("Kendi hesabınızı pasif yapamazsınız.");
        }
        String yeniSifreHash = (yeniSifreDuzYaDaBos == null || yeniSifreDuzYaDaBos.isBlank())
                ? null
                : passwordEncoder.encode(yeniSifreDuzYaDaBos);
        kullaniciRepository.guncelle(id, adSoyad, email, rolId, aktif, yeniSifreHash);
    }

    /**
     * Once kalici silme denenir. Kullanicinin islem gecmisi varsa FK hatasi gelir;
     * bu durumda kayit silinmez, pasif yapilir (giris yapamaz, gecmis korunur).
     *
     * @return true: tamamen silindi, false: FK nedeniyle pasife alindi
     */
    public boolean sil(int id, int aktifKullaniciId) {
        if (id == aktifKullaniciId) {
            throw new IsKuraliIhlaliException("Kendi hesabınızı silemezsiniz.");
        }
        try {
            kullaniciRepository.kalicaSil(id);
            return true;
        } catch (DataIntegrityViolationException e) {
            kullaniciRepository.pasifYap(id);
            return false;
        }
    }
}
