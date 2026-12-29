import { Image } from 'expo-image';
import { LinearGradient } from 'expo-linear-gradient';
import { router } from 'expo-router';
import { useState, type ReactElement } from 'react';
import { FlatList, Pressable, RefreshControl, ScrollView, StyleSheet, View } from 'react-native';
import { tamAdres } from '@/api/adres';
import { api, hataMetni } from '@/api/istemci';
import type { Aktivite, ApiYaniti, Etkinlik, Gorunurluk, Istatistik, Post, Profil, ProfilBolumu, ProfilRotasi } from '@/api/tipler';
import { useBildirim } from '@/bilesenler/Bildirim';
import { ayKisa, gun, km, saat, uzunTarih } from '@/ortak/bicim';
import { onayla } from '@/ortak/diyalog';
import { aktiviteleriAyir, etkinlikleriGrupla, type GecmisListesi } from '@/ortak/gecmis';
import { gpxIndir } from '@/ortak/gpx';
import { useVeri } from '@/ortak/kancalar';
import { gorunurlukEtiketi, GORUNURLUKLER } from '@/ortak/gorunurluk';
import { TURLER, turMetni } from '@/ortak/tur';
import { useGirisGerekli, useOturum } from '@/oturum/Oturum';
import { profilTemalari, renk } from '@/tema';
import { AcilirSecenekler, type Kutu } from './AcilirSecenekler';
import { DurumRozeti } from './DurumRozeti';
import { IcerikMenusu } from './IcerikMenusu';
import { SabitHarita } from './SabitHarita';
import { Avatar, Bilgi, BosDurum, Buton, Etiket, Kart, PremiumRozet, Yazi, Yukleniyor } from './temel';
import { YasalBaglantilar } from './Yasal';

export type ProfilSekmesi = 'activities' | 'routes' | 'stats' | 'events' | 'posts';
/** bolumler: sekme, bunlardan en az biri bakan kişiye açıksa görünür */
const SEKMELER: { ad: ProfilSekmesi; yazi: string; baskasinda?: string; bolumler?: ProfilBolumu[] }[] = [
  { ad: 'activities', yazi: '🏁 Aktivite Geçmişi', bolumler: ['ACTIVITIES'] },
  { ad: 'routes', yazi: '🗺️ Rotalarım', baskasinda: '🗺️ Rotaları', bolumler: ['ROUTES'] },
  { ad: 'stats', yazi: '📊 İstatistikler', bolumler: ['STATISTICS'] },
  { ad: 'events', yazi: '👥 Etkinlikler', bolumler: ['PLANNED_EVENTS', 'COMPLETED_EVENTS'] },
  { ad: 'posts', yazi: '📸 Gönderiler' },
];
const rotalaraGit = () => router.dismissTo('/rotalar');
const rotaCiz = () => router.push('/routes/create');

