import { createContext, use, useCallback, useRef, useState, type ReactNode } from 'react';
import { StyleSheet, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { renk } from '@/tema';
import { Yazi } from './temel';

type Goster = (mesaj: string, tur?: 'tamam' | 'hata') => void;
const Baglam = createContext<Goster>(() => {});
export const useBildirim = () => use(Baglam);

/** Ekranın altında birkaç saniye görünen kısa mesaj (sitedeki toast) */
export function BildirimSaglayici({ children }: { children: ReactNode }) {
  const [mesaj, setMesaj] = useState<{ metin: string; hata: boolean } | null>(null);
  const zamanlayici = useRef<ReturnType<typeof setTimeout>>(undefined);
  const { bottom } = useSafeAreaInsets();
  const goster = useCallback<Goster>((metin, tur = 'tamam') => {
    clearTimeout(zamanlayici.current);
    setMesaj({ metin, hata: tur === 'hata' });
    zamanlayici.current = setTimeout(() => setMesaj(null), 3700);
  }, []);
  return (
    <Baglam value={goster}>
      {children}
      {mesaj && (
        <View style={[s.kutu, { bottom: bottom + 84 }]} accessibilityLiveRegion="polite">
          <View style={[s.mesaj, { backgroundColor: mesaj.hata ? '#dc2626' : renk.metin }]}><Yazi kalinlik="orta" renkli="#fff">{mesaj.metin}</Yazi></View>
        </View>
      )}
    </Baglam>
  );
}

const s = StyleSheet.create({
  kutu: { position: 'absolute', left: 16, right: 16, alignItems: 'center', pointerEvents: 'none' },
  mesaj: { borderRadius: 12, paddingHorizontal: 16, paddingVertical: 12 },
});
