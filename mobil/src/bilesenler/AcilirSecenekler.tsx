import { Feather } from '@expo/vector-icons';
import { useState, type ComponentProps } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { Pencere } from '@/guvenlik/Pencere';
import { renk } from '@/tema';
import { Yazi } from './temel';

export type Kutu = { ad: string; deger: string; aktif: boolean; secenekler: { yazi: string; secili: boolean; sec: () => void }[] };

/** Kapalıyken tek satırlık küçük düğme; dokununca kutular açılır, kutuya dokununca seçenekleri gelir */
export function AcilirSecenekler({ ikon, ozet, etiket, aktif, kutular, temizle, not }: {
  ikon: ComponentProps<typeof Feather>['name']; ozet: string; etiket: string; aktif: boolean; kutular: Kutu[]; temizle?: () => void; not?: string;
}) {
  const [buyuk, setBuyuk] = useState(false);
  const [acik, setAcik] = useState<string | null>(null);
  const pencere = kutular.find((k) => k.ad === acik);
  return (
    <View style={{ gap: 8 }}>
      <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
        <Pressable onPress={() => setBuyuk(!buyuk)} hitSlop={6} accessibilityRole="button" accessibilityLabel={etiket} accessibilityState={{ expanded: buyuk }}
          style={[s.dugme, aktif && s.aktif]}>
          <Feather name={ikon} size={14} color={aktif ? renk.anaKoyu : renk.metin} />
          <Yazi kalinlik="kalin" boyut={13} renkli={aktif ? renk.anaKoyu : renk.metin} numberOfLines={1} style={{ flexShrink: 1 }}>{ozet}</Yazi>
          <Feather name={buyuk ? 'chevron-up' : 'chevron-down'} size={15} color={renk.soluk} />
        </Pressable>
        {temizle && (
          <Pressable onPress={temizle} hitSlop={10} accessibilityRole="button" accessibilityLabel="Filtreleri temizle"><Feather name="x" size={18} color={renk.soluk} /></Pressable>
        )}
      </View>
      {buyuk && <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 8 }}>
        {kutular.map((k) => (
          <Pressable key={k.ad} onPress={() => setAcik(k.ad)} accessibilityRole="button" accessibilityLabel={`${k.ad}: ${k.deger}`} style={[s.kutu, k.aktif && s.aktif]}>
            <View style={{ flex: 1 }}>
              <Yazi boyut={11} renkli={renk.soluk}>{k.ad}</Yazi>
              <Yazi kalinlik="kalin" boyut={13} renkli={k.aktif ? renk.anaKoyu : renk.metin} numberOfLines={1}>{k.deger}</Yazi>
            </View>
            <Feather name="chevron-down" size={16} color={renk.soluk} />
          </Pressable>
        ))}
      </View>}
      {buyuk && not && <Yazi boyut={12} renkli={renk.soluk}>{not}</Yazi>}
      {pencere && (
        <Pencere baslik={pencere.ad} kapat={() => setAcik(null)}>
          <View accessibilityRole="radiogroup">
            {pencere.secenekler.map((o) => (
              <Pressable key={o.yazi} onPress={() => { setAcik(null); o.sec(); }} accessibilityRole="radio" accessibilityState={{ checked: o.secili }} style={s.satir}>
                <Yazi kalinlik={o.secili ? 'kalin' : 'normal'} boyut={15} renkli={o.secili ? renk.anaKoyu : renk.metin} style={{ flex: 1 }}>{o.yazi}</Yazi>
                {o.secili && <Feather name="check" size={18} color={renk.anaKoyu} />}
              </Pressable>
            ))}
          </View>
        </Pencere>
      )}
    </View>
  );
}

const s = StyleSheet.create({
  dugme: { flexShrink: 1, minHeight: 36, flexDirection: 'row', alignItems: 'center', gap: 7, backgroundColor: '#fff', borderWidth: 1.5, borderColor: renk.cizgi, borderRadius: 999, paddingHorizontal: 14, paddingVertical: 6 },
  kutu: { flexGrow: 1, flexBasis: '45%', minHeight: 48, flexDirection: 'row', alignItems: 'center', gap: 6, backgroundColor: '#fff', borderWidth: 1.5, borderColor: renk.cizgi, borderRadius: 12, paddingHorizontal: 12, paddingVertical: 6 },
  aktif: { borderColor: renk.ana, backgroundColor: '#f0fdf4' },
  satir: { flexDirection: 'row', alignItems: 'center', minHeight: 46, borderBottomWidth: 1, borderColor: renk.cizgi },
});
