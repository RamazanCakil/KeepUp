import Constants from 'expo-constants';
import { Platform } from 'react-native';

/**
 * KeepUp sunucusunun adresi.
 *  - .env içinde EXPO_PUBLIC_SITE_URL varsa o kullanılır (yayındaki site).
 *  - Yoksa geliştirme sırasında "npx expo start" çalışan bilgisayarın 8080 portu kullanılır.
 */
function siteAdresi(): string {
  if (Platform.OS === 'web') return ''; // tarayıcıda deneme: aynı adres
  const ayar = process.env.EXPO_PUBLIC_SITE_URL?.trim().replace(/\/+$/, '');
  if (ayar) return ayar;
  const bilgisayar = Constants.expoConfig?.hostUri?.split(':')[0];
  return bilgisayar ? `http://${bilgisayar}:8080` : 'http://localhost:8080';
}

export const SITE = siteAdresi();

/** Sunucudan gelen "/uploads/..." yolunu tam adrese çevirir. */
export const tamAdres = (yol: string) => (yol.startsWith('/') ? SITE + yol : yol);
