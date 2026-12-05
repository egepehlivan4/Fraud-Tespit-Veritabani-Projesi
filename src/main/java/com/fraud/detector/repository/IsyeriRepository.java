package com.fraud.detector.repository;

import com.fraud.detector.common.AktifKullaniciBildirici;
import com.fraud.detector.model.Isyeri;
import com.fraud.detector.model.IsyeriRowMapper;
import com.fraud.detector.model.Kategori;
import com.fraud.detector.model.Sehir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class IsyeriRepository {

    /** Isyeri + kategori ve sehir adlari; listeleme ve tek kayit sorgularinin ortak basi. */
    private static final String TEMEL_SORGU = """
            SELECT y.id, y.ad, y.kategori_id, k.ad AS kategori_adi, y.sehir_id, s.ad AS sehir_adi
            FROM isyeri y JOIN kategori k ON k.id = y.kategori_id JOIN sehir s ON s.id = y.sehir_id
            """;

    private final JdbcTemplate jdbcTemplate;
    private final AktifKullaniciBildirici aktifKullanici;

    public IsyeriRepository(JdbcTemplate jdbcTemplate, AktifKullaniciBildirici aktifKullanici) {
        this.jdbcTemplate = jdbcTemplate;
        this.aktifKullanici = aktifKullanici;
    }

    /** Form dropdown'u icin kategoriler. */
    public List<Kategori> kategoriler() {
        return jdbcTemplate.query("SELECT id, ad FROM kategori ORDER BY ad",
                (rs, n) -> new Kategori(rs.getInt("id"), rs.getString("ad")));
    }

    /** Form dropdown'u icin sehirler. */
    public List<Sehir> sehirler() {
        return jdbcTemplate.query("SELECT id, ad FROM sehir ORDER BY ad",
                (rs, n) -> new Sehir(rs.getInt("id"), rs.getString("ad")));
    }

    /** Tum isyerleri. */
    public List<Isyeri> listele() {
        return jdbcTemplate.query(TEMEL_SORGU + " ORDER BY y.id", new IsyeriRowMapper());
    }

    /** Duzenleme ekrani icin tek isyeri. */
    public Optional<Isyeri> bul(int id) {
        return jdbcTemplate.query(TEMEL_SORGU + " WHERE y.id = ?", new IsyeriRowMapper(), id)
                .stream().findFirst();
    }

    /** Yeni isyeri ekler, id'sini doner. */
    @Transactional
    public int ekle(String ad, int kategoriId, int sehirId, int aktifKullaniciId) {
        aktifKullanici.ayarla(aktifKullaniciId);
        return jdbcTemplate.queryForObject(
                "INSERT INTO isyeri(ad, kategori_id, sehir_id) VALUES (?, ?, ?) RETURNING id",
                Integer.class, ad, kategoriId, sehirId);
    }

    /** Isyerinin adini, kategorisini ve sehrini gunceller. */
    @Transactional
    public void guncelle(int id, String ad, int kategoriId, int sehirId, int aktifKullaniciId) {
        aktifKullanici.ayarla(aktifKullaniciId);
        jdbcTemplate.update(
                "UPDATE isyeri SET ad = ?, kategori_id = ?, sehir_id = ? WHERE id = ?",
                ad, kategoriId, sehirId, id);
    }

    /** Islemi olan isyeri FK ihlali (23503) ile DataIntegrityViolationException firlatir. */
    @Transactional
    public void sil(int id, int aktifKullaniciId) {
        aktifKullanici.ayarla(aktifKullaniciId);
        jdbcTemplate.update("DELETE FROM isyeri WHERE id = ?", id);
    }
}
