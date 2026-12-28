import { StyleSheet, View } from 'react-native';
import { RotaHaritasi } from './RotaHaritasi';
import { Yazi } from './temel';

/** Sol üstünde mesafe ve süre yazan rota haritası */
export const RotaOnizleme = ({ koordinatlar, uclariGizli, yazi }: { koordinatlar: string; uclariGizli?: boolean; yazi: string }) => (
  <View>
    <RotaHaritasi koordinatlar={koordinatlar} uclariGizli={uclariGizli} />
    <View style={s.kutu}><Yazi kalinlik="kalin" boyut={12} renkli="#fff">{yazi}</Yazi></View>
  </View>
);
const s = StyleSheet.create({ kutu: { position: 'absolute', left: 10, top: 10, backgroundColor: 'rgba(15,23,42,0.8)', borderRadius: 999, paddingHorizontal: 12, paddingVertical: 6, pointerEvents: 'none' } });
