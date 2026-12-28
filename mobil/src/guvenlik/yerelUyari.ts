import { isRunningInExpoGo } from 'expo';
import { AppState, Platform, Vibration } from 'react-native';
import type { Uyari } from './metinler';

/**
 * Canlı takip sürerken telefonun kendi oluşturduğu bildirimler: hiçbir sunucudan geçmez, telefon bildirimi hesabı gerektirmez.
 * Yalnızca takip arka planda çalışırken işe yarar; Expo Go'da arka plan olmadığı için kapalıdır.
 */
const KANAL = 'guvenlik';
const kitaplik = () => import('expo-notifications');

/** Takip başlarken bir kez sorulur; verilmezse uyarılar yalnızca ekran açıkken görünür. */
export async function yerelUyariIzni() {
  if (isRunningInExpoGo()) return;
  try {
    const N = await kitaplik();
    if (Platform.OS === 'android') {
      await N.setNotificationChannelAsync(KANAL, { name: 'Acil durum ve gruptan uzaklaşma', importance: N.AndroidImportance.MAX, vibrationPattern: [0, 300, 150, 300, 150, 300] });
    }
    await N.requestPermissionsAsync();
  } catch { /* uyarılar ekranda yine görünür */ }
}

export async function yerelUyar(u: Uyari) {
  if (AppState.currentState === 'active') { Vibration.vibrate([0, 300, 150, 300, 150, 300]); return; }
  if (isRunningInExpoGo()) return;
  try {
    const N = await kitaplik();
    await N.scheduleNotificationAsync({
      identifier: `guvenlik-${u.anahtar}`, // aynı kişi için yenisi eskisinin yerine geçer
      content: { title: u.baslik, body: u.metin, sound: true },
      trigger: Platform.OS === 'android' ? { channelId: KANAL } : null,
    });
  } catch { /* izin yok */ }
}
