package com.fraud.detector.repository;

import com.fraud.detector.model.Kural;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class KuralRepository {

    private static final RowMapper<Kural> KURAL = (rs, n) -> new Kural(
            rs.getInt("id"), rs.getString("kod"), rs.getString("ad"),
            rs.getInt("puan"), rs.getBigDecimal("esik"), rs.getBoolean("aktif"));

    private final JdbcTemplate jdbcTemplate;

    public KuralRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Kural> listele() {
        return jdbcTemplate.query("SELECT * FROM kural ORDER BY kod, esik", KURAL);
    }

    public Optional<Kural> bul(int id) {
        return jdbcTemplate.query("SELECT * FROM kural WHERE id = ?", KURAL, id).stream().findFirst();
    }

    /** Yeni kural, trg_islem_risk tarafindan bir sonraki islemden itibaren kullanilir. */
    public void ekle(String kod, String ad, int puan, BigDecimal esik) {
        jdbcTemplate.update("INSERT INTO kural(kod, ad, puan, esik) VALUES (?, ?, ?, ?)",
                kod, ad, puan, esik);
    }

    /** kod kasten parametre degil — kuralin tipi olusturulduktan sonra degismez. @return guncellenen satir sayisi */
    public int guncelle(int id, String ad, int puan, BigDecimal esik, boolean aktif) {
        return jdbcTemplate.update("UPDATE kural SET ad = ?, puan = ?, esik = ?, aktif = ? WHERE id = ?",
                ad, puan, esik, aktif, id);
    }

    /** kural_ihlal kaydi varsa FK hatasi (DataIntegrityViolationException) verir. @return silinen satir sayisi */
    public int kalicaSil(int id) {
        return jdbcTemplate.update("DELETE FROM kural WHERE id = ?", id);
    }

    /** Mantiksal silme: kural kalir ama artik puan vermez. */
    public void pasifYap(int id) {
        jdbcTemplate.update("UPDATE kural SET aktif = false WHERE id = ?", id);
    }

    public BigDecimal alarmEsikGetir() {
        return jdbcTemplate.queryForObject(
                "SELECT deger FROM ayar WHERE anahtar = 'ALARM_ESIK'", BigDecimal.class);
    }

    public void alarmEsikGuncelle(BigDecimal deger) {
        jdbcTemplate.update("UPDATE ayar SET deger = ? WHERE anahtar = 'ALARM_ESIK'", deger);
    }

    public BigDecimal transferLimitGetir() {
        return jdbcTemplate.queryForObject(
                "SELECT deger FROM ayar WHERE anahtar = 'TRANSFER_LIMIT'", BigDecimal.class);
    }

    public void transferLimitGuncelle(BigDecimal deger) {
        jdbcTemplate.update("UPDATE ayar SET deger = ? WHERE anahtar = 'TRANSFER_LIMIT'", deger);
    }
}
