import { Feather } from '@expo/vector-icons';
import { router, Stack, useFocusEffect, useLocalSearchParams } from 'expo-router';
import { useCallback, useRef, useState } from 'react';
import { FlatList, Pressable, ScrollView, StyleSheet, TextInput, View } from 'react-native';
import { KeyboardAvoidingView } from 'react-native-keyboard-controller';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useHeaderHeight } from 'expo-router/react-navigation';
import { api, hataMetni } from '@/api/istemci';
import type { ChatMesaji, Etkinlik } from '@/api/tipler';
import { useBildirim } from '@/bilesenler/Bildirim';
import { IcerikMenusu } from '@/bilesenler/IcerikMenusu';
import { Avatar, BosDurum, Buton, profileGit, Yazi, Yukleniyor } from '@/bilesenler/temel';
import { gunAy, ilkAd, saat } from '@/ortak/bicim';
import { gruptanAyril } from '@/ortak/gruptanAyril';
import { useAralik, useVeri } from '@/ortak/kancalar';
import { DURUM_ADI, TURLER } from '@/ortak/tur';
import { useOturum } from '@/oturum/Oturum';
import { renk, yaziTipi } from '@/tema';

/** Paylaşılan rotanın grup sohbeti (yalnızca katılımcılar). Yeni mesajlar site gibi 3 saniyede bir sorulur. */
export default function GrupSohbeti() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { ben } = useOturum();
  const bildir = useBildirim();
  const { bottom } = useSafeAreaInsets();
  const baslikBoyu = useHeaderHeight();
  const etkinlik = useVeri(() => api<Etkinlik>(`/api/events/${id}`), id);
  const [mesajlar, setMesajlar] = useState<ChatMesaji[] | null>(null);
  const [hata, setHata] = useState<string | null>(null);
  const [metin, setMetin] = useState('');
  const [gonderiliyor, setGonderiliyor] = useState(false);
  const [onde, setOnde] = useState(false);
  const [ayriliyor, setAyriliyor] = useState(false);
  const sonId = useRef(0);

  // Aynı mesaj hem gönderme yanıtından hem sorgudan gelebilir: id'ye göre tekilleştirilir
  const ekle = (yeniler: ChatMesaji[]) => setMesajlar((eski) => {
    const varolan = new Set(eski?.map((m) => m.id));
    return [...(eski ?? []), ...yeniler.filter((m) => !varolan.has(m.id))].sort((a, b) => a.id - b.id);
  });
  // Kişi sayısı tamamlanana kadar sohbet kapalıdır; sunucu da mesaj vermez
  const kapali = !!etkinlik.veri?.kisiBekleniyor;
  // bastan: ekran öne gelince hepsi yeniden okunur, bu arada engellenen kişinin mesajları kaybolur
  const yokla = async (bastan = false) => {
    if (bastan) sonId.current = 0;
    try {
      const yeniler = await api<ChatMesaji[]>(`/api/events/${id}/messages${sonId.current ? `?sonra=${sonId.current}` : ''}`);
      if (bastan || yeniler.length) api(`/api/events/${id}/messages/read`, { method: 'POST' }).catch(() => {}); // "yeni mesaj" bildirimi okundu
      if (yeniler.length) sonId.current = Math.max(...yeniler.map((m) => m.id));
      if (bastan) setMesajlar(yeniler);
      else if (yeniler.length || !mesajlar) ekle(yeniler);
      setHata(null);
    } catch (e) { setHata(hataMetni(e)); }
  };
  const yoklaRef = useRef(yokla);
  yoklaRef.current = yokla;
  useFocusEffect(useCallback(() => { setOnde(true); yoklaRef.current(true); return () => setOnde(false); }, []));
  useAralik(() => (kapali ? etkinlik.oku() : yokla()), onde ? (kapali ? 10_000 : 3000) : null);

  const gonder = async () => {
    const icerik = metin.trim();
    if (!icerik || gonderiliyor) return;
    setGonderiliyor(true);
    try {
      ekle([await api<ChatMesaji>(`/api/events/${id}/messages`, { method: 'POST', body: { icerik } })]);
      setMetin('');
    } catch (e) { bildir(hataMetni(e), 'hata'); }
    finally { setGonderiliyor(false); }
  };

  const e = etkinlik.veri;
  const ayril = async () => {
    if (!e) return;
    setAyriliyor(true);
    try {
      const sonuc = await gruptanAyril(e, ben?.id);
      // Altta süren canlı takip varsa önce o ekran kendini durdurur (useAyrilinca), sonra kapatılabilir
      if (sonuc) setTimeout(() => { if (sonuc.etkinlikSilindi) router.dismissTo('/rotalar'); else router.dismissTo({ pathname: '/events/[id]', params: { id } }); }, 100);
    } catch (h) { bildir(hataMetni(h), 'hata'); }
    finally { setAyriliyor(false); }
  };
  return (
    <KeyboardAvoidingView behavior="padding" keyboardVerticalOffset={baslikBoyu - bottom} style={{ flex: 1, backgroundColor: '#fff' }}>
      <Stack.Screen options={{ title: e?.baslik ?? 'Grup Sohbeti' }} />
      {e && (
        <View style={s.ust}>
          <Yazi boyut={12} renkli={renk.soluk} style={{ textAlign: 'center' }}>{TURLER[e.aktiviteTuru].ad} • {gunAy(e.etkinlikTarihi)} {saat(e.etkinlikSaati)} • {DURUM_ADI[e.durum]}</Yazi>
          {!kapali && <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ gap: 14, paddingVertical: 8, flexGrow: 1, justifyContent: 'center' }}>
            {e.katilimcilar.map((k, i) => (
              <Pressable key={k.kullaniciId ?? `y${i}`} onPress={() => profileGit(k.kullaniciId)} style={{ alignItems: 'center', gap: 2 }} accessibilityRole="link" accessibilityLabel={`${k.adSoyad} profili`}>
                <Avatar url={k.avatarUrl} boyut={38} /><Yazi boyut={11} renkli={renk.soluk}>{ilkAd(k.adSoyad)}</Yazi>
              </Pressable>
            ))}
          </ScrollView>}
          <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10, justifyContent: 'center' }}>
            <Buton kucuk tur="cerceve" yazi="Rota Detayı" onPress={() => router.push({ pathname: '/events/[id]', params: { id } })} />
            {e.durum === 'ACTIVE' && <Buton kucuk tur="canli" yazi="🔴 Canlı Takip" onPress={() => router.push({ pathname: '/live/[id]', params: { id } })} />}
            <Buton kucuk tur="metinTehlike" yazi="Gruptan Ayrıl" onPress={ayril} bekliyor={ayriliyor} />
          </View>
        </View>
      )}
      {kapali && e ? (
        <View style={{ flex: 1, justifyContent: 'center', padding: 24 }}>
          <BosDurum ikon="🔒" baslik={e.durum === 'CANCELLED' ? 'Grup sohbeti açılmadı' : `${e.katilimciSayisi}/${e.kisiSarti} kişi katıldı`}
            alt={e.durum === 'CANCELLED' ? 'Etkinlik kişi sayısı tamamlanmadan iptal edildi.' : `Grup sohbeti ${e.kisiSarti} kişi olunca açılır. O zamana kadar katılanların profilleri gizli.`} />
        </View>
      ) : !mesajlar ? <View style={{ flex: 1 }}><Yukleniyor hata={hata} tekrar={() => yokla(true)} /></View> : (
        <FlatList inverted data={[...mesajlar].reverse()} keyExtractor={(m) => String(m.id)} contentContainerStyle={{ padding: 14, gap: 12 }} keyboardShouldPersistTaps="handled" keyboardDismissMode="interactive"
          renderItem={({ item }) => <Mesaj m={item} benimMi={item.gonderenId === ben?.id} />} />
      )}
      {!kapali && <View style={[s.yaziAlani, { paddingBottom: bottom + 10 }]}>
        <TextInput value={metin} onChangeText={setMetin} placeholder="Gruba bir mesaj yaz..." accessibilityLabel="Mesaj" placeholderTextColor={renk.acikMetin} maxLength={1000} multiline style={s.girdi} />
        <Pressable onPress={gonder} disabled={!metin.trim() || gonderiliyor} accessibilityRole="button" accessibilityLabel="Gönder" style={[s.gonder, (!metin.trim() || gonderiliyor) && { opacity: 0.5 }]}>
          <Feather name="send" size={20} color="#fff" />
        </Pressable>
      </View>}
    </KeyboardAvoidingView>
  );
}

