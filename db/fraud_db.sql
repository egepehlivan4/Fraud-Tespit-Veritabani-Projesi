-- =====================================================================
--  FRAUD TESPİT SİSTEMİ — PostgreSQL şeması
--  BMT-311 Veri Tabanı Yönetim Sistemleri dönem projesi
--  Bölümler: 1) Tablolar  2) Yardımcı fonksiyonlar  3) Trigger'lar
--            4) Stored procedure'ler  5) Sorgu fonksiyonları  6) Örnek veri
-- =====================================================================

DROP SCHEMA IF EXISTS fraud CASCADE;
CREATE SCHEMA fraud;
SET search_path TO fraud;

-- =====================================================================
-- 1) TABLOLAR (BCNF, bkz. db/normalizasyon.sql)
-- =====================================================================

CREATE TABLE rol (
    id   SERIAL PRIMARY KEY,
    ad   VARCHAR(20) NOT NULL UNIQUE          -- MUSTERI, ANALIST, ADMIN
);

CREATE TABLE kullanici (
    id          SERIAL PRIMARY KEY,
    ad_soyad    VARCHAR(100) NOT NULL
                CONSTRAINT kullanici_ad_bos_olamaz CHECK (btrim(ad_soyad) <> ''),
    email       VARCHAR(120) NOT NULL,
    sifre_hash  VARCHAR(100) NOT NULL,
    rol_id      INT NOT NULL REFERENCES rol(id),
    aktif       BOOLEAN NOT NULL DEFAULT TRUE,
    olusturma   TIMESTAMP NOT NULL DEFAULT NOW()
);
-- E-posta büyük/küçük harf farkı gözetmeden benzersiz (AYSE@demo.com = ayse@demo.com).
-- Eski UNIQUE(email) kısıtının yerine geçer; girişteki lower() aramasını da hızlandırır.
CREATE UNIQUE INDEX kullanici_email_uk ON kullanici (lower(email));

CREATE TABLE sehir (
    id      SERIAL PRIMARY KEY,
    ad      VARCHAR(50) NOT NULL UNIQUE,
    enlem   NUMERIC(9,6) NOT NULL,
    boylam  NUMERIC(9,6) NOT NULL
);

CREATE TABLE kategori (
    id  SERIAL PRIMARY KEY,
    ad  VARCHAR(50) NOT NULL UNIQUE           -- Market, Elektronik, Kuyumcu...
);

-- ad benzersiz değil: iki şube aynı adı taşıyabilir, işyerini id tanımlar.
CREATE TABLE isyeri (
    id           SERIAL PRIMARY KEY,
    ad           VARCHAR(100) NOT NULL
                 CONSTRAINT isyeri_ad_bos_olamaz CHECK (btrim(ad) <> ''),
    kategori_id  INT NOT NULL REFERENCES kategori(id),
    sehir_id     INT NOT NULL REFERENCES sehir(id)
);

CREATE TABLE hesap (
    id            SERIAL PRIMARY KEY,
    kullanici_id  INT NOT NULL REFERENCES kullanici(id) ON DELETE CASCADE,
    iban          CHAR(26) NOT NULL UNIQUE,
    bakiye        NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (bakiye >= 0)
);

CREATE TABLE kart (
    id         SERIAL PRIMARY KEY,
    hesap_id   INT NOT NULL REFERENCES hesap(id) ON DELETE CASCADE,
    son4       CHAR(4) NOT NULL,
    durum      VARCHAR(10) NOT NULL DEFAULT 'AKTIF'
               CHECK (durum IN ('AKTIF','BLOKE')),
    olusturma  TIMESTAMP NOT NULL DEFAULT NOW()
);

-- islem.kart_id ON DELETE kuralı yok: işlem geçmişi olan kullanıcı silinemez
-- (FK hatası), uygulama onu pasif yapar.
CREATE TABLE islem (
    id           BIGSERIAL PRIMARY KEY,
    kart_id      INT NOT NULL REFERENCES kart(id),
    isyeri_id    INT NOT NULL REFERENCES isyeri(id),
    tutar        NUMERIC(12,2) NOT NULL CHECK (tutar > 0),
    tarih        TIMESTAMP NOT NULL DEFAULT NOW(),
    durum        VARCHAR(12) NOT NULL DEFAULT 'ONAYLANDI'
                 CHECK (durum IN ('ONAYLANDI','REDDEDILDI'))
);
CREATE INDEX ix_islem_kart_tarih ON islem(kart_id, tarih);

