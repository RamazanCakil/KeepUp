/**
 * KeepUp - Canlı takip ekranındaki güvenlik özellikleri (canli-aktivite.html)
 *  - Gruba acil durum uyarısı verme, uyarıları gösterme
 *  - Canlı konumu üye olmayan bir yakına bağlantıyla gösterme
 *  - Gruptan uzaklaşma uyarısı
 * KeepUp yardım çağırmaz; bu yüzden her pencerede önce 112 yazar.
 */
(function () {
    'use strict';

    const KeepUp = window.KeepUp;
    const YOKLAMA_MS = 4000;
    const KONUM_YENILEME_MS = 30000;
    const kacis = KeepUp.htmlKacis;
    const $ = id => document.getElementById(id);

    const koordinatMetni = (lat, lng) => `${lat.toFixed(5)}, ${lng.toFixed(5)}`;
    const mesafeMetni = m => m < 1000 ? `${Math.round(m / 10) * 10} m` : `${(m / 1000).toFixed(1).replace('.', ',')} km`;
    KeepUp.yasMetni = sn => sn < 60 ? 'az önce' : sn < 3600 ? `${Math.floor(sn / 60)} dk önce` : `${Math.floor(sn / 3600)} sa önce`;

    function kopyala(metin, tamam) {
        const olmadi = () => window.prompt('Kopyala:', metin);
        if (navigator.clipboard) navigator.clipboard.writeText(metin).then(() => KeepUp.bildirim(tamam), olmadi);
        else olmadi();
    }

    /** Cihazın paylaşma menüsü varsa onu açar, yoksa yedek işi yapar */
    function gonder(veri, yedek) {
        if (!navigator.share) return yedek();
        navigator.share(veri).catch(e => { if (e.name !== 'AbortError') yedek(); });
    }

    /** Cihazın konumunu bir kez okur; alınamazsa null */
    function konumuOku() {
        return new Promise(coz => {
            if (!('geolocation' in navigator)) return coz(null);
            navigator.geolocation.getCurrentPosition(p => coz([p.coords.latitude, p.coords.longitude]), () => coz(null),
                { enableHighAccuracy: true, timeout: 10000, maximumAge: 15000 });
        });
    }

    let ses = null;
    function dikkatCek() {
        if (navigator.vibrate) navigator.vibrate([300, 150, 300, 150, 300]);
        try {
            ses = ses || new AudioContext();
            [0, 0.35, 0.7].forEach(t => {
                const o = ses.createOscillator(), g = ses.createGain();
                o.frequency.value = 880;
                g.gain.value = 0.2;
                o.connect(g).connect(ses.destination);
                o.start(ses.currentTime + t);
                o.stop(ses.currentTime + t + 0.2);
            });
        } catch (e) { /* ses çalınamıyorsa bant yeter */ }
    }

    /** s: { etkinlikId, harita, durum(), bitti(), konumum(), haritadaGoster(konum) } */
    KeepUp.guvenlikBaslat = function (s) {
        const kok = `/api/events/${s.etkinlikId}`;
        const isaretler = {};          // uyarı id -> haritadaki kırmızı işaret
        const ilkNoktalar = {};        // uyarı id -> uyarının ilk verildiği noktadaki işaret
        const acikAyrintilar = new Set(); // ayrıntısı açılmış uyarılar
        let kapananlar = [];           // bu ekran açıkken biten uyarılar; çarpıya basılana kadar durur
        const haberVerilen = new Set(); // sesle bir kez duyurulan uyarılar
        let guncel = { acilDurumlar: [], uzaklasanlar: [], uyariGorebilecekler: 0, paylasimYolu: null };
        let ilk = true, sira = 0, sonKonumYenileme = 0;

        const benim = () => guncel.acilDurumlar.find(a => a.benMi);

        function uygula(yeni) {
            const bitenler = guncel.acilDurumlar.filter(a => !a.benMi && !yeni.acilDurumlar.some(y => y.id === a.id));
            kapananlar = [...kapananlar, ...bitenler].filter(k => !yeni.acilDurumlar.some(y => y.kullaniciId === k.kullaniciId));
            guncel = yeni;
            const suren = s.durum() === 'ACTIVE';
            $('guvenlikDugmeleri').hidden = !(suren || benim());
            $('acilBtn').hidden = !!benim();
            $('paylasBtn').hidden = !guncel.paylasimYolu && (!suren || s.bitti());
            $('paylasBtn').textContent = guncel.paylasimYolu ? '📡 Konumun paylaşılıyor' : '📡 Yakınımla Paylaş';
            $('paylasBtn').classList.toggle('is-on', !!guncel.paylasimYolu);
            bandiCiz();
            isaretleriCiz();
            ilkNoktalariCiz();

            const anahtarlar = [...guncel.acilDurumlar.filter(a => !a.benMi).map(a => 'a' + a.id), ...guncel.uzaklasanlar.map(u => 'u' + u.kullaniciId)];
            const yeniVar = anahtarlar.some(a => !haberVerilen.has(a));
            haberVerilen.clear();
            anahtarlar.forEach(a => haberVerilen.add(a));
            if (yeniVar) dikkatCek();
        }

        /** Haritaya yer kalsın diye uyarı kısa durur; ayrıntısı oka basınca açılır. Açık uyarı kapatılamaz. */
        function acilSatiri(a) {
            const acik = acikAyrintilar.has(a.id);
            const gorenler = a.gorenler.length ? `Gördü: ${a.gorenler.map(kacis).join(', ')}` : 'Henüz kimse "Gördüm" demedi';
            const ben = s.konumum();
            const uzaklik = ben && a.lat !== null ? ` • sana ${mesafeMetni(KeepUp.haversineKm(ben, [a.lat, a.lng]) * 1000)}` : '';
            const baslik = a.benMi ? 'Acil durum uyarın açık' : `${kacis(a.adSoyad)}: acil durum`;
            const ozet = a.benMi ? gorenler : `${KeepUp.yasMetni(a.yasSn)}${a.lat === null ? ' • konumu alınamadı' : uzaklik}`;
            const ayrinti = a.benMi
                ? `${a.lat === null ? 'Konumun alınamadı.' : `Gruba gösterilen konumun ${KeepUp.yasMetni(a.konumYasiSn)} yenilendi.`} KeepUp yardım çağırmaz, hayati tehlike varsa 112'yi ara.`
                : `${a.lat === null ? '' : `Konumu: ${koordinatMetni(a.lat, a.lng)} (${KeepUp.yasMetni(a.konumYasiSn)}). `}Ona ulaşmaya çalış. Hayati tehlike varsa 112'yi ara ve konumu söyle. ${gorenler}.`;
            const dugme = (is, yazi) => `<button type="button" data-is="${is}" data-id="${a.id}">${yazi}</button>`;
            return `<div class="safety-row is-sos">
                <button type="button" class="safety-head" data-is="ayrinti" data-id="${a.id}" aria-expanded="${acik}"><span><strong>🆘 ${baslik}</strong><small>${ozet}</small></span><i aria-hidden="true">${acik ? '▲' : '▼'}</i></button>
                ${acik ? `<p>${ayrinti}</p>` : ''}
                <div class="safety-btns"><a href="tel:112">📞 112</a>${a.lat === null || a.benMi ? '' : dugme('goster', 'Haritada')}${a.benMi || a.gordumMu ? '' : dugme('gordum', 'Gördüm')}${
                    acik && !a.benMi && a.lat !== null ? dugme('kopyala', 'Konumu Kopyala') : ''}${a.benMi ? '<button type="button" data-is="kapat">İyiyim, Uyarıyı Kapat</button>' : ''}</div></div>`;
        }

        function bandiCiz() {
            const html = [
                ...guncel.acilDurumlar.map(acilSatiri),
                ...kapananlar.map(k => `<div class="safety-row is-ended"><div><strong>✅ ${kacis(k.adSoyad)}: acil durum uyarısı kapandı</strong>
                    ${k.ilkLat == null ? '' : '<span>İlk uyarı noktası haritada duruyor.</span>'}</div>
                    <button type="button" class="safety-close" data-is="kaldir" data-id="${k.id}" aria-label="Bildirimi ve haritadaki noktayı kaldır">✕</button></div>`),
                ...guncel.uzaklasanlar.map(u => `<div class="safety-row is-away">${u.benMi
                    ? `<strong>⚠️ Gruptan ${mesafeMetni(u.mesafeM)} uzaklaştın</strong> <span>Gruptakiler de bunu görüyor.</span>`
                    : `<strong>⚠️ ${kacis(u.adSoyad)} gruptan ${mesafeMetni(u.mesafeM)} uzakta</strong>`}</div>`)
            ].join('');
            const bant = $('guvenlikBandi');
            if (bant.dataset.html === html) return; // değişmeyen bant ekran okuyucuda tekrar okunmasın
            bant.dataset.html = html;
            bant.innerHTML = html;
            document.body.classList.toggle('has-sos', guncel.acilDurumlar.length > 0);
            s.harita.invalidateSize();
        }

        function isaretleriCiz() {
            const acik = guncel.acilDurumlar.filter(a => !a.benMi && a.lat !== null);
            acik.forEach(a => {
                if (isaretler[a.id]) { isaretler[a.id].setLatLng([a.lat, a.lng]); return; }
                isaretler[a.id] = L.marker([a.lat, a.lng], {
                    zIndexOffset: 2000,
                    icon: L.divIcon({ className: '', html: `<div class="sos-dot">🆘</div><div class="runner-label">${kacis(a.adSoyad.split(' ')[0])}</div>`, iconSize: [34, 34], iconAnchor: [17, 17] })
                }).addTo(s.harita);
            });
            Object.keys(isaretler).forEach(id => {
                if (!acik.some(a => a.id === Number(id))) { s.harita.removeLayer(isaretler[id]); delete isaretler[id]; }
            });
        }

        /** Uyarının ilk verildiği nokta: kişi hareket etse de yerinde kalır, uyarı bitince çarpıya basılana kadar gri durur */
        function ilkNoktalariCiz() {
            const hepsi = [...guncel.acilDurumlar, ...kapananlar].filter(a => a.ilkLat != null);
            hepsi.forEach(a => {
                const bitti = kapananlar.includes(a);
                let i = ilkNoktalar[a.id];
                if (!i) {
                    const saat = new Date(Date.now() - a.yasSn * 1000).toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' });
                    i = ilkNoktalar[a.id] = L.marker([a.ilkLat, a.ilkLng], {
                        zIndexOffset: 1500,
                        icon: L.divIcon({ className: '', html: `<div class="sos-first"><span>İlk uyarı: ${kacis(a.benMi ? 'Sen' : a.adSoyad.split(' ')[0])} ${saat}</span></div>`, iconSize: [22, 22], iconAnchor: [11, 11] })
                    }).addTo(s.harita);
                }
                i.getElement().firstChild.classList.toggle('is-ended', bitti);
            });
            Object.keys(ilkNoktalar).forEach(id => {
                if (!hepsi.some(a => a.id === Number(id))) { s.harita.removeLayer(ilkNoktalar[id]); delete ilkNoktalar[id]; }
            });
        }

        /** Sunucudan okur ya da bir işlem yapıp yeni durumu alır. Bu sırada yola çıkmış eski bir yanıt yenisini ezmez. */
        async function iste(yol, secenekler) {
            const benimSiram = ++sira;
            const yanit = await KeepUp.api(kok + yol, secenekler);
            if (benimSiram === sira) uygula(yanit);
            return yanit;
        }

        async function yokla() {
            if (s.durum() === 'PLANNED') return;
            if (!ilk && s.durum() !== 'ACTIVE' && !guncel.acilDurumlar.length) return;
            const bekleyen = sira;
            try {
                const yanit = await KeepUp.api(`${kok}/safety`);
                if (bekleyen === sira) uygula(yanit);
                ilk = false;
                // Takip kapalıyken verilen uyarının konumunu da güncel tut
                if (benim() && !s.konumum() && Date.now() - sonKonumYenileme > KONUM_YENILEME_MS) {
                    sonKonumYenileme = Date.now();
                    const k = await konumuOku();
                    if (k && benim()) await iste('/emergency', { method: 'POST', body: { lat: k[0], lng: k[1] } });
                }
            } catch (e) { /* tekrar denenecek */ }
        }

        // ---- Acil durum penceresi ----
        function acilPenceresi() {
            const n = guncel.uyariGorebilecekler;
            const kime = n ? `Uyarın ve konumun gruptaki <strong>${n} kişiye</strong> gösterilir. Canlı takip ekranı açık olanlar birkaç saniyede, diğerleri KeepUp'ı açınca görür. Birinin gördüğünden emin olmak için "Gördü" yazısını bekle.`
                : '<strong>Grupta uyarını görecek başka kimse yok.</strong>';
            const { pencere, kapat } = KeepUp.pencereAc('Acil Durum', `<div class="modal-form">
                <p class="sos-note"><strong>KeepUp yardım çağırmaz.</strong> Hayati tehlike varsa önce 112'yi ara.</p>
                <a class="sos-call" href="tel:112">📞 112'yi Ara</a>
                <p class="sos-coords">Konumun: <strong data-konum>aranıyor...</strong> <button type="button" data-kopyala hidden>Kopyala</button></p>
                <button type="button" class="btn-danger" data-gonder>🆘 Gruba Uyarı Gönder</button>
                <p class="modal-sub">${kime}${guncel.paylasimYolu ? ' Paylaştığın bağlantıyı açan yakının da görür.' : ''}</p>
                <button type="button" class="btn-secondary" data-mesaj>💬 Bir Yakınına Mesaj Yaz</button>
                <div class="form-error" role="alert"></div>
            </div>`);
            let konum = s.konumum();
            const goster = () => {
                pencere.querySelector('[data-konum]').textContent = konum ? koordinatMetni(konum[0], konum[1]) : 'alınamadı';
                pencere.querySelector('[data-kopyala]').hidden = !konum;
            };
            const okunan = konum ? Promise.resolve(konum) : konumuOku();
            okunan.then(k => { konum = konum || k; goster(); });
            if (konum) goster();

            pencere.querySelector('[data-kopyala]').addEventListener('click', () => kopyala(koordinatMetni(konum[0], konum[1]), 'Konumun kopyalandı.'));
            pencere.querySelector('[data-mesaj]').addEventListener('click', () => {
                const metin = 'Acil durumdayım, bana ulaşmaya çalış.' + (konum
                    ? ` Konumum: ${koordinatMetni(konum[0], konum[1])} https://www.openstreetmap.org/?mlat=${konum[0].toFixed(5)}&mlon=${konum[1].toFixed(5)}#map=17/${konum[0].toFixed(5)}/${konum[1].toFixed(5)}` : '');
                gonder({ text: metin }, () => { window.location.href = 'sms:?&body=' + encodeURIComponent(metin); });
            });
            pencere.querySelector('[data-gonder]').addEventListener('click', async e => {
                const dugme = e.currentTarget;
                dugme.disabled = true;
                try {
                    // Konum beklenmez: uyarı hemen gider, konum sonra bulunursa eklenir
                    await iste('/emergency', { method: 'POST', body: konum ? { lat: konum[0], lng: konum[1] } : {} });
                    kapat();
                    KeepUp.bildirim('Uyarın gruba gönderildi.');
                    if (!konum) okunan.then(k => { if (k && benim()) iste('/emergency', { method: 'POST', body: { lat: k[0], lng: k[1] } }).catch(() => {}); });
                } catch (hata) {
                    pencere.querySelector('.form-error').textContent =
                        `Uyarı gönderilemedi: ${hata.durum ? hata.message : 'internet bağlantısı yok.'} 112'yi internet olmadan da arayabilirsin.`;
                    dugme.disabled = false;
                }
            });
        }

        async function uyariyiKapat() {
            if (!confirm('Gruba, uyarını kapattığın bildirilir ve konumun uyarıdan silinir. Ekranı açık olanlar ilk uyarı noktanı kendileri kapatana kadar görebilir. Uyarı kapatılsın mı?')) return;
            try { await iste('/emergency', { method: 'DELETE' }); } catch (e) { KeepUp.bildirim(e.message, 'error'); }
        }

        // ---- Yakınla paylaşma penceresi ----
        const adres = () => window.location.origin + guncel.paylasimYolu;
        const baglantiyiGonder = () => gonder({ title: 'KeepUp', text: 'Canlı konumumu buradan izleyebilirsin:', url: adres() },
            () => kopyala(adres(), 'Bağlantı kopyalandı. Yakınına gönderebilirsin.'));

        function paylasimPenceresi() {
            const acik = !!guncel.paylasimYolu;
            const { pencere, kapat } = KeepUp.pencereAc(acik ? 'Konumun Paylaşılıyor' : 'Konumunu Yakınınla Paylaş', `<div class="modal-form">
                ${acik ? '' : '<p>Bir bağlantı oluşturulur, onu istediğin kişiye sen gönderirsin. Açmak için KeepUp üyeliği gerekmez.</p>'}
                <ul class="delete-list">
                    <li><strong>Kim görür:</strong> bağlantıyı bilen herkes. Yalnızca güvendiğin birine gönder.</li>
                    <li><strong>Ne görür:</strong> ilk adını, canlı konumunu, gittiğin mesafeyi ve varsa acil durum uyarını. Rotan ve gruptakiler görünmez.</li>
                    <li><strong>Ne zaman biter:</strong> "Durdur"a basınca, aktiviteni bitirince, gruptan ayrılınca ya da etkinlik kapanınca. Yalnızca acil durum uyarın açıksa, sen uyarıyı kapatana kadar (en çok 24 saat) sürer.</li>
                </ul>
                ${acik ? `<input type="text" readonly aria-label="Bağlantı" value="${kacis(adres())}">` : ''}
                <div class="form-error" role="alert"></div>
                <div class="modal-footer">${acik
                    ? '<button type="button" class="btn-danger" data-durdur>Durdur</button><button type="button" class="btn-primary" data-gonder>Bağlantıyı Gönder</button>'
                    : '<button type="button" class="btn-secondary" data-kapat>Vazgeç</button><button type="button" class="btn-primary" data-olustur>Bağlantı Oluştur</button>'}</div>
            </div>`);
            const calistir = async (e, is) => {
                e.currentTarget.disabled = true;
                const dugme = e.currentTarget;
                try { await is(); } catch (hata) { pencere.querySelector('.form-error').textContent = hata.message; dugme.disabled = false; }
            };
            const bagla = (secici, f) => { const d = pencere.querySelector(secici); if (d) d.addEventListener('click', f); };
            bagla('[data-gonder]', baglantiyiGonder);
            bagla('[data-olustur]', e => calistir(e, async () => {
                const { paylasimYolu } = await KeepUp.api(`${kok}/location-share`, { method: 'POST' });
                sira++;
                uygula({ ...guncel, paylasimYolu });
                kapat();
                paylasimPenceresi(); // tarayıcı paylaşma menüsünü yalnızca yeni bir dokunuşla açar
            }));
            bagla('[data-durdur]', e => calistir(e, async () => {
                await KeepUp.api(`${kok}/location-share`, { method: 'DELETE' });
                sira++;
                uygula({ ...guncel, paylasimYolu: null });
                kapat();
                KeepUp.bildirim('Paylaşım durdu, bağlantı artık çalışmıyor.');
            }));
        }

        $('acilBtn').addEventListener('click', acilPenceresi);
        $('paylasBtn').addEventListener('click', paylasimPenceresi);
        $('guvenlikBandi').addEventListener('click', e => {
            const d = e.target.closest('[data-is]');
            if (!d) return;
            const id = Number(d.dataset.id);
            const a = guncel.acilDurumlar.find(x => x.id === id);
            if (d.dataset.is === 'kapat') uyariyiKapat();
            else if (d.dataset.is === 'kaldir') { kapananlar = kapananlar.filter(k => k.id !== id); bandiCiz(); ilkNoktalariCiz(); }
            else if (!a) return;
            else if (d.dataset.is === 'goster') s.haritadaGoster([a.lat, a.lng]);
            else if (d.dataset.is === 'ayrinti') {
                if (!acikAyrintilar.delete(id)) acikAyrintilar.add(id);
                bandiCiz();
                $('guvenlikBandi').querySelector(`[data-is="ayrinti"][data-id="${id}"]`).focus();
            }
            else if (d.dataset.is === 'kopyala') kopyala(koordinatMetni(a.lat, a.lng), 'Konum kopyalandı.');
            else if (d.dataset.is === 'gordum') iste(`/emergency/${a.id}/seen`, { method: 'POST' }).catch(h => KeepUp.bildirim(h.message, 'error'));
        });
        yokla();
        setInterval(yokla, YOKLAMA_MS);
    };
})();
