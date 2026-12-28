import { Image } from 'expo-image';
import { useMemo, useState } from 'react';
import { StyleSheet, View } from 'react-native';
import Svg, { Circle, Polyline } from 'react-native-svg';
import { koordinatlariAyristir, sabitHarita } from '@/ortak/harita';
import { renk } from '@/tema';
import { GizliHarita } from './GizliHarita';
import { Yazi } from './temel';

// OpenStreetMap, uygulamaların kendini tanıtmasını ister
const BASLIKLAR = { 'User-Agent': 'KeepUp/1.0 (mobil uygulama)' };

/** Listelerdeki küçük, dokunulamayan rota haritası. Hafif olsun diye WebView yerine karo resimleri + çizgi kullanır. */
export function SabitHarita({ koordinatlar, uclariGizli = false, boy, bosluk = 20, kaynakYazisi = true }: { koordinatlar: string | null; uclariGizli?: boolean; boy: number; bosluk?: number; kaynakYazisi?: boolean }) {
  const [en, setEn] = useState(0);
  const harita = useMemo(() => sabitHarita(koordinatlariAyristir(koordinatlar), en, boy, bosluk), [koordinatlar, en, boy, bosluk]);
  if (uclariGizli && koordinatlariAyristir(koordinatlar).length < 2) return <GizliHarita boy={boy} />;
  return (
    <View style={{ height: boy, backgroundColor: '#e2e8f0', overflow: 'hidden' }} onLayout={(e) => setEn(Math.round(e.nativeEvent.layout.width))} accessibilityLabel="Rota haritası">
      {harita && (
        <>
          {harita.karolar.map((k) => (
            <Image key={k.anahtar} source={{ uri: k.url, headers: BASLIKLAR }} cachePolicy="disk" style={{ position: 'absolute', left: k.sol, top: k.ust, width: 256, height: 256 }} />
          ))}
          <Svg style={StyleSheet.absoluteFill}>
            <Polyline points={harita.cizgi.map((p) => p.map((n) => n.toFixed(1)).join(',')).join(' ')} fill="none" stroke={renk.rota} strokeWidth={4} strokeLinejoin="round" strokeLinecap="round" />
            {!uclariGizli && <Circle cx={harita.cizgi[0][0]} cy={harita.cizgi[0][1]} r={6} fill={renk.ana} stroke="#fff" strokeWidth={2} />}
            {!uclariGizli && <Circle cx={harita.cizgi[harita.cizgi.length - 1][0]} cy={harita.cizgi[harita.cizgi.length - 1][1]} r={6} fill={renk.kirmizi} stroke="#fff" strokeWidth={2} />}
          </Svg>
          {kaynakYazisi && <View style={s.kaynak}><Yazi boyut={9} renkli="#334155">© OpenStreetMap</Yazi></View>}
        </>
      )}
    </View>
  );
}

const s = StyleSheet.create({ kaynak: { position: 'absolute', right: 0, bottom: 0, backgroundColor: 'rgba(255,255,255,0.8)', paddingHorizontal: 4 } });
