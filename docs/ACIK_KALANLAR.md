# Açık Kalanlar — v2.0 sadeleştirme incelemesi

İnceleme: 1 tur Brutally Honest Review (BHR) + 1 Codex incelemesi, `sadelestirme` dalı.

- **Codex:** PASS ("No major findings"). BHR düzeltmesinden önce çalıştı.
- **BHR:** REVISE, 1 MAJOR. Düzeltildi, ama yeniden inceleme turu yapılmadı (1 tur sınırı).
  - MAJOR (düzeltildi): `db/demo_test.sql` alarm id'lerini (1, 2) sabit yazıyordu. Sequence'ler ROLLBACK'te
    geri dönmediği için `mvn test` sonrasında script bozuluyordu. Artık id'ler `\gset` ile alınıyor.
    DEMO.md ve ISTER_KONTROL.md, script'in `demo-reset.sh`'tan sonra, arayüz demosundan önce
    çalıştırılması gerektiğini söylüyor. Doğrulama: `mvn test` sonrası çalıştırıldı. İki "Beklenen hata"
    NOTICE'ı (bloke kart, `trg_alarm_kilit`) doğru çıktı.

Aşağıdakiler uygulamayı bozmuyor ve belgelerde yanlış bilgi içermiyor. Bu yüzden ertelendi.

## MINOR

1. **README.md:30-31:** README, DB kullanıcısının varsayılan olarak `whoami` olduğunu söylüyor.
   Oysa `application.yml:5`'te varsayılan `${DB_USERNAME:ege}`. Başka bir makinede `DB_USERNAME` verilmesi gerekir.
   *Öneri:* README'yi "varsayılan kullanıcı `ege`; kendi kullanıcınız için DB_USERNAME verin" diye düzeltin.
2. **KullaniciRepository.hesapAc / kartAc:** hesap ve kart INSERT'leri kullanıcı repository'sinde duruyor.
   *Öneri:* `HesapRepository` / `KartRepository`'ye taşıyıp `KullaniciService.ekle`'ye enjekte edin.
3. **Kullanılmayan record alanları:** `Kart` (hesapId, iban, olusturma) ve `Kullanici` (sifreHash, olusturma).
   Bunlar ve `KartRepository` sorgusundaki `h.iban` hiçbir ekranda okunmuyor.
4. **normalizasyon.sql:113-115 / :298-299 (eskiden beri):** 2NF adımı `kural_kod → kural_adi`
   bağımlılığına dayanıyor. BCNF adımı ise aynı kodla birden fazla kural olabileceğini söylüyor.
   *Öneri:* 2NF'e "bu bağımlılık düz tablodaki veride geçerli; asıl şemada kural id ile tanımlanır" notu ekleyin.
5. **Simülatör senaryolarının testi yok:** DEMO adım 2 ve 6'daki puanlar (105/75, 30) yalnızca elle,
   HTTP üzerinden doğrulandı. *Öneri:* `hizSenaryosu` ve `imkansizSeyahatSenaryosu` için birer test.
6. **Gece uyarısı eksik:** DEMO.md'deki gece (00:00–05:59) uyarısı yalnız 2. adımda yazıyor.
   Gece yapılan demoda 6. adımın puanı 30 değil 50 olur.

## NIT

7. `templates/analist/home.html:20`: "kural kırılımını, ve müşterinin…" cümlesindeki fazla virgül.
8. Eskimiş yorumlar: `SecurityConfig.java:19` ("ileride {bcrypt}", zaten yapılıyor) ve
   `GlobalExceptionHandler.java:9` ("(Asama 3/4)").
9. `db/fraud_db.sql:13` başlığı "TABLOLAR (3NF)" diyor. Tablolar BCNF'te (normalizasyon.sql); başlık "(BCNF)" olabilir.
