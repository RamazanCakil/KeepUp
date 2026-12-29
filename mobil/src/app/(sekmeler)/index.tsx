import { router } from 'expo-router';
import { FlatList, Pressable, RefreshControl, StyleSheet, View } from 'react-native';
import { api } from '@/api/istemci';
import type { Aktivite, ApiYaniti } from '@/api/tipler';
import { GonderiKarti } from '@/bilesenler/GonderiKarti';
import { ListeFiltresi, UzaklikSatiri, useListeFiltresi } from '@/bilesenler/ListeFiltresi';
import { Avatar, Banner, BosDurum, Buton, Kart, Yazi, Yukleniyor } from '@/bilesenler/temel';
import { TurFiltresi } from '@/bilesenler/TurFiltresi';
import { useAkis } from '@/ortak/akis';
import { km } from '@/ortak/bicim';
import { seciliMi, uzaklikMetni, yakinaGore } from '@/ortak/filtre';
import { useVeri } from '@/ortak/kancalar';
import { TURLER } from '@/ortak/tur';
import { useOturum } from '@/oturum/Oturum';
import { renk } from '@/tema';

/** Akış: herkesin paylaştığı aktiviteler (giriş gerekmez) */
export default function Akis() {
  const { ben } = useOturum();
  const f = useListeFiltresi();
  const akis = useAkis(f.filtre, ben?.id);
  const { liste, uzakliklar } = yakinaGore(akis.veri ?? [], f.filtre.sirala, f.konum, (p) => p.rotaKoordinatlariJson);
  const paylasilmamis = useVeri(async () => {
    if (!ben) return [];
    const { veri } = await api<ApiYaniti<Aktivite[]>>('/api/activities/my');
    return veri.filter((a) => !a.postOlarakPaylasildi).slice(0, 5);
  }, `${ben?.id}`);

  return (
    <FlatList
      data={liste} keyExtractor={(p) => String(p.id)} contentContainerStyle={{ padding: 16, gap: 16 }}
      initialNumToRender={3} windowSize={7} onEndReached={akis.dahaFazla} onEndReachedThreshold={1.5}
      refreshControl={<RefreshControl refreshing={akis.yenileniyor} onRefresh={() => { akis.yenile(); paylasilmamis.oku(); }} tintColor={renk.ana} colors={[renk.ana]} />}
      renderItem={({ item }) => (
        <View>
          <UzaklikSatiri metin={uzaklikMetni(uzakliklar.get(item.id), f.filtre.sirala)} />
          <GonderiKarti post={item} degisti={(yeni) => akis.setVeri((l) => l.map((p) => (p.id === yeni.id ? yeni : p)))} />
        </View>
      )}
      ListHeaderComponent={
        <View style={{ gap: 16 }}>
          <Banner baslik="Akış" alt="Topluluğun tamamladığı rotalar, fotoğraflar ve hikayeler"><TurFiltresi secili={f.filtre.tur} degis={(tur) => f.degis({ tur })} /></Banner>
          <ListeFiltresi f={f} />
          <PaylasKutusu aktiviteler={paylasilmamis.veri ?? []} />
        </View>
      }
      ListEmptyComponent={akis.veri && seciliMi(f.filtre)
        ? <BosDurum ikon="🔍" baslik="Bu filtrelere uyan sonuç yok" alt={f.filtre.arkadaslar ? 'Arkadaşlarım, takip ettiğin kişileri gösterir.' : undefined} buton="Filtreleri Temizle" onPress={f.temizle} />
        : akis.veri
        ? <BosDurum ikon="🗺️" baslik="Henüz bu kategoride paylaşılan aktivite yok" alt="Bir rotaya katıl, tamamla ve ilk paylaşımı sen yap!" buton="Paylaşılan Rotalara Göz At" onPress={() => router.push('/rotalar')} />
        : <Yukleniyor hata={akis.hata} tekrar={akis.oku} />}
    />
  );
}

function PaylasKutusu({ aktiviteler }: { aktiviteler: Aktivite[] }) {
  const { ben } = useOturum();
  const [baslik, alt] = !ben
    ? ['Rotanı tamamla, anını paylaş', 'Paylaşım yapmak, beğenmek ve yorum yazmak için giriş yap.']
    : aktiviteler.length
      ? ['Henüz paylaşmadığın aktiviteler var 📸', null]
      : ['Paylaşılacak yeni aktiviten yok', 'Bir rotaya katıl, tamamla; aktiviten geçmişine kaydedilir ve buradan fotoğrafla paylaşabilirsin.'];
  return (
    <Kart style={{ gap: 12 }}>
      <View style={{ flexDirection: 'row', gap: 12, alignItems: 'center' }}>
        <Avatar url={ben?.avatarUrl} boyut={42} premium={ben?.premiumMu} kisi={ben ? { id: ben.id, ad: ben.adSoyad } : undefined} />
        <View style={{ flex: 1, gap: 2 }}>
          <Yazi kalinlik="kalin">{baslik}</Yazi>
          {alt && <Yazi boyut={13} renkli={renk.soluk}>{alt}</Yazi>}
        </View>
      </View>
      {aktiviteler.length > 0 && (
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 8 }}>
          {aktiviteler.map((a) => (
            <Pressable key={a.id} style={s.cip} accessibilityRole="button" onPress={() => router.push({ pathname: '/activities/[id]/share', params: { id: String(a.id) } })}>
              <Yazi kalinlik="orta" boyut={13} renkli={renk.anaKoyu}>{TURLER[a.aktiviteTuru].emoji} {a.baslik} • {km(a.mesafeKm)}</Yazi>
            </Pressable>
          ))}
        </View>
      )}
      {!ben ? <Buton kucuk yazi="Giriş Yap" onPress={() => router.push('/giris')} />
        : aktiviteler.length === 0 && <Buton kucuk yazi="Rotaları Keşfet" onPress={() => router.push('/rotalar')} />}
    </Kart>
  );
}
const s = StyleSheet.create({ cip: { backgroundColor: renk.anaAcik, borderRadius: 999, paddingHorizontal: 12, paddingVertical: 9 } });