/** Hem kendi profilim hem başkalarının profili. Geçmişi, etkinlikleri, rotaları ve istatistikleri sahibinin seçtiği kişiler görür. */
export function ProfilSayfasi({ kullaniciId, sekme, sekmeDegis }: { kullaniciId: number; sekme?: string; sekmeDegis: (s: ProfilSekmesi) => void }) {
  const { ben, cikisYap } = useOturum();
  const girisGerekli = useGirisGerekli();
  const bildir = useBildirim();
  const [takipBekliyor, setTakipBekliyor] = useState(false);
  const [gecmis, setGecmis] = useState<GecmisListesi | null>(null); // null: dolu olan liste
  const benMi = ben?.id === kullaniciId;

  const sayfa = useVeri(async () => {
    const [{ veri: profil }, postlar, etkinlikler, aktiviteler, rotalar, { veri: istatistik }] = await Promise.all([
      api<ApiYaniti<Profil>>(`/api/users/${kullaniciId}/profile`),
      api<Post[]>(`/api/users/${kullaniciId}/posts`),
      api<Etkinlik[]>(`/api/users/${kullaniciId}/events`),
      benMi ? api<ApiYaniti<Aktivite[]>>('/api/activities/my').then((y) => y.veri) : api<Aktivite[]>(`/api/users/${kullaniciId}/activities`),
      api<ProfilRotasi[]>(`/api/users/${kullaniciId}/routes`),
      api<ApiYaniti<Istatistik | null>>(`/api/users/${kullaniciId}/statistics`),
    ]);
    return { profil, postlar, etkinlikler, aktiviteler, rotalar, istatistik };
  }, `${kullaniciId}-${ben?.id}`);
  if (!sayfa.veri) return <Yukleniyor hata={sayfa.hata} tekrar={sayfa.oku} />;

  const { profil: p, postlar, etkinlikler, aktiviteler, rotalar, istatistik } = sayfa.veri;
  const sekmeler = SEKMELER.filter((x) => !x.bolumler || x.bolumler.some((b) => p.acikBolumler.includes(b)));
  const aktif = sekmeler.find((x) => x.ad === sekme)?.ad ?? sekmeler[0].ad;

  const cik = async () => { if (await onayla('Çıkış yap', 'Bu telefondaki oturumun kapatılsın mı?', 'Çıkış Yap')) { router.dismissTo('/'); await cikisYap(); } };
  const takip = async () => {
    if (!girisGerekli()) return;
    setTakipBekliyor(true);
    try { await api(`/api/users/${kullaniciId}/follow`, { method: p.takipEdiliyorMu ? 'DELETE' : 'POST' }); await sayfa.oku(); }
    catch (e) { bildir(hataMetni(e), 'hata'); }
    finally { setTakipBekliyor(false); }
  };
  const engeliKaldir = async () => {
    setTakipBekliyor(true);
    try { await api(`/api/users/${kullaniciId}/block`, { method: 'DELETE' }); await sayfa.oku(); }
    catch (e) { bildir(hataMetni(e), 'hata'); }
    finally { setTakipBekliyor(false); }
  };
  const rotaSil = async (r: ProfilRotasi) => {
    try {
      const { aciklama } = await api<{ aciklama: string }>(`/api/routes/${r.id}/deletion`);
      if (!(await onayla('Bu rota silinsin mi?', `${r.baslik}\n\n${aciklama}`, 'Sil', true))) return;
      await api(`/api/routes/${r.id}`, { method: 'DELETE' });
      bildir('Rota silindi.');
      await sayfa.oku();
    }
    catch (e) { bildir(hataMetni(e), 'hata'); }
  };

  const gorunurlukDegistir = async (bolum: ProfilBolumu, gorunurluk: Gorunurluk) => {
    try {
      const { mesaj } = await api<ApiYaniti<null>>('/api/users/me/profile-visibility', { method: 'PUT', body: { bolum, gorunurluk } });
      sayfa.setVeri((v) => ({ ...v, profil: { ...v.profil, gorunurlukler: v.profil.gorunurlukler && { ...v.profil.gorunurlukler, [bolum]: gorunurluk } } }));
      bildir(mesaj ?? 'Kaydedildi.');
    } catch (e) { bildir(hataMetni(e), 'hata'); }
  };
  const aktiviteSil = async (a: Aktivite) => {
    const not = a.postId != null ? ' Akıştaki gönderin silinmez.' : '';
    if (!(await onayla('Bu aktivite silinsin mi?', `${a.baslik}\n\nGeri alınamaz ve toplam km, saat ile istatistiklerinden düşer.${not}`, 'Sil', true))) return;
    try { await api(`/api/activities/${a.id}`, { method: 'DELETE' }); bildir('Aktivite silindi.'); await sayfa.oku(); }
    catch (e) { bildir(hataMetni(e), 'hata'); }
  };
  const gorunurlukKutulari = p.gorunurlukler && ([
    ['ACTIVITIES', 'Aktivite geçmişim'], ['ROUTES', 'Rotalarım'], ['PLANNED_EVENTS', 'Planlanan etkinlikler'], ['COMPLETED_EVENTS', 'Tamamlanan etkinlikler'],
    ...(p.premiumMu ? [['STATISTICS', 'İstatistiklerim']] : []),
  ] as [ProfilBolumu, string][]).map(([bolum, ad]): Kutu => {
    const secili = p.gorunurlukler![bolum];
    return {
      ad, deger: GORUNURLUKLER.find((g) => g.deger === secili)!.yazi, aktif: secili !== 'PRIVATE',
      secenekler: GORUNURLUKLER.map((g) => ({ yazi: g.yazi, secili: g.deger === secili, sec: () => { gorunurlukDegistir(bolum, g.deger); } })),
    };
  });
  const acikSayisi = gorunurlukKutulari?.filter((k) => k.aktif).length ?? 0;
  const gorunurlukOzeti = `Kimler görebilir? · ${acikSayisi ? `${acikSayisi} bölüm açık` : 'Yalnızca ben'}`;
  const ayrilmis = aktiviteleriAyir(aktiviteler);
  const gecmisListesi: GecmisListesi = gecmis ?? (ayrilmis.tamamlanan.length || !ayrilmis.tamamlanmayan.length ? 'tamamlanan' : 'tamamlanmayan');

  const icerik: Record<ProfilSekmesi, () => ReactElement[]> = {
    activities: () => [
      ...(aktiviteler.length ? [
        <View key="ayrim" style={{ flexDirection: 'row', gap: 8 }} accessibilityRole="tablist">
          <GecmisDugmesi yazi={`✓ Tamamlanan (${ayrilmis.tamamlanan.length})`} secili={gecmisListesi === 'tamamlanan'} onPress={() => setGecmis('tamamlanan')} />
          <GecmisDugmesi yazi={`Tamamlanmayan (${ayrilmis.tamamlanmayan.length})`} secili={gecmisListesi === 'tamamlanmayan'} onPress={() => setGecmis('tamamlanmayan')} />
        </View>,
        ...(ayrilmis[gecmisListesi].length ? ayrilmis[gecmisListesi].map((a) => <AktiviteKarti key={`a${a.id}`} a={a} sil={benMi ? () => aktiviteSil(a) : undefined} />)
          : [<Yazi key="yok" renkli={renk.soluk} style={{ textAlign: 'center', padding: 20 }}>{gecmisListesi === 'tamamlanan' ? 'Bitiş noktasına ulaşılan aktivite yok.' : 'Yarıda bırakılan aktivite yok.'}</Yazi>]),
      ] : [
        <BosDurum key="bos" ikon="🏁" baslik="Henüz aktivite yok" {...(benMi && { alt: 'Paylaşılan bir rotaya katıl; etkinlik saati gelince canlı takiple tamamla, aktiviten buraya otomatik kaydedilsin.', buton: 'Rotaları Keşfet', onPress: rotalaraGit })} />]),
    ],
    routes: () => [
      ...(rotalar.length ? [
        ...(benMi ? [<Buton key="ciz" kucuk tur="cerceve" yazi="+ Yeni Rota Çiz" onPress={rotaCiz} style={{ alignSelf: 'flex-end' }} />] : []),
        ...rotalar.map((r) => <RotaKarti key={`r${r.id}`} r={r} premium={p.premiumMu} sil={benMi ? () => rotaSil(r) : undefined} />),
      ] : [<BosDurum key="bos" ikon="🗺️" baslik="Henüz kaydedilmiş rota yok" {...(benMi && { alt: 'Haritadan başlangıç ve bitiş noktası seçerek ilk rotanı oluştur.', buton: '+ Haritadan Rota Çiz', onPress: rotaCiz })} />]),
    ],
    stats: () => istatistik ? [
      <Istatistikler key="i" i={istatistik} />,
    ] : [
      <BosDurum key="bos" ikon="👑" baslik="Gelişmiş istatistikler Premium'a özel" alt="Haftalık mesafe grafiği, aylık karşılaştırma ve kişisel rekorlar." buton="Premium'u İncele" onPress={() => router.push('/premium')} />],
    events: () => [
      ...(etkinlikler.length ? etkinlikleriGrupla(etkinlikler).flatMap((g) => [
      <Yazi key={g.baslik} kalinlik="kalin" renkli={renk.soluk} accessibilityRole="header">{g.baslik} ({g.liste.length})</Yazi>,
      ...g.liste.map((e) => <EtkinlikSatiri key={`e${e.id}`} e={e} />),
    ]) : [
      <BosDurum key="bos" ikon="👥" baslik={ben ? (benMi ? 'Henüz etkinlik yok' : 'Gösterilecek etkinlik yok') : 'Etkinlikleri görmek için giriş yap'} {...(!ben ? { buton: 'Giriş Yap', onPress: () => router.push('/giris') } : benMi && { buton: 'Rotaları Keşfet', onPress: rotalaraGit })} />]),
    ],
    posts: () => postlar.length
      ? Array.from({ length: Math.ceil(postlar.length / 2) }, (_, i) => (
        <View key={`p${postlar[i * 2].id}`} style={{ flexDirection: 'row', gap: 12 }}>
          <PostKaresi p={postlar[i * 2]} />
          {postlar[i * 2 + 1] ? <PostKaresi p={postlar[i * 2 + 1]} /> : <View style={{ flex: 1 }} />}
        </View>
      ))
      : [<BosDurum key="bos" ikon="📸" baslik="Henüz gönderi yok" alt={benMi ? 'Aktivite geçmişindeki bir aktiviteyi fotoğrafla paylaşabilirsin.' : undefined} />],
  };

  return (
    <FlatList
      data={p.engelledimMi ? [] : icerik[aktif]()} keyExtractor={(o) => String(o.key)} renderItem={({ item }) => <View style={{ paddingHorizontal: 16 }}>{item}</View>}
      ItemSeparatorComponent={Bosluk} initialNumToRender={4} windowSize={7}
      refreshControl={<RefreshControl refreshing={sayfa.yenileniyor} onRefresh={sayfa.yenile} tintColor={renk.ana} colors={[renk.ana]} />}
      ListHeaderComponent={
        <View style={{ paddingBottom: 16 }}>
          <LinearGradient colors={profilTemalari[p.tema ?? 'ZUMRUT'].renkler} start={{ x: 0, y: 0 }} end={{ x: 1, y: 1 }} style={s.kapak}>
            <Avatar url={p.avatarUrl} boyut={96} premium={p.premiumMu} />
            <Yazi kalinlik="cokKalin" boyut={23} renkli="#fff" style={{ textAlign: 'center' }} accessibilityRole="header">{p.adSoyad}<PremiumRozet goster={p.premiumMu} /></Yazi>
            <Yazi renkli="rgba(255,255,255,0.85)">@{p.kullaniciAdi}</Yazi>
            {p.bio ? <Yazi renkli="#fff" style={{ textAlign: 'center' }}>{p.bio}</Yazi> : null}
            {p.konum ? <Yazi boyut={13} renkli="#fff">📍 {p.konum}</Yazi> : null}
            <View style={{ flexDirection: 'row', gap: 20 }}>
              <TakipSayisi sayi={p.takipciSayisi} ad="takipçi" ac={benMi ? () => takipListesi('followers') : undefined} />
              <TakipSayisi sayi={p.takipEdilenSayisi} ad="takip" ac={benMi ? () => takipListesi('following') : undefined} />
            </View>
            <View style={{ flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'center', gap: 10, marginTop: 6 }}>
              {benMi ? (
                <>
                  <Buton kucuk tur="beyaz" yazi="✏️ Profili Düzenle" onPress={() => router.push('/profil-duzenle')} />
                  <Buton kucuk tur="beyaz" yazi="🆘 Acil Durum Numaralarım" onPress={() => router.push('/acil-numaralar')} />
                  <Buton kucuk tur="saydam" yazi="🚪 Çıkış Yap" onPress={cik} />
                </>
              ) : p.engelledimMi ? <Buton kucuk tur="beyaz" yazi="Engeli Kaldır" onPress={engeliKaldir} bekliyor={takipBekliyor} /> : (
                <>
                  <Buton kucuk tur={p.takipEdiliyorMu ? 'saydam' : 'beyaz'} yazi={p.takipEdiliyorMu ? 'Takipten Çık' : '+ Takip Et'} onPress={takip} bekliyor={takipBekliyor} />
                  <IcerikMenusu tur="KULLANICI" hedefId={p.id} kullaniciId={p.id} ad={p.adSoyad} renkli="#fff" style={{ justifyContent: 'center', paddingHorizontal: 8 }} />
                </>
              )}
            </View>
          </LinearGradient>
          {p.engelledimMi ? <Yazi renkli={renk.soluk} style={{ textAlign: 'center', padding: 24 }}>🚫 Bu kişiyi engelledin. Birbirinizin gönderilerini, yorumlarını ve mesajlarını görmüyorsunuz.</Yazi> : <>
          <View style={s.sayilar}>
            <Sayi deger={p.toplamMesafeKm.toFixed(1).replace('.', ',')} ad="Toplam km" /><Sayi deger={String(p.toplamAktivite)} ad="Aktivite" />
            <Sayi deger={(p.toplamSureDakika / 60).toFixed(1).replace('.', ',')} ad="Saat" /><Sayi deger={String(postlar.length)} ad="Gönderi" />
          </View>
          {gorunurlukKutulari && (
            <View style={{ paddingHorizontal: 16, paddingBottom: 12 }}>
              <AcilirSecenekler ikon="eye" ozet={gorunurlukOzeti} etiket={gorunurlukOzeti} aktif={acikSayisi > 0} kutular={gorunurlukKutulari}
                not={'Rotalarının başlangıç ve bitiş çevresi ile aktivite saatlerin başkalarına gösterilmez. Etkinlikleri yalnızca giriş yapmış üyeler görür; süren ve iptal edilenler "Planlanan" seçimine uyar. Katıldığın etkinliğin kendi sayfasında adın, üstteki toplamlar da profilinde görünmeye devam eder.'} />
            </View>
          )}
          <ScrollView horizontal showsHorizontalScrollIndicator={false} accessibilityRole="tablist" contentContainerStyle={{ gap: 8, paddingHorizontal: 16 }}>
            {sekmeler.map((x) => (
              <Pressable key={x.ad} onPress={() => sekmeDegis(x.ad)} accessibilityRole="tab" accessibilityState={{ selected: x.ad === aktif }} style={[s.sekme, x.ad === aktif && { backgroundColor: renk.anaKoyu, borderColor: renk.anaKoyu }]}>
                <Yazi kalinlik="orta" boyut={13} renkli={x.ad === aktif ? '#fff' : renk.metin}>{benMi ? x.yazi : x.baskasinda ?? x.yazi}</Yazi>
              </Pressable>
            ))}
          </ScrollView>
          </>}
        </View>
      }
      ListFooterComponent={benMi ? <YasalBaglantilar /> : <View style={{ height: 32 }} />}
    />
  );
}

