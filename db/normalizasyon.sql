-- =====================================================================
--  FRAUD TESPİT SİSTEMİ — NORMALİZASYON ADIMLARI (1NF → 2NF → 3NF → BCNF → 4NF)
--  BMT-311 dönem projesi
--
--  Bu dosya fraud_db.sql'deki tabloların hangi normalizasyon adımlarıyla
--  elde edildiğini gösterir. Kendi şemasında ("normalizasyon") çalışır,
--  asıl "fraud" şemasına dokunmaz. Tekrar tekrar çalıştırılabilir.
--
--  Başlangıç noktası: analistin gördüğü "alarm raporu"nun tek bir düz
--  tabloda tutulduğu varsayımı. Veriler demo_test.sql senaryosundan alındı.
--
--  Her adımda:  *_eski  = normalize edilmemiş hal
--               diğerleri = o adım sonunda elde edilen tablolar
-- =====================================================================

DROP SCHEMA IF EXISTS normalizasyon CASCADE;
CREATE SCHEMA normalizasyon;
SET search_path TO normalizasyon;


-- =====================================================================
-- 0) BAŞLANGIÇ — normalize edilmemiş tek tablo
--    Sorun: tetiklenen_kurallar hücresinde birden fazla değer var,
--    müşteri / işyeri / şehir bilgileri her işlemde tekrar ediyor.
-- =====================================================================
CREATE TABLE alarm_raporu_eski (
    islem_id             INT PRIMARY KEY,
    tarih                TIMESTAMP,
    tutar                NUMERIC(12,2),
    musteri_ad_soyad     VARCHAR(100),
    musteri_email        VARCHAR(120),
    musteri_rol          VARCHAR(20),
    iban                 CHAR(26),
    kart_no              CHAR(16),         -- kartı tanımlayan benzersiz numara
    kart_son4            CHAR(4),
    isyeri               VARCHAR(100),
    kategori             VARCHAR(50),
    sehir                VARCHAR(50),
    enlem                NUMERIC(9,6),
    boylam               NUMERIC(9,6),
    tetiklenen_kurallar  TEXT,             -- çok değerli alan (1NF ihlali)
    toplam_puan          INT
);

INSERT INTO alarm_raporu_eski VALUES
 (1, '2026-11-30 14:00', 250,  'Ayşe Yılmaz', 'ayse@demo.com',   'MUSTERI', 'TR000000000000000000000003', '4000000000001111', '1111',
     'Kızılay Market',      'Market',     'Ankara',   39.9334, 32.8597, NULL, 0),
 (2, '2026-11-30 14:10', 9000, 'Ayşe Yılmaz', 'ayse@demo.com',   'MUSTERI', 'TR000000000000000000000003', '4000000000001111', '1111',
     'Alsancak Elektronik', 'Elektronik', 'İzmir',    38.4237, 27.1428,
     'IMKANSIZ_SEYAHAT:60, YENI_ISYERI:15, YUKSEK_TUTAR:40', 115),
 (3, '2026-11-30 03:00', 100,  'Mehmet Kaya', 'mehmet@demo.com', 'MUSTERI', 'TR000000000000000000000004', '4000000000002222', '2222',
     'Kadıköy Market',      'Market',     'İstanbul', 41.0082, 28.9784, 'GECE:20', 20),
 (4, '2026-11-30 03:01', 120,  'Mehmet Kaya', 'mehmet@demo.com', 'MUSTERI', 'TR000000000000000000000004', '4000000000002222', '2222',
     'Kadıköy Market',      'Market',     'İstanbul', 41.0082, 28.9784, 'GECE:20', 20),
 (5, '2026-11-30 03:02', 2500, 'Mehmet Kaya', 'mehmet@demo.com', 'MUSTERI', 'TR000000000000000000000004', '4000000000002222', '2222',
     'Kapalıçarşı Kuyumcu', 'Kuyumcu',    'İstanbul', 41.0082, 28.9784,
     'GECE:20, HIZ:30, YUKSEK_TUTAR:40', 90);


