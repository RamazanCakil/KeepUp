import { isRunningInExpoGo } from 'expo';
import Constants from 'expo-constants';
import { router, usePathname } from 'expo-router';
import { useEffect, useRef } from 'react';
import { Platform } from 'react-native';
import { api } from '@/api/istemci';
import { depo } from '@/oturum/depo';
import { bildirimBaglantisi } from './baglanti';
import { okunmamislariOku } from './okunmamis';

/**
 * Uygulama kapalıyken telefona düşen bildirimler. Üye, Bildirimler ekranından kendisi açar.
 * Expo Go'da çalışmaz; EAS projesi (projectId) olan derlenmiş uygulama gerekir (BENIOKU.md).
 */
const ANAHTAR = 'keepup_telefon_bildirimi'; // açıksa bu cihazın Expo adresi
const projectId: string | undefined = Constants.expoConfig?.extra?.eas?.projectId ?? Constants.easConfig?.projectId;
export const telefonBildirimiDesteklenir = !isRunningInExpoGo() && !!projectId;

// Expo Go'da yüklenmesi bile uyarı verir, o yüzden yalnızca gerekince yüklenir
const kitaplik = () => import('expo-notifications');

export const telefonBildirimiAcikMi = async () => telefonBildirimiDesteklenir && !!(await depo.oku(ANAHTAR));

async function kaydet() {
  const N = await kitaplik();
  const { data } = await N.getExpoPushTokenAsync({ projectId });
  await api('/api/notifications/devices', { method: 'POST', body: { token: data } });
  await depo.yaz(ANAHTAR, data);
}

/** İzin ister ve cihazı kaydeder. İzin verilmediyse false döner. */
export async function telefonBildirimiAc(): Promise<boolean> {
  const N = await kitaplik();
  // Android'de izin penceresi ancak bir kanal varsa çıkar
  if (Platform.OS === 'android') await N.setNotificationChannelAsync('etkinlik', { name: 'Mesajlar ve etkinlikler', importance: N.AndroidImportance.HIGH });
  if (!(await N.requestPermissionsAsync()).granted) return false;
  await kaydet();
  return true;
}

/** Çıkışta da çağrılır: bu telefona artık eski hesabın bildirimi gelmez. */
export async function telefonBildirimiKapat() {
  if (!telefonBildirimiDesteklenir) return;
  const token = await depo.oku(ANAHTAR);
  if (!token) return;
  await depo.sil(ANAHTAR);
  // İnternet yoksa sunucudaki kayıt silinemez; cihazın adresi yine de geçersiz olur
  await Promise.allSettled([api('/api/notifications/devices', { method: 'DELETE', body: { token } }), kitaplik().then((N) => N.unregisterForNotificationsAsync())]);
}

/** Bildirime dokununca ilgili ekranı açar. hazir: giriş yapılmış ve ekranlar çizilmiş */
export function useTelefonBildirimi(hazir: boolean) {
  const adres = useRef('');
  adres.current = usePathname();
  useEffect(() => {
    if (!hazir || !telefonBildirimiDesteklenir) return;
    let bitti = false;
    let abonelikler: { remove: () => void }[] = [];
    (async () => {
      const N = await kitaplik();
      if (bitti) return;
      const git = (yanit: import('expo-notifications').NotificationResponse | null) => {
        const link = bildirimBaglantisi(yanit?.notification.request.content.data?.link);
        if (!yanit) return;
        N.clearLastNotificationResponse();
        if (link && link !== adres.current) router.push(link as never);
      };
      N.setNotificationHandler({
        handleNotification: async (b) => {
          okunmamislariOku();
          const goster = b.request.content.data?.link !== adres.current; // o sohbet zaten ekrandaysa gösterme
          return { shouldShowBanner: goster, shouldShowList: goster, shouldPlaySound: goster, shouldSetBadge: false };
        },
      });
      git(N.getLastNotificationResponse());
      abonelikler = [N.addNotificationResponseReceivedListener(git)];
      // Cihazın adresi zamanla değişebilir: açıksa her açılışta yeniden kaydedilir
      if ((await depo.oku(ANAHTAR)) && (await N.getPermissionsAsync()).granted && !bitti) await kaydet();
    })().catch(() => {});
    return () => { bitti = true; abonelikler.forEach((a) => a.remove()); };
  }, [hazir]);
}
