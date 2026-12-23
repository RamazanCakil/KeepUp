import * as SecureStore from 'expo-secure-store';

/** Oturum bilgisi telefonun şifreli deposunda (Keychain / Keystore) durur. */
export const depo = {
  oku: (anahtar: string) => SecureStore.getItemAsync(anahtar).catch(() => null),
  yaz: (anahtar: string, deger: string) => SecureStore.setItemAsync(anahtar, deger),
  sil: (anahtar: string) => SecureStore.deleteItemAsync(anahtar).catch(() => {}),
};
