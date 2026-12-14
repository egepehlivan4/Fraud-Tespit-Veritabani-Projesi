package com.fraud.detector.repository;

import com.fraud.detector.model.Kart;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class KartRepository {

    /** Kart + hesap IBAN'i + sahibi; kart listelerinin ortak basi. */
    private static final String TEMEL_SORGU = """
            SELECT k.id, k.hesap_id, h.iban, u.ad_soyad AS sahip, k.son4, k.durum, k.olusturma
            FROM kart k JOIN hesap h ON h.id = k.hesap_id JOIN kullanici u ON u.id = h.kullanici_id
            """;

    private static final RowMapper<Kart> KART = (rs, n) -> new Kart(
            rs.getInt("id"), rs.getInt("hesap_id"), rs.getString("iban"), rs.getString("sahip"),
            rs.getString("son4"), rs.getString("durum"), rs.getTimestamp("olusturma").toLocalDateTime());

    private final JdbcTemplate jdbcTemplate;

    public KartRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Musterinin kendi kartlari (ana sayfa, harcama formu, islem filtresi). */
    public List<Kart> listeleKullanici(int kullaniciId) {
        return jdbcTemplate.query(TEMEL_SORGU + " WHERE h.kullanici_id = ? ORDER BY k.id", KART, kullaniciId);
    }

    /** Tum kartlar (admin islem simulatoru). */
    public List<Kart> listele() {
        return jdbcTemplate.query(TEMEL_SORGU + " ORDER BY k.id", KART);
    }
}
