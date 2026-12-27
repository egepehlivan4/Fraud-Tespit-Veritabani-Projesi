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

    // 2) Tıklanabilir satır: <tr data-href="..."> satırın herhangi bir yerine tıklayınca o adrese gider.
    //    Ctrl/Cmd/Shift + tık ve orta tık yeni sekmede açar. Satırdaki bağlantı/buton/form kendi işini yapar;
//    metin seçerken gezinmez.
    //    Klavye kullanıcıları için ilk hücredeki normal bağlantı yerinde kalır.
    document.querySelectorAll('tr[data-href]').forEach(function (tr) {
        tr.addEventListener('click', function (e) {
            if (e.target.closest('a, button, input, select, textarea, form')) { return; }
            if (window.getSelection && String(window.getSelection())) { return; }
            if (e.metaKey || e.ctrlKey || e.shiftKey) { window.open(tr.dataset.href, '_blank'); return; }
            location.href = tr.dataset.href;
        });
        // Orta tık (tekerlek) gerçek bağlantıdaki gibi yeni sekmede açar.
        tr.addEventListener('auxclick', function (e) {
            if (e.button !== 1 || e.target.closest('a, button, input, select, textarea, form')) { return; }
            e.preventDefault();
            window.open(tr.dataset.href, '_blank');
        });
    });

    // 3) Form doğrulama hatası: tarayıcı balonu yerine alanın altında küçük kırmızı metin.
    //    Hata metni aria-describedby ile alana bağlanır (ekran okuyucu okur), alan aria-invalid olur
    //    ve gönderim denemesinde hatalı İLK alana odak gider.
    var sayac = 0;
    // Mesaj tarayıcının dilinden bağımsız Türkçe; hangi kuralın bozulduğu ValidityState'ten okunur.
    function turkceMesaj(alan) {
        var v = alan.validity;
        if (v.valueMissing) { return alan.tagName === 'SELECT' ? 'Bir seçim yapın.' : 'Bu alan zorunlu.'; }
        if (v.typeMismatch) { return alan.type === 'email' ? 'Geçerli bir e-posta adresi girin.' : 'Geçerli bir değer girin.'; }
        if (v.badInput) { return 'Geçerli bir sayı girin.'; }
        if (v.patternMismatch) { return alan.title ? alan.title : 'Biçim uygun değil.'; }
        if (v.tooShort) { return 'En az ' + alan.minLength + ' karakter girin.'; }
        if (v.tooLong) { return 'En fazla ' + alan.maxLength + ' karakter girin.'; }
        if (v.rangeUnderflow) { return 'En az ' + alan.min + ' olmalı.'; }
        if (v.rangeOverflow) { return 'En fazla ' + alan.max + ' olmalı.'; }
        if (v.stepMismatch) { return 'Geçersiz değer (adım: ' + (alan.step || 1) + ').'; }
        return alan.validationMessage;
    }
    function hataYaz(alan) {
        var etiket = alan.closest('label') || alan.parentElement;
        var mevcut = etiket.querySelector('.alan-hata');
        if (!mevcut) {
            mevcut = document.createElement('span');
            mevcut.className = 'alan-hata';
            mevcut.id = 'alan-hata-' + (++sayac);
            // label içinde durduğu için alanın adına da katılırdı; aria-hidden ile addan çıkar,
            // metin aria-describedby üzerinden yalnız bir kez (açıklama olarak) okunur.
            mevcut.setAttribute('aria-hidden', 'true');
            etiket.appendChild(mevcut);
        }
        mevcut.textContent = turkceMesaj(alan);
        alan.classList.add('gecersiz');
        alan.setAttribute('aria-invalid', 'true');
        alan.setAttribute('aria-describedby', mevcut.id);
    }
    function hataSil(alan) {
        var etiket = alan.closest('label') || alan.parentElement;
        var mevcut = etiket.querySelector('.alan-hata');
        if (mevcut) { mevcut.remove(); }
        alan.classList.remove('gecersiz');
        alan.removeAttribute('aria-invalid');
        alan.removeAttribute('aria-describedby');
    }
    document.querySelectorAll('form').forEach(function (form) {
        var odaklandi = false;   // bir gönderim denemesinde yalnız ilk hatalı alana odak
        form.addEventListener('invalid', function (e) {
            e.preventDefault();          // tarayıcı balonu çıkmasın
            hataYaz(e.target);
            if (!odaklandi) {
                odaklandi = true;
                e.target.focus();
                setTimeout(function () { odaklandi = false; }, 0);   // sonraki denemede yeniden
            }
        }, true);
        form.addEventListener('input', function (e) {
            if (e.target.checkValidity && e.target.checkValidity()) { hataSil(e.target); }
        });
    });

    // 4) Fraud Asistanı (fragments/layout.html :: asistan): bekleyen alarm varsa pencereyi açar.
    //    showModal() arkadaki sayfayı kullanılamaz yapar. Esc ile kapanmaz; tarayıcı yine de
    //    kapatırsa (ör. geri hareketi) hemen yeniden açılır. Yalnız Evet/Hayır ile sayfa ilerler.
    var asistan = document.getElementById('asistan');
    if (asistan) {
        asistan.showModal();
        document.addEventListener('keydown', function (e) {
            if (e.key === 'Escape') { e.preventDefault(); }
        }, true);
        asistan.addEventListener('cancel', function (e) { e.preventDefault(); });
        asistan.addEventListener('close', function () { asistan.showModal(); });
    }

    // 5) Giriş sayfası derinliği: farenin ekrandaki yeri (-1..1) CSS değişkenine yazılır, kartları
    //    app.css (.yuzen) kaydırır. Dokunmatik ekranda ve "hareketi azalt" açıkken çalışmaz.
    var sahne = document.querySelector('.sahne');
    if (sahne && matchMedia('(hover: hover) and (prefers-reduced-motion: no-preference)').matches) {
        document.addEventListener('pointermove', function (e) {
            sahne.style.setProperty('--fx', (e.clientX / innerWidth * 2 - 1).toFixed(3));
            sahne.style.setProperty('--fy', (e.clientY / innerHeight * 2 - 1).toFixed(3));
        }, { passive: true });
    }

    // 6) Ana sayfadaki büyük sayılar 0'dan değerine sayar (yalnız görünüm: sayı sunucudan hazır gelir,
    //    sonunda sunucunun yazdığı metin aynen geri konur). Hareketi azalt açıkken çalışmaz.
    if (!matchMedia('(prefers-reduced-motion: reduce)').matches) {
        document.querySelectorAll('.pano .buyuk').forEach(function (e) {
            var metin = e.textContent;
            var p = metin.match(/^([\d.]+)(?:,(\d+))?(.*)$/);          // "7.765,00 ₺" → 7.765 | 00 | " ₺"
            if (!p) { return; }
            var hedef = Number(p[1].replace(/\./g, '') + '.' + (p[2] || 0));
            var hane = (p[2] || '').length;
            var bas = null;
            function adim(t) {
                if (bas === null) { bas = t; }
                var oran = Math.min((t - bas) / 600, 1);
                if (oran === 1) { e.textContent = metin; return; }
                var deger = hedef * (1 - Math.pow(1 - oran, 3));       // sona doğru yavaşlar
                e.textContent = (hane ? deger : Math.round(deger)).toLocaleString('tr-TR',
                    { minimumFractionDigits: hane, maximumFractionDigits: hane }) + p[3];
                requestAnimationFrame(adim);
            }
            requestAnimationFrame(adim);
        });
    }

    // 7) Banka kartı fare üstündeyken en fazla 6 derece eğilir; açı ve ışık CSS değişkeniyle verilir.
    if (matchMedia('(hover: hover) and (prefers-reduced-motion: no-preference)').matches) {
        document.querySelectorAll('.banka-karti:not(.bloke)').forEach(function (kart) {
            kart.addEventListener('pointermove', function (e) {
                var r = kart.getBoundingClientRect();
                var x = (e.clientX - r.left) / r.width, y = (e.clientY - r.top) / r.height;   // 0..1
                kart.style.setProperty('--ey', ((x - 0.5) * 12).toFixed(2) + 'deg');
                kart.style.setProperty('--ex', ((0.5 - y) * 12).toFixed(2) + 'deg');
                kart.style.setProperty('--ix', (x * 100).toFixed(0) + '%');
                kart.style.setProperty('--iy', (y * 100).toFixed(0) + '%');
            });
            kart.addEventListener('pointerleave', function () { kart.removeAttribute('style'); });
        });
    }
})();
