// Müşteri ana sayfasının iki grafiği (Chart.js yerel: js/vendor). Sayılar sayfadaki
// <li data-ad data-deger> listelerinden okunur; burada hesap ya da sunucu isteği yok.
(function () {
    var MAVI = '#3B9FE6';
    // Renk kategoriye bağlıdır, sıraya değil: veri değişse de Market hep aynı renk kalır.
    var KATEGORI_RENK = {
        'Market': '#3B9FE6', 'Elektronik': '#D9822B', 'Kuyumcu': '#6D54C8',
        'Restoran': '#D46BA3', 'Akaryakıt': '#1F5FA8', 'Online': '#B08900'
    };
    var DIGER_RENK = '#9A9FA9';

    function oku(id) {
        return Array.from(document.querySelectorAll('#' + id + ' li')).map(function (li) {
            return { ad: li.dataset.ad, deger: Number(li.dataset.deger), li: li };
        });
    }
    function tl(sayi) {
        return sayi.toLocaleString('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) + ' ₺';
    }

    var aylik = document.getElementById('aylik-grafik');
    if (!aylik) { return; }          // hiç işlemi olmayan müşteride grafik bölümü yok

    Chart.defaults.font.family = getComputedStyle(document.body).fontFamily;
    Chart.defaults.color = '#484C56';

    var aylar = oku('aylik-veri');
    new Chart(aylik, {
        type: 'bar',
        data: {
            labels: aylar.map(function (a) { return a.ad; }),
            datasets: [{
                data: aylar.map(function (a) { return a.deger; }),
                backgroundColor: 'rgba(59, 159, 230, .18)',
                hoverBackgroundColor: 'rgba(59, 159, 230, .32)',
                borderColor: MAVI,
                borderWidth: { top: 2 },
                maxBarThickness: 56
            }]
        },
        options: {
            maintainAspectRatio: false,
            plugins: {
                legend: { display: false },
                tooltip: { displayColors: false, callbacks: { label: function (c) { return tl(c.parsed.y); } } }
            },
            scales: {
                x: { grid: { display: false }, border: { color: 'rgba(23, 24, 28, .15)' } },
                y: {
                    beginAtZero: true, border: { display: false }, grid: { color: 'rgba(23, 24, 28, .07)' },
                    ticks: { maxTicksLimit: 5, callback: function (v) { return v.toLocaleString('tr-TR') + ' ₺'; } }
                }
            }
        }
    });

    var kategoriler = oku('kategori-veri');
    var renkler = kategoriler.map(function (k) { return KATEGORI_RENK[k.ad] || DIGER_RENK; });
    kategoriler.forEach(function (k, n) { k.li.querySelector('.nokta').style.background = renkler[n]; });
    new Chart(document.getElementById('kategori-grafik'), {
        type: 'doughnut',
        data: {
            labels: kategoriler.map(function (k) { return k.ad; }),
            datasets: [{
                data: kategoriler.map(function (k) { return k.deger; }),
                backgroundColor: renkler, borderColor: '#FFFFFF', borderWidth: 2
            }]
        },
        options: {
            maintainAspectRatio: false,
            cutout: '68%',
            plugins: {
                legend: { display: false },      // açıklama listesi yanda, tutarlarıyla
                tooltip: { callbacks: { label: function (c) { return ' ' + tl(c.parsed); } } }
            }
        }
    });
})();