-- =====================================================================
-- 1) 1NF — çok değerli alanı ayır
--    tetiklenen_kurallar hücresi atomik değil. Her (işlem, kural) çifti
--    ayrı satıra taşınır. Kural açıklaması da artık satır başına tutulur.
-- =====================================================================
CREATE TABLE islem_1nf (
    islem_id          INT PRIMARY KEY,
    tarih             TIMESTAMP,
    tutar             NUMERIC(12,2),
    musteri_ad_soyad  VARCHAR(100),
    musteri_email     VARCHAR(120),
    musteri_rol       VARCHAR(20),
    iban              CHAR(26),
    kart_no           CHAR(16),
    kart_son4         CHAR(4),
    isyeri            VARCHAR(100),
    kategori          VARCHAR(50),
    sehir             VARCHAR(50),
    enlem             NUMERIC(9,6),
    boylam            NUMERIC(9,6),
    toplam_puan       INT
);

INSERT INTO islem_1nf
SELECT islem_id, tarih, tutar, musteri_ad_soyad, musteri_email, musteri_rol, iban,
       kart_no, kart_son4, isyeri, kategori, sehir, enlem, boylam, toplam_puan
FROM alarm_raporu_eski;

CREATE TABLE islem_kural_1nf (
    islem_id   INT REFERENCES islem_1nf(islem_id),
    kural_kod  VARCHAR(30),
    kural_adi  VARCHAR(100),
    puan       INT,
    aciklama   VARCHAR(200),
    PRIMARY KEY (islem_id, kural_kod)
);

INSERT INTO islem_kural_1nf VALUES
 (2, 'IMKANSIZ_SEYAHAT', 'İmkânsız seyahat',           60, 'Ankara → 520.5 km, 10 dk içinde'),
 (2, 'YENI_ISYERI',      'İlk kez kullanılan işyeri',  15, 'Kart bu işyerinde ilk kez kullanıldı'),
 (2, 'YUKSEK_TUTAR',     'Ortalamanın üzerinde tutar', 40, 'Tutar ortalamanın 23.9 katı'),
 (3, 'GECE',             'Gece saatinde işlem',        20, 'Gece saatinde işlem (03:00)'),
 (4, 'GECE',             'Gece saatinde işlem',        20, 'Gece saatinde işlem (03:01)'),
 (5, 'GECE',             'Gece saatinde işlem',        20, 'Gece saatinde işlem (03:02)'),
 (5, 'HIZ',              'Kısa sürede çok işlem',      30, '10 dakikada 3 işlem'),
 (5, 'YUKSEK_TUTAR',     'Ortalamanın üzerinde tutar', 40, 'Tutar ortalamanın 6.9 katı');


-- =====================================================================
-- 2) 2NF — kısmi bağımlılığı kaldır
--    islem_1nf'in anahtarı tek sütunlu (islem_id) olduğu için kısmi
--    bağımlılık oluşamaz: tablo zaten 2NF'tedir. Kısmi bağımlılık
--    yalnızca bileşik anahtarlı islem_kural_1nf'te var.
--    islem_kural_1nf'in anahtarı (islem_id, kural_kod) bileşik.
--    kural_adi yalnızca kural_kod'a bağlı (anahtarın bir parçasına) →
--    kural bilgileri "kural" tablosuna, ihlaller "kural_ihlal" tablosuna.
--    puan ihlal satırında kalır: admin kuralın puanını sonradan
--    değiştirebildiği için o işlemde verilen puan ayrıca saklanmalı.
-- =====================================================================
CREATE TABLE kural (
    id     SERIAL PRIMARY KEY,
    kod    VARCHAR(30) NOT NULL,
    ad     VARCHAR(100) NOT NULL,
    puan   INT NOT NULL,              -- kuralın şu anki puanı
    esik   NUMERIC(10,2),
    aktif  BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT INTO kural(kod, ad, puan, esik) VALUES
 ('GECE',             'Gece saatinde işlem',        20, NULL),
 ('YUKSEK_TUTAR',     'Ortalamanın üzerinde tutar', 40, 5),
 ('YENI_ISYERI',      'İlk kez kullanılan işyeri',  15, NULL),
 ('HIZ',              'Kısa sürede çok işlem',      30, 3),
 ('IMKANSIZ_SEYAHAT', 'İmkânsız seyahat',           60, 900);

CREATE TABLE kural_ihlal (
    islem_id  INT NOT NULL REFERENCES islem_1nf(islem_id),
    kural_id  INT NOT NULL REFERENCES kural(id),
    puan      INT NOT NULL,           -- o işlemde verilen puan
    aciklama  VARCHAR(200),
    PRIMARY KEY (islem_id, kural_id)
);

INSERT INTO kural_ihlal(islem_id, kural_id, puan, aciklama)
SELECT ik.islem_id, k.id, ik.puan, ik.aciklama
FROM islem_kural_1nf ik
JOIN kural k ON k.kod = ik.kural_kod;


-- =====================================================================
-- 3) 3NF — geçişli bağımlılıkları kaldır
--    islem_1nf'in anahtarı islem_id, ama:
--      islem_id → kart_no → iban → musteri_email → ad_soyad, rol
--      islem_id → isyeri → kategori, sehir
--      sehir → enlem, boylam          (labdaki "ilçe → posta kodu" gibi)
--    kart_son4 benzersiz değildir (iki farklı kartın son 4 hanesi aynı
--    olabilir), bu yüzden belirleyici olamaz; zincir kart_no üzerinden
--    kurulur (kart_no → kart_son4 de geçerlidir).
--    Son şemada (fraud_db.sql) kartı kart.id vekil anahtarı tanımlar;
--    güvenlik için yalnızca son4 saklanır.
--    isyeri → kategori, sehir bağımlılığında işyeri adının benzersiz
--    olduğu varsayılmıştır.
--    Her bilgi kendi tablosuna alınır, islem tablosunda yalnızca FK kalır.
--
--    toplam_puan — BİLİNÇLİ DENORMALİZASYON:
--    Teknik olarak kural_ihlal puanlarının toplamından hesaplanabilir,
--    yine de alarm tablosunda saklanır. Sebep: alarm kararı verildiği
--    andaki puan sabitlenmelidir; admin kural puanlarını sonradan
--    değiştirebilir ve geçmiş alarmın puanı bundan etkilenmemelidir.
--    Tutarlılığı trigger sağlar: asıl şemada trg_islem_risk
--    (fn_islem_risk) kural_ihlal satırlarını ve alarm.toplam_puan'ı
--    aynı işlem içinde, aynı toplamdan yazar.
-- =====================================================================
CREATE TABLE rol (
    id  SERIAL PRIMARY KEY,
    ad  VARCHAR(20) NOT NULL UNIQUE
);

