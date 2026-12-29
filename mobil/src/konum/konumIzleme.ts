import { isRunningInExpoGo } from 'expo';
import * as Location from 'expo-location';
import { Platform } from 'react-native';

/**
 * Telefonun GPS'ini izler. Derlenmiş uygulamada telefon kilitliyken de sürer (Android'de kalıcı bildirimle).
 * Expo Go arka planda konum veremez; orada ekran açık kaldığı sürece çalışır.
 */
const GOREV = 'keepup-canli-takip';
const ARKA_PLAN_VAR = Platform.OS !== 'web' && !isRunningInExpoGo();

type Dinleyici = (konum: Location.LocationObject) => void;
let dinleyici: Dinleyici | null = null;

if (ARKA_PLAN_VAR) {
  // Görev, uygulama açılır açılmaz tanımlanmış olmalı: bu dosya app/_layout.tsx içinden yüklenir
  const TaskManager = require('expo-task-manager') as typeof import('expo-task-manager');
  TaskManager.defineTask<{ locations: Location.LocationObject[] }>(GOREV, async ({ data, error }) => {
    if (!dinleyici) { // uygulama kapatılıp yeniden açıldıysa eski takip boşuna pil harcamasın
      await Location.stopLocationUpdatesAsync(GOREV).catch(() => {});
      return;
    }
    if (!error) data.locations.forEach(dinleyici);
  });
}

export class KonumIzniYok extends Error {}

export const konumIzniIste = async () => (await Location.requestForegroundPermissionsAsync()).granted;

/** İzlemeyi başlatır ve durdurma işlevini döndürür. İzin verilmezse KonumIzniYok fırlatır. */
export async function konumIzle(yeniKonum: Dinleyici): Promise<() => void> {
  if (!(await konumIzniIste())) throw new KonumIzniYok();
  const ayar = { accuracy: Location.Accuracy.BestForNavigation, timeInterval: 1000, distanceInterval: 0 };
  if (ARKA_PLAN_VAR) {
    try {
      dinleyici = yeniKonum;
      await Location.startLocationUpdatesAsync(GOREV, {
        ...ayar,
        activityType: Location.ActivityType.Fitness,
        pausesUpdatesAutomatically: false,
        showsBackgroundLocationIndicator: true,
        foregroundService: {
          notificationTitle: 'KeepUp aktiviten sürüyor',
          notificationBody: 'Mesafen ve konumun kaydediliyor. Bitirmek için uygulamayı aç.',
          notificationColor: '#059669',
          killServiceOnDestroy: true,
        },
      });
      return () => { dinleyici = null; Location.stopLocationUpdatesAsync(GOREV).catch(() => {}); };
    } catch {
      dinleyici = null; // arka plan başlatılamadı: ekran açıkken izlemeyle devam et
    }
  }
  const abonelik = await Location.watchPositionAsync(ayar, yeniKonum);
  return () => abonelik.remove();
}

/** Acil durum için kesin konum; 10 saniyede bulunamazsa telefonun son 2 dakikada bildiği konum, o da yoksa null. */
export async function konumuOku(): Promise<[number, number] | null> {
  try {
    if (!(await konumIzniIste())) return null;
    const k = await Promise.race([
      Location.getCurrentPositionAsync({ accuracy: Location.Accuracy.High }).catch(() => null),
      new Promise<null>((coz) => setTimeout(() => coz(null), 10_000)),
    ]) ?? await Location.getLastKnownPositionAsync({ maxAge: 120_000 });
    return k && [k.coords.latitude, k.coords.longitude];
  } catch { return null; }
}

/** Haritayı ortalamak ve en yakın rotaları bulmak için tek seferlik yaklaşık konum; 10 saniyede alınamazsa null. */
export async function suankiKonum(): Promise<[number, number] | null> {
  try {
    if (!(await konumIzniIste())) return null;
    const k = await Promise.race([
      Location.getCurrentPositionAsync({ accuracy: Location.Accuracy.Balanced }).catch(() => null),
      new Promise<null>((coz) => setTimeout(() => coz(null), 10_000)),
    ]) ?? await Location.getLastKnownPositionAsync({ maxAge: 600_000 });
    return k && [k.coords.latitude, k.coords.longitude];
  } catch { return null; }
}
