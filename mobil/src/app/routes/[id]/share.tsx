import { useLocalSearchParams } from 'expo-router';
import { api } from '@/api/istemci';
import type { Rota } from '@/api/tipler';
import { EtkinlikFormu } from '@/bilesenler/EtkinlikFormu';
import { Yukleniyor } from '@/bilesenler/temel';
import { useVeri } from '@/ortak/kancalar';

/** Kayıtlı rotaya zaman ve yer ekleyip herkese açar */
export default function RotayiPaylas() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const rota = useVeri(() => api<Rota>(`/api/routes/${id}`), id);
  return rota.veri ? <EtkinlikFormu rota={rota.veri} /> : <Yukleniyor hata={rota.hata} tekrar={rota.oku} />;
}