const takipListesi = (liste: 'followers' | 'following') => router.push({ pathname: '/takip/[liste]', params: { liste } });
/** ac verilmezse yalnızca sayıdır: listeleri yalnızca sahibi açabilir */
function TakipSayisi({ sayi, ad, ac }: { sayi: number; ad: string; ac?: () => void }) {
  const yazi = <Yazi renkli="#fff"><Yazi kalinlik="kalin" renkli="#fff">{sayi}</Yazi> {ad}</Yazi>;
  return ac ? <Pressable onPress={ac} hitSlop={10} accessibilityRole="link" accessibilityLabel={`${sayi} ${ad}, listeyi aç`}>{yazi}</Pressable> : yazi;
}

const Bosluk = () => <View style={{ height: 14 }} />;
const Sayi = ({ deger, ad }: { deger: string; ad: string }) => (
  <View style={{ flex: 1, alignItems: 'center' }}><Yazi kalinlik="cokKalin" boyut={18} renkli={renk.anaKoyu}>{deger}</Yazi><Yazi boyut={11} renkli={renk.soluk}>{ad}</Yazi></View>
);

const GecmisDugmesi = ({ yazi, secili, onPress }: { yazi: string; secili: boolean; onPress: () => void }) => (
  <Pressable onPress={onPress} accessibilityRole="tab" accessibilityState={{ selected: secili }}
    style={[s.sekme, { flex: 1, alignItems: 'center', paddingHorizontal: 6 }, secili && { borderColor: renk.ana, backgroundColor: renk.anaAcik }]}>
    <Yazi kalinlik="orta" boyut={13} renkli={secili ? renk.anaKoyu : renk.soluk} numberOfLines={1}>{yazi}</Yazi>
  </Pressable>
);