CREATE TABLE kullanici (
    id        SERIAL PRIMARY KEY,
    ad_soyad  VARCHAR(100) NOT NULL,
    email     VARCHAR(120) NOT NULL UNIQUE,
    rol_id    INT NOT NULL REFERENCES rol(id)
);

CREATE TABLE hesap (
    id            SERIAL PRIMARY KEY,
    kullanici_id  INT NOT NULL REFERENCES kullanici(id),
    iban          CHAR(26) NOT NULL UNIQUE
);

CREATE TABLE kart (
    id        SERIAL PRIMARY KEY,
    hesap_id  INT NOT NULL REFERENCES hesap(id),
    kart_no   CHAR(16) NOT NULL UNIQUE,
    son4      CHAR(4) NOT NULL
);

CREATE TABLE sehir (
    id      SERIAL PRIMARY KEY,
    ad      VARCHAR(50) NOT NULL UNIQUE,
    enlem   NUMERIC(9,6) NOT NULL,
    boylam  NUMERIC(9,6) NOT NULL
);

CREATE TABLE kategori (
    id  SERIAL PRIMARY KEY,
    ad  VARCHAR(50) NOT NULL UNIQUE
);

CREATE TABLE isyeri (
    id           SERIAL PRIMARY KEY,
    ad           VARCHAR(100) NOT NULL UNIQUE,   -- varsayım: işyeri adı benzersiz
    kategori_id  INT NOT NULL REFERENCES kategori(id),
    sehir_id     INT NOT NULL REFERENCES sehir(id)
);

CREATE TABLE islem (
    id         INT PRIMARY KEY,
    kart_id    INT NOT NULL REFERENCES kart(id),
    isyeri_id  INT NOT NULL REFERENCES isyeri(id),
    tutar      NUMERIC(12,2) NOT NULL,
    tarih      TIMESTAMP NOT NULL
);

CREATE TABLE alarm (
    id           SERIAL PRIMARY KEY,
    islem_id     INT NOT NULL UNIQUE REFERENCES islem(id),
    toplam_puan  INT NOT NULL
);

INSERT INTO rol(ad) VALUES ('MUSTERI'), ('ANALIST'), ('ADMIN');

INSERT INTO kullanici(ad_soyad, email, rol_id)
SELECT DISTINCT e.musteri_ad_soyad, e.musteri_email, r.id
FROM islem_1nf e JOIN rol r ON r.ad = e.musteri_rol
ORDER BY e.musteri_email;

