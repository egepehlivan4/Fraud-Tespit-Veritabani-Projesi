package com.fraud.detector.repository;

import com.fraud.detector.model.AlarmAciklama;
import com.fraud.detector.model.AlarmDetay;
import com.fraud.detector.model.AlarmGecmisi;
import com.fraud.detector.model.AlarmOzet;
import com.fraud.detector.model.BekleyenOnay;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class AlarmRepository {

    /** Alarm + islem, kart, sahip ve isyeri bilgisi; analist liste ve detayinin ortak basi. */
    private static final String ANALIST_TEMEL_SORGU = """
            SELECT a.id, i.tarih, y.ad AS isyeri_adi, k.son4 AS kart_son4, u.ad_soyad AS sahip,
                   i.tutar, a.toplam_puan, a.durum, a.musteri_teyit, h.id AS hesap_id, u.id AS kullanici_id
            FROM alarm a
            JOIN islem i ON i.id = a.islem_id
            JOIN kart k ON k.id = i.kart_id
            JOIN hesap h ON h.id = k.hesap_id
            JOIN kullanici u ON u.id = h.kullanici_id
            JOIN isyeri y ON y.id = i.isyeri_id
            """;

    private static final RowMapper<AlarmOzet> ALARM_OZET = (rs, n) -> new AlarmOzet(
            rs.getInt("id"),
            rs.getTimestamp("tarih").toLocalDateTime(),
            rs.getString("isyeri_adi"),
            rs.getString("sahip"),
            rs.getBigDecimal("tutar"),
            rs.getInt("toplam_puan"),
            rs.getString("durum"),
            (Boolean) rs.getObject("musteri_teyit"));

    private final JdbcTemplate jdbcTemplate;

    public AlarmRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Bekleyenler ustte, aralarinda toplam puana gore azalan sirada; puan esitse yeni alarm once. */
    public List<AlarmOzet> listele(String durumFiltre) {
        String sql = ANALIST_TEMEL_SORGU
                + " WHERE (?::varchar IS NULL OR a.durum = ?)"
                + " ORDER BY (a.durum = 'BEKLIYOR') DESC, a.toplam_puan DESC, a.id DESC";
        return jdbcTemplate.query(sql, ALARM_OZET, durumFiltre, durumFiltre);
    }

    /** Analist ana sayfasi: en yuksek puanli bekleyen alarmlar. */
    public List<AlarmOzet> enRiskliBekleyenler(int limit) {
        return jdbcTemplate.query(ANALIST_TEMEL_SORGU
                + " WHERE a.durum = 'BEKLIYOR' ORDER BY a.toplam_puan DESC, a.id DESC LIMIT ?",
                ALARM_OZET, limit);
    }

    /** Alarm detay ekrani icin tek alarm. */
    public Optional<AlarmDetay> bul(int alarmId) {
        return jdbcTemplate.query(ANALIST_TEMEL_SORGU + " WHERE a.id = ?",
                (rs, n) -> new AlarmDetay(
                        rs.getInt("id"),
                        rs.getTimestamp("tarih").toLocalDateTime(),
                        rs.getString("isyeri_adi"),
                        rs.getString("kart_son4"),
                        rs.getString("sahip"),
                        rs.getBigDecimal("tutar"),
                        rs.getInt("toplam_puan"),
                        rs.getString("durum"),
                        (Boolean) rs.getObject("musteri_teyit"),
                        rs.getInt("hesap_id"),
                        rs.getInt("kullanici_id")),
                alarmId).stream().findFirst();
    }

    /** Alarmin kural kirilimi (fn_alarm_aciklama). */
    public List<AlarmAciklama> aciklama(int alarmId) {
        return jdbcTemplate.query("SELECT * FROM fn_alarm_aciklama(?)",
                (rs, n) -> new AlarmAciklama(
                        rs.getString("kural"), rs.getInt("puan"), rs.getString("aciklama")),
                alarmId);
    }

    /** Musterinin bu alarm disindaki tum alarmlari (eski ve yeni) ve kacinin FRAUD ciktigi. */
    public AlarmGecmisi digerAlarmlar(int kullaniciId, int alarmId) {
        return jdbcTemplate.queryForObject("""
                -- Müşterinin bu alarm dışındaki alarm sayısı ve bunlardan FRAUD olanlar
                SELECT COUNT(*) AS alarm_sayisi,
                       COUNT(*) FILTER (WHERE a.durum = 'FRAUD') AS fraud_sayisi
                FROM alarm a
                JOIN islem i ON i.id = a.islem_id
                JOIN kart k ON k.id = i.kart_id
                JOIN hesap h ON h.id = k.hesap_id
                WHERE h.kullanici_id = ? AND a.id <> ?
                """,
                (rs, n) -> new AlarmGecmisi(rs.getInt("alarm_sayisi"), rs.getInt("fraud_sayisi")),
                kullaniciId, alarmId);
    }

    /** sp_alarm_karar yetki (ANALIST/ADMIN) ve karar kontrolunu kendisi yapar. */
    public void karar(int alarmId, int analistId, String karar) {
        jdbcTemplate.update("CALL sp_alarm_karar(?, ?, ?)", alarmId, analistId, karar);
    }

    /** Musterinin kendi kartlarindaki, hala BEKLIYOR durumundaki alarmlar. */
    public List<BekleyenOnay> bekleyenler(int kullaniciId) {
        return jdbcTemplate.query("""
                SELECT a.id, i.tarih, y.ad AS isyeri_adi, i.tutar
                FROM alarm a
                JOIN islem i ON i.id = a.islem_id
                JOIN kart k ON k.id = i.kart_id
                JOIN hesap h ON h.id = k.hesap_id
                JOIN isyeri y ON y.id = i.isyeri_id
                WHERE h.kullanici_id = ? AND a.durum = 'BEKLIYOR'
                ORDER BY a.olusturma DESC
                """,
                (rs, n) -> new BekleyenOnay(
                        rs.getInt("id"),
                        rs.getTimestamp("tarih").toLocalDateTime(),
                        rs.getString("isyeri_adi"),
                        rs.getBigDecimal("tutar")),
                kullaniciId);
    }

    /** sp_musteri_teyit sahiplik (IDOR) ve BEKLIYOR kontrolunu kendisi yapar. */
    public void teyitEt(int alarmId, int kullaniciId, boolean onay) {
        jdbcTemplate.update("CALL sp_musteri_teyit(?, ?, ?)", alarmId, kullaniciId, onay);
    }
}