/** sil verilmezse başkasının aktivitesidir: paylaşma ve silme düğmeleri ile saat görünmez */
function AktiviteKarti({ a, sil }: { a: Aktivite; sil?: () => void }) {
  return (
    <Kart style={{ padding: 0, overflow: 'hidden' }}>
      <SabitHarita koordinatlar={a.rotaKoordinatlariJson} uclariGizli={a.uclariGizli} boy={140} />
      <View style={{ padding: 14, gap: 10 }}>
        <View style={s.satirArasi}><Yazi kalinlik="orta" boyut={12} renkli={renk.anaKoyu}>{turMetni(a.aktiviteTuru)}</Yazi><Yazi boyut={12} renkli={renk.soluk}>{uzunTarih(a.tamamlanmaZamani)}{sil ? ` ${saat(a.tamamlanmaZamani)}` : ''}</Yazi></View>
        <Yazi kalinlik="kalin" boyut={16}>{a.baslik}</Yazi>
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 8 }}>
          {a.rotaTamamlandi ? <Etiket yazi="✓ Rota tamamlandı" zemin={renk.anaAcik} renkli={renk.anaKoyu} /> : <Etiket yazi="Bitişe ulaşılmadı" zemin="#fef3c7" renkli="#92400e" />}
          {a.etkinlikId != null && <Pressable accessibilityRole="link" hitSlop={8} onPress={() => router.push({ pathname: '/events/[id]', params: { id: String(a.etkinlikId) } })}><Etiket yazi="👥 Grup etkinliği" /></Pressable>}
        </View>
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 8 }}>
          <Bilgi etiket="Mesafe" deger={km(a.mesafeKm, 2)} /><Bilgi etiket="Süre" deger={a.sureMetni} />
          <Bilgi etiket="Ort. hız" deger={a.ortHiz ?? '-'} /><Bilgi etiket="Tempo" deger={a.tempo ?? '-'} />
        </View>
        {sil && <View style={{ flexDirection: 'row', gap: 8 }}>{!a.postOlarakPaylasildi
          ? <Buton kucuk style={{ flex: 1 }} yazi="📸 Fotoğrafla Paylaş" onPress={() => router.push({ pathname: '/activities/[id]/share', params: { id: String(a.id) } })} />
          : a.postId != null && <Buton kucuk style={{ flex: 1 }} tur="cerceve" yazi="Gönderiyi gör" onPress={() => router.push({ pathname: '/posts/[id]', params: { id: String(a.postId) } })} />}
          <Buton kucuk tur="metinTehlike" yazi="Sil" onPress={sil} />
        </View>}
      </View>
    </Kart>
  );
}

