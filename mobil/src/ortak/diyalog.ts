import { Alert, Platform, Share } from 'react-native';
import { SITE } from '@/api/adres';

/** Sitedeki confirm() karşılığı */
export function onayla(baslik: string, mesaj: string, evet: string, tehlikeli = false): Promise<boolean> {
  if (Platform.OS === 'web') return Promise.resolve(window.confirm(`${baslik}\n${mesaj}`));
  return new Promise((coz) => Alert.alert(baslik, mesaj, [
    { text: 'Vazgeç', style: 'cancel', onPress: () => coz(false) },
    { text: evet, style: tehlikeli ? 'destructive' : 'default', onPress: () => coz(true) },
  ], { cancelable: true, onDismiss: () => coz(false) }));
}

export const gonderiyiPaylas = (postId: number) =>
  Share.share({ message: `KeepUp'ta bu aktiviteye göz at! ${SITE}/posts/${postId}` }).catch(() => {});
