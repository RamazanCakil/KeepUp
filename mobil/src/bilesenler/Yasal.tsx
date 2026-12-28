import * as WebBrowser from 'expo-web-browser';
import { View } from 'react-native';
import { SITE } from '@/api/adres';
import { renk } from '@/tema';
import { Yazi } from './temel';

/** Yasal metinler tek yerde, sitede durur; uygulama içi tarayıcıda açılır. */
export const siteSayfasiAc = (yol: '/gizlilik' | '/hakkimizda' | '/iade' | '/kullanim-kosullari' | '/mesafeli-satis') => { WebBrowser.openBrowserAsync(SITE + yol); };

export const YasalBaglantilar = () => (
  <View style={{ flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'center', gap: 20, padding: 12 }}>
    <Baglanti yazi="Hakkımızda ve İletişim" onPress={() => siteSayfasiAc('/hakkimizda')} />
    <Baglanti yazi="Gizlilik" onPress={() => siteSayfasiAc('/gizlilik')} />
    <Baglanti yazi="Kullanım Koşulları" onPress={() => siteSayfasiAc('/kullanim-kosullari')} />
    <Baglanti yazi="Harita © OpenStreetMap" onPress={() => { WebBrowser.openBrowserAsync('https://www.openstreetmap.org/copyright'); }} />
  </View>
);
const Baglanti = ({ yazi, onPress }: { yazi: string; onPress: () => void }) => (
  <Yazi accessibilityRole="link" onPress={onPress} boyut={12} renkli={renk.soluk} style={{ paddingVertical: 6 }}>{yazi}</Yazi>
);