/** sil verilmezse başkasının rotasıdır: düğmeler görünmez */
function RotaKarti({ r, premium, sil }: { r: ProfilRotasi; premium: boolean; sil?: () => void }) {
  const bildir = useBildirim();
  const [iniyor, setIniyor] = useState(false);
  const gpx = async () => {
    if (!premium) { router.push('/premium'); return; }
    setIniyor(true);
    try { await gpxIndir(r.id); } catch (e) { bildir(`GPX indirilemedi. ${hataMetni(e)}`, 'hata'); } finally { setIniyor(false); }
  };
  return (
    <Kart style={{ padding: 0, overflow: 'hidden' }}>
      <SabitHarita koordinatlar={r.rotaKoordinatlariJson} uclariGizli={r.uclariGizli} boy={120} />
      <View style={{ padding: 14, gap: 8 }}>
        <Yazi kalinlik="kalin" boyut={16}>{r.baslik}</Yazi>
        <Yazi boyut={13} renkli={renk.soluk}>{TURLER[r.aktiviteTuru].emoji} {km(r.mesafeKm)} • ~{r.tahminiDakika} dk • {r.zorluk}</Yazi>
        {sil && <View style={{ flexDirection: 'row', gap: 8 }}>
          <Buton kucuk yazi="🚀 Paylaş" onPress={() => router.push({ pathname: '/routes/[id]/share', params: { id: String(r.id) } })} style={{ flex: 1 }} />
          <Buton kucuk tur="cerceve" yazi={premium ? '📥 GPX' : '👑 GPX'} onPress={gpx} bekliyor={iniyor} />
          <Buton kucuk tur="metinTehlike" yazi="Sil" onPress={sil} />
        </View>}
      </View>
    </Kart>
  );
}