function Mesaj({ m, benimMi }: { m: ChatMesaji; benimMi: boolean }) {
  if (m.sistemMesajiMi) return <View style={s.sistem}><Yazi boyut={12} renkli={renk.soluk} style={{ textAlign: 'center' }}>{m.icerik}</Yazi></View>;
  if (benimMi) {
    return (
      <View style={{ alignSelf: 'flex-end', maxWidth: '80%', alignItems: 'flex-end', gap: 3 }}>
        <View style={[s.balon, s.benim]}><Yazi kalinlik="orta" boyut={15} renkli="#fff">{m.icerik}</Yazi></View>
        <Yazi boyut={11} renkli={renk.acikMetin}>{saat(m.gonderilmeZamani)}</Yazi>
      </View>
    );
  }
  return (
    <View style={{ flexDirection: 'row', gap: 8, maxWidth: '85%', alignItems: 'flex-end' }}>
      <Pressable onPress={() => profileGit(m.gonderenId)} accessibilityRole="link" accessibilityLabel={`${m.gonderenAdSoyad} profili`}><Avatar url={m.gonderenAvatarUrl} boyut={32} /></Pressable>
      <View style={{ gap: 3, flexShrink: 1, alignItems: 'flex-start' }}>
        <Yazi kalinlik="orta" boyut={12} renkli={renk.soluk}>{m.gonderenAdSoyad}</Yazi>
        <View style={[s.balon, s.diger]}><Yazi boyut={15}>{m.icerik}</Yazi></View>
        <Yazi boyut={11} renkli={renk.acikMetin}>{saat(m.gonderilmeZamani)}</Yazi>
      </View>
      <IcerikMenusu tur="MESAJ" hedefId={m.id} kullaniciId={m.gonderenId} ad={m.gonderenAdSoyad} style={{ alignSelf: 'center' }} />
    </View>
  );
}

