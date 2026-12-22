-- =====================================================================
--  DEMO SENARYOSU (psql) — fraud_db.sql çalıştırıldıktan sonra
--  Arayüzdeki akışın aynısı, doğrudan SQL ile. Sonunda ROLLBACK edilir,
--  demo verisi bozulmaz.   Çalıştırma: psql -d frauddb -f db/demo_test.sql
--  Ayşe'nin kartı (1) AKTIF olmalı: scripts/demo-reset.sh'tan sonra, arayüz
--  demosundan önce çalıştırın. Alarm id'leri sabit yazılmaz, \gset ile alınır.
-- =====================================================================
SET search_path TO fraud;
BEGIN;

-- 1) Ayşe (kart 1, Ankara) normal bir alışveriş yapıyor → alarm yok
INSERT INTO islem(kart_id, isyeri_id, tutar, tarih)
VALUES (1, 1, 250, DATE_TRUNC('day', NOW()) + INTERVAL '14 hours');

-- 2) 10 dk sonra İzmir'de 9000 TL → İMKÂNSIZ SEYAHAT + YÜKSEK TUTAR + YENİ İŞYERİ = 115
INSERT INTO islem(kart_id, isyeri_id, tutar, tarih)
VALUES (1, 7, 9000, DATE_TRUNC('day', NOW()) + INTERVAL '14 hours 10 minutes');
SELECT id AS alarm1 FROM alarm WHERE islem_id = currval('islem_id_seq') \gset
SELECT * FROM alarm WHERE id = :alarm1;

-- 3) Alarmın nedeni (analistin alarm detay ekranındaki tablo)
SELECT * FROM fn_alarm_aciklama(:alarm1);

-- 4) Müşteri "bu işlemi ben yapmadım" diyor → kart bloke, işlem reddedildi, para iade
CALL sp_musteri_teyit(:alarm1, 3, FALSE);
SELECT k.id, k.durum, h.bakiye FROM kart k JOIN hesap h ON h.id = k.hesap_id WHERE k.id = 1;

-- 5) Bloke kartla yeni işlem → trg_islem_on_kontrol reddeder
--    (DO ... EXCEPTION bloğu hatayı yakalar, transaction devam eder)
DO $$ BEGIN
  INSERT INTO islem(kart_id, isyeri_id, tutar) VALUES (1, 1, 50);
EXCEPTION WHEN OTHERS THEN RAISE NOTICE 'Beklenen hata: %', SQLERRM;
END $$;

-- 6) Kapanmış alarm (4. adımdaki, en son açılan) doğrudan UPDATE ile bile değiştirilemez → trg_alarm_kilit
DO $$ DECLARE v_alarm INT := (SELECT max(id) FROM alarm); BEGIN
  UPDATE alarm SET durum = 'TEMIZ' WHERE id = v_alarm;
EXCEPTION WHEN OTHERS THEN RAISE NOTICE 'Beklenen hata (trigger): %', SQLERRM;
END $$;

-- 6b) Aynı alarma procedure ile karar da verilemez → sp_alarm_karar BEKLIYOR kontrolü
DO $$ DECLARE v_alarm INT := (SELECT max(id) FROM alarm); BEGIN
  CALL sp_alarm_karar(v_alarm, 2, 'TEMIZ');
EXCEPTION WHEN OTHERS THEN RAISE NOTICE 'Beklenen hata (procedure): %', SQLERRM;
END $$;

-- 7) HIZ + GECE: Mehmet gece 3 dakikada 3 işlem, sonuncusu yüklü → 90 puan, alarm
INSERT INTO islem(kart_id, isyeri_id, tutar, tarih) VALUES
 (2, 5, 100,  DATE_TRUNC('day', NOW()) + INTERVAL '3 hours'),
 (2, 5, 120,  DATE_TRUNC('day', NOW()) + INTERVAL '3 hours 1 minute'),
 (2, 6, 2500, DATE_TRUNC('day', NOW()) + INTERVAL '3 hours 2 minutes');
SELECT id AS alarm2 FROM alarm WHERE islem_id = currval('islem_id_seq') \gset
SELECT id, islem_id, toplam_puan, durum FROM alarm WHERE id IN (:alarm1, :alarm2) ORDER BY id;
SELECT * FROM fn_alarm_aciklama(:alarm2);

-- 8) Analist FRAUD kararı verir (sp_alarm_karar)
CALL sp_alarm_karar(:alarm2, 2, 'FRAUD');
SELECT id, durum, karar_veren_id FROM alarm WHERE id IN (:alarm1, :alarm2) ORDER BY id;

-- 9) Rapor: şehir / kategori bazında alarm sayıları
SELECT * FROM fn_rapor_sehir_kategori(CURRENT_DATE - 90, CURRENT_DATE)
WHERE alarm_sayisi > 0;

ROLLBACK;
