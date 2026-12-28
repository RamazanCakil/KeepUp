import { useLocalSearchParams } from 'expo-router';
import { api } from '@/api/istemci';
import type { Etkinlik } from '@/api/tipler';
import { EtkinlikFormu } from '@/bilesenler/EtkinlikFormu';
import { Yukleniyor } from '@/bilesenler/temel';
import { useVeri } from '@/ortak/kancalar';

/** Organizatör, başlamamış etkinliğinin bilgilerini değiştirir (yetkiyi sunucu denetler) */
export default function EtkinligiDuzenle() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const etkinlik = useVeri(() => api<Etkinlik>(`/api/events/${id}`), id);
  return etkinlik.veri ? <EtkinlikFormu rota={etkinlik.veri.rota} etkinlik={etkinlik.veri} /> : <Yukleniyor hata={etkinlik.hata} tekrar={etkinlik.oku} />;
}
