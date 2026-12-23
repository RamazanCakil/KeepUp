import { Feather } from '@expo/vector-icons';
import { router } from 'expo-router';
import { Pressable, type StyleProp, type ViewStyle } from 'react-native';
import type { SikayetTuru } from '@/api/tipler';
import { useGirisGerekli, useOturum } from '@/oturum/Oturum';
import { renk } from '@/tema';

/** Başkasının içeriğindeki "⋯" düğmesi: şikayet et ya da sahibini engelle. Kendi içeriğinde görünmez. */
export function IcerikMenusu({ tur, hedefId, kullaniciId, ad, renkli = renk.soluk, style }: {
  tur: SikayetTuru; hedefId: number; kullaniciId: number | null | undefined; ad: string | null; renkli?: string; style?: StyleProp<ViewStyle>;
}) {
  const { ben } = useOturum();
  const girisGerekli = useGirisGerekli();
  if (!kullaniciId || kullaniciId === ben?.id) return null;
  return (
    <Pressable accessibilityRole="button" accessibilityLabel={`${ad ?? 'Kullanıcı'}: şikayet et veya engelle`} hitSlop={10} style={[{ padding: 4 }, style]}
      onPress={() => { if (girisGerekli()) router.push({ pathname: '/sikayet', params: { tur, hedefId: String(hedefId), kullaniciId: String(kullaniciId), ad: ad ?? 'Bu kullanıcı' } }); }}>
      <Feather name="more-horizontal" size={20} color={renkli} />
    </Pressable>
  );
}
