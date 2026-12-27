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
        Rol rol = rolBul(rolId);
        emailKontrol(email);
        if (sifreDuz == null || sifreDuz.isBlank()) {
            throw new IsKuraliIhlaliException("Şifre boş olamaz.");
        }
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
        Kullanici eski = bul(id).orElseThrow(() -> new IsKuraliIhlaliException("Kullanıcı bulunamadı."));
        // Hesap ve kart yalniz eklenirken acilir: musteri olmayan biri sonradan musteri
        // yapilirsa kartsiz kalir, musteri baska role gecerse karti sahipsiz kalir.
        boolean eskiMusteri = "MUSTERI".equals(eski.rolAdi());
        boolean yeniMusteri = "MUSTERI".equals(rolBul(rolId).ad());
        if (eskiMusteri != yeniMusteri) {
            throw new IsKuraliIhlaliException("Müşteri rolü sonradan değiştirilemez; yeni kullanıcı ekleyin.");
        }
        emailKontrol(email);
        String yeniSifreHash = (yeniSifreDuzYaDaBos == null || yeniSifreDuzYaDaBos.isBlank())
                ? null
                : passwordEncoder.encode(yeniSifreDuzYaDaBos);
        kullaniciRepository.guncelle(id, adSoyad, email, rolId, aktif, yeniSifreHash);
    }

    /**
     * Once kalici silme denenir. Kullanicinin islem ya da transfer gecmisi varsa FK hatasi gelir;
     * bu durumda kayit silinmez, pasif yapilir (giris yapamaz, gecmis korunur).
     *
     * @return true: tamamen silindi, false: FK nedeniyle pasife alindi
     */
    public boolean sil(int id, int aktifKullaniciId) {
        if (id == aktifKullaniciId) {
            throw new IsKuraliIhlaliException("Kendi hesabınızı silemezsiniz.");
        }
        try {
            if (kullaniciRepository.kalicaSil(id) == 0) {
                throw new IsKuraliIhlaliException("Kullanıcı bulunamadı.");
            }
            return true;
        } catch (DataIntegrityViolationException e) {
            kullaniciRepository.pasifYap(id);
            return false;
        }
    }

    private Rol rolBul(int rolId) {
        return roller().stream().filter(r -> r.id() == rolId).findFirst()
                .orElseThrow(() -> new IsKuraliIhlaliException("Geçersiz rol seçildi."));
    }

    /** Tarayicidaki type="email" kontrolunun sunucu tarafi karsiligi (basit bicim kontrolu). */
    private void emailKontrol(String email) {
        if (email == null || !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new IsKuraliIhlaliException("Geçerli bir e-posta adresi girin.");
        }
    }
}
