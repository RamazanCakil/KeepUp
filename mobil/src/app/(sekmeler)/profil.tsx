import { Redirect, router, useLocalSearchParams } from 'expo-router';
import { ProfilSayfasi } from '@/bilesenler/ProfilSayfasi';
import { useOturum } from '@/oturum/Oturum';

export default function Profilim() {
  const { sekme } = useLocalSearchParams<{ sekme?: string }>();
  const { ben } = useOturum();
  if (!ben) return <Redirect href="/" />;
  return <ProfilSayfasi kullaniciId={ben.id} sekme={sekme} sekmeDegis={(yeni) => router.setParams({ sekme: yeni })} />;
}
