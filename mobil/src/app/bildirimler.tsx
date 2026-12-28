import { router, type Href } from 'expo-router';
import { useEffect, useState } from 'react';
import { FlatList, Linking, Pressable, RefreshControl, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api, hataMetni } from '@/api/istemci';
import type { Bildirim } from '@/api/tipler';
import { useBildirim } from '@/bilesenler/Bildirim';
import { BosDurum, Buton, Etiket, Kart, Yazi, Yukleniyor } from '@/bilesenler/temel';
import { okunmamislariOku, okunmamislariSifirla, useOkunmamis } from '@/bildirim/okunmamis';
import { telefonBildirimiAc, telefonBildirimiAcikMi, telefonBildirimiDesteklenir, telefonBildirimiKapat } from '@/bildirim/telefonBildirimi';
import { gunAy, saat } from '@/ortak/bicim';
import { onayla } from '@/ortak/diyalog';
import { useVeri } from '@/ortak/kancalar';
import { useOturum } from '@/oturum/Oturum';
import { renk } from '@/tema';

/** Zil simgesiyle açılan liste. Görülen bildirimler okunmuş sayılır, "Yeni" işareti bu ziyarette kalır. */
export default function Bildirimler() {
  const { ben } = useOturum();
  const { bottom } = useSafeAreaInsets();
  const { telefonBildirimiAcik } = useOkunmamis();
  const liste = useVeri(async () => {
    const bildirimler = await api<Bildirim[]>('/api/notifications');
    if (bildirimler.some((b) => !b.okundu)) {
      api(`/api/notifications/read?sonId=${Math.max(...bildirimler.map((b) => b.id))}`, { method: 'POST' }).then(okunmamislariOku).catch(() => {});
      okunmamislariSifirla();
    }
    return bildirimler;
  }, `${ben?.id}`);
  return (
    <FlatList
      data={liste.veri ?? []} keyExtractor={(b) => String(b.id)} contentContainerStyle={{ padding: 16, gap: 10, paddingBottom: bottom + 24 }}
      refreshControl={<RefreshControl refreshing={liste.yenileniyor} onRefresh={liste.yenile} tintColor={renk.ana} colors={[renk.ana]} />}
      ListHeaderComponent={telefonBildirimiAcik && telefonBildirimiDesteklenir ? <TelefonAyari /> : undefined}
      ListEmptyComponent={liste.veri
        ? <BosDurum ikon="🔔" baslik="Henüz bildirimin yok" alt="Gruplarına mesaj gelince, etkinliğine biri katılınca ya da etkinliğin başlayınca, değişince veya iptal olunca burada görürsün." />
        : <Yukleniyor hata={liste.hata} tekrar={liste.oku} />}
      renderItem={({ item: b }) => (
        <Pressable disabled={!b.link} onPress={() => router.push(b.link as Href)} accessibilityRole={b.link ? 'link' : undefined} style={[s.satir, !b.okundu && s.yeni]}>
          <Text style={{ fontSize: 22 }}>{b.ikon}</Text>
          <View style={{ flex: 1, gap: 3 }}>
            <Yazi kalinlik="kalin" boyut={15}>{b.baslik}</Yazi>
            <Yazi style={{ lineHeight: 20 }}>{b.metin}</Yazi>
            <Yazi boyut={12} renkli={renk.soluk}>{gunAy(b.zaman)} {saat(b.zaman)}</Yazi>
          </View>
          {!b.okundu && <Etiket yazi="Yeni" zemin={renk.anaKoyu} renkli="#fff" />}
        </Pressable>
      )}
    />
  );
}

function TelefonAyari() {
  const bildir = useBildirim();
  const [acik, setAcik] = useState<boolean | null>(null);
  const [bekliyor, setBekliyor] = useState(false);
  useEffect(() => { telefonBildirimiAcikMi().then(setAcik); }, []);
  if (acik === null) return null;

  const degistir = async () => {
    setBekliyor(true);
    try {
      if (acik) { await telefonBildirimiKapat(); setAcik(false); }
      else if (await telefonBildirimiAc()) setAcik(true);
      else if (await onayla('Bildirim izni kapalı', 'KeepUp bildirimlerine telefonunun ayarlarından izin verebilirsin.', 'Ayarları Aç')) Linking.openSettings();
    } catch (e) { bildir(hataMetni(e), 'hata'); }
    finally { setBekliyor(false); }
  };
  return (
    <Kart style={{ gap: 10 }}>
      <Yazi kalinlik="kalin" boyut={16}>{acik ? '🔔 Telefon bildirimleri açık' : '🔕 Telefon bildirimleri kapalı'}</Yazi>
      <Yazi boyut={13} renkli={renk.soluk} style={{ lineHeight: 19 }}>
        Uygulama kapalıyken de haber verir. Bildirimler Expo ile Google ya da Apple sunucularından (ABD) geçer; etkinliğin adı yazar, mesajın metni ve kişi adları yazmaz.
      </Yazi>
      <Buton kucuk tur={acik ? 'cerceve' : 'ana'} yazi={acik ? 'Kapat' : 'Telefon Bildirimlerini Aç'} onPress={degistir} bekliyor={bekliyor} />
    </Kart>
  );
}

const s = StyleSheet.create({
  satir: { flexDirection: 'row', alignItems: 'flex-start', gap: 12, backgroundColor: '#fff', borderRadius: 16, borderWidth: 1, borderColor: renk.cizgi, padding: 14 },
  yeni: { backgroundColor: '#f0fdf4', borderColor: '#bbf7d0' },
});