-- Kurallar: puan ve eşik admin panelinden değiştirilebilir.
-- kod, trigger'ın tanıdığı 5 kural tipinden biridir.
CREATE TABLE kural (
    id     SERIAL PRIMARY KEY,
    kod    VARCHAR(30) NOT NULL
           CHECK (kod IN ('GECE', 'YUKSEK_TUTAR', 'YENI_ISYERI', 'HIZ', 'IMKANSIZ_SEYAHAT')),
    ad     VARCHAR(100) NOT NULL
           CONSTRAINT kural_ad_bos_olamaz CHECK (btrim(ad) <> ''),
    puan   INT NOT NULL CHECK (puan BETWEEN 0 AND 100),
    esik   NUMERIC(10,2),                      -- kurala göre anlamı değişir
    aktif  BOOLEAN NOT NULL DEFAULT TRUE
);

-- Genel ayarlar: alarm eşiği ve tek transferin üst sınırı
CREATE TABLE ayar (
    anahtar  VARCHAR(30) PRIMARY KEY,
    deger    NUMERIC(10,2) NOT NULL CHECK (deger > 0)   -- 0 olursa her işlem alarm açar, transfer yapılamaz
);

-- Bir işlemde hangi kural kaç puan verdi (alarmın nedeni)
CREATE TABLE kural_ihlal (
    islem_id  BIGINT NOT NULL REFERENCES islem(id) ON DELETE CASCADE,
    kural_id  INT    NOT NULL REFERENCES kural(id),
    puan      INT    NOT NULL,
    aciklama  VARCHAR(200),
    PRIMARY KEY (islem_id, kural_id)
);

CREATE TABLE alarm (
    id             SERIAL PRIMARY KEY,
    islem_id       BIGINT NOT NULL UNIQUE REFERENCES islem(id) ON DELETE CASCADE,
    toplam_puan    INT NOT NULL,               -- bilinçli denormalizasyon: SUM(kural_ihlal.puan);
                                               -- alarm listesi puana göre sıralandığı için hazır tutulur
                                               -- (her satırda JOIN + SUM yapmamak için, normalizasyon.sql)
    durum          VARCHAR(10) NOT NULL DEFAULT 'BEKLIYOR'
                   CHECK (durum IN ('BEKLIYOR','FRAUD','TEMIZ')),
    musteri_teyit  BOOLEAN,                    -- NULL: müşteri cevap vermedi
    karar_veren_id INT REFERENCES kullanici(id),
    karar_tarihi   TIMESTAMP,
    olusturma      TIMESTAMP NOT NULL DEFAULT NOW()
);

-- Müşteriler arası para transferi (sp_para_gonder yazar). Kart işlemi değildir,
-- bu yüzden islem tablosuna girmez ve fraud kurallarıyla puanlanmaz.
-- CASCADE yok: transfer geçmişi olan kullanıcı silinemez, uygulama onu pasif yapar.
CREATE TABLE transfer (
    id                 SERIAL PRIMARY KEY,
    gonderen_hesap_id  INT NOT NULL REFERENCES hesap(id),
    alici_hesap_id     INT NOT NULL REFERENCES hesap(id),
    tutar              NUMERIC(12,2) NOT NULL CHECK (tutar > 0),
    aciklama           VARCHAR(100),
    tarih              TIMESTAMP NOT NULL DEFAULT NOW(),
    CHECK (gonderen_hesap_id <> alici_hesap_id)
);

-- =====================================================================
-- 2) YARDIMCI FONKSİYONLAR
-- =====================================================================

-- fn_mesafe_km: iki koordinat arası mesafe (km), Haversine formülü.
-- İMKANSIZ_SEYAHAT kuralı iki şehir arasındaki mesafeyi bununla bulur.
CREATE FUNCTION fn_mesafe_km(lat1 NUMERIC, lon1 NUMERIC, lat2 NUMERIC, lon2 NUMERIC)
RETURNS NUMERIC AS $$
DECLARE
    r CONSTANT NUMERIC := 6371;               -- dünya yarıçapı (km)
    dlat NUMERIC := radians(lat2 - lat1);
    dlon NUMERIC := radians(lon2 - lon1);
    a NUMERIC;
BEGIN
    a := sin(dlat/2)^2 + cos(radians(lat1)) * cos(radians(lat2)) * sin(dlon/2)^2;
    RETURN round((2 * r * asin(sqrt(a)))::NUMERIC, 1);
END;
$$ LANGUAGE plpgsql IMMUTABLE;

