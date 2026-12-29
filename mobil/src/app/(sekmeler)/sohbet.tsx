import { Feather } from '@expo/vector-icons';
import { router } from 'expo-router';
import { FlatList, Pressable, RefreshControl, StyleSheet, Text, View } from 'react-native';
import { api } from '@/api/istemci';
import type { Etkinlik } from '@/api/tipler';
import { BosDurum, Etiket, Yazi, Yukleniyor } from '@/bilesenler/temel';
import { gunAy, saat } from '@/ortak/bicim';
import { useVeri } from '@/ortak/kancalar';
import { DURUM_ADI, TURLER } from '@/ortak/tur';
import { useOturum } from '@/oturum/Oturum';
import { golge, renk } from '@/tema';

/** Katıldığın grupların sohbetleri: süren ve yaklaşanlar önce */
export default function Sohbet() {
  const { ben } = useOturum();
  const gruplar = useVeri(async () => {
    if (!ben) return [];
    const liste = await api<Etkinlik[]>(`/api/users/${ben.id}/events`);
    const sira = { ACTIVE: 0, PLANNED: 1, COMPLETED: 2, CANCELLED: 3 };
    return liste.sort((a, b) => sira[a.durum] - sira[b.durum]);
  }, `${ben?.id}`);
  return (
    <FlatList
      data={gruplar.veri ?? []} keyExtractor={(e) => String(e.id)} contentContainerStyle={{ padding: 16, gap: 10 }}
      refreshControl={<RefreshControl refreshing={gruplar.yenileniyor} onRefresh={gruplar.yenile} tintColor={renk.ana} colors={[renk.ana]} />}
      ListHeaderComponent={<Yazi kalinlik="cokKalin" boyut={22} accessibilityRole="header" style={{ marginBottom: 4 }}>Sohbetlerim</Yazi>}
      ListEmptyComponent={gruplar.veri
        ? <BosDurum ikon="💬" baslik="Henüz bir gruba katılmadın" alt="Paylaşılan bir rotaya katıldığında o rotanın grup sohbetine otomatik eklenirsin." buton="Paylaşılan Rotaları Keşfet" onPress={() => router.push('/rotalar')} />
        : <Yukleniyor hata={gruplar.hata} tekrar={gruplar.oku} />}
      renderItem={({ item: e }) => (
        <Pressable style={s.grup} accessibilityRole="button" onPress={() => router.push({ pathname: '/chat/[id]', params: { id: String(e.id) } })}>
          <Text style={{ fontSize: 26 }}>{TURLER[e.aktiviteTuru].emoji}</Text>
          <View style={{ flex: 1, gap: 2 }}>
            <Yazi kalinlik="kalin" boyut={15} numberOfLines={1}>{e.baslik}</Yazi>
            <Yazi boyut={12} renkli={renk.soluk}>{gunAy(e.etkinlikTarihi)} {saat(e.etkinlikSaati)} • {e.kisiBekleniyor && e.durum === 'PLANNED' ? `🔒 ${e.katilimciSayisi}/${e.kisiSarti}` : e.katilimciSayisi} kişi • {DURUM_ADI[e.durum]}</Yazi>
          </View>
          {e.durum === 'ACTIVE' && <Etiket yazi="● canlı" zemin={renk.kirmiziAcik} renkli={renk.kirmiziKoyu} />}
          <Feather name="chevron-right" size={20} color={renk.acikMetin} />
        </Pressable>
      )}
    />
  );
}
const s = StyleSheet.create({ grup: { flexDirection: 'row', alignItems: 'center', gap: 12, backgroundColor: '#fff', borderRadius: 16, borderWidth: 1, borderColor: renk.cizgi, padding: 14, ...golge } });
