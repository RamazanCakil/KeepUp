import { useEffect, useRef } from 'react';
import { api } from '@/api/istemci';
import type { Etkinlik, EtkinlikDurumu } from '@/api/tipler';
import { ayrilmaMetni } from './ayrilmaMetni';
import { onayla } from './diyalog';

export type AyrilmaSonucu = { etkinlikSilindi: boolean };

const dinleyenler = new Set<(id: number, sonuc: AyrilmaSonucu) => void>();

/** Altta açık kalan canlı takip ekranı, sohbetten ayrılınca da konum paylaşmayı bıraksın diye haber alır. */
export function useAyrilinca(id: number, f: (sonuc: AyrilmaSonucu) => void) {
  const ref = useRef(f);
  useEffect(() => { ref.current = f; });
  useEffect(() => {
    const dinle = (ayrilinan: number, sonuc: AyrilmaSonucu) => { if (ayrilinan === id) ref.current(sonuc); };
    dinleyenler.add(dinle);
    return () => { dinleyenler.delete(dinle); };
  }, [id]);
}

/** Onay alıp gruptan çıkar; vazgeçilirse null döner. Sunucu hatası fırlatılır. */
export async function gruptanAyril(e: Etkinlik, benId: number | undefined, durum: EtkinlikDurumu = e.durum): Promise<AyrilmaSonucu | null> {
  const mesaj = ayrilmaMetni(durum, e.organizator?.id === benId, e.katilimciSayisi, e.kisiBekleniyor);
  if (!(await onayla('Gruptan ayrıl', mesaj, 'Ayrıl', true))) return null;
  const sonuc = await api<AyrilmaSonucu>(`/api/events/${e.id}/leave`, { method: 'POST' });
  dinleyenler.forEach((f) => f(e.id, sonuc));
  return sonuc;
}
