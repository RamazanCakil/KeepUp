import { Feather } from '@expo/vector-icons';
import { Image } from 'expo-image';
import { router, useLocalSearchParams } from 'expo-router';
import { useRef, useState } from 'react';
import { Pressable, StyleSheet, TextInput, View, type TextInputInstance } from 'react-native';
import { KeyboardStickyView } from 'react-native-keyboard-controller';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { tamAdres } from '@/api/adres';
import { api, hataMetni } from '@/api/istemci';
import type { ApiYaniti, Gorunurluk, Post, Yorum } from '@/api/tipler';
import { useBildirim } from '@/bilesenler/Bildirim';
import { Ekran } from '@/bilesenler/Ekran';
import { FotoGoruntuleyici } from '@/bilesenler/Fotograflar';
import { GonderiEylemleri } from '@/bilesenler/GonderiEylemleri';
import { IcerikMenusu } from '@/bilesenler/IcerikMenusu';
import { RotaHaritasi } from '@/bilesenler/RotaHaritasi';
import { Avatar, Banner, Bilgi, Buton, Etiket, Kart, PremiumRozet, profileGit, Secenekler, Yazi, Yukleniyor } from '@/bilesenler/temel';
import { gunAy, km, saat, uzunTarih } from '@/ortak/bicim';
import { onayla } from '@/ortak/diyalog';
import { useVeri } from '@/ortak/kancalar';
import { GORUNURLUKLER, gorunurlukEtiketi } from '@/ortak/gorunurluk';
import { turMetni } from '@/ortak/tur';
import { useOturum } from '@/oturum/Oturum';
import { renk, yaziTipi } from '@/tema';

