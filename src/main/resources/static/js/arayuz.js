// Arayüz yardımcıları — yalnızca görünüm; sunucuya giden veri değişmez.
(function () {
    // 1) Kenar menüde bulunulan sayfayı işaretle: adresle en uzun eşleşen bağlantı aktif olur.
    var yol = location.pathname;
    var enIyi = null;
    document.querySelectorAll('.yan .menu a').forEach(function (a) {
        var href = a.getAttribute('href');
        var eslesir = yol === href || yol.indexOf(href + '/') === 0;
        if (eslesir && (!enIyi || href.length > enIyi.getAttribute('href').length)) { enIyi = a; }
    });
    if (enIyi) { enIyi.classList.add('aktif'); }

    // 2) Form doğrulama hatası: tarayıcı balonu yerine alanın altında küçük kırmızı metin.
    function hataYaz(alan) {
        var etiket = alan.closest('label') || alan.parentElement;
        var mevcut = etiket.querySelector('.alan-hata');
        if (!mevcut) {
            mevcut = document.createElement('span');
            mevcut.className = 'alan-hata';
            etiket.appendChild(mevcut);
        }
        mevcut.textContent = alan.validationMessage;
        alan.classList.add('gecersiz');
    }
    function hataSil(alan) {
        var etiket = alan.closest('label') || alan.parentElement;
        var mevcut = etiket.querySelector('.alan-hata');
        if (mevcut) { mevcut.remove(); }
        alan.classList.remove('gecersiz');
    }
    document.querySelectorAll('form').forEach(function (form) {
        form.addEventListener('invalid', function (e) {
            e.preventDefault();
            hataYaz(e.target);
        }, true);
        form.addEventListener('input', function (e) {
            if (e.target.checkValidity && e.target.checkValidity()) { hataSil(e.target); }
        });
    });
})();