INSERT INTO hesap(kullanici_id, iban)
SELECT DISTINCT u.id, e.iban
FROM islem_1nf e JOIN kullanici u ON u.email = e.musteri_email
ORDER BY e.iban;

INSERT INTO kart(hesap_id, kart_no, son4)
SELECT DISTINCT h.id, e.kart_no, e.kart_son4
FROM islem_1nf e JOIN hesap h ON h.iban = e.iban
ORDER BY e.kart_no;

INSERT INTO sehir(ad, enlem, boylam)
SELECT DISTINCT sehir, enlem, boylam FROM islem_1nf ORDER BY sehir;

INSERT INTO kategori(ad)
SELECT DISTINCT kategori FROM islem_1nf ORDER BY kategori;

INSERT INTO isyeri(ad, kategori_id, sehir_id)
SELECT DISTINCT e.isyeri, c.id, s.id
FROM islem_1nf e
JOIN kategori c ON c.ad = e.kategori
JOIN sehir    s ON s.ad = e.sehir
ORDER BY e.isyeri;

INSERT INTO islem(id, kart_id, isyeri_id, tutar, tarih)
SELECT e.islem_id, k.id, y.id, e.tutar, e.tarih
FROM islem_1nf e
JOIN kart   k ON k.kart_no = e.kart_no
JOIN isyeri y ON y.ad      = e.isyeri;

-- Alarm eşiği 60: toplam puanı 60 ve üzeri olan işlemler alarm üretir
INSERT INTO alarm(islem_id, toplam_puan)
SELECT islem_id, toplam_puan FROM islem_1nf WHERE toplam_puan >= 60 ORDER BY islem_id;

-- kural_ihlal artık 3NF islem tablosuna bağlanır
ALTER TABLE kural_ihlal DROP CONSTRAINT kural_ihlal_islem_id_fkey;
ALTER TABLE kural_ihlal ADD FOREIGN KEY (islem_id) REFERENCES islem(id);

-- ---------------------------------------------------------------------
-- Asıl şemadaki (fraud_db.sql) diğer türetilmiş değerler — aynı gerekçe
-- (karar anındaki değeri sabitlemek / her işlemde yeniden toplamamak):
--   islem.risk_puani : o işlemin kural_ihlal puanlarının toplamı. İşlem
--       anındaki puan sabitlenir (kural puanı sonradan değişebilir).
--       Güncel tutan: trg_islem_risk (fn_islem_risk), AFTER INSERT ON islem.
--   aylik_harcama    : hesabın aylık onaylı işlem toplamı ve sayısı.
--       Harcama profili her işlemde bu özetten okunur; tüm işlemleri
--       yeniden toplamak gerekmez. Güncel tutan: trg_islem_profil
--       (fn_islem_profil) INSERT'te ekler, trg_islem_iade (fn_islem_iade)
--       işlem REDDEDILDI olunca düşer; sp_profil_yeniden_egit sıfırdan kurar.
--   hesap.bakiye     : açılış bakiyesi işlemlerde olmadığı için tamamen
--       türetilemez, ama her işlemde değişir. Güncel tutan: trg_islem_risk
--       (fn_islem_risk) işlem tutarını düşer; fraud kararında
--       sp_alarm_karar / sp_musteri_teyit procedure'leri iade eder.
-- ---------------------------------------------------------------------


-- =====================================================================
-- 3.5) BCNF — her belirleyici bir aday anahtar mı?
--    Yeni tablo gerekmez; 3NF sonundaki her tablo kontrol edilir:
--      rol          : id → ad;  ad → id            (id, ad aday anahtar)
--      kullanici    : id → *;   email → *          (id, email aday anahtar)
--      hesap        : id → *;   iban → *           (id, iban aday anahtar)
--      kart         : id → *;   kart_no → *        (id, kart_no aday anahtar)
--      sehir        : id → *;   ad → enlem, boylam (id, ad aday anahtar)
--      kategori     : id → ad;  ad → id            (id, ad aday anahtar)
--      isyeri       : id → *;   ad → *             (id, ad aday anahtar)
--      islem        : id → *                       (tek belirleyici: id)
--      alarm        : id → *;   islem_id → *       (id, islem_id aday anahtar)
--      kural        : id → *  (kod benzersiz değil: aynı kodla kademeli
--                     kurallar tanımlanabilir, belirleyici yalnız id)
--      kural_ihlal  : (islem_id, kural_id) → puan, aciklama
--    Her fonksiyonel bağımlılığın sol tarafı aday anahtardır,
--    dolayısıyla tüm tablolar BCNF'tedir.
-- =====================================================================


