import { sunucuSaati, sunucuTarihi } from '@/ortak/bicim';

/** Yalnızca tarayıcıda deneme için; telefonda TarihSaat.tsx kullanılır. */
export function TarihSaat({ deger, degis }: { deger: Date; degis: (d: Date) => void }) {
  return <input type="datetime-local" aria-label="Tarih ve saat" value={`${sunucuTarihi(deger)}T${sunucuSaati(deger)}`} onChange={(e) => e.target.value && degis(new Date(e.target.value))} />;
}
