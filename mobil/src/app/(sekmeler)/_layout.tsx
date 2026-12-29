import { Feather } from '@expo/vector-icons';
import { LinearGradient } from 'expo-linear-gradient';
import { router, useFocusEffect } from 'expo-router';
import { Tabs } from 'expo-router/js-tabs';
import { useCallback, useEffect } from 'react';
import { AppState, Pressable, StyleSheet, useWindowDimensions, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { Avatar, Yazi, type IkonAdi } from '@/bilesenler/temel';
import { okunmamislariOku, useOkunmamis } from '@/bildirim/okunmamis';
import { useAralik } from '@/ortak/kancalar';
import { useGirisGerekli, useOturum } from '@/oturum/Oturum';
import { gecis, renk, yaziTipi } from '@/tema';

const ikon = (ad: IkonAdi) => function SekmeIkonu({ color }: { color: string | import('react-native').ColorValue }) { return <Feather name={ad} size={22} color={color as string} />; };

/** Üst menüdeki zil: okunmamış bildirim sayısı */
function Zil() {
  const { sayi } = useOkunmamis();
  return (
    <Pressable onPress={() => router.push('/bildirimler')} hitSlop={8} accessibilityRole="button" accessibilityLabel={sayi ? `Bildirimler, ${sayi} yeni` : 'Bildirimler'}>
      <Feather name="bell" size={23} color={renk.metin} />
      {sayi > 0 && <View style={s.sayi}><Yazi kalinlik="kalin" boyut={10} renkli="#fff">{sayi > 9 ? '9+' : sayi}</Yazi></View>}
    </Pressable>
  );
}

/** Sitedeki üst menü ve mobil alt menü */
export default function Sekmeler() {
  const { ben } = useOturum();
  const girisGerekli = useGirisGerekli();
  const { bottom } = useSafeAreaInsets();
  const dar = useWindowDimensions().width < 410; // dar ekranda büyütece yer kalsın diye Premium yalnızca simgeyle görünür
  // Zildeki sayı: sekmelere dönünce, uygulama öne gelince ve 45 saniyede bir
  const benId = ben?.id;
  const sayiyiOku = useCallback(() => { if (benId && AppState.currentState !== 'background') okunmamislariOku(); }, [benId]);
  useFocusEffect(sayiyiOku);
  useAralik(sayiyiOku, 45_000);
  useEffect(() => { const a = AppState.addEventListener('change', (d) => { if (d === 'active') sayiyiOku(); }); return () => a.remove(); }, [sayiyiOku]);
  return (
    <Tabs screenOptions={{
      tabBarActiveTintColor: renk.anaKoyu, tabBarInactiveTintColor: renk.soluk,
      sceneStyle: { backgroundColor: renk.zemin },
      tabBarStyle: { height: 62 + bottom },
      tabBarLabelStyle: { fontFamily: yaziTipi.orta, fontSize: 11 },
      headerTitleAlign: 'left',
      headerTitle: () => <Yazi kalinlik="cokKalin" boyut={21} renkli={renk.anaKoyu}>⛰️ KeepUp</Yazi>,
      headerRight: () => (
        <View style={s.sag}>
          <Pressable onPress={() => router.push('/premium')} style={s.premium} accessibilityRole="button" accessibilityLabel="KeepUp Premium"><Yazi kalinlik="kalin" boyut={13} renkli="#854d0e">{dar ? '👑' : '👑 Premium'}</Yazi></Pressable>
          {ben && (
            <Pressable onPress={() => router.push('/kisi-ara')} hitSlop={8} accessibilityRole="button" accessibilityLabel="Kişi ara"><Feather name="search" size={23} color={renk.metin} /></Pressable>
          )}
          {ben && <Zil />}
          {ben ? (
            <Pressable onPress={() => router.push('/profil')} accessibilityRole="button" accessibilityLabel="Profilim"><Avatar url={ben.avatarUrl} boyut={36} premium={ben.premiumMu} /></Pressable>
          ) : (
            <Pressable onPress={() => router.push('/giris')} accessibilityRole="button" hitSlop={8}><Yazi kalinlik="kalin" renkli={renk.anaKoyu}>Giriş Yap</Yazi></Pressable>
          )}
        </View>
      ),
    }}>
      <Tabs.Screen name="index" options={{ title: 'Akış', tabBarIcon: ikon('home') }} />
      <Tabs.Screen name="rotalar" options={{ title: 'Rotalar', tabBarIcon: ikon('map') }} />
      <Tabs.Screen name="olustur" options={{
        title: 'Rota Oluştur', tabBarLabel: () => null, tabBarAccessibilityLabel: 'Rota Oluştur',
        tabBarIcon: () => (
          <LinearGradient colors={gecis.ana} style={s.arti}><Feather name="plus" size={26} color="#fff" /></LinearGradient>
        ),
      }} listeners={{ tabPress: (e) => { e.preventDefault(); if (girisGerekli()) router.push('/routes/create'); } }} />
      <Tabs.Screen name="sohbet" options={{ title: 'Sohbet', tabBarIcon: ikon('message-circle') }} listeners={{ tabPress: (e) => { if (!girisGerekli()) e.preventDefault(); } }} />
      <Tabs.Screen name="profil" options={{ title: ben ? 'Profil' : 'Giriş', tabBarIcon: ikon('user') }} listeners={{ tabPress: (e) => { if (!girisGerekli()) e.preventDefault(); } }} />
    </Tabs>
  );
}

const s = StyleSheet.create({
  sag: { flexDirection: 'row', alignItems: 'center', gap: 14, paddingRight: 16 },
  premium: { backgroundColor: '#fef9c3', borderRadius: 999, paddingHorizontal: 12, paddingVertical: 8 },
  sayi: { position: 'absolute', top: -6, right: -8, minWidth: 18, height: 18, paddingHorizontal: 4, borderRadius: 9, backgroundColor: '#dc2626', alignItems: 'center', justifyContent: 'center' },
  arti: { width: 50, height: 50, borderRadius: 25, alignItems: 'center', justifyContent: 'center', marginTop: 14 },
});