-- =====================================================================
-- 4) 4NF — bağımsız çok değerli bağımlılıkları ayır
--    Bir hesabın kartları ile kullandığı cihazlar birbirinden bağımsızdır:
--      hesap_id →→ kart_no        hesap_id →→ cihaz
--    Aynı tabloda tutulursa (labdaki öğrenci–ders–spor örneği gibi)
--    her kart her cihazla tekrar yazılmak zorunda kalır.
-- =====================================================================
CREATE TABLE hesap_kart_cihaz_eski (
    hesap_id  INT,
    kart_no   CHAR(16),
    cihaz     VARCHAR(64),
    PRIMARY KEY (hesap_id, kart_no, cihaz)
);

-- Hesap 1'in 2 kartı × 2 cihazı = 4 satır: her kart her cihazla tekrar yazılır
INSERT INTO hesap_kart_cihaz_eski VALUES
 (1, '4000000000001111', 'dev-ayse-iphone'),
 (1, '4000000000001111', 'dev-ortak-1'),
 (1, '4000000000006666', 'dev-ayse-iphone'),
 (1, '4000000000006666', 'dev-ortak-1'),
 (2, '4000000000002222', 'dev-mehmet-laptop'),
 (2, '4000000000002222', 'dev-ortak-2');

-- Hesap 1'in ikinci kartı ('6666') 3NF kart tablosuna da eklenir
INSERT INTO kart(hesap_id, kart_no, son4)
SELECT id, '4000000000006666', '6666' FROM hesap WHERE iban = 'TR000000000000000000000003';

-- Ayrıştırma: iki bağımsız çok değerli bağımlılık iki projeksiyona ayrılır
CREATE TABLE hesap_kart_4nf (
    hesap_id  INT,
    kart_no   CHAR(16),
    PRIMARY KEY (hesap_id, kart_no)
);

CREATE TABLE hesap_cihaz_4nf (
    hesap_id  INT,
    cihaz     VARCHAR(64),
    PRIMARY KEY (hesap_id, cihaz)
);

INSERT INTO hesap_kart_4nf  SELECT DISTINCT hesap_id, kart_no FROM hesap_kart_cihaz_eski;
INSERT INTO hesap_cihaz_4nf SELECT DISTINCT hesap_id, cihaz   FROM hesap_kart_cihaz_eski;
-- Sonuç: 6 satırlık tekrarlı tablo yerine 3 + 4 satır, tekrar yok.
-- Kayıpsız olduğu dosyanın sonundaki "4NF kontrolü" sorgusuyla gösterilir.

-- Bizim tasarımda hesap–cihaz bilgisi işlemlerden türetildiği için ayrı
-- tablo yerine islem.cihaz_id + v_hesap_cihaz view'ı kullanılmıştır.
-- Hesap–kart karşılığı zaten 3NF'deki "kart" tablosundadır (hesap_id, kart_no).
CREATE TABLE cihaz (
    id          SERIAL PRIMARY KEY,
    parmak_izi  VARCHAR(64) NOT NULL UNIQUE,
    tanim       VARCHAR(100)
);

INSERT INTO cihaz(parmak_izi, tanim) VALUES
 ('dev-ayse-iphone',   'Ayşe - iPhone'),
 ('dev-mehmet-laptop', 'Mehmet - Laptop'),
 ('dev-ortak-1',       'Şüpheli ortak cihaz 1'),
 ('dev-ortak-2',       'Şüpheli ortak cihaz 2');

ALTER TABLE islem ADD COLUMN cihaz_id INT REFERENCES cihaz(id);

UPDATE islem SET cihaz_id = (SELECT id FROM cihaz WHERE parmak_izi = 'dev-ayse-iphone')   WHERE id = 1;
UPDATE islem SET cihaz_id = (SELECT id FROM cihaz WHERE parmak_izi = 'dev-ortak-1')       WHERE id = 2;
UPDATE islem SET cihaz_id = (SELECT id FROM cihaz WHERE parmak_izi = 'dev-mehmet-laptop') WHERE id = 3;
UPDATE islem SET cihaz_id = (SELECT id FROM cihaz WHERE parmak_izi = 'dev-ortak-2')       WHERE id = 5;