-- fn_rol_var_mi: kullanıcının rolü verilen rollerden biri mi?
-- sp_alarm_karar'ı yalnızca analist/admin çalıştırabilsin diye kullanılır.
CREATE FUNCTION fn_rol_var_mi(p_kullanici_id INT, p_roller VARCHAR[]) RETURNS BOOLEAN AS $$
    SELECT EXISTS (SELECT 1 FROM kullanici k JOIN rol r ON r.id = k.rol_id
                   WHERE k.id = p_kullanici_id AND r.ad = ANY(p_roller));
$$ LANGUAGE sql STABLE;

-- fn_hesap_engelli_mi: hesabın BLOKE kartı ya da cevap bekleyen alarmı var mı?
-- sp_para_gonder hem gönderen hem alıcı için sorar; kontrol tek yerde dursun diye ayrı.
CREATE FUNCTION fn_hesap_engelli_mi(p_hesap_id INT) RETURNS BOOLEAN AS $$
    SELECT EXISTS (SELECT 1 FROM kart
                   WHERE hesap_id = p_hesap_id AND durum = 'BLOKE')
        OR EXISTS (SELECT 1 FROM alarm a
                   JOIN islem i ON i.id = a.islem_id
                   JOIN kart  k ON k.id = i.kart_id
                   WHERE k.hesap_id = p_hesap_id AND a.durum = 'BEKLIYOR');
$$ LANGUAGE sql STABLE;

-- ---------------------------------------------------------------------
-- 2.1 FRAUD KURALLARI — her kural kendi küçük fonksiyonu.
--  Kural ihlal edildiyse analistin göreceği açıklamayı, edilmediyse
--  NULL döner. Puanı fn_islem_risk ekler.
-- ---------------------------------------------------------------------

-- GECE: işlem saati 00:00–05:59 arasında.
CREATE FUNCTION fn_kural_gece(p_islem islem) RETURNS VARCHAR AS $$
BEGIN
    IF EXTRACT(HOUR FROM p_islem.tarih) < 6 THEN
        RETURN 'Gece saatinde işlem (' || to_char(p_islem.tarih, 'HH24:MI') || ')';
    END IF;
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

-- YUKSEK_TUTAR: tutar, kartın son 90 gün ortalamasının p_esik katından büyük.
-- Ortalama anlamlı olsun diye en az 3 geçmiş işlem gerekir.
CREATE FUNCTION fn_kural_yuksek_tutar(p_islem islem, p_esik NUMERIC) RETURNS VARCHAR AS $$
DECLARE
    v_ort  NUMERIC;
    v_sayi INT;
BEGIN
    SELECT AVG(tutar), COUNT(*) INTO v_ort, v_sayi
    FROM islem
    WHERE kart_id = p_islem.kart_id AND id <> p_islem.id
      AND tarih BETWEEN p_islem.tarih - INTERVAL '90 days' AND p_islem.tarih;

    IF v_sayi >= 3 AND p_islem.tutar > v_ort * p_esik THEN
        RETURN 'Tutar ortalamanın ' || round(p_islem.tutar / v_ort, 1) || ' katı';
    END IF;
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

-- YENI_ISYERI: kart bu işyerinde ilk kez kullanılıyor.
CREATE FUNCTION fn_kural_yeni_isyeri(p_islem islem) RETURNS VARCHAR AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM islem
                   WHERE kart_id = p_islem.kart_id AND isyeri_id = p_islem.isyeri_id
                     AND id <> p_islem.id) THEN
        RETURN 'Kart bu işyerinde ilk kez kullanıldı';
    END IF;
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

-- HIZ: son 10 dakikada (bu işlem dahil) p_esik veya daha fazla işlem.
CREATE FUNCTION fn_kural_hiz(p_islem islem, p_esik NUMERIC) RETURNS VARCHAR AS $$
DECLARE
    v_sayi INT;
BEGIN
    SELECT COUNT(*) INTO v_sayi FROM islem
    WHERE kart_id = p_islem.kart_id
      AND tarih BETWEEN p_islem.tarih - INTERVAL '10 minutes' AND p_islem.tarih;

    IF v_sayi >= p_esik THEN
        RETURN '10 dakikada ' || v_sayi || ' işlem';
    END IF;
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

-- IMKANSIZ_SEYAHAT: kartın önceki işleminin şehrinden buraya gelmek için
-- gereken hız p_esik km/saat'ten fazla (50 km altı aynı şehir sayılır).
CREATE FUNCTION fn_kural_imkansiz_seyahat(p_islem islem, p_esik NUMERIC) RETURNS VARCHAR AS $$
DECLARE
    v_onceki RECORD;
    v_km     NUMERIC;
    v_saat   NUMERIC;
    v_hiz    NUMERIC;
