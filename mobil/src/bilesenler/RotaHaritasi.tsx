import { useState } from 'react';
import { View } from 'react-native';
import { koordinatlariAyristir } from '@/ortak/harita';
import { GizliHarita } from './GizliHarita';
import { Harita } from './Harita';

/** Detay ekranlarındaki etkileşimli rota haritası */
export function RotaHaritasi({ koordinatlar, uclariGizli = false, boy = 280 }: { koordinatlar: string | null; uclariGizli?: boolean; boy?: number }) {
  const [noktalar] = useState(() => koordinatlariAyristir(koordinatlar));
  if (uclariGizli && noktalar.length < 2) return <GizliHarita boy={boy} style={{ borderRadius: 16 }} />;
  return (
    <View style={{ height: boy, borderRadius: 16, overflow: 'hidden' }}>
      <Harita ilkKomutlar={() => [{ tur: 'rota', noktalar, sigdir: true, uclariGizli }]} />
    </View>
  );
}