-- Hesap–cihaz ilişkisi ayrı bir tabloda değil, işlemlerden türetilir
-- (projede fn_fraud_halkasi fonksiyonundaki hesap_cihaz CTE'si de bunu yapar)
CREATE VIEW v_hesap_cihaz AS
SELECT DISTINCT k.hesap_id, c.parmak_izi AS cihaz
FROM islem i
JOIN kart  k ON k.id = i.kart_id
JOIN cihaz c ON c.id = i.cihaz_id;


-- =====================================================================
-- RAPOR İÇİN SORGULAR
-- pgAdmin sadece son sorgunun sonucunu gösterir: her satırı seçip
-- ayrı ayrı çalıştır (F5) ve ekran görüntüsünü al.
-- =====================================================================

-- 0) Başlangıç
-- SELECT * FROM normalizasyon.alarm_raporu_eski;

-- 1) 1NF
-- SELECT * FROM normalizasyon.islem_1nf;
-- SELECT * FROM normalizasyon.islem_kural_1nf;

-- 2) 2NF
-- SELECT * FROM normalizasyon.kural;
-- SELECT * FROM normalizasyon.kural_ihlal;

-- 3) 3NF
-- SELECT * FROM normalizasyon.rol;
-- SELECT * FROM normalizasyon.kullanici;
-- SELECT * FROM normalizasyon.hesap;
-- SELECT * FROM normalizasyon.kart;
-- SELECT * FROM normalizasyon.sehir;
-- SELECT * FROM normalizasyon.kategori;
-- SELECT * FROM normalizasyon.isyeri;
-- SELECT * FROM normalizasyon.islem;
-- SELECT * FROM normalizasyon.alarm;

-- 4) 4NF
-- SELECT * FROM normalizasyon.hesap_kart_cihaz_eski;
-- SELECT * FROM normalizasyon.hesap_kart_4nf;
-- SELECT * FROM normalizasyon.hesap_cihaz_4nf;
-- SELECT * FROM normalizasyon.kart;
-- SELECT * FROM normalizasyon.cihaz;
-- SELECT * FROM normalizasyon.v_hesap_cihaz;

-- Kontroller: aşağıdaki iki sorgu dosya çalışınca da çalışır;
-- pgAdmin'de her birini seçip ayrı ayrı çalıştır.

-- 4NF kontrolü: iki projeksiyonun doğal birleşimi eski tabloyu birebir
-- geri üretir (satır sayıları eşit ve iki yönlü EXCEPT boş → birebir_ayni = true)
WITH birlesim AS (
    SELECT hesap_id, kart_no, cihaz
    FROM normalizasyon.hesap_kart_4nf NATURAL JOIN normalizasyon.hesap_cihaz_4nf
)
SELECT (SELECT COUNT(*) FROM normalizasyon.hesap_kart_cihaz_eski) AS eski_satir,
       (SELECT COUNT(*) FROM birlesim)                            AS birlesim_satir,
       NOT EXISTS (SELECT * FROM normalizasyon.hesap_kart_cihaz_eski
                   EXCEPT SELECT * FROM birlesim)
   AND NOT EXISTS (SELECT * FROM birlesim
                   EXCEPT SELECT * FROM normalizasyon.hesap_kart_cihaz_eski) AS birebir_ayni;

-- Son kontrol: normalize tablolardan başlangıçtaki alarm raporu geri üretilir
-- (veri kaybı olmadığını gösterir)
SELECT i.id AS islem_id, i.tarih, i.tutar, u.ad_soyad, u.email, r.ad AS rol,
       h.iban, k.kart_no, k.son4, y.ad AS isyeri, c.ad AS kategori, s.ad AS sehir,
       string_agg(kr.kod || ':' || ki.puan, ', ' ORDER BY kr.kod) AS tetiklenen_kurallar,
       COALESCE(SUM(ki.puan), 0) AS toplam_puan
FROM islem i
JOIN kart      k  ON k.id  = i.kart_id
JOIN hesap     h  ON h.id  = k.hesap_id
JOIN kullanici u  ON u.id  = h.kullanici_id
JOIN rol       r  ON r.id  = u.rol_id
JOIN isyeri    y  ON y.id  = i.isyeri_id
JOIN kategori  c  ON c.id  = y.kategori_id
JOIN sehir     s  ON s.id  = y.sehir_id
LEFT JOIN kural_ihlal ki ON ki.islem_id = i.id
LEFT JOIN kural       kr ON kr.id       = ki.kural_id
GROUP BY i.id, i.tarih, i.tutar, u.ad_soyad, u.email, r.ad, h.iban, k.kart_no, k.son4, y.ad, c.ad, s.ad
ORDER BY i.id;
