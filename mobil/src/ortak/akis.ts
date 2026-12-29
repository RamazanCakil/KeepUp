import { useRef } from 'react';
import { api } from '@/api/istemci';
import type { Post } from '@/api/tipler';
import { AKIS_PARCASI, akisAdresi, parcaEkle, yakinaGoreMi, type Filtre } from './filtre';
import { useVeri } from './kancalar';

const EN_COK = 100; // sunucunun bir seferde verdiği en fazla gönderi

/** Akış listesi: 10'ar gönderi okunur, listenin sonuna gelince `dahaFazla` devamını ekler. */
export function useAkis(filtre: Filtre, kullaniciId: number | undefined) {
  const anahtar = `${akisAdresi(filtre, AKIS_PARCASI)}-${kullaniciId}`;
  const durum = useRef({ anahtar, adet: 0, bitti: false, suruyor: false, surum: 0 });
  if (durum.current.anahtar !== anahtar) durum.current = { anahtar, adet: 0, bitti: false, suruyor: false, surum: 0 };

  const akis = useVeri(async () => {
    const d = durum.current;
    // Ekrana geri dönülünce o ana kadar açılmış gönderilerin hepsi tazelenir, liste başa sarmaz
    const adet = Math.min(EN_COK, Math.max(AKIS_PARCASI, d.adet));
    const liste = await api<Post[]>(akisAdresi(filtre, adet));
    d.surum++;
    d.adet = liste.length;
    d.bitti = yakinaGoreMi(filtre) || liste.length < adet;
    return liste;
  }, anahtar);

  const dahaFazla = async () => {
    const d = durum.current, son = akis.veri?.at(-1);
    if (!son || d.bitti || d.suruyor) return;
    d.suruyor = true;
    const surum = d.surum;
    try {
      const parca = await api<Post[]>(akisAdresi(filtre, AKIS_PARCASI, son.id));
      if (d !== durum.current || surum !== d.surum) return; // bu arada filtre değişti ya da liste yenilendi
      d.bitti = parca.length < AKIS_PARCASI;
      d.adet += parca.length;
      akis.setVeri((l) => parcaEkle(l, parca));
    } catch { /* bağlantı hatası: biraz daha kaydırınca yeniden denenir */ } finally { d.suruyor = false; }
  };
  return { ...akis, dahaFazla };
}