export default function GonderiDetay() {
  const { id, yorum: yorumaOdaklan } = useLocalSearchParams<{ id: string; yorum?: string }>();
  const { ben } = useOturum();
  const { bottom } = useSafeAreaInsets();
  const bildir = useBildirim();
  const girdi = useRef<TextInputInstance>(null);
  const [metin, setMetin] = useState('');
  const [acikFoto, setAcikFoto] = useState<number | null>(null);
  const [gonderiliyor, setGonderiliyor] = useState(false);
  const gonderi = useVeri(() => api<Post>(`/api/posts/${id}`), `${id}-${ben?.id}`);
  const yorumlar = useVeri(async () => (await api<ApiYaniti<Yorum[]>>(`/api/comments/post/${id}`)).veri, id);
  const post = gonderi.veri;
  if (!post) return <Yukleniyor hata={gonderi.hata} tekrar={gonderi.oku} />;
  const benimMi = !!ben && post.kullaniciId === ben.id;

  const yorumGonder = async () => {
    const icerik = metin.trim();
    if (!icerik || gonderiliyor) return;
    setGonderiliyor(true);
    try {
      await api(`/api/posts/${id}/comments`, { method: 'POST', body: { icerik } });
      setMetin('');
      await yorumlar.oku();
    } catch (e) { bildir(hataMetni(e), 'hata'); }
    finally { setGonderiliyor(false); }
  };
  const yorumSil = async (y: Yorum) => {
    if (!(await onayla('Yorum silinsin mi?', y.icerik.slice(0, 80), 'Sil', true))) return;
    try { await api(`/api/comments/${y.id}`, { method: 'DELETE' }); await yorumlar.oku(); }
    catch (e) { bildir(hataMetni(e), 'hata'); }
  };
  const gorunurlukDegistir = async (gorunurluk: Gorunurluk) => {
    try { bildir((await api<ApiYaniti<null>>(`/api/posts/${id}/visibility`, { method: 'PUT', body: { gorunurluk } })).mesaj ?? 'Değişti.'); await gonderi.oku(); }
    catch (e) { bildir(hataMetni(e), 'hata'); }
  };
  const gonderiSil = async () => {
    if (!(await onayla('Bu gönderi silinsin mi?', 'Aktiviten geçmişinde kalmaya devam eder.', 'Sil', true))) return;
    try { await api(`/api/posts/${id}`, { method: 'DELETE' }); router.back(); }
    catch (e) { bildir(hataMetni(e), 'hata'); }
  };

  const veriler = ([
    ['📏 Mesafe', post.mesafeKm != null && km(post.mesafeKm, 2)],
    ['⏱️ Süre', post.sureDakika != null && `${post.sureDakika} dk`],
    ['⚡ Ort. Hız', post.ortHiz],
    ['🚀 Maks. Hız', post.maksHiz],
    ['🎯 Tempo', post.tempo],
    ['🔥 Kalori', !!post.kalori && `${post.kalori} kcal`],
    ['👟 Adım', !!post.adimSayisi && String(post.adimSayisi).replace(/\B(?=(\d{3})+$)/g, '.')],
    ['⛰️ Yükselti', !!post.yukseklikKazanci && `+${post.yukseklikKazanci} m`],
  ] as [string, string | false | null][]).filter((v): v is [string, string] => !!v[1]);
  const yorumSayisi = yorumlar.veri?.length ?? post.yorumSayisi;

  return (
    <View style={{ flex: 1 }}>
      <Ekran yenile={() => { gonderi.yenile(); yorumlar.oku(); }} yenileniyor={gonderi.yenileniyor}>
        <Banner baslik={post.baslik} alt={post.konum} ust={<Etiket yazi={turMetni(post.aktiviteTuru)} zemin="rgba(255,255,255,0.9)" />} />
        <Kart style={{ padding: 0, overflow: 'hidden' }}>
          <View style={s.ust}>
            <Pressable onPress={() => profileGit(post.kullaniciId)} style={s.kisi} accessibilityRole="link">
              <Avatar url={post.kullaniciAvatarUrl} premium={post.kullaniciPremiumMu} />
              <View style={{ flex: 1 }}>
                <Yazi kalinlik="kalin" boyut={15}>{post.kullaniciAdSoyad}<PremiumRozet goster={post.kullaniciPremiumMu} /></Yazi>
                <Yazi boyut={12} renkli={renk.soluk}>{post.kullaniciEtiket} • {uzunTarih(post.olusturulmaZamani)} {saat(post.olusturulmaZamani)}{!benimMi && gorunurlukEtiketi(post.gorunurluk) ? ` • ${gorunurlukEtiketi(post.gorunurluk)}` : ''}</Yazi>
              </View>
            </Pressable>
            {benimMi && <Buton kucuk tur="metinTehlike" yazi="Sil" ikon="trash-2" onPress={gonderiSil} />}
            <IcerikMenusu tur="GONDERI" hedefId={post.id} kullaniciId={post.kullaniciId} ad={post.kullaniciAdSoyad} />
          </View>
          {benimMi && <View style={{ paddingHorizontal: 14, paddingBottom: 14 }}><Secenekler etiket="Kimler görebilir?" secenekler={GORUNURLUKLER} secili={post.gorunurluk} degis={gorunurlukDegistir} /></View>}
          <View style={{ gap: 12, paddingHorizontal: 14 }}>
            {post.galeriGorselleri.map((g, i) => (
              <Pressable key={g} onPress={() => setAcikFoto(i)} accessibilityRole="imagebutton" accessibilityLabel={`Fotoğraf ${i + 1}, büyüt`}>
                <Image source={{ uri: tamAdres(g) }} style={s.foto} contentFit="cover" transition={150} />
                {post.galeriGorselleri.length > 1 && <View style={s.fotoNo}><Yazi kalinlik="orta" boyut={12} renkli="#fff">{i + 1} / {post.galeriGorselleri.length}</Yazi></View>}
              </Pressable>
            ))}
          </View>
          {acikFoto != null && <FotoGoruntuleyici fotograflar={post.galeriGorselleri} ilk={acikFoto} kapat={() => setAcikFoto(null)} />}
          <View style={{ paddingVertical: 8 }}>
            <GonderiEylemleri post={{ ...post, yorumSayisi }} begeniDegisti={(b) => gonderi.setVeri((p) => ({ ...p, ...b }))} yorumaGit={() => girdi.current?.focus()} />
          </View>
          {post.hikaye?.trim() ? <View style={{ paddingHorizontal: 16, paddingBottom: 16, gap: 6 }}><Yazi kalinlik="cokKalin" boyut={17}>Hikayem</Yazi><Yazi boyut={15} style={{ lineHeight: 23 }}>{post.hikaye}</Yazi></View> : null}
        </Kart>

        <Kart style={{ gap: 12 }}>
          <Yazi kalinlik="kalin" boyut={16}>📊 Aktivite Verileri</Yazi>
          <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10 }}>{veriler.map(([ad, deger]) => <Bilgi key={ad} etiket={ad} deger={deger} />)}</View>
        </Kart>

        {(post.rotaKoordinatlariJson?.length ?? 0) > 4 && (
          <Kart style={{ gap: 12 }}>
            <Yazi kalinlik="kalin" boyut={16}>🗺️ Tamamlanan Rota</Yazi>
            <RotaHaritasi koordinatlar={post.rotaKoordinatlariJson} uclariGizli={post.uclariGizli} />
            <Yazi boyut={12} renkli={renk.soluk}>{post.uclariGizli ? '🔒 Gizlilik için rotanın başlangıç ve bitiş çevresi gösterilmiyor' : '🟢 Başlangıç   〰️ Gidilen yol   🏁 Varış'}</Yazi>
            {benimMi && <Yazi boyut={12} renkli={renk.soluk}>Tam rotayı yalnızca sen görürsün. Başkalarına başlangıç ve bitiş çevresi gösterilmez.</Yazi>}
          </Kart>
        )}

        {!ben && post.katilimciSayisi > 0 && <Yazi boyut={13} renkli={renk.soluk} style={{ textAlign: 'center' }}>{post.katilimciSayisi} kişiyle birlikte tamamlandı. Kimler olduğunu görmek için giriş yap.</Yazi>}
        {post.katilimcilar.length > 0 && (
          <Kart style={{ gap: 12 }}>
            <Yazi kalinlik="kalin" boyut={16}>👥 Birlikte Tamamlayanlar ({post.katilimcilar.length} kişi)</Yazi>
            {post.katilimcilar.map((k, i) => (
              <Pressable key={k.kullaniciId ?? `y${i}`} onPress={() => profileGit(k.kullaniciId)} style={s.kisi} accessibilityRole="link">
                <Avatar url={k.avatarUrl} boyut={38} />
                <View><Yazi kalinlik="orta">{k.adSoyad}</Yazi><Yazi boyut={12} renkli={renk.soluk}>{k.etiket}</Yazi></View>
              </Pressable>
            ))}
          </Kart>
        )}

        <Kart style={{ gap: 14 }}>
          <Yazi kalinlik="kalin" boyut={16}>💬 Yorumlar ({yorumSayisi})</Yazi>
          {!yorumlar.veri ? <Yukleniyor hata={yorumlar.hata} tekrar={yorumlar.oku} /> : yorumlar.veri.length === 0 && <Yazi renkli={renk.soluk}>Henüz yorum yok. İlk yorumu sen yaz!</Yazi>}
          {yorumlar.veri?.map((y) => (
            <View key={y.id} style={{ flexDirection: 'row', gap: 10 }}>
              <Pressable onPress={() => profileGit(y.kullaniciId)} accessibilityRole="link" accessibilityLabel={`${y.kullaniciAdSoyad} profili`}><Avatar url={y.kullaniciAvatarUrl} boyut={34} /></Pressable>
              <View style={s.yorum}>
                <Yazi kalinlik="kalin" boyut={13}>{y.kullaniciAdSoyad}<PremiumRozet goster={y.kullaniciPremiumMu} /><Yazi boyut={11} renkli={renk.soluk}>  {gunAy(y.olusturulmaZamani)} {saat(y.olusturulmaZamani)}</Yazi></Yazi>
                <Yazi>{y.icerik}</Yazi>
              </View>
              {ben && (y.kullaniciId === ben.id || benimMi) && <Pressable onPress={() => yorumSil(y)} hitSlop={12} accessibilityRole="button" accessibilityLabel="Yorumu sil"><Feather name="x" size={16} color={renk.acikMetin} /></Pressable>}
              <IcerikMenusu tur="YORUM" hedefId={y.id} kullaniciId={y.kullaniciId} ad={y.kullaniciAdSoyad} />
            </View>
          ))}
          {!ben && <Buton kucuk tur="cerceve" yazi="💬 Yorum yapmak için giriş yap" onPress={() => router.push('/giris')} />}
        </Kart>
        {ben && <View style={{ height: 56 }} />}
      </Ekran>

      {ben && (
        <KeyboardStickyView offset={{ closed: 0, opened: bottom }} style={s.yaziAlaniKutu}>
          <View style={[s.yaziAlani, { paddingBottom: bottom + 10 }]}>
            <Avatar url={ben.avatarUrl} boyut={36} premium={ben.premiumMu} kisi={{ id: ben.id, ad: ben.adSoyad }} />
            <TextInput ref={girdi} autoFocus={yorumaOdaklan === '1'} value={metin} onChangeText={setMetin} placeholder="Bir yorum yaz..." accessibilityLabel="Yorum" placeholderTextColor={renk.acikMetin} maxLength={1000} returnKeyType="send" onSubmitEditing={yorumGonder} style={s.girdi} />
            <Buton kucuk yazi="Gönder" onPress={yorumGonder} bekliyor={gonderiliyor} pasif={!metin.trim()} />
          </View>
        </KeyboardStickyView>
      )}
    </View>
  );
}

const s = StyleSheet.create({
  ust: { flexDirection: 'row', alignItems: 'center', padding: 14 },
  kisi: { flex: 1, flexDirection: 'row', alignItems: 'center', gap: 10 },
  foto: { width: '100%', aspectRatio: 4 / 3, borderRadius: 14, backgroundColor: renk.cizgi },
  fotoNo: { position: 'absolute', right: 10, top: 10, backgroundColor: 'rgba(15,23,42,0.7)', borderRadius: 999, paddingHorizontal: 10, paddingVertical: 4 },
  yorum: { flex: 1, backgroundColor: renk.zemin, borderRadius: 14, padding: 10, gap: 2 },
  yaziAlaniKutu: { position: 'absolute', left: 0, right: 0, bottom: 0 },
  yaziAlani: { flexDirection: 'row', alignItems: 'center', gap: 10, backgroundColor: '#fff', borderTopWidth: 1, borderColor: renk.cizgi, paddingHorizontal: 12, paddingTop: 10 },
  girdi: { flex: 1, minHeight: 42, borderRadius: 21, backgroundColor: '#f1f5f9', paddingHorizontal: 16, fontFamily: yaziTipi.normal, fontSize: 14, color: renk.metin },
});
