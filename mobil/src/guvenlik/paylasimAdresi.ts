import { Platform } from 'react-native';
import { SITE } from '@/api/adres';

/** Yakının açacağı tam adres; bağlantı yoksa null */
export const paylasimAdresi = (yol: string | null) => yol && (Platform.OS === 'web' ? window.location.origin : SITE) + yol;