const EtkinlikSatiri = ({ e }: { e: Etkinlik }) => (
  <Pressable onPress={() => router.push({ pathname: '/events/[id]', params: { id: String(e.id) } })} accessibilityRole="link">
    <Kart style={{ flexDirection: 'row', gap: 14, alignItems: 'center' }}>
      <View style={s.tarih}>
        <Yazi kalinlik="cokKalin" boyut={20} renkli={renk.anaKoyu}>{gun(e.etkinlikTarihi)}</Yazi>
        <Yazi kalinlik="orta" boyut={12} renkli={renk.anaKoyu}>{ayKisa(e.etkinlikTarihi)}</Yazi>
        <Yazi boyut={11} renkli={renk.soluk}>{saat(e.etkinlikSaati)}</Yazi>
      </View>
      <View style={{ flex: 1, gap: 4 }}>
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', gap: 8 }}><Yazi boyut={12} renkli={renk.soluk}>{turMetni(e.aktiviteTuru)}</Yazi><DurumRozeti durum={e.durum} /></View>
        <Yazi kalinlik="kalin" boyut={15}>{e.baslik}</Yazi>
        <Yazi boyut={12} renkli={renk.soluk} numberOfLines={1}>📍 {e.bulusmaNoktasi}</Yazi>
      </View>
    </Kart>
  </Pressable>
);

