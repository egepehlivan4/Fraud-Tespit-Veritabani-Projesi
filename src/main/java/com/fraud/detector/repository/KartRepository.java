package com.fraud.detector.repository;

import com.fraud.detector.model.Kart;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class KartRepository {

    /** Kart + sahibinin adi (kart → hesap → kullanici); kart listelerinin ortak basi. */
    private static final String TEMEL_SORGU = """
            SELECT k.id, u.ad_soyad AS sahip, k.son4, k.durum
            FROM kart k JOIN hesap h ON h.id = k.hesap_id JOIN kullanici u ON u.id = h.kullanici_id
            """;

    private static final RowMapper<Kart> KART = (rs, n) -> new Kart(
            rs.getInt("id"), rs.getString("sahip"), rs.getString("son4"), rs.getString("durum"));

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

    /** Yeni musterinin hesabina kart acar; son 4 hane hesap id'sinden uretilir (demo). */
    public void ekle(int hesapId) {
        jdbcTemplate.update("INSERT INTO kart(hesap_id, son4) VALUES (?, ?)",
                hesapId, String.format("%04d", hesapId % 10000));
    }
}
