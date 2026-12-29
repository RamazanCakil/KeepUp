import { Feather } from '@expo/vector-icons';
import { useKeepAwake } from 'expo-keep-awake';
import { router, useFocusEffect, useLocalSearchParams, useNavigation, usePreventRemove } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { useCallback, useEffect, useRef, useState } from 'react';
import { AppState, Linking, Modal, Platform, Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api, ApiHatasi, hataMetni } from '@/api/istemci';
import type { Acil, AcilKisi, Aktivite, ApiYaniti, CanliKonum, Etkinlik, EtkinlikDurumYaniti } from '@/api/tipler';
import { useBildirim } from '@/bilesenler/Bildirim';
import { Harita } from '@/bilesenler/Harita';
import type { HaritaRef } from '@/bilesenler/haritaKuyrugu';
import { Avatar, Buton, Yazi, Yukleniyor } from '@/bilesenler/temel';
import { AktiviteTakibi, rotaSimulasyonu, tempoMetni, type KonumOkumasi } from '@/konum/aktiviteTakibi';
import { AcilPenceresi } from '@/guvenlik/AcilPenceresi';
import { GuvenlikBandi } from '@/guvenlik/GuvenlikBandi';
import { acilKonumu, ilkNokta, UYARI_KALDIRMA_SORUSU } from '@/guvenlik/metinler';
import { paylasimAdresi } from '@/guvenlik/paylasimAdresi';
import { PaylasimPenceresi } from '@/guvenlik/PaylasimPenceresi';
import { useGuvenlik } from '@/guvenlik/useGuvenlik';
import { yerelUyariIzni } from '@/guvenlik/yerelUyari';
import { konumIzle, KonumIzniYok } from '@/konum/konumIzleme';
import { gunAy, ilkAd, km, saat, sureyiBicimlendir, tarihAyristir } from '@/ortak/bicim';
import { onayla } from '@/ortak/diyalog';
import { gruptanAyril, useAyrilinca, type AyrilmaSonucu } from '@/ortak/gruptanAyril';
import { haversineKm, koordinatlariAyristir, seyrelt } from '@/ortak/harita';
import { useAralik, useVeri } from '@/ortak/kancalar';
import { useOturum } from '@/oturum/Oturum';
import { gecis, renk } from '@/tema';

const SIM_CARPANI = 10;
const SIM_HIZ_KMSA = { RUNNING: 10, CYCLING: 20, HIKING: 4.5, WALKING: 5 };
const GONDERIM_ARALIGI_MS = 2500;
const DURURKEN_GONDERIM_MS = 20_000; // duran kişi haritadan kaybolmasın

export default function CanliAktivite() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const sayfa = useVeri(async () => {
    const durum = await api<EtkinlikDurumYaniti>(`/api/events/${id}/status`);
    return { durum, etkinlik: await api<Etkinlik>(`/api/events/${id}`) };
  }, id);
  // Veri ekran öne geldikçe yenilenir; süren takip bundan etkilenmesin diye ilk hali kullanılır
  const [ilk, setIlk] = useState<typeof sayfa.veri>(null);
  if (!ilk && sayfa.veri) setIlk(sayfa.veri);
  if (!ilk) return <View style={{ flex: 1, justifyContent: 'center' }}><Yukleniyor hata={sayfa.hata} tekrar={sayfa.oku} />{sayfa.hata && <Buton tur="metin" yazi="Geri dön" onPress={() => router.back()} />}</View>;
  return <Canli etkinlik={ilk.etkinlik} ilkDurum={ilk.durum} />;
}

type Asama = 'bekliyor' | 'takipte' | 'kaydediliyor' | 'kaydedilemedi' | 'bitti';
type Ozet = { aktiviteId: number; bitiseUlasildi: boolean; mesafe: string; sure: string; hiz: string; tempo: string };

