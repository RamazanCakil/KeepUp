/**
 * KeepUp - Ortak yardımcılar (tüm sayfalarda yüklenir)
 *  - api(): fetch + JSON + 401 olursa giriş sayfasına yönlendirme
 *  - requireLogin(): giriş yapılmamışsa /login?redirect=... adresine gönderir
 *  - toast(), escapeHtml(), drawRouteMap(), formatDuration(), haversineKm()
 */
(function () {
    'use strict';

    const KeepUp = window.KeepUp = window.KeepUp || {};
    const ben = window.KEEPUP || { girisYapildi: false };
    KeepUp.ben = ben;

    KeepUp.girisAdresi = function () {
        const suankiAdres = window.location.pathname + window.location.search + window.location.hash;
        return '/login?redirect=' + encodeURIComponent(suankiAdres);
    };

    /** Giriş yapılmamışsa login sayfasına yönlendirir ve false döner. */
    KeepUp.girisGerekli = function () {
        if (!ben.girisYapildi) {
            window.location.href = KeepUp.girisAdresi();
            return false;
        }
        return true;
    };

    /** JSON fetch yardımcısı. Hata durumunda Error(message) fırlatır. */
    KeepUp.api = async function (url, secenekler = {}) {
        const ayarlar = Object.assign({ method: 'GET', headers: {} }, secenekler);
        if (ayarlar.body && !(ayarlar.body instanceof FormData) && typeof ayarlar.body !== 'string') {
            ayarlar.body = JSON.stringify(ayarlar.body);
            ayarlar.headers['Content-Type'] = 'application/json';
        }
        const yanit = await fetch(url, ayarlar);
        if (yanit.status === 401) {
            window.location.href = KeepUp.girisAdresi();
            throw new Error('Giriş yapmalısınız.');
        }
        let veri = null;
        const metin = await yanit.text();
        try { veri = metin ? JSON.parse(metin) : null; } catch (e) { veri = metin; }
        if (!yanit.ok) {
            const mesaj = (veri && veri.mesaj) ? veri.mesaj : 'İşlem başarısız oldu (' + yanit.status + ').';
            throw Object.assign(new Error(mesaj), { durum: yanit.status });
        }
        return veri;
    };

    /**
     * Onay alıp gruptan çıkar. Ayrıldıysa gidilecek adresi, vazgeçildiyse ya da hata olduysa null döndürür.
     * etkinlik: { id, durum, organizatorMu, katilimciSayisi, kisiBekleniyor }
     */
    KeepUp.gruptanAyril = async function (etkinlik) {
        const satirlar = ['Gruptan ve grup sohbetinden ayrılmak istediğine emin misin?'];
        if (etkinlik.katilimciSayisi <= 1) satirlar.push('Grupta senden başka kimse yok: etkinlik ve sohbeti kalıcı olarak silinir.');
        else if (etkinlik.durum === 'COMPLETED') satirlar.push('Etkinlik bittiği için gruba tekrar katılamazsın.');
        else if (etkinlik.durum === 'CANCELLED') satirlar.push('Etkinlik iptal edildiği için gruba tekrar katılamazsın.');
        else if (etkinlik.organizatorMu && etkinlik.kisiBekleniyor) satirlar.push('Kişi sayısı henüz tamamlanmadığı için etkinlik iptal olur.');
        else if (etkinlik.organizatorMu) satirlar.push('Etkinlik iptal olmaz, organizatörlük sıradaki katılımcıya geçer.');
        if (etkinlik.durum === 'ACTIVE') satirlar.push('Canlı takibin sürüyorsa durur ve kaydedilmez. Kaydetmek istiyorsan önce "Bitir"e bas.');
        else if (etkinlik.durum === 'COMPLETED') satirlar.push('Aktivite geçmişindeki kaydın silinmez.');
        if (!confirm(satirlar.join('\n\n'))) return null;
        try {
            const yanit = await KeepUp.api(`/api/events/${etkinlik.id}/leave`, { method: 'POST' });
            return yanit.etkinlikSilindi ? '/routes' : `/events/${etkinlik.id}`;
        } catch (e) {
            KeepUp.bildirim(e.message, 'error');
            return null;
        }
    };

    /** Sayfadaki "Gruptan Ayrıl" düğmesini çalıştırır. guncel: sayfa açıldıktan sonra değişen bilgiler (canlı takip). */
    KeepUp.ayrilDugmesi = function (sonra, guncel = () => ({})) {
        const dugme = document.getElementById('ayrilBtn');
        if (!dugme) return;
        dugme.addEventListener('click', async () => {
            const g = guncel();
            if (g.mesgul) return; // aktivite şu an kaydediliyor
            const d = dugme.dataset;
            dugme.disabled = true;
            const adres = await KeepUp.gruptanAyril({ id: d.etkinlikId, durum: g.durum || d.durum, organizatorMu: d.organizator === 'true', katilimciSayisi: Number(d.kisi), kisiBekleniyor: d.kisiBekleniyor === 'true' });
            if (adres) sonra(adres);
            else dugme.disabled = false;
        });
    };

    /** Kişi sayısı bekleyen sayfa: sayı değişince ya da grup açılınca sayfayı yeniler. */
    KeepUp.kisiBekle = function () {
        const kutu = document.getElementById('kisiBekleme');
        if (!kutu) return;
        setInterval(async () => {
            if (document.hidden) return;
            try {
                const d = await KeepUp.api(`/api/events/${kutu.dataset.etkinlikId}/status`);
                if (!d.kisiBekleniyor || d.durum !== 'PLANNED' || d.katilimciSayisi !== Number(kutu.dataset.kisi)) location.reload();
            } catch (e) { /* bağlantı hatası: sonraki denemede tekrar */ }
        }, 10000);
    };

    /** Fotoğrafı göndermeden önce tarayıcıda küçültür: yükleme de hızlanır. Olmazsa aslı gider, sunucu küçültür. */
    async function fotografiKucult(dosya, enFazla) {
        if (dosya.type === 'image/gif' || typeof createImageBitmap === 'undefined') return dosya;
        try {
            const resim = await createImageBitmap(dosya, { imageOrientation: 'from-image' });
            const oran = enFazla / Math.max(resim.width, resim.height);
            if (oran >= 1) return dosya;
            const tuval = document.createElement('canvas');
            tuval.width = Math.round(resim.width * oran);
            tuval.height = Math.round(resim.height * oran);
            const c = tuval.getContext('2d');
            c.fillStyle = '#fff'; // saydam yerler siyah olmasın
            c.fillRect(0, 0, tuval.width, tuval.height);
            c.imageSmoothingQuality = 'high';
            c.drawImage(resim, 0, 0, tuval.width, tuval.height);
            resim.close();
            const kucuk = await new Promise(tamam => tuval.toBlob(tamam, 'image/jpeg', 0.82));
            return kucuk && kucuk.size < dosya.size ? kucuk : dosya;
        } catch (e) { return dosya; }
    }

    /** Fotoğraf yükler, URL döndürür. */
    KeepUp.gorselYukle = async function (dosya, avatarMi = false) {
        const fd = new FormData();
        fd.append('dosya', await fotografiKucult(dosya, avatarMi ? 400 : 1280), 'foto');
        const veri = await KeepUp.api('/api/upload' + (avatarMi ? '?avatar=true' : ''), { method: 'POST', body: fd });
        return veri.url;
    };

    KeepUp.logout = async function () {
        try { await fetch('/api/auth/logout', { method: 'POST' }); } catch (e) { /* yoksay */ }
        try { localStorage.removeItem('keepup_token'); localStorage.removeItem('keepup_user'); } catch (e) { /* yoksay */ }
        window.location.href = '/';
    };

    KeepUp.bildirim = function (mesaj, tur) {
        let kutu = document.getElementById('kuToastBox');
        if (!kutu) {
            kutu = document.createElement('div');
            kutu.id = 'kuToastBox';
            kutu.className = 'ku-toast-box';
            document.body.appendChild(kutu);
        }
        const t = document.createElement('div');
        t.className = 'ku-toast ' + (tur === 'error' ? 'ku-toast-error' : 'ku-toast-ok');
        t.textContent = mesaj;
        kutu.appendChild(t);
        setTimeout(() => t.classList.add('hide'), 3200);
        setTimeout(() => t.remove(), 3700);
    };

    KeepUp.htmlKacis = function (metin) {
        if (metin === null || metin === undefined) return '';
        return String(metin).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    };

    KeepUp.avatar = function (url) {
        return url && url.length > 0 ? url : '/images/avatar.svg';
    };

    /** Basınca kişinin profilini açan profil fotoğrafı (layout.html'deki avatarBagi parçasının JS karşılığı) */
    KeepUp.avatarBagi = function (id, url, ad, sinif) {
        const esc = KeepUp.htmlKacis;
        return `<a class="avatar-link" ${id ? `href="/users/id/${Number(id)}" aria-label="${esc(ad)} profili"` : ''}><img src="${esc(KeepUp.avatar(url))}" class="${sinif}" alt="" title="${esc(ad)}" onerror="this.onerror=null;this.src='/images/avatar.svg'"></a>`;
    };

    KeepUp.koordinatlariAyristir = function (json) {
        try {
            const noktalar = typeof json === 'string' ? JSON.parse(json) : json;
            return Array.isArray(noktalar) ? noktalar.filter(p => Array.isArray(p) && p.length >= 2) : [];
        } catch (e) { return []; }
    };

    /** Bir div içine rota haritası çizer. opts: { interactive, color, padding } */
    KeepUp.rotaHaritasiCiz = function (hedefOge, koordinatlar, ayarlar = {}) {
        if (!hedefOge || typeof L === 'undefined') return null;
        const noktalar = KeepUp.koordinatlariAyristir(koordinatlar);
        const etkilesimli = ayarlar.interactive !== false;
        if (ayarlar.uclariGizli && noktalar.length < 2) {
            hedefOge.classList.add('map-hidden');
            hedefOge.textContent = '🔒 Bu rota kısa olduğu için haritası gizli';
            return null;
        }
        const harita = L.map(hedefOge, {
            zoomControl: etkilesimli, attributionControl: etkilesimli,
            dragging: etkilesimli, scrollWheelZoom: false, doubleClickZoom: etkilesimli,
            touchZoom: etkilesimli, boxZoom: etkilesimli, keyboard: etkilesimli
        }).setView(noktalar.length ? noktalar[0] : [41.0082, 28.9784], 13);
        L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
            attribution: '© OpenStreetMap', maxZoom: 19
        }).addTo(harita);
        if (noktalar.length) {
            const cizgi = L.polyline(noktalar, { color: ayarlar.color || '#0284c7', weight: ayarlar.weight || 5, opacity: 0.95 }).addTo(harita);
            // Sunucu iki ucu kestiyse çizginin uçları gerçek başlangıç ve bitiş değildir
            if (!ayarlar.uclariGizli) {
                L.circleMarker(noktalar[0], { radius: 8, color: '#fff', weight: 3, fillColor: '#10b981', fillOpacity: 1 })
                    .addTo(harita).bindPopup('🟢 Başlangıç');
                L.circleMarker(noktalar[noktalar.length - 1], { radius: 8, color: '#fff', weight: 3, fillColor: '#ef4444', fillOpacity: 1 })
                    .addTo(harita).bindPopup('🏁 Bitiş');
            }
            harita.fitBounds(cizgi.getBounds(), { padding: [ayarlar.padding || 25, ayarlar.padding || 25] });
        }
        return harita;
    };

    /** Haritayı, öğe ekrana yaklaşınca çizer: görülmeyen haritaların resimleri boşuna inmesin. */
    KeepUp.gorununceCiz = function (oge, koordinatlar, ayarlar) {
        if (!('IntersectionObserver' in window)) { KeepUp.rotaHaritasiCiz(oge, koordinatlar, ayarlar); return; }
        const gozcu = new IntersectionObserver(kayitlar => {
            if (!kayitlar.some(k => k.isIntersecting)) return;
            gozcu.disconnect();
            KeepUp.rotaHaritasiCiz(oge, koordinatlar, ayarlar);
        }, { rootMargin: '400px' });
        gozcu.observe(oge);
    };

    /** Sayfadaki tüm [data-route-map] öğelerine harita çizer. */
    KeepUp.rotaHaritalariniBaslat = function () {
        document.querySelectorAll('[data-route-map]').forEach(oge => {
            if (oge.dataset.mapReady) return;
            oge.dataset.mapReady = '1';
            KeepUp.gorununceCiz(oge, oge.getAttribute('data-coords'), {
                interactive: oge.getAttribute('data-route-map') !== 'static',
                uclariGizli: oge.dataset.uclariGizli === 'true'
            });
        });
    };

    KeepUp.haversineKm = function (a, b) {
        const R = 6371, radyana = d => d * Math.PI / 180;
        const dLat = radyana(b[0] - a[0]), dLng = radyana(b[1] - a[1]);
        const x = Math.sin(dLat / 2) ** 2 + Math.cos(radyana(a[0])) * Math.cos(radyana(b[0])) * Math.sin(dLng / 2) ** 2;
        return R * 2 * Math.atan2(Math.sqrt(x), Math.sqrt(1 - x));
    };

    KeepUp.yolUzunluguKm = function (noktalar) {
        let d = 0;
        for (let i = 1; i < noktalar.length; i++) d += KeepUp.haversineKm(noktalar[i - 1], noktalar[i]);
        return d;
    };

    KeepUp.sureyiBicimlendir = function (toplamSaniye) {
        toplamSaniye = Math.max(0, Math.floor(toplamSaniye));
        const h = Math.floor(toplamSaniye / 3600), m = Math.floor((toplamSaniye % 3600) / 60), s = toplamSaniye % 60;
        const mm = String(m).padStart(2, '0'), ss = String(s).padStart(2, '0');
        return h > 0 ? `${h}:${mm}:${ss}` : `${mm}:${ss}`;
    };

    // ---------------- Bildirim zili ----------------

    const BILDIRIM_ARALIGI_MS = 45000;
    let sonBildirimSayisi = null;

    KeepUp.bildirimSayisiniOku = async function () {
        const rozet = document.getElementById('bildirimSayisi');
        if (!rozet) return;
        // KeepUp.api kullanılmaz: oturum bittiyse arka plandaki bu istek kimseyi giriş sayfasına atmasın
        const yanit = await fetch('/api/notifications/count');
        if (!yanit.ok) return;
        const { okunmamis, acilDurumlar } = await yanit.json();
        acilSeridiniGoster(acilDurumlar);
        rozet.hidden = okunmamis === 0;
        rozet.textContent = okunmamis > 9 ? '9+' : okunmamis;
        document.getElementById('bildirimZili').setAttribute('aria-label', okunmamis ? `Bildirimler, ${okunmamis} yeni` : 'Bildirimler');
        if (sonBildirimSayisi !== null && okunmamis > sonBildirimSayisi) KeepUp.bildirim('🔔 Yeni bildirimin var.');
        sonBildirimSayisi = okunmamis;
    };

    KeepUp.UYARI_KALDIRMA_SORUSU = 'Uyarı hâlâ açık, kişi iyi olduğunu henüz bildirmedi. Yalnızca senin ekranından kalkar; Bildirimler sayfasından yeniden açabilirsin. Kaldırılsın mı?';

    /** Gruplarından birinde acil durum uyarısı açıksa her sayfanın üstünde durur; çarpı yalnızca bu üyeden kaldırır. Canlı takip ekranının kendi bandı vardır. */
    function acilSeridiniGoster(uyarilar) {
        let serit = document.getElementById('acilSeridi');
        if (!uyarilar.length) { if (serit) serit.remove(); return; }
        if (!serit) {
            serit = document.createElement('div');
            serit.id = 'acilSeridi';
            serit.className = 'sos-strip';
            serit.setAttribute('role', 'alert');
            document.querySelector('.app-header').after(serit);
        }
        const html = uyarilar.map(u => `<div><a href="${u.benMi ? '/live/' + u.etkinlikId : `/events/${u.etkinlikId}/emergencies`}">🆘 ${u.benMi ? 'Acil durum uyarın hâlâ açık' : `<strong>${KeepUp.htmlKacis(u.adSoyad)}</strong> acil durum uyarısı verdi`}
            (${KeepUp.htmlKacis(u.etkinlikBasligi)}). <u>${u.benMi ? 'Uyarına git' : 'Konumunu gör'}</u></a>${u.benMi ? '' : `<button type="button" data-kaldir="${u.acilId}" data-etkinlik="${u.etkinlikId}" aria-label="Bu uyarıyı ekranımdan kaldır">✕</button>`}</div>`).join('');
        if (serit.dataset.html !== html) { serit.dataset.html = html; serit.innerHTML = html; }
        serit.onclick = async e => {
            const d = e.target.closest('[data-kaldir]');
            if (!d || !confirm(KeepUp.UYARI_KALDIRMA_SORUSU)) return;
            try {
                await KeepUp.api(`/api/events/${d.dataset.etkinlik}/emergency/${d.dataset.kaldir}/dismiss`, { method: 'POST' });
                await KeepUp.bildirimSayisiniOku();
            } catch (h) { KeepUp.bildirim(h.message, 'error'); }
        };
    }

    /** Sohbet ekrandayken o grubun "yeni mesaj" bildirimi okunmuş sayılır. */
    KeepUp.sohbetOkundu = function (etkinlikId) {
        if (document.visibilityState !== 'visible') return;
        fetch(`/api/events/${etkinlikId}/messages/read`, { method: 'POST' }).catch(() => {});
    };

    function bildirimleriIzle() {
        if (!ben.girisYapildi) return;
        const oku = () => { if (document.visibilityState === 'visible') KeepUp.bildirimSayisiniOku().catch(() => {}); };
        oku();
        setInterval(oku, BILDIRIM_ARALIGI_MS);
        document.addEventListener('visibilitychange', oku);
    }

    // ---------------- Gönderi etkileşimleri (akış + detay) ----------------

    KeepUp.begeniDegistir = async function (postId, buton) {
        if (!KeepUp.girisGerekli()) return;
        const sayacOgesi = buton.querySelector('.action-count');
        try {
            const veri = await KeepUp.api(`/api/posts/${postId}/like`, { method: 'POST' });
            buton.classList.toggle('liked', !!veri.benBegendim);
            if (sayacOgesi) sayacOgesi.textContent = veri.begeniSayisi;
        } catch (e) {
            KeepUp.bildirim(e.message, 'error');
        }
    };

    KeepUp.postBaglantisiniPaylas = function (postId) {
        const url = `${window.location.origin}/posts/${postId}`;
        if (navigator.share) {
            navigator.share({ title: 'KeepUp', text: 'Bu aktiviteye göz at!', url }).catch(() => {});
        } else if (navigator.clipboard) {
            navigator.clipboard.writeText(url).then(() => KeepUp.bildirim('Bağlantı panoya kopyalandı.'));
        } else {
            window.prompt('Bağlantıyı kopyalayın:', url);
        }
    };

    // ---------------- Fotoğraflar: akışta yana kaydırma ve tam ekran görüntüleyici ----------------

    /** Yana kayan şeridin sayacını ve oklarını, görünen fotoğrafa göre günceller. Görünen sırayı döndüren işlevi verir. */
    function seridiBagla(kutu, serit) {
        const adet = serit.children.length, sayac = kutu.querySelector('[data-foto-sayac]');
        const sira = () => Math.min(adet - 1, Math.max(0, Math.round(serit.scrollLeft / (serit.clientWidth || 1))));
        const guncelle = () => {
            const n = sira();
            if (sayac) sayac.textContent = `${n + 1} / ${adet}`;
            kutu.querySelectorAll('[data-foto-yon]').forEach(ok => { ok.hidden = ok.dataset.fotoYon === '-1' ? n === 0 : n === adet - 1; });
        };
        serit.addEventListener('scroll', guncelle, { passive: true });
        kutu.querySelectorAll('[data-foto-yon]').forEach(ok => ok.addEventListener('click', () =>
            serit.scrollTo({ left: (sira() + Number(ok.dataset.fotoYon)) * serit.clientWidth, behavior: 'smooth' })));
        guncelle();
        return sira;
    }

    /** Fotoğrafları tam ekran açar; yana kaydırınca diğerleri gelir. Telefonun geri tuşu yalnızca bu ekranı kapatır. */
    function fotografGoster(adresler, ilk, kapaninca) {
        const ekran = document.createElement('div');
        ekran.className = 'photo-viewer';
        ekran.setAttribute('role', 'dialog');
        ekran.setAttribute('aria-modal', 'true');
        ekran.setAttribute('aria-label', 'Fotoğraflar');
        ekran.innerHTML = `<div class="photo-track">${adresler.map((a, i) => `<div class="photo-slide"><img src="${KeepUp.htmlKacis(a)}" alt="Fotoğraf ${i + 1}"></div>`).join('')}</div>
            ${adresler.length > 1 ? `<div class="photo-viewer-count" data-foto-sayac></div>
            <button type="button" class="photo-arrow prev" data-foto-yon="-1" aria-label="Önceki fotoğraf">‹</button>
            <button type="button" class="photo-arrow next" data-foto-yon="1" aria-label="Sonraki fotoğraf">›</button>` : ''}
            <button type="button" class="photo-viewer-close" aria-label="Kapat">&times;</button>`;
        document.body.appendChild(ekran);
        const serit = ekran.querySelector('.photo-track');
        serit.scrollLeft = ilk * serit.clientWidth;
        const sira = seridiBagla(ekran, serit);
        const oncekiTasma = document.body.style.overflow;
        document.body.style.overflow = 'hidden';
        history.pushState({ fotograf: true }, '');

        const kapat = () => history.back(); // asıl kapanış popstate'te
        const kapandi = () => {
            const son = sira();
            window.removeEventListener('popstate', kapandi);
            document.removeEventListener('keydown', tus);
            document.body.style.overflow = oncekiTasma;
            ekran.remove();
            kapaninca(son);
        };
        const tus = e => {
            if (e.key === 'Escape') kapat();
            else if (e.key === 'ArrowLeft' || e.key === 'ArrowRight') {
                e.preventDefault();
                const n = sira() + (e.key === 'ArrowRight' ? 1 : -1);
                serit.scrollTo({ left: n * serit.clientWidth, behavior: 'smooth' });
            } else if (e.key === 'Tab') {
                const dugmeler = [...ekran.querySelectorAll('button')].filter(d => d.offsetParent);
                e.preventDefault();
                dugmeler[(dugmeler.indexOf(document.activeElement) + (e.shiftKey ? -1 : 1) + dugmeler.length) % dugmeler.length].focus();
            }
        };
        window.addEventListener('popstate', kapandi);
        document.addEventListener('keydown', tus);
        const kapatDugmesi = ekran.querySelector('.photo-viewer-close');
        kapatDugmesi.addEventListener('click', kapat, { once: true });
        ekran.addEventListener('click', e => { if (e.target.closest('.photo-slide') && e.target.tagName !== 'IMG') kapat(); });
        kapatDugmesi.focus();
    }

    function fotograflariBaslat() {
        document.querySelectorAll('[data-foto-galeri]:not([data-hazir])').forEach(galeri => {
            galeri.dataset.hazir = '1';
            const serit = galeri.querySelector('[data-foto-serit]');
            if (serit) seridiBagla(galeri, serit);
            const fotolar = [...galeri.querySelectorAll('[data-foto]')];
            fotolar.forEach((dugme, i) => dugme.addEventListener('click', () =>
                fotografGoster(fotolar.map(f => f.querySelector('img').getAttribute('src')), i, son => {
                    if (serit) serit.scrollLeft = son * serit.clientWidth;
                    fotolar[son].focus({ preventScroll: true });
                })));
        });
    }

    // ---------------- Akış: sayfanın sonuna yaklaşınca sonraki gönderiler ----------------

    function akisiSurdur() {
        const dugme = document.getElementById('dahaFazla'), liste = document.getElementById('postsStream');
        if (!dugme) return;
        const anahtar = 'keepup_akis:' + location.pathname + location.search;
        const kartSayisi = () => liste.querySelectorAll('article').length;
        let surenIstek = null;

        async function getir() {
            dugme.textContent = 'Yükleniyor...';
            try {
                const yanit = await fetch(dugme.href);
                if (!yanit.ok) throw new Error();
                const sayfa = new DOMParser().parseFromString(await yanit.text(), 'text/html');
                sayfa.querySelectorAll('#postsStream > article').forEach(kart => {
                    if (!liste.querySelector(`article[data-post-id="${kart.dataset.postId}"]`)) liste.appendChild(kart);
                });
                fotograflariBaslat();
                KeepUp.rotaHaritalariniBaslat();
                const sonraki = sayfa.getElementById('dahaFazla');
                if (sonraki) dugme.setAttribute('href', sonraki.getAttribute('href')); else dugme.remove();
                dugme.textContent = 'Daha fazla göster';
                return true;
            } catch (e) {
                dugme.textContent = 'Yüklenemedi, tekrar dene';
                return false;
            }
        }
        const dahaFazla = () => surenIstek ??= getir().finally(() => { surenIstek = null; });

        dugme.addEventListener('click', e => { e.preventDefault(); dahaFazla(); });
        if ('IntersectionObserver' in window) {
            const gozcu = new IntersectionObserver(async kayitlar => {
                if (!kayitlar.at(-1).isIntersecting) return;
                gozcu.unobserve(dugme);
                // Yeniden izlemeye başlayınca, düğme hâlâ yakındaysa bir sonraki parça da gelir
                if (await dahaFazla() && dugme.isConnected) gozcu.observe(dugme);
            }, { rootMargin: '1000px' });
            gozcu.observe(dugme);
        }

        // Bir gönderiden geri dönülünce liste kaldığı yerden devam etsin
        window.addEventListener('pagehide', () => {
            try { sessionStorage.setItem(anahtar, JSON.stringify({ kart: kartSayisi(), y: window.scrollY })); } catch (e) { /* yoksay */ }
        });
        if (performance.getEntriesByType('navigation')[0]?.type !== 'back_forward') return;
        let kalinan = null;
        try { kalinan = JSON.parse(sessionStorage.getItem(anahtar)); } catch (e) { /* yoksay */ }
        if (!kalinan || kalinan.kart <= kartSayisi()) return;
        (async () => {
            while (dugme.isConnected && kartSayisi() < kalinan.kart) if (!await dahaFazla()) return;
            window.scrollTo(0, kalinan.y);
        })();
    }

    // ---------------- Akış ve Rotalar filtreleri (fragments/layout.html > listeFiltresi) ----------------

    function filtreleriBaslat() {
        const form = document.getElementById('listeFiltresi');
        if (!form) return;
        form.addEventListener('submit', e => {
            e.preventDefault();
            const secilenler = new URLSearchParams([...new FormData(form)].filter(([, deger]) => deger));
            const adres = form.getAttribute('action') + (secilenler.size ? '?' + secilenler : '');
            window.location.href = secilenler.has('arkadaslar') && !ben.girisYapildi ? '/login?redirect=' + encodeURIComponent(adres) : adres;
        });
        // Geri tuşuyla dönülünce küçük düğme ve kutular, listelenen filtreyi göstersin
        window.addEventListener('pageshow', e => { if (e.persisted) { form.reset(); form.closest('details').open = false; } });
        const uc = form.elements.sirala.value;
        if (uc === 'baslangic' || uc === 'bitis') yakinaGoreSirala(uc);
    }

    /** Kartları, rotanın başlangıcı ya da bitişi bana en yakın olandan uzağa dizer. Konum bu cihazda kalır, sunucuya gönderilmez. */
    function yakinaGoreSirala(uc) {
        const liste = document.getElementById('postsStream'), durum = document.getElementById('filtreDurumu');
        const kartlar = [...liste.querySelectorAll('article')];
        if (!kartlar.length) return;
        const yaz = metin => { durum.textContent = metin; durum.hidden = !metin; };
        const alinamadi = neden => yaz(`${neden} Liste normal sırasıyla gösteriliyor.`);
        if (!('geolocation' in navigator) || !window.isSecureContext) return alinamadi('Bu tarayıcıda konum kullanılamıyor.');
        yaz('📍 Konumun alınıyor...');
        navigator.geolocation.getCurrentPosition(({ coords }) => {
            const benimYerim = [coords.latitude, coords.longitude];
            kartlar.map(kart => {
                const nokta = KeepUp.koordinatlariAyristir(kart.dataset.coords).at(uc === 'bitis' ? -1 : 0);
                return { kart, km: nokta ? KeepUp.haversineKm(benimYerim, nokta) : Infinity };
            }).sort((a, b) => a.km === b.km ? 0 : a.km - b.km).forEach(({ kart, km }) => {
                liste.appendChild(kart);
                if (km === Infinity) return;
                const satir = kart.querySelector('.distance-line');
                satir.textContent = `📍 ${uc === 'bitis' ? 'Bitişi' : 'Başlangıcı'} sana yaklaşık ${km < 1 ? '1 km\'den yakın' : km.toLocaleString('tr-TR', { maximumFractionDigits: km < 10 ? 1 : 0 }) + ' km'}`;
                satir.hidden = false;
            });
            yaz('');
        }, hata => alinamadi(hata.code === hata.PERMISSION_DENIED ? 'En yakını bulmak için konum izni gerekiyor.' : 'Konumun alınamadı.'),
        { timeout: 10000, maximumAge: 300000 });
    }

    // ---------------- Şikayet et / Engelle menüsü ([data-icerik-menusu] düğmeleri) ----------------

    const SIKAYET_TURLERI = { GONDERI: 'Gönderiyi', YORUM: 'Yorumu', MESAJ: 'Mesajı', ETKINLIK: 'Etkinliği', KULLANICI: 'Kullanıcıyı' };
    const SIKAYET_NEDENLERI = [
        ['SPAM', 'Spam veya reklam'],
        ['HAKARET', 'Hakaret, taciz veya nefret söylemi'],
        ['CINSEL', 'Cinsel içerik'],
        ['SIDDET', 'Şiddet veya tehlikeli davranış'],
        ['SAHTE', 'Sahte hesap ya da izinsiz kişisel bilgi'],
        ['DIGER', 'Başka bir neden']
    ];

    const pencereAc = KeepUp.pencereAc = function (baslik, govde) {
        const pencere = document.createElement('div');
        pencere.className = 'modal-overlay active';
        pencere.innerHTML = `<div class="modal-window" role="dialog" aria-modal="true" aria-label="${KeepUp.htmlKacis(baslik)}">
            <div class="modal-header"><h3>${KeepUp.htmlKacis(baslik)}</h3><button type="button" class="close-modal-btn" data-kapat aria-label="Kapat">&times;</button></div>
            ${govde}</div>`;
        const kapat = () => { pencere.remove(); document.removeEventListener('keydown', escIleKapat); };
        const escIleKapat = e => { if (e.key === 'Escape') kapat(); };
        pencere.addEventListener('click', e => { if (e.target === pencere || e.target.closest('[data-kapat]')) kapat(); });
        document.addEventListener('keydown', escIleKapat);
        document.body.appendChild(pencere);
        const ilk = pencere.querySelector('.modal-form button, .modal-form input');
        if (ilk) ilk.focus();
        return { pencere, kapat };
    };

    KeepUp.icerikMenusu = function (tur, hedefId, kullaniciId, ad) {
        if (!KeepUp.girisGerekli()) return;
        const { pencere, kapat } = pencereAc(ad, `<div class="modal-form">
            <button type="button" class="menu-row" data-sikayet>🚩 ${SIKAYET_TURLERI[tur]} şikayet et</button>
            <button type="button" class="menu-row" data-engelle>🚫 ${KeepUp.htmlKacis(ad)} adlı kişiyi engelle</button>
        </div>`);
        pencere.querySelector('[data-sikayet]').addEventListener('click', () => { kapat(); sikayetPenceresi(tur, hedefId); });
        pencere.querySelector('[data-engelle]').addEventListener('click', () => { kapat(); engellemePenceresi(kullaniciId, ad); });
    };

    function sikayetPenceresi(tur, hedefId) {
        const { pencere, kapat } = pencereAc(`${SIKAYET_TURLERI[tur]} Şikayet Et`, `<form class="modal-form">
            ${SIKAYET_NEDENLERI.map(([kod, yazi]) => `<label class="reason-row"><input type="radio" name="neden" value="${kod}" required> ${yazi}</label>`).join('')}
            <div class="form-group"><label for="sikayetAciklama">Eklemek istediğin (isteğe bağlı)</label><textarea id="sikayetAciklama" rows="3" maxlength="500"></textarea></div>
            <p class="modal-sub">Şikayet ettiğin kişi bunu senin yaptığını görmez.</p>
            <div class="form-error" role="alert"></div>
            <div class="modal-footer"><button type="button" class="btn-secondary" data-kapat>Vazgeç</button><button type="submit" class="btn-primary">Gönder</button></div>
        </form>`);
        const form = pencere.querySelector('form');
        form.addEventListener('submit', async e => {
            e.preventDefault();
            const buton = form.querySelector('[type=submit]');
            buton.disabled = true;
            try {
                const yanit = await KeepUp.api('/api/reports', {
                    method: 'POST', body: { tur, hedefId, neden: form.elements.neden.value, aciklama: form.querySelector('textarea').value }
                });
                kapat();
                KeepUp.bildirim(yanit.mesaj);
            } catch (hata) {
                form.querySelector('.form-error').textContent = hata.message;
                buton.disabled = false;
            }
        });
    }

    function engellemePenceresi(kullaniciId, ad) {
        const { pencere } = pencereAc('Kullanıcıyı Engelle', `<div class="modal-form">
            <p><strong>${KeepUp.htmlKacis(ad)}</strong> adlı kişiyi engellersen:</p>
            <ul class="delete-list">
                <li>Birbirinizin profilini, gönderilerini, yorumlarını, sohbet mesajlarını ve canlı konumunu görmezsiniz.</li>
                <li>Takipleşmeniz biter. Birbirinizin düzenlediği, henüz başlamamış etkinliklerden çıkarılırsınız.</li>
                <li>Ona haber verilmez. Engeli Profil → Profili Düzenle → "Engellediğim kişiler" bölümünden kaldırabilirsin.</li>
            </ul>
            <p class="modal-sub">Herkese açık gönderilerini, giriş yapmadan bakan biri yine görebilir.</p>
            <div class="form-error" role="alert"></div>
            <div class="modal-footer"><button type="button" class="btn-secondary" data-kapat>Vazgeç</button><button type="button" class="btn-danger" data-onayla>Engelle</button></div>
        </div>`);
        const buton = pencere.querySelector('[data-onayla]');
        buton.addEventListener('click', async () => {
            buton.disabled = true;
            try {
                await KeepUp.api(`/api/users/${kullaniciId}/block`, { method: 'POST' });
                // Bulunduğumuz sayfa o kişinin içeriğiyse artık açılmaz, akışa dönülür
                const sayfa = await fetch(window.location.href);
                if (sayfa.ok) window.location.reload(); else window.location.href = '/';
            } catch (hata) {
                pencere.querySelector('.form-error').textContent = hata.message;
                buton.disabled = false;
            }
        });
    }

    document.addEventListener('click', e => {
        const d = e.target.closest('[data-icerik-menusu]');
        if (d) KeepUp.icerikMenusu(d.dataset.icerikMenusu, Number(d.dataset.hedefId), Number(d.dataset.kullaniciId), d.dataset.ad);
    });

    document.addEventListener('DOMContentLoaded', () => {
        KeepUp.rotaHaritalariniBaslat();
        bildirimleriIzle();
        filtreleriBaslat();
        fotograflariBaslat();
        akisiSurdur();

        // Giriş gerektiren link/butonlar: data-require-login
        document.querySelectorAll('[data-require-login]').forEach(oge => {
            oge.addEventListener('click', e => {
                if (!ben.girisYapildi) { e.preventDefault(); KeepUp.girisGerekli(); }
            });
        });
        document.querySelectorAll('[data-logout]').forEach(oge => {
            oge.addEventListener('click', e => { e.preventDefault(); KeepUp.logout(); });
        });
    });
})();
