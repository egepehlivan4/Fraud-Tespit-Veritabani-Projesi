// Ana sayfa grafikleri (Chart.js yerel: js/vendor). Müşteri: aylık + kategori, analist: günlük.
// Sayılar sayfadaki <li data-ad data-deger> listelerinden okunur; burada hesap ya da sunucu isteği yok.
(function () {
    // Renk kategoriye bağlıdır, sıraya değil: veri değişse de Market hep aynı renk kalır.
    var KATEGORI_RENK = {
        'Market': '#3B9FE6', 'Elektronik': '#D9822B', 'Kuyumcu': '#6D54C8',
        'Restoran': '#D46BA3', 'Akaryakıt': '#1F5FA8', 'Online': '#B08900'
    };
    var DIGER_RENK = '#9A9FA9';

    function oku(id) {
        return Array.from(document.querySelectorAll('#' + id + ' li')).map(function (li) {
            return { ad: li.dataset.ad, deger: Number(li.dataset.deger), adet: li.dataset.adet, li: li };
        });
    }
    function al(liste, alan) { return liste.map(function (x) { return x[alan]; }); }
    function tl(sayi) {
        return sayi.toLocaleString('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) + ' ₺';
    }
    // Grafik alanının altından üstüne renk geçişi; alan ilk çizimde henüz belli değildir (undefined).
    function gecis(renkler) {
        return function (c) {
            var alan = c.chart.chartArea;
            if (!alan) { return renkler[0]; }
            var g = c.chart.ctx.createLinearGradient(0, alan.bottom, 0, alan.top);
            renkler.forEach(function (r, n) { g.addColorStop(n / (renkler.length - 1), r); });
            return g;
        };
    }
    function eksenler(xEk) {
        return {
            x: Object.assign({ grid: { display: false }, border: { color: 'rgba(23, 24, 28, .15)' } }, xEk),
            y: {
                beginAtZero: true, border: { display: false }, grid: { color: 'rgba(23, 24, 28, .07)' },
                ticks: { maxTicksLimit: 5, callback: function (v) { return v.toLocaleString('tr-TR') + ' ₺'; } }
            }
        };
    }

    Chart.defaults.font.family = getComputedStyle(document.body).fontFamily;
    Chart.defaults.color = '#484C56';
    Chart.defaults.maintainAspectRatio = false;
    Chart.defaults.plugins.legend.display = false;      // tek seri ya da yanda yazılı açıklama var
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) {
        Chart.defaults.animation = false;
    } else {
        Chart.defaults.animation.duration = 600;        // nesnenin öteki ayarları (renk geçişi vb.) korunmalı
    }

    // Müşteri: aylık harcama. Hiç işlemi olmayan müşteride grafik bölümü (ve canvas) yoktur.
    var aylik = document.getElementById('aylik-grafik');
    if (aylik) {
        var aylar = oku('aylik-veri');
        new Chart(aylik, {
            type: 'bar',
            data: {
                labels: al(aylar, 'ad'),
                datasets: [{
                    data: al(aylar, 'deger'),
                    backgroundColor: gecis(['#2F8BFF', '#8A6BFF', '#EE5A9E']),
                    borderRadius: { topLeft: 10, topRight: 10 },
                    maxBarThickness: 56
                }]
            },
            options: {
                plugins: { tooltip: { displayColors: false, callbacks: { label: function (c) { return tl(c.parsed.y); } } } },
                scales: eksenler()
            }
        });
    }

    // Müşteri: kategori dağılımı; açıklama listesi yanda, tutarlarıyla.
    var kategori = document.getElementById('kategori-grafik');
    if (kategori) {
        var kategoriler = oku('kategori-veri');
        var renkler = kategoriler.map(function (k) { return KATEGORI_RENK[k.ad] || DIGER_RENK; });
        kategoriler.forEach(function (k, n) { k.li.querySelector('.nokta').style.background = renkler[n]; });
        new Chart(kategori, {
            type: 'doughnut',
            data: {
                labels: al(kategoriler, 'ad'),
                datasets: [{ data: al(kategoriler, 'deger'), backgroundColor: renkler, borderColor: '#FFFFFF', borderWidth: 2 }]
            },
            options: {
                cutout: '68%',
                plugins: { tooltip: { callbacks: { label: function (c) { return ' ' + tl(c.parsed); } } } }
            }
        });
    }

    // Analist: son 30 günün günlük işlem tutarı; ipucunda işlem sayısı da yazar.
    var gunluk = document.getElementById('gunluk-grafik');
    if (gunluk) {
        var gunler = oku('gunluk-veri');
        new Chart(gunluk, {
            type: 'line',
            data: {
                labels: al(gunler, 'ad'),
                datasets: [{
                    data: al(gunler, 'deger'),
                    borderColor: '#5B6BF5', borderWidth: 2.5, cubicInterpolationMode: 'monotone',   // eğri gerçek değerlerin dışına taşmaz
                    fill: true, backgroundColor: gecis(['rgba(91, 107, 245, 0)', 'rgba(91, 107, 245, .45)']),
                    pointRadius: 0, pointHoverRadius: 5, pointBackgroundColor: '#5B6BF5', pointBorderColor: '#FFFFFF'
                }]
            },
            options: {
                interaction: { mode: 'index', intersect: false },
                plugins: {
                    tooltip: {
                        displayColors: false,
                        callbacks: { label: function (c) { return gunler[c.dataIndex].adet + ' işlem, ' + tl(c.parsed.y); } }
                    }
                },
                scales: eksenler({ ticks: { maxTicksLimit: 7, maxRotation: 0 } })
            }
        });
    }
})();
