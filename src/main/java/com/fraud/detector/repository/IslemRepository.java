package com.fraud.detector.repository;

import com.fraud.detector.model.AlarmAciklama;
import com.fraud.detector.model.AylikHarcama;
import com.fraud.detector.model.IslemOzet;
import com.fraud.detector.model.KategoriHarcama;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class IslemRepository {

    /** Musterinin islem gecmisi: kart ve tarih filtreleri bos (null) ise o kosula bakilmaz. */
    private static final String GECMIS_WHERE = """
            FROM islem i
            JOIN kart k ON k.id = i.kart_id
            JOIN hesap h ON h.id = k.hesap_id
            JOIN isyeri y ON y.id = i.isyeri_id
            JOIN kategori c ON c.id = y.kategori_id
            WHERE h.kullanici_id = ?
              AND (?::int IS NULL OR k.id = ?)
              AND (?::date IS NULL OR i.tarih::date >= ?)
              AND (?::date IS NULL OR i.tarih::date <= ?)
            """;

    private final JdbcTemplate jdbcTemplate;

    public IslemRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Guvenlik siniri: kart_id formda elle degistirilse bile gercek sahiplik burada dogrulanir. */
    public boolean kartKullaniciyaAitMi(int kartId, int kullaniciId) {
        Boolean sonuc = jdbcTemplate.queryForObject("""
                SELECT EXISTS(
                    SELECT 1 FROM kart k JOIN hesap h ON h.id = k.hesap_id
                    WHERE k.id = ? AND h.kullanici_id = ?
                )
                """, Boolean.class, kartId, kullaniciId);
        return Boolean.TRUE.equals(sonuc);
    }

    /**
     * Islemi ekler ve yeni id'yi doner. Kontrol (bloke kart, bakiye) ve risk
     * puanlama veritabanindaki trigger'larda yapilir; burada yalnizca INSERT var.
     * tarih null ise simdiki zaman (LOCALTIMESTAMP) kullanilir (musteri "Harcama Yap");
     * admin simulatoru bugunun bir saatini verir.
     */
    public long ekle(int kartId, int isyeriId, BigDecimal tutar, LocalDateTime tarih) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO islem(kart_id, isyeri_id, tutar, tarih)
                VALUES (?, ?, ?, COALESCE(?::timestamp, LOCALTIMESTAMP))
                RETURNING id
                """, Long.class,
                kartId, isyeriId, tutar, tarih == null ? null : Timestamp.valueOf(tarih));
    }

    /** Islem alarm esigini gecip alarm actirdi mi? */
    public boolean alarmVarMi(long islemId) {
        Boolean sonuc = jdbcTemplate.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM alarm WHERE islem_id = ?)", Boolean.class, islemId);
        return Boolean.TRUE.equals(sonuc);
    }

    /** Hangi kurallarin kac puan verdigini gosterir (alarm esigine ulasmasa bile). */
    public List<AlarmAciklama> kuralIhlalleri(long islemId) {
        return jdbcTemplate.query("""
                SELECT k.ad AS kural, ki.puan, ki.aciklama
                FROM kural_ihlal ki JOIN kural k ON k.id = ki.kural_id
                WHERE ki.islem_id = ? ORDER BY ki.puan DESC
                """,
                (rs, n) -> new AlarmAciklama(rs.getString("kural"), rs.getInt("puan"), rs.getString("aciklama")),
                islemId);
    }

    /** Kartin son kullandigi isyeri — hazir senaryo butonlari icin varsayilan secim. */
    public Optional<Integer> sonIsyeri(int kartId) {
        return jdbcTemplate.query(
                "SELECT isyeri_id FROM islem WHERE kart_id = ? ORDER BY tarih DESC LIMIT 1",
                (rs, n) -> rs.getInt("isyeri_id"), kartId).stream().findFirst();
    }

    /** Islemlerim ekrani: filtrelenmis gecmisin bir sayfasi (en yeni ustte). */
    public List<IslemOzet> gecmis(int kullaniciId, Integer kartId, LocalDate bas, LocalDate bit,
                                   int limit, int offset) {
        String sql = "SELECT i.id, i.tarih, y.ad AS isyeri_adi, c.ad AS kategori_adi, i.tutar, i.durum, k.son4 "
                + GECMIS_WHERE + " ORDER BY i.tarih DESC LIMIT ? OFFSET ?";
        return jdbcTemplate.query(sql,
                (rs, n) -> new IslemOzet(
                        rs.getLong("id"),
                        rs.getTimestamp("tarih").toLocalDateTime(),
                        rs.getString("isyeri_adi"),
                        rs.getString("kategori_adi"),
                        rs.getBigDecimal("tutar"),
                        rs.getString("durum"),
                        rs.getString("son4")),
                kullaniciId, kartId, kartId, bas, bas, bit, bit, limit, offset);
    }

    /** Ana sayfa cubuk grafigi ve "bu ay" kartlari: yalniz islem olan aylar gelir. */
    public List<AylikHarcama> aylikHarcama(int kullaniciId) {
        return jdbcTemplate.query("""
                -- Müşterinin onaylı işlemlerinin ay ay toplamı ve sayısı
                SELECT date_trunc('month', i.tarih)::date AS ay, SUM(i.tutar) AS toplam, COUNT(*) AS adet
                FROM islem i
                JOIN kart k ON k.id = i.kart_id
                JOIN hesap h ON h.id = k.hesap_id
                WHERE h.kullanici_id = ? AND i.durum = 'ONAYLANDI'
                GROUP BY ay
                ORDER BY ay
                """,
                (rs, n) -> new AylikHarcama(
                        rs.getDate("ay").toLocalDate(), rs.getBigDecimal("toplam"), rs.getInt("adet")),
                kullaniciId);
    }

    /** Ana sayfa halka grafigi: en cok harcanan kategori basta. */
    public List<KategoriHarcama> kategoriDagilimi(int kullaniciId) {
        return jdbcTemplate.query("""
                -- Müşterinin onaylı işlemlerinin kategoriye göre toplamı
                SELECT c.ad AS kategori, SUM(i.tutar) AS toplam
                FROM islem i
                JOIN kart k ON k.id = i.kart_id
                JOIN hesap h ON h.id = k.hesap_id
                JOIN isyeri y ON y.id = i.isyeri_id
                JOIN kategori c ON c.id = y.kategori_id
                WHERE h.kullanici_id = ? AND i.durum = 'ONAYLANDI'
                GROUP BY c.ad
                ORDER BY toplam DESC
                """,
                (rs, n) -> new KategoriHarcama(rs.getString("kategori"), rs.getBigDecimal("toplam")),
                kullaniciId);
    }

    /** Sayfalama icin filtreye uyan toplam islem sayisi. */
    public int gecmisSayisi(int kullaniciId, Integer kartId, LocalDate bas, LocalDate bit) {
        String sql = "SELECT count(*) " + GECMIS_WHERE;
        Integer sonuc = jdbcTemplate.queryForObject(sql, Integer.class,
                kullaniciId, kartId, kartId, bas, bas, bit, bit);
        return sonuc == null ? 0 : sonuc;
    }
}
