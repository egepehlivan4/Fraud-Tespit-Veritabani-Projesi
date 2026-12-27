package com.fraud.detector.repository;

import com.fraud.detector.model.Transfer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public class TransferRepository {

    private final JdbcTemplate jdbcTemplate;

    public TransferRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** sp_para_gonder butun kontrolleri (tutar, limit, engel, bakiye) kendisi yapar. */
    public void gonder(int kullaniciId, String aliciIban, BigDecimal tutar, String aciklama) {
        jdbcTemplate.update("CALL sp_para_gonder(?, ?, ?, ?)", kullaniciId, aliciIban, tutar, aciklama);
    }

    /** Musterinin gelen ve giden transferleri, en yenisi ustte. */
    public List<Transfer> listele(int kullaniciId) {
        return jdbcTemplate.query("""
                -- benim: müşterinin hesabı, karsi: transferin diğer tarafındaki hesap
                SELECT t.tarih, t.gonderen_hesap_id = benim.id AS giden,
                       u.ad_soyad AS karsi_taraf, t.tutar, t.aciklama
                FROM transfer t
                JOIN hesap benim ON benim.id IN (t.gonderen_hesap_id, t.alici_hesap_id)
                JOIN hesap karsi ON karsi.id IN (t.gonderen_hesap_id, t.alici_hesap_id)
                                AND karsi.id <> benim.id
                JOIN kullanici u ON u.id = karsi.kullanici_id
                WHERE benim.kullanici_id = ?
                ORDER BY t.id DESC
                """,
                (rs, n) -> new Transfer(
                        rs.getTimestamp("tarih").toLocalDateTime(),
                        rs.getBoolean("giden"),
                        rs.getString("karsi_taraf"),
                        rs.getBigDecimal("tutar"),
                        rs.getString("aciklama")),
                kullaniciId);
    }
}
