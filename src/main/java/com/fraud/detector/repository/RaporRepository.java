package com.fraud.detector.repository;

import com.fraud.detector.model.AdSayi;
import com.fraud.detector.model.AlarmSayilari;
import com.fraud.detector.model.GunlukIslem;
import com.fraud.detector.model.SehirKategoriRaporSatiri;
import com.fraud.detector.model.SistemSayilari;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public class RaporRepository {

    private final JdbcTemplate jdbcTemplate;

    public RaporRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Raporlar ekrani: tarih araligindaki islem/alarm/fraud sayilari, sehir ve kategoriye gore. */
    public List<SehirKategoriRaporSatiri> sehirKategori(LocalDate bas, LocalDate bit) {
        return jdbcTemplate.query("SELECT * FROM fn_rapor_sehir_kategori(?, ?)",
                (rs, n) -> new SehirKategoriRaporSatiri(
                        rs.getString("sehir"),
                        rs.getString("kategori"),
                        rs.getLong("islem_sayisi"),
                        rs.getLong("alarm_sayisi"),
                        rs.getLong("fraud_sayisi"),
                        rs.getBigDecimal("alarm_orani")),
                bas, bit);
    }

    /** Analist ana sayfasi: dort sayi karti. */
    public AlarmSayilari alarmSayilari() {
        return jdbcTemplate.queryForObject("""
                -- Bekleyen, toplam ve FRAUD alarm sayısı; kararı verilmiş alarmların işlem tutarı
                SELECT COUNT(*) FILTER (WHERE a.durum = 'BEKLIYOR') AS bekleyen,
                       COUNT(*) AS toplam,
                       COUNT(*) FILTER (WHERE a.durum = 'FRAUD') AS fraud,
                       COALESCE(SUM(i.tutar) FILTER (WHERE a.durum <> 'BEKLIYOR'), 0) AS incelenen_tutar
                FROM alarm a
                JOIN islem i ON i.id = a.islem_id
                """,
                (rs, n) -> new AlarmSayilari(
                        rs.getInt("bekleyen"), rs.getInt("toplam"), rs.getInt("fraud"),
                        rs.getBigDecimal("incelenen_tutar")));
    }

    /** Analist ana sayfasi: cizgi grafik. Islem olmayan gun de 0 olarak gelir. */
    public List<GunlukIslem> sonOtuzGun() {
        return jdbcTemplate.query("""
                -- Bugün dahil son 30 günün işlem sayısı ve tutarı (generate_series boş günleri de üretir)
                SELECT g::date AS gun, COUNT(i.id) AS adet, COALESCE(SUM(i.tutar), 0) AS toplam
                FROM generate_series(CURRENT_DATE - 29, CURRENT_DATE, INTERVAL '1 day') g
                LEFT JOIN islem i ON i.tarih::date = g::date
                GROUP BY g
                ORDER BY g
                """,
                (rs, n) -> new GunlukIslem(
                        rs.getDate("gun").toLocalDate(), rs.getInt("adet"), rs.getBigDecimal("toplam")));
    }

    /** Analist ana sayfasi: hangi kural kac kez puan verdi. */
    public List<AdSayi> kuralDagilimi() {
        return jdbcTemplate.query("""
                -- Kuralların tetiklenme sayısı, çoktan aza
                SELECT k.ad, COUNT(*) AS adet
                FROM kural_ihlal ki
                JOIN kural k ON k.id = ki.kural_id
                GROUP BY k.id, k.ad
                ORDER BY adet DESC, k.ad
                """,
                (rs, n) -> new AdSayi(rs.getString("ad"), rs.getInt("adet")));
    }

    /** Admin ana sayfasi: dort sayi karti. */
    public SistemSayilari sistemSayilari() {
        return jdbcTemplate.queryForObject("""
                -- Kullanıcı, işyeri, aktif kural ve bugünkü işlem sayısı
                SELECT (SELECT COUNT(*) FROM kullanici) AS kullanici,
                       (SELECT COUNT(*) FROM isyeri) AS isyeri,
                       (SELECT COUNT(*) FROM kural WHERE aktif) AS aktif_kural,
                       (SELECT COUNT(*) FROM islem WHERE tarih::date = CURRENT_DATE) AS bugunku_islem
                """,
                (rs, n) -> new SistemSayilari(
                        rs.getInt("kullanici"), rs.getInt("isyeri"),
                        rs.getInt("aktif_kural"), rs.getInt("bugunku_islem")));
    }

    /** Admin ana sayfasi: sehirlere gore islem grafigi. */
    public List<AdSayi> sehirDagilimi() {
        return jdbcTemplate.query("""
                -- İşyerinin şehrine göre işlem sayısı, çoktan aza
                SELECT s.ad, COUNT(*) AS adet
                FROM islem i
                JOIN isyeri y ON y.id = i.isyeri_id
                JOIN sehir s ON s.id = y.sehir_id
                GROUP BY s.ad
                ORDER BY adet DESC, s.ad
                """,
                (rs, n) -> new AdSayi(rs.getString("ad"), rs.getInt("adet")));
    }
}
