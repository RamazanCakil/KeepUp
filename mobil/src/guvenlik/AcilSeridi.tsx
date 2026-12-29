import { Feather } from '@expo/vector-icons';
import { router, usePathname } from 'expo-router';
import { Pressable, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api, hataMetni } from '@/api/istemci';
import type { AcilOzet } from '@/api/tipler';
import { useBildirim } from '@/bilesenler/Bildirim';
import { Yazi } from '@/bilesenler/temel';
import { okunmamislariOku, useOkunmamis } from '@/bildirim/okunmamis';
import { onayla } from '@/ortak/diyalog';
import { UYARI_KALDIRMA_SORUSU } from './metinler';

/** Gruplarından birinde acil durum uyarısı açıksa hangi ekranda olursa olsun altta durur; çarpı yalnızca bu üyeden kaldırır. Canlı takip ekranının kendi bandı vardır. */
export function AcilSeridi() {
  const { acilDurumlar } = useOkunmamis();
  const adres = usePathname();
  const bildir = useBildirim();
  const { bottom } = useSafeAreaInsets();
  if (!acilDurumlar.length || adres.startsWith('/live/')) return null;
  const kaldir = async (u: AcilOzet) => {
    if (!(await onayla('Uyarı kaldırılsın mı?', UYARI_KALDIRMA_SORUSU, 'Kaldır'))) return;
    try {
      await api(`/api/events/${u.etkinlikId}/emergency/${u.acilId}/dismiss`, { method: 'POST' });
      await okunmamislariOku();
    } catch (e) { bildir(hataMetni(e), 'hata'); }
  };
  return (
    <View style={{ backgroundColor: '#b91c1c', paddingBottom: bottom }} accessibilityLiveRegion="assertive">
      {acilDurumlar.map((u) => (
        <View key={u.acilId} style={{ flexDirection: 'row', alignItems: 'center', paddingRight: 10 }}>
          <Pressable accessibilityRole="link" onPress={() => router.push({ pathname: u.benMi ? '/live/[id]' : '/events/[id]/emergencies', params: { id: String(u.etkinlikId) } })} style={{ flex: 1, paddingHorizontal: 16, paddingVertical: 12 }}>
            <Yazi kalinlik="kalin" renkli="#fff">🆘 {u.benMi ? 'Acil durum uyarın hâlâ açık' : `${u.adSoyad} acil durum uyarısı verdi`}</Yazi>
            <Yazi boyut={13} renkli="#fff">{u.etkinlikBasligi}. {u.benMi ? 'Uyarına git' : 'Konumunu gör'} →</Yazi>
          </Pressable>
          {!u.benMi && (
            <Pressable onPress={() => kaldir(u)} accessibilityRole="button" accessibilityLabel="Bu uyarıyı ekranımdan kaldır" hitSlop={6}
              style={{ width: 40, height: 40, borderRadius: 20, backgroundColor: 'rgba(255,255,255,0.15)', alignItems: 'center', justifyContent: 'center' }}><Feather name="x" size={20} color="#fff" /></Pressable>
          )}
        </View>
      ))}
    </View>
  );
}
