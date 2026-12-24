package com.fraud.detector.repository;

import com.fraud.detector.model.Isyeri;
import com.fraud.detector.model.Kategori;
import com.fraud.detector.model.Sehir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class IsyeriRepository {

    /** Isyeri + kategori ve sehir adlari; listeleme ve tek kayit sorgularinin ortak basi. */
    private static final String TEMEL_SORGU = """
            SELECT y.id, y.ad, y.kategori_id, k.ad AS kategori_adi, y.sehir_id, s.ad AS sehir_adi
            FROM isyeri y JOIN kategori k ON k.id = y.kategori_id JOIN sehir s ON s.id = y.sehir_id
            """;

    private static final RowMapper<Isyeri> ISYERI = (rs, n) -> new Isyeri(
            rs.getInt("id"), rs.getString("ad"),
            rs.getInt("kategori_id"), rs.getString("kategori_adi"),
            rs.getInt("sehir_id"), rs.getString("sehir_adi"));

    private final JdbcTemplate jdbcTemplate;

    public IsyeriRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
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

    public List<Isyeri> listele() {
        return jdbcTemplate.query(TEMEL_SORGU + " ORDER BY y.id", ISYERI);
    }

    // Isyeri adi, kategori adi ya da sehir adinda buyuk/kucuk harf duyarsiz (ILIKE) parca arar.
    // Kelime ? ile parametre olarak gider, SQL'e eklenmez: tek tirnak vb. SQL injection yapamaz.
    public List<Isyeri> ara(String kelime) {
        String desen = "%" + kelime + "%";
        return jdbcTemplate.query(TEMEL_SORGU + " WHERE y.ad ILIKE ? OR k.ad ILIKE ? OR s.ad ILIKE ? ORDER BY y.id",
                ISYERI, desen, desen, desen);
    }

    public Optional<Isyeri> bul(int id) {
        return jdbcTemplate.query(TEMEL_SORGU + " WHERE y.id = ?", ISYERI, id).stream().findFirst();
    }

    public void ekle(String ad, int kategoriId, int sehirId) {
        jdbcTemplate.update("INSERT INTO isyeri(ad, kategori_id, sehir_id) VALUES (?, ?, ?)",
                ad, kategoriId, sehirId);
    }

    /** @return guncellenen satir sayisi (0: boyle bir isyeri yok) */
    public int guncelle(int id, String ad, int kategoriId, int sehirId) {
        return jdbcTemplate.update("UPDATE isyeri SET ad = ?, kategori_id = ?, sehir_id = ? WHERE id = ?",
                ad, kategoriId, sehirId, id);
    }

    /** Islemi olan isyeri FK hatasi (23503) verir. @return silinen satir sayisi (0: yok) */
    public int sil(int id) {
        return jdbcTemplate.update("DELETE FROM isyeri WHERE id = ?", id);
    }
}
