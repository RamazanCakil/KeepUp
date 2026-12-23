import { useState } from 'react';
import { View } from 'react-native';
import { koordinatlariAyristir } from '@/ortak/harita';
import { Harita } from './Harita';

/** Detay ekranlarındaki etkileşimli rota haritası */
export function RotaHaritasi({ koordinatlar, boy = 280 }: { koordinatlar: string | null; boy?: number }) {
  const [noktalar] = useState(() => koordinatlariAyristir(koordinatlar));
  return (
    <View style={{ height: boy, borderRadius: 16, overflow: 'hidden' }}>
      <Harita ilkKomutlar={() => [{ tur: 'rota', noktalar, sigdir: true }]} />
    </View>
  );
}