const PostKaresi = ({ p }: { p: Post }) => (
  <Pressable onPress={() => router.push({ pathname: '/posts/[id]', params: { id: String(p.id) } })} accessibilityRole="link" style={{ flex: 1 }}>
    <Kart style={{ padding: 0, overflow: 'hidden', flex: 1 }}>
      {p.gorselUrl ? <Image source={{ uri: tamAdres(p.gorselUrl) }} style={{ width: '100%', aspectRatio: 1 }} contentFit="cover" /> : <View style={s.gorselsiz}><Yazi boyut={40}>{TURLER[p.aktiviteTuru].emoji}</Yazi></View>}
      <View style={{ padding: 10, gap: 4 }}>
        <Yazi kalinlik="kalin" numberOfLines={2}>{p.baslik}</Yazi>
        <Yazi boyut={12} renkli={renk.soluk}>{p.mesafeKm != null ? `${km(p.mesafeKm)} • ` : ''}❤️ {p.begeniSayisi}{gorunurlukEtiketi(p.gorunurluk) ? ` • ${gorunurlukEtiketi(p.gorunurluk)}` : ''}</Yazi>
      </View>
    </Kart>
  </Pressable>
);

function Istatistikler({ i }: { i: Istatistik }) {
  const [secili, setSecili] = useState<number | null>(null);
  const h = secili != null ? i.haftalar[secili] : null;
  return (
    <View style={{ gap: 14 }}>
      <Kart style={{ gap: 8 }}>
        <Yazi kalinlik="kalin" boyut={16}>Haftalık mesafe (km), son 8 hafta</Yazi>
        <Yazi boyut={12} renkli={renk.soluk}>{h ? `${h.etiket} haftası: ${km(h.km)}` : 'Bir haftayı görmek için sütununa dokun.'}</Yazi>
        <View style={{ flexDirection: 'row', height: 170, gap: 6, borderBottomWidth: 1, borderColor: renk.cizgi }}>
          {i.haftalar.map((x, n) => (
            <Pressable key={x.etiket} onPress={() => setSecili(n)} accessibilityLabel={`${x.etiket} haftası: ${km(x.km)}`} style={{ flex: 1, justifyContent: 'flex-end', alignItems: 'center' }}>
              {x.etiketGoster && <Yazi kalinlik="orta" boyut={11}>{x.km.toFixed(1).replace('.', ',')}</Yazi>}
              <View style={{ width: '70%', maxWidth: 28, height: `${x.yuzde * 0.85}%`, backgroundColor: n === secili ? renk.anaKoyu : renk.ana, borderTopLeftRadius: 4, borderTopRightRadius: 4 }} />
            </Pressable>
          ))}
        </View>
        <View style={{ flexDirection: 'row', gap: 6 }}>{i.haftalar.map((x) => <Yazi key={x.etiket} boyut={10} renkli={renk.soluk} style={{ flex: 1, textAlign: 'center' }}>{x.etiket}</Yazi>)}</View>
      </Kart>
      <Kart style={{ gap: 10 }}>
        <Yazi kalinlik="kalin" boyut={16}>Aylık karşılaştırma</Yazi>
        <View style={{ flexDirection: 'row', gap: 10 }}><Bilgi etiket="Bu ay" deger={km(i.buAyKm)} /><Bilgi etiket="Geçen ay" deger={km(i.gecenAyKm)} /></View>
      </Kart>
      <Kart style={{ gap: 10 }}>
        <Yazi kalinlik="kalin" boyut={16}>🏆 Kişisel rekorlar</Yazi>
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10 }}>
          <Bilgi etiket="En uzun mesafe" deger={i.enUzunMesafeKm > 0 ? km(i.enUzunMesafeKm) : '-'} /><Bilgi etiket="En uzun süre" deger={i.enUzunSure} /><Bilgi etiket="En yüksek ort. hız" deger={i.enYuksekOrtHiz} />
        </View>
      </Kart>
    </View>
  );
}

const s = StyleSheet.create({
  kapak: { alignItems: 'center', gap: 6, paddingHorizontal: 20, paddingTop: 24, paddingBottom: 44 },
  sayilar: { flexDirection: 'row', backgroundColor: '#fff', marginHorizontal: 16, marginTop: -26, marginBottom: 16, borderRadius: 18, paddingVertical: 14, boxShadow: '0 4px 14px rgba(0,0,0,0.08)' },
  sekme: { borderWidth: 1, borderColor: renk.cizgi, backgroundColor: '#fff', borderRadius: 999, paddingHorizontal: 14, paddingVertical: 10 },
  satirArasi: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 8 },
  tarih: { alignItems: 'center', backgroundColor: '#f0fdf4', borderRadius: 14, paddingHorizontal: 12, paddingVertical: 8, minWidth: 58 },
  gorselsiz: { width: '100%', aspectRatio: 1, backgroundColor: renk.anaAcik, alignItems: 'center', justifyContent: 'center' },
});
