package com.fraud.detector.repository;

import com.fraud.detector.common.AktifKullaniciBildirici;
import com.fraud.detector.model.Kullanici;
import com.fraud.detector.model.KullaniciRowMapper;
import com.fraud.detector.model.Rol;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class KullaniciRepository {

    /** Kullanici + rol adi; listeleme ve tek kayit sorgularinin ortak basi. */
    private static final String TEMEL_SORGU = """
            SELECT k.id, k.ad_soyad, k.email, k.sifre_hash, k.rol_id, r.ad AS rol_adi,
                   k.aktif, k.olusturma
            FROM kullanici k JOIN rol r ON r.id = k.rol_id
            """;

    private final JdbcTemplate jdbcTemplate;
    private final AktifKullaniciBildirici aktifKullanici;

    public KullaniciRepository(JdbcTemplate jdbcTemplate, AktifKullaniciBildirici aktifKullanici) {
        this.jdbcTemplate = jdbcTemplate;
        this.aktifKullanici = aktifKullanici;
    }

    /** Form dropdown'u icin roller. */
    public List<Rol> roller() {
        return jdbcTemplate.query("SELECT id, ad FROM rol ORDER BY id",
                (rs, n) -> new Rol(rs.getInt("id"), rs.getString("ad")));
    }

    /** rolFiltre/aktifFiltre null ise o kritere bakilmaz (hepsi gelir). */
    public List<Kullanici> listele(String rolFiltre, Boolean aktifFiltre) {
        String sql = TEMEL_SORGU +
                " WHERE (?::varchar IS NULL OR r.ad = ?) AND (?::boolean IS NULL OR k.aktif = ?)" +
                " ORDER BY k.id";
        return jdbcTemplate.query(sql, new KullaniciRowMapper(),
                rolFiltre, rolFiltre, aktifFiltre, aktifFiltre);
    }

    /** Duzenleme ekrani icin tek kullanici. */
    public Optional<Kullanici> bul(int id) {
        return jdbcTemplate.query(TEMEL_SORGU + " WHERE k.id = ?", new KullaniciRowMapper(), id)
                .stream().findFirst();
    }

    /** Yeni kullanici ekler, id'sini doner (trg_denetim_kullanici log'a yazar). */
    @Transactional
    public int ekle(String adSoyad, String email, String sifreHash, int rolId, int aktifKullaniciId) {
        aktifKullanici.ayarla(aktifKullaniciId);
        return jdbcTemplate.queryForObject(
                "INSERT INTO kullanici(ad_soyad, email, sifre_hash, rol_id) VALUES (?, ?, ?, ?) RETURNING id",
                Integer.class, adSoyad, email, sifreHash, rolId);
    }

    /**
     * MUSTERI eklenince cagrilir. hesap INSERT edilince trg_hesap_profil_ac
     * kendisi bos bir harcama_profili satiri acar — burada tekrar yazilmaz.
     */
    @Transactional
    public void hesapAc(int kullaniciId, int aktifKullaniciId) {
        aktifKullanici.ayarla(aktifKullaniciId);
        String iban = "TR" + String.format("%024d", kullaniciId);
        jdbcTemplate.update(
                "INSERT INTO hesap(kullanici_id, iban, bakiye) VALUES (?, ?, 0)",
                kullaniciId, iban);
    }

    /** Kullaniciyi gunceller; yeni sifre bos (null) ise mevcut sifre korunur. */
    @Transactional
    public void guncelle(int id, String adSoyad, String email, int rolId, boolean aktif,
                          String yeniSifreHashYadaNull, int aktifKullaniciId) {
        aktifKullanici.ayarla(aktifKullaniciId);
        jdbcTemplate.update("""
                UPDATE kullanici
                SET ad_soyad = ?, email = ?, rol_id = ?, aktif = ?,
                    sifre_hash = COALESCE(?, sifre_hash)
                WHERE id = ?
                """, adSoyad, email, rolId, aktif, yeniSifreHashYadaNull, id);
    }

    /** FK ihlali varsa (iliskili islem/alarm kaydi) DataIntegrityViolationException firlatir. */
    @Transactional
    public void kalicaSil(int id, int aktifKullaniciId) {
        aktifKullanici.ayarla(aktifKullaniciId);
        jdbcTemplate.update("DELETE FROM kullanici WHERE id = ?", id);
    }

    /** Mantiksal silme: kayit kalir, kullanici giris yapamaz. */
    @Transactional
    public void pasifYap(int id, int aktifKullaniciId) {
        aktifKullanici.ayarla(aktifKullaniciId);
        jdbcTemplate.update("UPDATE kullanici SET aktif = false WHERE id = ?", id);
    }
}