BEGIN
    -- kartın bir önceki işlemi ve şehri
    SELECT i.tarih, s.ad, s.enlem, s.boylam INTO v_onceki
    FROM islem i
    JOIN isyeri y ON y.id = i.isyeri_id
    JOIN sehir  s ON s.id = y.sehir_id
    WHERE i.kart_id = p_islem.kart_id AND i.id <> p_islem.id AND i.tarih <= p_islem.tarih
    ORDER BY i.tarih DESC LIMIT 1;

    IF NOT FOUND THEN
        RETURN NULL;                              -- kartın ilk işlemi
    END IF;

    -- önceki şehir ile bu işlemin şehri arası mesafe
    SELECT fn_mesafe_km(v_onceki.enlem, v_onceki.boylam, s.enlem, s.boylam) INTO v_km
    FROM isyeri y JOIN sehir s ON s.id = y.sehir_id
    WHERE y.id = p_islem.isyeri_id;

    IF v_km <= 50 THEN
        RETURN NULL;
    END IF;

    v_saat := EXTRACT(EPOCH FROM (p_islem.tarih - v_onceki.tarih)) / 3600.0;
    v_hiz  := CASE WHEN v_saat = 0 THEN 99999 ELSE v_km / v_saat END;
    IF v_hiz > p_esik THEN
        RETURN v_onceki.ad || ' → ' || v_km || ' km, ' || round(v_saat * 60) || ' dk içinde';
    END IF;
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

-- fn_fraud_sonucu_uygula: işlem fraud çıktığında kartı BLOKE eder, işlemi
-- REDDEDILDI yapar, tutarı hesaba iade eder. sp_alarm_karar ve
-- sp_musteri_teyit aynı adımları uygular; kod tekrarı olmasın diye tek yerde.
-- Tekrar çağrılırsa hiçbir şey yapmaz: yalnız ONAYLANDI işlem reddedilip iade
-- edilir, böylece para hangi yoldan gelinirse gelinsin bir kez iade edilir.
CREATE FUNCTION fn_fraud_sonucu_uygula(p_islem_id BIGINT) RETURNS VOID AS $$
DECLARE
    v_islem islem%ROWTYPE;
BEGIN
    UPDATE islem SET durum = 'REDDEDILDI'
    WHERE id = p_islem_id AND durum = 'ONAYLANDI'
    RETURNING * INTO v_islem;
    IF NOT FOUND THEN
        RETURN;                                   -- zaten reddedilmiş (iade yapılmış)
    END IF;

    UPDATE kart  SET durum = 'BLOKE' WHERE id = v_islem.kart_id;
    UPDATE hesap SET bakiye = bakiye + v_islem.tutar
    WHERE id = (SELECT hesap_id FROM kart WHERE id = v_islem.kart_id);
END;
$$ LANGUAGE plpgsql;

-- =====================================================================
-- 3) TRIGGER'LAR
-- =====================================================================

-- 3.1 trg_islem_on_kontrol
--  Ne zaman: islem tablosuna her INSERT'ten ÖNCE.
--  Ne yapar: kart AKTIF değilse veya bakiye yetmiyorsa işlemi reddeder.
--  Neden:    geçersiz işlem hiç kaydedilmesin; hangi ekrandan gelirse gelsin bu kontrolden geçer.
CREATE FUNCTION fn_islem_on_kontrol() RETURNS trigger AS $$
DECLARE
    v_durum  VARCHAR;
    v_bakiye NUMERIC;
BEGIN
    SELECT k.durum, h.bakiye INTO v_durum, v_bakiye
    FROM kart k JOIN hesap h ON h.id = k.hesap_id
    WHERE k.id = NEW.kart_id;

    IF v_durum <> 'AKTIF' THEN
        RAISE EXCEPTION 'Kart % durumda, işlem reddedildi', v_durum;
    END IF;
    IF v_bakiye < NEW.tutar THEN
        RAISE EXCEPTION 'Yetersiz bakiye (% TL)', v_bakiye;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_islem_on_kontrol
BEFORE INSERT ON islem
FOR EACH ROW EXECUTE FUNCTION fn_islem_on_kontrol();