function Canli({ etkinlik, ilkDurum }: { etkinlik: Etkinlik; ilkDurum: EtkinlikDurumYaniti }) {
  const id = etkinlik.id;
  const { ben } = useOturum();
  const bildir = useBildirim();
  const kenar = useSafeAreaInsets();
  const navigation = useNavigation();
  const harita = useRef<HaritaRef>(null);
  const [rota] = useState(() => koordinatlariAyristir(etkinlik.rota.rotaKoordinatlariJson));

  const [durum, setDurum] = useState(ilkDurum.durum);
  const [asama, setAsamaDurumu] = useState<Asama>(ilkDurum.bitirdiMi ? 'bitti' : 'bekliyor');
  const [ozet, setOzet] = useState<Ozet | null>(null);
  const [digerleri, setDigerleri] = useState<CanliKonum[]>([]);
  const [gps, setGps] = useState('-');
  const [, ciz] = useState(0);

  // Konumlar arka planda da gelir; hesaplar bu yüzden ekranın çizilmesini beklemez, ref'lerde tutulur
  const asamaRef = useRef(asama);
  const takip = useRef<AktiviteTakibi>(null);
  if (!takip.current) takip.current = new AktiviteTakibi(rota);
  const t = takip.current;
  const baslangic = useRef(0);
  const bitisSaniyesi = useRef<number | null>(null);
  const bitiseUlasildi = useRef(false);
  const simulasyon = useRef(false);
  const durdur = useRef<(() => void) | null>(null);
  const sonGonderim = useRef(0);
  const monteEdili = useRef(true);
  const asamaAyarla = (a: Asama) => { asamaRef.current = a; setAsamaDurumu(a); };

  useKeepAwake();
  const saniye = () => bitisSaniyesi.current ?? (baslangic.current ? ((Date.now() - baslangic.current) / 1000) * (simulasyon.current ? SIM_CARPANI : 1) : 0);
  const izlemeyiDurdur = () => { durdur.current?.(); durdur.current = null; };
  useEffect(() => { monteEdili.current = true; return () => { monteEdili.current = false; asamaRef.current = 'bitti'; izlemeyiDurdur(); }; }, []);

  const suruyor = asama === 'takipte' || asama === 'kaydediliyor' || asama === 'kaydedilemedi';
  usePreventRemove(suruyor, async ({ data }) => {
    if (await onayla('Takip sürüyor', 'Şimdi çıkarsan bu aktivite kaydedilmez. Yine de çıkılsın mı?', 'Çık', true)) {
      izlemeyiDurdur();
      asamaAyarla('bekliyor');
      setTimeout(() => navigation.dispatch(data.action), 0); // engel kalktıktan sonra
    }
  });

  // Gruptan ayrılınca konum paylaşımı hemen durur. Ekran, çıkış engeli (usePreventRemove) kalktıktan sonra kapanır.
  const [ayrildi, setAyrildi] = useState<AyrilmaSonucu | null>(null);
  const cikildi = (etkinlikSilindi: boolean) => {
    izlemeyiDurdur();
    if (!ozet) asamaAyarla('bekliyor');
    setAyrildi({ etkinlikSilindi });
  };
  useAyrilinca(id, (s) => cikildi(s.etkinlikSilindi));
  useFocusEffect(useCallback(() => { // üstte sohbet açıksa oradan yönlendirilir
    if (!ayrildi || ozet) return;
    if (ayrildi.etkinlikSilindi) router.dismissTo('/rotalar');
    else router.dismissTo({ pathname: '/events/[id]', params: { id: String(id) } });
  }, [ayrildi]));
  const ayril = async () => {
    try { await gruptanAyril(etkinlik, ben?.id, durum); } catch (e) { bildir(hataMetni(e), 'hata'); }
  };

  // Acil durum uyarıları, yakınla paylaşma ve gruptan uzaklaşma
  const { guvenlik, guncel: guvenlikRef, kapananlar, kapananiKaldir, iste, paylasimAyarla, arkaPlandaYokla } = useGuvenlik(id, durum, () => asamaRef.current === 'takipte', !!ayrildi);
  const [pencere, setPencere] = useState<'acil' | 'mesaj' | 'paylas' | null>(null);
  // Acil durum numaraları; internet kesilse de elde olsun diye baştan okunur, numara ekranından dönünce yenilenir
  const kisiler = useVeri(() => api<AcilKisi[]>('/api/users/me/emergency-contacts'), 'numaralar').veri;
  const [haritaAcik, setHaritaAcik] = useState(false); // "Haritada Göster" bekleme katmanını kaldırır
  const konumum = asama === 'takipte' && t.iz.length ? t.iz[t.iz.length - 1] : null;
  const acilIsaretleri = () => ({
    tur: 'acil' as const,
    kisiler: guvenlikRef.current.acilDurumlar.flatMap((a) => { const k = a.benMi ? null : acilKonumu(a); return k ? [{ ad: ilkAd(a.adSoyad), konum: k }] : []; }),
    ilkler: [...guvenlikRef.current.acilDurumlar, ...kapananlar].flatMap((a) => {
      const k = ilkNokta(a);
      const verildi = new Date(Date.now() - a.yasSn * 1000);
      return k ? [{ yazi: `İlk uyarı: ${a.benMi ? 'Sen' : ilkAd(a.adSoyad)} ${String(verildi.getHours()).padStart(2, '0')}:${String(verildi.getMinutes()).padStart(2, '0')}`, konum: k, bitti: kapananlar.includes(a) }] : [];
    }),
  });
  useEffect(() => { harita.current?.komut(acilIsaretleri()); }, [guvenlik, kapananlar]);
  const gordum = async (a: Acil) => { try { await iste(`/emergency/${a.id}/seen`, 'POST'); } catch (e) { bildir(hataMetni(e), 'hata'); } };
  const gizle = async (a: Acil) => {
    if (!(await onayla('Uyarı kaldırılsın mı?', UYARI_KALDIRMA_SORUSU, 'Kaldır'))) return;
    try { await iste(`/emergency/${a.id}/dismiss`, 'POST'); } catch (e) { bildir(hataMetni(e), 'hata'); }
  };
  const uyarimiKapat = async () => {
    if (!(await onayla('Uyarı kapatılsın mı?', 'Gruba, uyarını kapattığın bildirilir ve uyarıdaki canlı konumun silinir. Düğmeye bastığın yer gruptakilere bildirimde görünmeye devam eder; aktivite bitince oradan silebilirsin.', 'Uyarıyı Kapat'))) return;
    try { await iste('/emergency', 'DELETE'); } catch (e) { bildir(hataMetni(e), 'hata'); }
  };

  // Durum sorgusu saati gelen etkinliği sunucuda başlatır
  useAralik(async () => {
    try {
      const s = await api<EtkinlikDurumYaniti>(`/api/events/${id}/status`);
      if (!s.katilimciMi) { cikildi(false); return; } // başka bir cihazdan ayrılmış
      if (s.durum === 'CANCELLED') { router.dismissTo({ pathname: '/events/[id]', params: { id: String(id) } }); return; }
      setDurum(s.durum);
      if (s.bitirdiMi && asamaRef.current === 'bekliyor') asamaAyarla('bitti');
    } catch (e) { if (e instanceof ApiHatasi && e.durum === 404) cikildi(true); /* diğer hatalar: tekrar denenecek */ }
  }, ayrildi ? null : 5000);
  useAralik(() => ciz((n) => n + 1), 1000);
  useAralik(async () => {
    try {
      const { veri } = await api<ApiYaniti<CanliKonum[]>>(`/api/events/${id}/live-locations`);
      const kisiler = (veri ?? []).filter((k) => k.kullaniciId !== ben?.id);
      setDigerleri(kisiler);
      harita.current?.komut({ tur: 'digerleri', kisiler: kisiler.map((k) => ({ id: k.kullaniciId, ad: ilkAd(k.adSoyad || k.kullaniciAdi), konum: [k.lat, k.lng] })) });
    } catch { /* tekrar denenecek */ }
  }, durum === 'ACTIVE' ? 4000 : null);
  // Uygulama arka plandayken haritaya gönderilenler kaybolabilir: öne gelince izin tamamını yeniden çiz
  useEffect(() => {
    const abonelik = AppState.addEventListener('change', (d) => {
      const iz = takip.current?.iz;
      if (d === 'active' && iz?.length) harita.current?.komut({ tur: 'ben', konum: iz[iz.length - 1], iz });
    });
    return () => abonelik.remove();
  }, []);

  const bitir = async () => {
    izlemeyiDurdur();
    const sn = Math.round(saniye());
    bitisSaniyesi.current = sn;
    asamaAyarla('kaydediliyor');
    const ort = `${(sn > 0 ? t.mesafeKm / (sn / 3600) : 0).toFixed(1)} km/sa`;
    const tempo = tempoMetni(sn, t.mesafeKm);
    try {
      const { veri } = await api<ApiYaniti<Aktivite>>('/api/activities/finish', {
        method: 'POST',
        body: {
          etkinlikId: id, mesafeKm: Number(t.mesafeKm.toFixed(2)), sureSaniye: sn, ortHiz: ort, maksHiz: `${t.maksKmSa.toFixed(1)} km/sa`,
          tempo: t.mesafeKm >= 0.05 ? `${tempo} /km` : null, yukseklikKazanci: Math.round(t.yukseklikKazanci),
          rotaKoordinatlariJson: JSON.stringify(seyrelt(t.iz.length > 1 ? t.iz : rota, 3000)), rotaTamamlandi: bitiseUlasildi.current,
        },
      });
      asamaAyarla('bitti');
      setOzet({ aktiviteId: veri.id, bitiseUlasildi: bitiseUlasildi.current, mesafe: km(t.mesafeKm, 2), sure: sureyiBicimlendir(sn), hiz: ort, tempo });
    } catch (e) {
      asamaAyarla('kaydedilemedi');
      bildir(`Kaydedilemedi: ${hataMetni(e)}`, 'hata');
    }
  };

  const konumGeldi = (okuma: KonumOkumasi) => {
    if (asamaRef.current !== 'takipte') return;
    if (!simulasyon.current && okuma.dogruluk != null) setGps(`±${Math.round(okuma.dogruluk)}m`);
    arkaPlandaYokla();
    const ilerledi = t.konumAlindi(okuma);
    if (ilerledi) {
      harita.current?.komut({ tur: 'ben', konum: [okuma.lat, okuma.lng] });
      if (t.bitiseUlasildiMi) { bitiseUlasildi.current = true; bitir(); return; }
    } else {
      const son = t.iz[t.iz.length - 1];
      if (!son || haversineKm(son, [okuma.lat, okuma.lng]) > 0.01) return; // kötü sinyal ya da sıçrama
    }
    if (Date.now() - sonGonderim.current >= (ilerledi ? GONDERIM_ARALIGI_MS : DURURKEN_GONDERIM_MS)) {
      sonGonderim.current = Date.now();
      api(`/api/events/${id}/live-locations`, { method: 'POST', body: { lat: okuma.lat, lng: okuma.lng, rakim: okuma.rakim ?? null, hiz: t.anlikKmSa, mesafeKm: Number(t.mesafeKm.toFixed(2)), ilerlemeYuzdesi: t.ilerlemeYuzdesi } })
        .catch(() => {}); // ağ hatası: sonraki konumda tekrar
    }
  };

  const baslat = async (simMi: boolean) => {
    simulasyon.current = simMi;
    baslangic.current = Date.now();
    setGps(simMi ? 'SİM' : 'aranıyor');
    asamaAyarla('takipte');
    if (simMi) {
      const konumlar = rotaSimulasyonu(rota, () => ((SIM_HIZ_KMSA[etkinlik.aktiviteTuru] * (0.85 + Math.random() * 0.3)) / 3600) * SIM_CARPANI);
      const adim = () => { const k = konumlar.next(); if (!k.done) konumGeldi({ lat: k.value[0], lng: k.value[1], saniye: saniye() }); };
      const z = setInterval(adim, 1000);
      durdur.current = () => clearInterval(z);
      adim();
      return;
    }
    try {
      const birak = await konumIzle(({ coords: c, timestamp }) => {
        // Süre konumun ölçüldüğü andan hesaplanır: arka planda konumlar toplu gelebilir. Eski (önbellekteki) konum sayılmaz.
        const sn = (timestamp - baslangic.current) / 1000;
        if (sn >= 0) konumGeldi({ lat: c.latitude, lng: c.longitude, hizMs: c.speed, rakim: c.altitude, dogruluk: c.accuracy, saniye: sn });
      });
      if (monteEdili.current && asamaRef.current === 'takipte') { durdur.current = birak; yerelUyariIzni(); }
      else birak();
    } catch (e) {
      baslangic.current = 0;
      setGps('-');
      asamaAyarla('bekliyor');
      if (e instanceof KonumIzniYok) {
        if (Platform.OS !== 'web' && (await onayla('Konum izni gerekli', 'Mesafeni ölçebilmek için KeepUp\'a konum izni ver.', 'Ayarları Aç'))) Linking.openSettings();
        else bildir('Konum izni verilmedi.', 'hata');
      } else bildir('Konum alınamadı. Telefonunun konum servisini açıp tekrar dene.', 'hata');
    }
  };

  const bitisiOnayla = async () => {
    if (asama === 'kaydedilemedi') { bitir(); return; }
    const mesaj = t.ilerlemeYuzdesi >= 85 ? 'Aktiviten kaydedilsin mi?' : `Henüz bitiş noktasına ulaşmadın (%${t.ilerlemeYuzdesi}). Yine de bitirip kaydedilsin mi?`;
    if (await onayla('Aktiviteyi bitir', mesaj, 'Bitir ve kaydet') && asamaRef.current === 'takipte') bitir();
  };
  const simdiBaslat = async () => {
    try { await api(`/api/events/${id}/start`, { method: 'POST' }); setDurum('ACTIVE'); } catch (e) { bildir(hataMetni(e), 'hata'); }
  };
  // Çarpı: bitiş ekranı kapanır, harita açık kalır ve ekran yeniden gelmez
  const bitisiKapat = () => {
    setOzet(null);
    setHaritaAcik(true);
    if (ayrildi) router.dismissTo(ayrildi.etkinlikSilindi ? '/rotalar' : { pathname: '/events/[id]', params: { id: String(id) } });
  };
  const gecmiseGit = () => { setOzet(null); router.dismissTo({ pathname: '/profil', params: { sekme: 'activities' } }); };

  const sn = saniye();
  const ortalama = sn > 0 ? t.mesafeKm / (sn / 3600) : 0;
  const kalanSn = etkinlik.baslangicZamani ? Math.floor((tarihAyristir(etkinlik.baslangicZamani).getTime() - Date.now()) / 1000) : 0;
  const katman = ozet || suruyor || haritaAcik ? null : asama === 'bitti' ? 'bitirdim' : durum === 'PLANNED' ? 'bekliyor' : durum === 'ACTIVE' ? 'hazir' : 'kapandi';
  const acilVar = durum === 'ACTIVE' && !guvenlik.acilDurumlar.some((a) => a.benMi);
  const paylasVar = !!guvenlik.paylasimYolu || (durum === 'ACTIVE' && asama !== 'bitti');
  const kalan = t.kalanKm < 1 ? `${Math.round(t.kalanKm * 1000)} m` : km(t.kalanKm, 2);

  return (
    <View style={{ flex: 1, backgroundColor: renk.gece }}>
      <StatusBar style="light" />
      <View style={[s.ust, { paddingTop: kenar.top + 8 }]}>
        <Pressable onPress={() => (router.canGoBack() ? router.back() : router.replace('/'))} hitSlop={12} accessibilityRole="button" accessibilityLabel="Geri"><Feather name="arrow-left" size={24} color="#fff" /></Pressable>
        <View style={[s.rozet, durum !== 'ACTIVE' && { backgroundColor: '#475569' }]}><View style={s.canliNokta} /><Yazi kalinlik="cokKalin" boyut={11} renkli="#fff">{durum === 'ACTIVE' ? 'CANLI' : durum === 'PLANNED' ? 'BEKLİYOR' : 'BİTTİ'}</Yazi></View>
        <Yazi kalinlik="kalin" boyut={15} renkli="#fff" numberOfLines={1} style={{ flex: 1 }}>{etkinlik.baslik}</Yazi>
        <Buton kucuk tur="canli" yazi={asama === 'kaydedilemedi' ? 'Tekrar kaydet' : 'Bitir 🏁'} onPress={bitisiOnayla} pasif={asama !== 'takipte' && asama !== 'kaydedilemedi'} bekliyor={asama === 'kaydediliyor'} />
      </View>

      <GuvenlikBandi guvenlik={guvenlik} kapananlar={kapananlar} kaldir={kapananiKaldir} konumum={konumum} gordum={gordum} gizle={gizle} mesaj={() => setPencere('mesaj')} uyarimiKapat={uyarimiKapat}
        goster={(k) => { setHaritaAcik(true); harita.current?.komut({ tur: 'merkez', konum: k, yakinlik: 16 }); }} />

      <View style={{ flex: 1 }}>
        <Harita ref={harita} ilkKomutlar={() => [
          { tur: 'rota', noktalar: rota, kesikli: true, sigdir: true },
          ...(t.iz.length ? [{ tur: 'ben' as const, konum: t.iz[t.iz.length - 1], iz: t.iz }] : []),
          acilIsaretleri(),
        ]} />
        <Pressable onPress={() => router.push({ pathname: '/chat/[id]', params: { id: String(id) } })} accessibilityRole="button" accessibilityLabel="Grup sohbeti" style={s.sohbet}><Yazi boyut={22}>💬</Yazi></Pressable>
        <View style={s.ilerleme} accessible accessibilityLabel={`Yüzde ${t.ilerlemeYuzdesi} tamamlandı, bitişe ${kalan}`}>
          <View style={s.cubuk}><View style={{ height: '100%', width: `${t.ilerlemeYuzdesi}%`, backgroundColor: renk.ana }} /></View>
          <Yazi kalinlik="orta" boyut={12} renkli="#fff">%{t.ilerlemeYuzdesi} • Bitişe <Yazi kalinlik="cokKalin" boyut={12} renkli="#fff">{kalan}</Yazi></Yazi>
        </View>
        {katman && (
          <ScrollView style={s.katman} contentContainerStyle={{ flexGrow: 1, justifyContent: 'center', padding: 20 }}>
            <View style={s.katmanKarti}>
              {(katman === 'bitirdim' || katman === 'kapandi') && <Carpi kapat={bitisiKapat} koyu />}
              {katman === 'bekliyor' && (
                <>
                  <Baslik ikon="⏳">Aktivite henüz başlamadı</Baslik>
                  {etkinlik.baslangicZamani && <Metin>Başlangıç: {gunAy(etkinlik.baslangicZamani)} {saat(etkinlik.baslangicZamani)}</Metin>}
                  <Yazi kalinlik="cokKalin" boyut={30} renkli={renk.ana}>{kalanSn > 0 ? sureyiBicimlendir(kalanSn) : 'Başlıyor...'}</Yazi>
                  <Metin>Saat geldiğinde canlı takip otomatik açılır. Bu ekranı açık bırakabilirsin.</Metin>
                  {etkinlik.organizator?.id === ben?.id && <Buton yazi="▶️ Şimdi Başlat (organizatör)" onPress={simdiBaslat} style={{ alignSelf: 'stretch' }} />}
                </>
              )}
              {katman === 'hazir' && (
                <>
                  <Baslik ikon="🚀">Aktivite başladı!</Baslik>
                  <Metin>Takibi başlattığında konumun gruptaki herkese canlı olarak görünür; mesafe, hız ve süren hesaplanır. Gruptan uzaklaşırsan sana ve gruba haber verilir.</Metin>
                  <Buton yazi="📍 GPS ile Takibi Başlat" onPress={() => baslat(false)} style={{ alignSelf: 'stretch' }} />
                  {ilkDurum.simulasyonAcik && <Buton tur="saydam" yazi="🧪 Test: Rota üzerinde simülasyon (10× hızlı)" onPress={() => baslat(true)} style={{ alignSelf: 'stretch' }} />}
                  <Metin>Bitiş noktasına ulaştığında aktivite otomatik tamamlanır ve geçmişine kaydedilir.</Metin>
                </>
              )}
              {(katman === 'bekliyor' || katman === 'hazir') && kisiler?.length === 0 && (
                <Buton tur="saydam" yazi="🆘 Acil durum numarası ekle" onPress={() => router.push('/acil-numaralar')} style={{ alignSelf: 'stretch' }} />
              )}
              {katman === 'bitirdim' && <><Baslik ikon="✅">Bu rotayı tamamladın</Baslik><Metin>Aktiviten geçmişine kaydedildi.</Metin><Buton yazi="Aktivite geçmişime git" onPress={gecmiseGit} /></>}
              {katman === 'kapandi' && <><Baslik ikon="🏁">Etkinlik tamamlandı</Baslik><Buton yazi="Rota detayına dön" onPress={() => router.dismissTo({ pathname: '/events/[id]', params: { id: String(id) } })} /></>}
            </View>
          </ScrollView>
        )}
      </View>

      <View style={{ paddingBottom: kenar.bottom + 8, paddingTop: 10, gap: 10 }}>
        <View style={s.satir}>
          <Olcu ad="KM" deger={t.mesafeKm.toFixed(2)} /><Olcu ad="SÜRE" deger={sureyiBicimlendir(sn)} /><Olcu ad="ANLIK KM/SA" deger={t.anlikKmSa.toFixed(1)} /><Olcu ad="ORT. KM/SA" deger={ortalama.toFixed(1)} />
        </View>
        {!guvenlik.acilDurumlar.length && <View style={s.satir}>
          <Olcu ad="TEMPO /KM" deger={tempoMetni(sn, t.mesafeKm)} renkli="#fbbf24" /><Olcu ad="MAKS KM/SA" deger={t.maksKmSa.toFixed(1)} renkli="#fb7185" /><Olcu ad="YÜKSELTİ M" deger={String(Math.round(t.yukseklikKazanci))} renkli="#a5b4fc" /><Olcu ad="GPS" deger={gps} renkli="#67e8f9" />
        </View>}
        {(acilVar || paylasVar) && (
          <View style={{ flexDirection: 'row', gap: 8, paddingHorizontal: 12 }}>
            {acilVar && <Buton tur="tehlike" yazi="🆘 Acil Durum" onPress={() => setPencere('acil')} style={{ flex: 1 }} />}
            {paylasVar && <Buton tur="saydam" yazi={guvenlik.paylasimYolu ? '📡 Paylaşılıyor' : '📡 Yakınımla Paylaş'} onPress={() => setPencere('paylas')} style={[{ flex: 1 }, !!guvenlik.paylasimYolu && { backgroundColor: '#0369a1' }]} />}
          </View>
        )}
        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ gap: 10, paddingHorizontal: 12 }}>
          {etkinlik.katilimcilar.map((k, i) => {
            const benMi = k.kullaniciId === ben?.id;
            const canli = benMi ? (asama === 'takipte' ? { mesafeKm: t.mesafeKm, ilerlemeYuzdesi: t.ilerlemeYuzdesi } : null) : digerleri.find((d) => d.kullaniciId === k.kullaniciId);
            return (
              <View key={k.kullaniciId ?? `y${i}`} style={[s.kisi, !canli && { opacity: 0.6 }]}>
                <Avatar url={k.avatarUrl} boyut={30} kisi={{ id: k.kullaniciId, ad: k.adSoyad }} />
                <View><Yazi kalinlik="kalin" boyut={12} renkli="#fff">{benMi ? 'Sen' : ilkAd(k.adSoyad)}</Yazi><Yazi boyut={11} renkli="#94a3b8">{canli ? `${km(canli.mesafeKm, 2)} • %${canli.ilerlemeYuzdesi ?? 0}` : 'çevrimdışı'}</Yazi></View>
              </View>
            );
          })}
        </ScrollView>
        {!guvenlik.acilDurumlar.length && <Buton kucuk tur="metinTehlike" yazi="Gruptan Ayrıl" onPress={ayril} pasif={asama === 'kaydediliyor' || !!ayrildi} style={{ alignSelf: 'center' }} />}
      </View>

      {(pencere === 'acil' || pencere === 'mesaj') && (
        <AcilPenceresi yalnizMesaj={pencere === 'mesaj'} kisiler={kisiler ?? []} baglanti={() => paylasimAdresi(guvenlikRef.current.paylasimYolu)} kapat={() => setPencere(null)} konum={konumum} gorebilecekler={guvenlik.uyariGorebilecekler} paylasimAcik={!!guvenlik.paylasimYolu}
          gonder={(k) => iste('/emergency', 'POST', k ? { lat: k[0], lng: k[1] } : {})} />
      )}
      {pencere === 'paylas' && <PaylasimPenceresi etkinlikId={id} yol={guvenlik.paylasimYolu} ayarla={paylasimAyarla} kapat={() => setPencere(null)} />}

      <Modal visible={!!ozet} transparent animationType="fade" onRequestClose={bitisiKapat}>
        {ozet && (
          <View style={s.perde}>
            <View style={s.bitis}>
              <Carpi kapat={bitisiKapat} />
              <Yazi boyut={52}>{ozet.bitiseUlasildi ? '🏆' : '🏁'}</Yazi>
              <Yazi kalinlik="cokKalin" boyut={22}>{ozet.bitiseUlasildi ? 'Rota tamamlandı!' : 'Aktivite kaydedildi'}</Yazi>
              <Yazi renkli={renk.soluk} style={{ textAlign: 'center' }}>Aktiviten otomatik olarak aktivite geçmişine kaydedildi.</Yazi>
              <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10, marginVertical: 8 }}>
                {[['Mesafe', ozet.mesafe], ['Süre', ozet.sure], ['Ort. Hız', ozet.hiz], ['Tempo', ozet.tempo]].map(([ad, deger]) => (
                  <View key={ad} style={s.bitisOlcu}><Yazi kalinlik="cokKalin" boyut={16} renkli={renk.anaKoyu}>{deger}</Yazi><Yazi boyut={11} renkli={renk.soluk}>{ad}</Yazi></View>
                ))}
              </View>
              <Buton yazi="📸 Fotoğraf ekle & akışta paylaş" onPress={() => { const aktiviteId = String(ozet.aktiviteId); setOzet(null); router.replace({ pathname: '/activities/[id]/share', params: { id: aktiviteId } }); }} style={{ alignSelf: 'stretch' }} />
              <Buton tur="metin" yazi="Aktivite geçmişime git" onPress={gecmiseGit} />
            </View>
          </View>
        )}
      </Modal>
    </View>
  );
}

