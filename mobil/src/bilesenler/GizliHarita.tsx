import { View, type StyleProp, type ViewStyle } from 'react-native';
import { renk } from '@/tema';
import { Yazi } from './temel';

/** Rota, gizlenen başlangıç ve bitiş çevresinin içinde kaldığında haritanın yerine */
export const GizliHarita = ({ boy, style }: { boy: number; style?: StyleProp<ViewStyle> }) => (
  <View style={[{ height: boy, alignItems: 'center', justifyContent: 'center', padding: 16, backgroundColor: renk.cizgi }, style]}>
    <Yazi boyut={13} renkli="#475569" style={{ textAlign: 'center' }}>🔒 Bu rota kısa olduğu için haritası gizli</Yazi>
  </View>
);
