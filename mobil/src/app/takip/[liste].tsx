import { Stack, useLocalSearchParams } from 'expo-router';
import { FlatList, RefreshControl } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api } from '@/api/istemci';
import type { ApiYaniti, Kisi } from '@/api/tipler';
import { KisiSatiri } from '@/bilesenler/KisiSatiri';
import { BosDurum, Yukleniyor } from '@/bilesenler/temel';
import { useVeri } from '@/ortak/kancalar';
import { renk } from '@/tema';

/** Takipçilerim ve takip ettiklerim: liste = followers | following */
export default function TakipListesi() {
  const takipciler = useLocalSearchParams<{ liste: string }>().liste === 'followers';
  const { bottom } = useSafeAreaInsets();
  const kisiler = useVeri(async () => (await api<ApiYaniti<Kisi[]>>(`/api/users/me/${takipciler ? 'followers' : 'following'}`)).veri, String(takipciler));
  return (
    <>
      <Stack.Screen options={{ title: takipciler ? 'Takipçilerim' : 'Takip Ettiklerim' }} />
      {!kisiler.veri ? <Yukleniyor hata={kisiler.hata} tekrar={kisiler.oku} /> : (
        <FlatList
          data={kisiler.veri} keyExtractor={(k) => String(k.id)} contentContainerStyle={{ padding: 16, gap: 10, paddingBottom: bottom + 24 }}
          refreshControl={<RefreshControl refreshing={kisiler.yenileniyor} onRefresh={kisiler.yenile} tintColor={renk.ana} colors={[renk.ana]} />}
          renderItem={({ item }) => <KisiSatiri kisi={item} degisti={(yeni) => kisiler.setVeri((l) => l.map((k) => (k.id === yeni.id ? yeni : k)))} />}
          ListEmptyComponent={takipciler ? <BosDurum ikon="👥" baslik="Henüz takipçin yok" />
            : <BosDurum ikon="👥" baslik="Henüz kimseyi takip etmiyorsun" alt="Üst menüdeki büyüteçle kişi arayabilirsin." />}
        />
      )}
    </>
  );
}
