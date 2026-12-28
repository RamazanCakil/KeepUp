import { router, usePathname } from 'expo-router';
import { Pressable, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { Yazi } from '@/bilesenler/temel';
import { useOkunmamis } from '@/bildirim/okunmamis';

/** Gruplarından birinde acil durum uyarısı açıksa hangi ekranda olursa olsun altta durur. Canlı takip ekranının kendi bandı vardır. */
export function AcilSeridi() {
  const { acilDurumlar } = useOkunmamis();
  const adres = usePathname();
  const { bottom } = useSafeAreaInsets();
  if (!acilDurumlar.length || adres.startsWith('/live/')) return null;
  return (
    <View style={{ backgroundColor: '#b91c1c', paddingBottom: bottom }} accessibilityLiveRegion="assertive">
      {acilDurumlar.map((u, i) => (
        <Pressable key={i} accessibilityRole="link" onPress={() => router.push({ pathname: '/live/[id]', params: { id: String(u.etkinlikId) } })} style={{ paddingHorizontal: 16, paddingVertical: 12 }}>
          <Yazi kalinlik="kalin" renkli="#fff">🆘 {u.benMi ? 'Acil durum uyarın hâlâ açık' : `${u.adSoyad} acil durum uyarısı verdi`}</Yazi>
          <Yazi boyut={13} renkli="#fff">{u.etkinlikBasligi}. {u.benMi ? 'Uyarına git' : 'Konumunu gör'} →</Yazi>
        </Pressable>
      ))}
    </View>
  );
}
