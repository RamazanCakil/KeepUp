import { useImperativeHandle, useRef, type Ref } from 'react';
import type { HaritaKomutu, HaritaOlayi } from './haritaSayfasi';
import type { Nokta } from '@/ortak/harita';

export type HaritaRef = { komut: (k: HaritaKomutu) => void };
export type HaritaOzellikleri = { ref?: Ref<HaritaRef>; ilkKomutlar?: () => HaritaKomutu[]; dokunuldu?: (konum: Nokta) => void };

/** Harita sayfası yüklenene kadar gelen komutları bekletir. */
export function useHaritaKuyrugu({ ref, ilkKomutlar, dokunuldu }: HaritaOzellikleri, ilet: (json: string) => void) {
  const hazir = useRef(false);
  const kuyruk = useRef<HaritaKomutu[]>([]);
  useImperativeHandle(ref, () => ({
    komut: (k) => { if (hazir.current) ilet(JSON.stringify(k)); else kuyruk.current.push(k); },
  }));
  return (mesaj: string) => {
    const olay = JSON.parse(mesaj) as HaritaOlayi;
    if (olay.tur === 'dokunma') return dokunuldu?.(olay.konum);
    // Telefon belleği boşaltmak için haritayı kapatıp yeniden açabilir; o yüzden ilk komutlar her "hazir"da yeniden gönderilir
    hazir.current = true;
    [...(ilkKomutlar?.() ?? []), ...kuyruk.current].forEach((k) => ilet(JSON.stringify(k)));
    kuyruk.current = [];
  };
}
