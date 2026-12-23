import { Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import type { AktiviteTuru } from '@/api/tipler';
import { TUR_LISTESI, TURLER } from '@/ortak/tur';
import { Yazi } from './temel';

/** Akış ve Rotalar başındaki yuvarlak kategori düğmeleri */
export function TurFiltresi({ secili, degis }: { secili: AktiviteTuru | null; degis: (t: AktiviteTuru | null) => void }) {
  return (
    <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ gap: 16, paddingTop: 12, paddingHorizontal: 2 }}>
      {[null, ...TUR_LISTESI].map((t) => (
        <Pressable key={t ?? 'tumu'} onPress={() => degis(t)} accessibilityRole="button" accessibilityState={{ selected: t === secili }} accessibilityLabel={t ? TURLER[t].ad : 'Tümü'} style={{ alignItems: 'center', gap: 6 }}>
          <View style={[s.daire, t === secili && { borderColor: '#facc15' }]}><Text style={{ fontSize: 24 }}>{t ? TURLER[t].emoji : '🌟'}</Text></View>
          <Yazi kalinlik="orta" boyut={12} renkli="#fff">{t ? TURLER[t].ad : 'Tümü'}</Yazi>
        </Pressable>
      ))}
    </ScrollView>
  );
}
const s = StyleSheet.create({ daire: { width: 54, height: 54, borderRadius: 27, backgroundColor: 'rgba(255,255,255,0.95)', borderWidth: 3, borderColor: 'transparent', alignItems: 'center', justifyContent: 'center' } });