const Carpi = ({ kapat, koyu }: { kapat: () => void; koyu?: boolean }) => (
  <Pressable onPress={kapat} accessibilityRole="button" accessibilityLabel="Kapat, haritaya dön" style={[s.carpi, koyu && { backgroundColor: 'rgba(255,255,255,0.12)' }]}><Feather name="x" size={22} color={koyu ? '#fff' : renk.gece} /></Pressable>
);
const Baslik = ({ ikon, children }: { ikon: string; children: string }) => <><Yazi boyut={44}>{ikon}</Yazi><Yazi kalinlik="cokKalin" boyut={20} renkli="#fff" style={{ textAlign: 'center' }}>{children}</Yazi></>;
const Metin = ({ children }: { children: React.ReactNode }) => <Yazi renkli="#cbd5e1" style={{ textAlign: 'center', lineHeight: 21 }}>{children}</Yazi>;
const Olcu = ({ ad, deger, renkli = '#fff' }: { ad: string; deger: string; renkli?: string }) => (
  <View style={{ flex: 1, alignItems: 'center' }}><Yazi kalinlik="cokKalin" boyut={20} renkli={renkli} numberOfLines={1} adjustsFontSizeToFit>{deger}</Yazi><Yazi boyut={10} renkli="#94a3b8" numberOfLines={1}>{ad}</Yazi></View>
);

