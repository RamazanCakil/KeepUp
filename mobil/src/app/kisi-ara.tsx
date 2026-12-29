import { useEffect, useState } from 'react';
import { FlatList, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api } from '@/api/istemci';
import type { ApiYaniti, Kisi } from '@/api/tipler';
import { KisiSatiri } from '@/bilesenler/KisiSatiri';
import { BosDurum, Girdi, Yazi, Yukleniyor } from '@/bilesenler/temel';
import { useVeri } from '@/ortak/kancalar';
import { renk } from '@/tema';

/** Üst menüdeki büyüteç: ada ya da kullanıcı adına göre arama (e-postada aranmaz) */
export default function KisiAra() {
  const { bottom } = useSafeAreaInsets();
  const [yazilan, setYazilan] = useState('');
  const [aranan, setAranan] = useState('');
  useEffect(() => { const z = setTimeout(() => setAranan(yazilan.trim()), 300); return () => clearTimeout(z); }, [yazilan]);
  const kisa = aranan.replace(/^@/, '').trim().length < 2;
  const sonuc = useVeri(async () => (kisa ? [] : (await api<ApiYaniti<Kisi[]>>(`/api/users/search?q=${encodeURIComponent(aranan)}`)).veri), aranan);

  return (
    <View style={{ flex: 1 }}>
      <View style={{ padding: 16, paddingBottom: 0 }}>
        <Girdi placeholder="Ad ya da kullanıcı adı" value={yazilan} onChangeText={setYazilan} onSubmitEditing={() => setAranan(yazilan.trim())}
          autoFocus autoCapitalize="none" autoCorrect={false} maxLength={60} returnKeyType="search" clearButtonMode="while-editing" />
      </View>
      <FlatList
        data={sonuc.veri ?? []} keyExtractor={(k) => String(k.id)} keyboardShouldPersistTaps="handled" keyboardDismissMode="on-drag"
        contentContainerStyle={{ padding: 16, gap: 10, paddingBottom: bottom + 24 }}
        renderItem={({ item }) => <KisiSatiri kisi={item} degisti={(yeni) => sonuc.setVeri((l) => l.map((k) => (k.id === yeni.id ? yeni : k)))} />}
        ListEmptyComponent={kisa ? <Yazi renkli={renk.soluk}>Aramak için en az 2 harf yaz.</Yazi>
          : sonuc.veri ? <BosDurum ikon="🔍" baslik={`“${aranan}” için kimse bulunamadı`} />
          : <Yukleniyor hata={sonuc.hata} tekrar={sonuc.oku} />}
      />
    </View>
  );
}