-- 3.2 trg_islem_risk
--  Ne zaman: islem tablosuna her INSERT'ten SONRA.
--  Ne yapar: bakiyeden düşer, aktif kuralları tek tek dener, ihlalleri
--            kural_ihlal'e yazar, toplam puan eşiği geçerse alarm açar.
--  Neden:    fraud kararı veritabanında, işlemle aynı transaction içinde verilir.
CREATE FUNCTION fn_islem_risk() RETURNS trigger AS $$
DECLARE
    r           kural%ROWTYPE;
    v_aciklama  VARCHAR;
    v_toplam    INT := 0;
    v_esik      NUMERIC;
BEGIN
    -- 1) bakiyeden düş
    UPDATE hesap SET bakiye = bakiye - NEW.tutar
    WHERE id = (SELECT hesap_id FROM kart WHERE id = NEW.kart_id);

    -- 2) her aktif kuralı dene; ihlal edilen kuralı ve puanını kaydet
    FOR r IN SELECT * FROM kural WHERE aktif LOOP
        v_aciklama := CASE r.kod
            WHEN 'GECE'             THEN fn_kural_gece(NEW)
            WHEN 'YUKSEK_TUTAR'     THEN fn_kural_yuksek_tutar(NEW, r.esik)
            WHEN 'YENI_ISYERI'      THEN fn_kural_yeni_isyeri(NEW)
            WHEN 'HIZ'              THEN fn_kural_hiz(NEW, r.esik)
            WHEN 'IMKANSIZ_SEYAHAT' THEN fn_kural_imkansiz_seyahat(NEW, r.esik)
        END;

        IF v_aciklama IS NOT NULL THEN
            INSERT INTO kural_ihlal VALUES (NEW.id, r.id, r.puan, v_aciklama);
            v_toplam := v_toplam + r.puan;
        END IF;
    END LOOP;

    -- 3) toplam puan alarm eşiğini geçtiyse alarm aç (müşteri onayı bekler)
    SELECT deger INTO v_esik FROM ayar WHERE anahtar = 'ALARM_ESIK';
    IF v_toplam >= v_esik THEN
        INSERT INTO alarm(islem_id, toplam_puan) VALUES (NEW.id, v_toplam);
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_islem_risk
AFTER INSERT ON islem
FOR EACH ROW EXECUTE FUNCTION fn_islem_risk();

-- 3.3 trg_alarm_kilit
--  Ne zaman: alarm tablosunda her UPDATE'ten ÖNCE.
--  Ne yapar: kapanmış (FRAUD/TEMIZ) bir alarm hiçbir şekilde güncellenemez
--            (aynı kararı tekrar vermek dahil).
--  Neden:    verilmiş karar, kararı veren ve tarihi sonradan sessizce değişmesin;
--            FRAUD tekrar uygulanıp para ikinci kez iade edilmesin.
CREATE FUNCTION fn_alarm_kilit() RETURNS trigger AS $$
BEGIN
    IF OLD.durum <> 'BEKLIYOR' THEN
        RAISE EXCEPTION 'Alarm % zaten % olarak kapatılmış', OLD.id, OLD.durum;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_alarm_kilit
BEFORE UPDATE ON alarm
FOR EACH ROW EXECUTE FUNCTION fn_alarm_kilit();

-- =====================================================================
-- 4) STORED PROCEDURE'LER
-- =====================================================================

-- 4.1 sp_alarm_karar
--  Ne zaman: Analist → Alarm detay ekranında FRAUD / TEMIZ butonu.
--  Ne yapar: alarmı kapatır; FRAUD ise kartı bloklar, işlemi reddeder, parayı iade eder.
--  Neden:    karar ve sonuçları tek transaction'da, yetki kontrolüyle birlikte uygulanır.
--            Yalnız BEKLIYOR alarma karar verilir: kapalı alarma tekrar FRAUD
--            verilip para ikinci kez iade edilemez.
CREATE PROCEDURE sp_alarm_karar(p_alarm_id INT, p_analist_id INT, p_karar VARCHAR)
LANGUAGE plpgsql AS $$
DECLARE
    v_durum VARCHAR;
