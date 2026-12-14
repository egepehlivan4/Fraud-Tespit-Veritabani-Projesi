package com.fraud.detector.repository;

import com.fraud.detector.model.Kullanici;
import com.fraud.detector.model.Rol;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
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

    private static final RowMapper<Kullanici> KULLANICI = (rs, n) -> new Kullanici(
            rs.getInt("id"), rs.getString("ad_soyad"), rs.getString("email"),
            rs.getString("sifre_hash"), rs.getInt("rol_id"), rs.getString("rol_adi"),
            rs.getBoolean("aktif"), rs.getTimestamp("olusturma").toLocalDateTime());

    private final JdbcTemplate jdbcTemplate;

    public KullaniciRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Rol> roller() {
        return jdbcTemplate.query("SELECT id, ad FROM rol ORDER BY id",
                (rs, n) -> new Rol(rs.getInt("id"), rs.getString("ad")));
    }

    /** rolFiltre/aktifFiltre null ise o kritere bakilmaz (hepsi gelir). */
    public List<Kullanici> listele(String rolFiltre, Boolean aktifFiltre) {
        String sql = TEMEL_SORGU
                + " WHERE (?::varchar IS NULL OR r.ad = ?) AND (?::boolean IS NULL OR k.aktif = ?)"
                + " ORDER BY k.id";
        return jdbcTemplate.query(sql, KULLANICI, rolFiltre, rolFiltre, aktifFiltre, aktifFiltre);
    }

    public Optional<Kullanici> bul(int id) {
        return jdbcTemplate.query(TEMEL_SORGU + " WHERE k.id = ?", KULLANICI, id).stream().findFirst();
    }

    /** Yeni kullanici ekler, id'sini doner. */
    public int ekle(String adSoyad, String email, String sifreHash, int rolId) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO kullanici(ad_soyad, email, sifre_hash, rol_id) VALUES (?, ?, ?, ?) RETURNING id",
                Integer.class, adSoyad, email, sifreHash, rolId);
    }

    /** Yeni MUSTERI icin hesap acar, hesap id'sini doner. IBAN kullanici id'sinden uretilir. */
    public int hesapAc(int kullaniciId, BigDecimal bakiye) {
        String iban = "TR" + String.format("%024d", kullaniciId);
        return jdbcTemplate.queryForObject(
                "INSERT INTO hesap(kullanici_id, iban, bakiye) VALUES (?, ?, ?) RETURNING id",
                Integer.class, kullaniciId, iban, bakiye);
    }

    /** Hesaba kart acar; son 4 hane hesap id'sinden uretilir (demo). */
    public void kartAc(int hesapId) {
        jdbcTemplate.update("INSERT INTO kart(hesap_id, son4) VALUES (?, ?)",
                hesapId, String.format("%04d", hesapId % 10000));
    }

    /** Yeni sifre bos (null) ise mevcut sifre korunur. */
    public void guncelle(int id, String adSoyad, String email, int rolId, boolean aktif,
                          String yeniSifreHashYadaNull) {
        jdbcTemplate.update("""
                UPDATE kullanici
                SET ad_soyad = ?, email = ?, rol_id = ?, aktif = ?,
                    sifre_hash = COALESCE(?, sifre_hash)
                WHERE id = ?
                """, adSoyad, email, rolId, aktif, yeniSifreHashYadaNull, id);
    }

    /** Islem gecmisi varsa (islem.kart_id FK) DataIntegrityViolationException firlatir. */
    public void kalicaSil(int id) {
        jdbcTemplate.update("DELETE FROM kullanici WHERE id = ?", id);
    }

    /** Mantiksal silme: kayit kalir, kullanici giris yapamaz. */
    public void pasifYap(int id) {
        jdbcTemplate.update("UPDATE kullanici SET aktif = false WHERE id = ?", id);
    }
}
