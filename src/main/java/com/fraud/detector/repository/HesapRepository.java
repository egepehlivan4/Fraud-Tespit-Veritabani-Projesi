package com.fraud.detector.repository;

import com.fraud.detector.model.HesapOzet;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public class HesapRepository {

    private final JdbcTemplate jdbcTemplate;

    public HesapRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Yeni musteri icin hesap acar, hesap id'sini doner. IBAN kullanici id'sinden uretilir (demo). */
    public int ekle(int kullaniciId, BigDecimal bakiye) {
        String iban = "TR" + String.format("%024d", kullaniciId);
        return jdbcTemplate.queryForObject(
                "INSERT INTO hesap(kullanici_id, iban, bakiye) VALUES (?, ?, ?) RETURNING id",
                Integer.class, kullaniciId, iban, bakiye);
    }

    /** Musterinin hesaplari ve bakiyeleri. */
    public List<HesapOzet> listeleKullanici(int kullaniciId) {
        return jdbcTemplate.query(
                "SELECT id, iban, bakiye FROM hesap WHERE kullanici_id = ? ORDER BY id",
                (rs, n) -> new HesapOzet(rs.getInt("id"), rs.getString("iban"), rs.getBigDecimal("bakiye")),
                kullaniciId);
    }
}