const s = StyleSheet.create({
  ust: { padding: 10, borderBottomWidth: 1, borderColor: renk.cizgi, backgroundColor: '#fff' },
  sistem: { alignSelf: 'center', backgroundColor: '#f1f5f9', borderRadius: 999, paddingHorizontal: 14, paddingVertical: 6 },
  balon: { paddingHorizontal: 16, paddingVertical: 11, borderRadius: 20 },
  benim: { backgroundColor: renk.anaKoyu, borderBottomRightRadius: 4 },
  diger: { backgroundColor: '#f1f5f9', borderWidth: 1, borderColor: renk.cizgi, borderBottomLeftRadius: 4 },
  yaziAlani: { flexDirection: 'row', alignItems: 'flex-end', gap: 10, paddingHorizontal: 12, paddingTop: 10, borderTopWidth: 1, borderColor: renk.cizgi, backgroundColor: '#fff' },
  girdi: { flex: 1, minHeight: 44, maxHeight: 120, borderRadius: 22, backgroundColor: '#f1f5f9', paddingHorizontal: 16, paddingVertical: 11, fontFamily: yaziTipi.normal, fontSize: 15, color: renk.metin },
  gonder: { width: 44, height: 44, borderRadius: 22, backgroundColor: renk.anaKoyu, alignItems: 'center', justifyContent: 'center' },
});