const s = StyleSheet.create({
  ust: { flexDirection: 'row', alignItems: 'center', gap: 10, paddingHorizontal: 14, paddingBottom: 10 },
  rozet: { flexDirection: 'row', alignItems: 'center', gap: 5, backgroundColor: gecis.canli[0], borderRadius: 999, paddingHorizontal: 9, paddingVertical: 4 },
  canliNokta: { width: 7, height: 7, borderRadius: 4, backgroundColor: '#fff' },
  sohbet: { position: 'absolute', right: 12, top: 12, width: 48, height: 48, borderRadius: 24, backgroundColor: '#fff', alignItems: 'center', justifyContent: 'center' },
  ilerleme: { position: 'absolute', left: 12, right: 72, top: 12, backgroundColor: 'rgba(15,23,42,0.85)', borderRadius: 14, padding: 10, gap: 6, pointerEvents: 'none' },
  cubuk: { height: 6, borderRadius: 3, backgroundColor: 'rgba(255,255,255,0.2)', overflow: 'hidden' },
  katman: { ...StyleSheet.absoluteFill, backgroundColor: 'rgba(15,23,42,0.75)' },
  katmanKarti: { backgroundColor: '#1e293b', borderRadius: 24, padding: 22, gap: 12, alignItems: 'center' },
  carpi: { position: 'absolute', top: 10, right: 10, zIndex: 1, width: 44, height: 44, borderRadius: 22, backgroundColor: renk.zemin, alignItems: 'center', justifyContent: 'center' },
  satir: { flexDirection: 'row', paddingHorizontal: 8 },
  kisi: { flexDirection: 'row', alignItems: 'center', gap: 8, backgroundColor: 'rgba(255,255,255,0.08)', borderRadius: 14, paddingHorizontal: 10, paddingVertical: 7 },
  perde: { flex: 1, backgroundColor: 'rgba(15,23,42,0.75)', justifyContent: 'center', padding: 20 },
  bitis: { backgroundColor: '#fff', borderRadius: 26, padding: 24, gap: 8, alignItems: 'center' },
  bitisOlcu: { flexGrow: 1, flexBasis: '42%', alignItems: 'center', backgroundColor: renk.zemin, borderRadius: 14, padding: 12 },
});
