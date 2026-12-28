import { useSyncExternalStore } from 'react';
import { api } from '@/api/istemci';
import type { AcilOzet } from '@/api/tipler';

type Durum = { sayi: number; telefonBildirimiAcik: boolean; acilDurumlar: AcilOzet[] };

let durum: Durum = { sayi: 0, telefonBildirimiAcik: false, acilDurumlar: [] };
const dinleyenler = new Set<() => void>();
const ayarla = (yeni: Durum) => { durum = yeni; dinleyenler.forEach((f) => f()); };

/** Zildeki sayıyı ve gruplarındaki açık acil durum uyarılarını sunucudan okur; ulaşılamazsa eskisi kalır. */
export async function okunmamislariOku() {
  try {
    const y = await api<{ okunmamis: number; telefonBildirimiAcik: boolean; acilDurumlar: AcilOzet[] }>('/api/notifications/count');
    ayarla({ sayi: y.okunmamis, telefonBildirimiAcik: y.telefonBildirimiAcik, acilDurumlar: y.acilDurumlar });
  } catch { /* sonraki denemede */ }
}
export const okunmamislariSifirla = () => ayarla({ ...durum, sayi: 0 });

export const useOkunmamis = () => useSyncExternalStore((f) => { dinleyenler.add(f); return () => { dinleyenler.delete(f); }; }, () => durum, () => durum);