BEGIN
    IF NOT fn_rol_var_mi(p_analist_id, ARRAY['ANALIST','ADMIN']) THEN
        RAISE EXCEPTION 'Bu işlem için analist yetkisi gerekli';
    END IF;
    IF p_karar NOT IN ('FRAUD','TEMIZ') THEN
        RAISE EXCEPTION 'Geçersiz karar: %', p_karar;
    END IF;

    -- FOR UPDATE: aynı anda iki karar gelirse ikincisi bekler ve kapalı alarmı görür
    SELECT durum INTO v_durum FROM alarm WHERE id = p_alarm_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Alarm % bulunamadı', p_alarm_id;
    END IF;
    IF v_durum <> 'BEKLIYOR' THEN
        RAISE EXCEPTION 'Alarm % için zaten karar verilmiş (%)', p_alarm_id, v_durum;
    END IF;

    UPDATE alarm
    SET durum = p_karar, karar_veren_id = p_analist_id, karar_tarihi = NOW()
    WHERE id = p_alarm_id;               -- trg_alarm_kilit: procedure dışı doğrudan UPDATE'e ve sp_musteri_teyit yarışına karşı güvence

    IF p_karar = 'FRAUD' THEN
        PERFORM fn_fraud_sonucu_uygula((SELECT islem_id FROM alarm WHERE id = p_alarm_id));
    END IF;
END;
$$;

-- 4.2 sp_musteri_teyit
--  Ne zaman: Müşteri → Onay Bekleyenler ekranında "Ben yaptım" / "Ben yapmadım".
--  Ne yapar: "ben yaptım" → alarm TEMIZ; "ben yapmadım" → alarm FRAUD,
--            kart bloke, işlem reddedilir, para iade edilir.
--  Neden:    müşteri sadece kendi hesabındaki ve hâlâ bekleyen alarmı yanıtlayabilir.
CREATE PROCEDURE sp_musteri_teyit(p_alarm_id INT, p_kullanici_id INT, p_onay BOOLEAN)
LANGUAGE plpgsql AS $$
DECLARE
    v_islem_id BIGINT;
BEGIN
    SELECT a.islem_id INTO v_islem_id
    FROM alarm a
    JOIN islem i ON i.id = a.islem_id
    JOIN kart  k ON k.id = i.kart_id
    JOIN hesap h ON h.id = k.hesap_id
    WHERE a.id = p_alarm_id AND h.kullanici_id = p_kullanici_id AND a.durum = 'BEKLIYOR';

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Bu alarm size ait değil veya zaten kapatılmış';
    END IF;

    IF p_onay THEN
        UPDATE alarm SET musteri_teyit = TRUE, durum = 'TEMIZ',
               karar_veren_id = p_kullanici_id, karar_tarihi = NOW()
        WHERE id = p_alarm_id;
    ELSE
        UPDATE alarm SET musteri_teyit = FALSE, durum = 'FRAUD',
               karar_veren_id = p_kullanici_id, karar_tarihi = NOW()
        WHERE id = p_alarm_id;
        PERFORM fn_fraud_sonucu_uygula(v_islem_id);
    END IF;
END;
$$;

-- 4.3 sp_para_gonder
--  Ne zaman: Müşteri → Para Gönder ekranında "Gönder" butonu.
--  Ne yapar: kontrolleri sırayla yapar, parayı bir hesaptan diğerine geçirir, transferi kaydeder.
--  Neden:    iki bakiye ve transfer kaydı tek transaction'da değişir; herhangi bir
--            adımda hata olursa hepsi geri alınır, para kaybolmaz ya da çoğalmaz.
CREATE PROCEDURE sp_para_gonder(p_kullanici_id INT, p_alici_iban VARCHAR, p_tutar NUMERIC, p_aciklama VARCHAR)
LANGUAGE plpgsql AS $$
DECLARE
    v_gonderen     INT;                           -- gönderenin hesap id'si
    v_alici        INT;                           -- alıcının hesap id'si
    v_alici_aktif  BOOLEAN;
    v_tutar        NUMERIC := round(p_tutar, 2);  -- kuruştan küçük kısım yuvarlanır
    v_limit        NUMERIC;
    v_bakiye       NUMERIC;
