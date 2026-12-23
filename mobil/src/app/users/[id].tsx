import { useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { ProfilSayfasi, type ProfilSekmesi } from '@/bilesenler/ProfilSayfasi';

export default function KullaniciProfili() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const [sekme, setSekme] = useState<ProfilSekmesi>();
  return <ProfilSayfasi kullaniciId={Number(id)} sekme={sekme} sekmeDegis={setSekme} />;
}