BEGIN
    -- 1) gönderenin ve alıcının hesabını bul (her müşterinin tek hesabı var)
    SELECT id INTO v_gonderen FROM hesap WHERE kullanici_id = p_kullanici_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Para gönderebileceğiniz bir hesabınız yok';
    END IF;

    SELECT h.id, u.aktif INTO v_alici, v_alici_aktif
    FROM hesap h JOIN kullanici u ON u.id = h.kullanici_id
    WHERE h.iban = p_alici_iban;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Bu IBAN ile kayıtlı hesap bulunamadı';
    END IF;
    IF v_alici = v_gonderen THEN
        RAISE EXCEPTION 'Kendi hesabınıza para gönderemezsiniz';
    END IF;

    -- 2) iki hesabı kilitle; hep küçük id önce kilitlenir ki aynı anda birbirine
    --    para gönderen iki kişi birbirini beklemesin (deadlock)
    PERFORM id FROM hesap WHERE id IN (v_gonderen, v_alici) ORDER BY id FOR UPDATE;

    -- 3) tutar geçerli mi, limiti aşıyor mu
    IF v_tutar IS NULL OR v_tutar <= 0 THEN
        RAISE EXCEPTION 'Tutar sıfırdan büyük olmalı';
    END IF;
    SELECT deger INTO v_limit FROM ayar WHERE anahtar = 'TRANSFER_LIMIT';
    IF v_tutar > v_limit THEN
        RAISE EXCEPTION 'Tek seferde en fazla % TL gönderebilirsiniz', v_limit;
    END IF;

    -- 4) gönderen engelli mi; kendi hesabı olduğu için nedeni açıkça söylenir
    IF fn_hesap_engelli_mi(v_gonderen) THEN
        IF EXISTS (SELECT 1 FROM kart WHERE hesap_id = v_gonderen AND durum = 'BLOKE') THEN
            RAISE EXCEPTION 'Kartınız bloke olduğu için para gönderemezsiniz';
        END IF;
        RAISE EXCEPTION 'Yanıt bekleyen bir güvenlik alarmınız olduğu için para gönderemezsiniz';
    END IF;

    -- 5) alıcı engelli ya da pasif mi; neden gizli kalır (başkasının durumu açıklanmaz)
    IF fn_hesap_engelli_mi(v_alici) OR NOT v_alici_aktif THEN
        RAISE EXCEPTION 'Bu hesaba şu an para gönderilemiyor';
    END IF;

    -- 6) bakiye yetiyor mu (kilitten sonra okunur, artık değişemez)
    SELECT bakiye INTO v_bakiye FROM hesap WHERE id = v_gonderen;
    IF v_bakiye < v_tutar THEN
        RAISE EXCEPTION 'Yetersiz bakiye (% TL)', v_bakiye;
    END IF;

    -- 7) gönderenden düş, alıcıya ekle, transferi kaydet
    UPDATE hesap SET bakiye = bakiye - v_tutar WHERE id = v_gonderen;
    UPDATE hesap SET bakiye = bakiye + v_tutar WHERE id = v_alici;
    INSERT INTO transfer(gonderen_hesap_id, alici_hesap_id, tutar, aciklama)
    VALUES (v_gonderen, v_alici, v_tutar, p_aciklama);
END;
$$;

-- =====================================================================
-- 5) SORGU FONKSİYONLARI (sonuç tablosu döndürdükleri için FUNCTION)
-- =====================================================================

-- 5.1 fn_alarm_aciklama
--  Ne zaman: Analist → Alarm detay ekranı.
--  Ne yapar: alarmın hangi kurallardan kaç puan aldığını listeler.
CREATE FUNCTION fn_alarm_aciklama(p_alarm_id INT)
RETURNS TABLE(kural VARCHAR, puan INT, aciklama VARCHAR) AS $$
    SELECT k.ad, ki.puan, ki.aciklama
    FROM alarm a
    JOIN kural_ihlal ki ON ki.islem_id = a.islem_id
    JOIN kural k        ON k.id = ki.kural_id
    WHERE a.id = p_alarm_id
    ORDER BY ki.puan DESC;
$$ LANGUAGE sql;

-- 5.2 fn_rapor_sehir_kategori
--  Ne zaman: Analist → Raporlar ekranı (tarih aralığı seçilir).
--  Ne yapar: şehir ve kategori bazında işlem, alarm, fraud sayısı ve alarm oranı.
CREATE FUNCTION fn_rapor_sehir_kategori(p_bas DATE, p_bit DATE)
RETURNS TABLE(sehir VARCHAR, kategori VARCHAR, islem_sayisi BIGINT,
              alarm_sayisi BIGINT, fraud_sayisi BIGINT, alarm_orani NUMERIC) AS $$
    SELECT s.ad, c.ad,
           COUNT(i.id),
           COUNT(a.id),
           COUNT(a.id) FILTER (WHERE a.durum = 'FRAUD'),
           round(100.0 * COUNT(a.id) / NULLIF(COUNT(i.id), 0), 2)
    FROM islem i
    JOIN isyeri   y ON y.id = i.isyeri_id
    JOIN sehir    s ON s.id = y.sehir_id
    JOIN kategori c ON c.id = y.kategori_id
    LEFT JOIN alarm a ON a.islem_id = i.id
    WHERE i.tarih::DATE BETWEEN p_bas AND p_bit
    GROUP BY s.ad, c.ad
    ORDER BY COUNT(a.id) DESC, s.ad;
$$ LANGUAGE sql;

-- =====================================================================
-- 6) ÖRNEK VERİ
-- =====================================================================

INSERT INTO rol(ad) VALUES ('MUSTERI'), ('ANALIST'), ('ADMIN');

-- {noop} öneki: Spring Security'de düz şifre (demo için). Gerçekte BCrypt kullanılır.
INSERT INTO kullanici(ad_soyad, email, sifre_hash, rol_id) VALUES
 ('Sistem Yöneticisi', 'admin@demo.com',   '{noop}1234', 3),
 ('Fraud Analisti',    'analist@demo.com', '{noop}1234', 2),
 ('Ayşe Yılmaz',       'ayse@demo.com',    '{noop}1234', 1),
 ('Mehmet Kaya',       'mehmet@demo.com',  '{noop}1234', 1),
 ('Zeynep Demir',      'zeynep@demo.com',  '{noop}1234', 1);

INSERT INTO sehir(ad, enlem, boylam) VALUES
 ('Ankara',   39.9334, 32.8597),
 ('İstanbul', 41.0082, 28.9784),
 ('İzmir',    38.4237, 27.1428),
 ('Antalya',  36.8969, 30.7133),
 ('Trabzon',  41.0027, 39.7168);

INSERT INTO kategori(ad) VALUES
 ('Market'), ('Elektronik'), ('Kuyumcu'), ('Restoran'), ('Akaryakıt'), ('Online');

INSERT INTO isyeri(ad, kategori_id, sehir_id) VALUES
 ('Kızılay Market',        1, 1),
 ('Ankara Teknoloji',      2, 1),
 ('Çankaya Döner',         4, 1),
 ('Eskişehir Yolu Petrol', 5, 1),
 ('Kadıköy Market',        1, 2),
 ('Kapalıçarşı Kuyumcu',   3, 2),
 ('Alsancak Elektronik',   2, 3),
 ('Konyaaltı Restoran',    4, 4),
 ('Trabzon Kuyumcu',       3, 5),
 ('Online Mağaza',         6, 2);

INSERT INTO hesap(kullanici_id, iban, bakiye) VALUES
 (3, 'TR000000000000000000000003', 50000),
 (4, 'TR000000000000000000000004', 30000),
 (5, 'TR000000000000000000000005', 20000);

INSERT INTO kart(hesap_id, son4) VALUES
 (1, '1111'), (2, '2222'), (3, '3333');

INSERT INTO kural(kod, ad, puan, esik) VALUES
 ('GECE',             'Gece saatinde işlem',         20, NULL),
 ('YUKSEK_TUTAR',     'Ortalamanın üzerinde tutar',  40, 5),     -- ortalamanın 5 katı
 ('YENI_ISYERI',      'İlk kez kullanılan işyeri',   15, NULL),
 ('HIZ',              'Kısa sürede çok işlem',       30, 3),     -- 10 dk'da 3 işlem
 ('IMKANSIZ_SEYAHAT', 'İmkânsız seyahat',            60, 900);   -- km/saat

INSERT INTO ayar VALUES ('ALARM_ESIK', 60), ('TRANSFER_LIMIT', 20000);

-- Geçmiş "normal" işlemler: son 90 gün, her kart için günde bir, hep gündüz,
-- müşterinin kendi şehrinde. Kurallar geçmişi bilsin (ortalama, bilinen
-- işyerleri) ama demo alarmsız başlasın diye risk trigger'ı kapalıyken yüklenir;
-- bakiye de bu yüzden değişmez.
ALTER TABLE islem DISABLE TRIGGER trg_islem_risk;

INSERT INTO islem(kart_id, isyeri_id, tutar, tarih)
SELECT
    k.id,
    CASE k.id WHEN 1 THEN (ARRAY[1,2,3,4])[1 + g % 4]    -- Ayşe: Ankara
              WHEN 2 THEN (ARRAY[5,6,10])[1 + g % 3]     -- Mehmet: İstanbul
              ELSE        (ARRAY[7,10])[1 + g % 2] END,  -- Zeynep: İzmir
    100 + (g * 37 + k.id * 53) % 400,                    -- 100–499 TL arası, sabit
    DATE_TRUNC('day', NOW()) - (g || ' days')::INTERVAL
        + ((9 + g % 10) || ' hours')::INTERVAL           -- 09:00–18:00
FROM kart k, generate_series(1, 90) g;

ALTER TABLE islem ENABLE TRIGGER trg_islem_risk;
