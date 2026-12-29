import type { AktiviteTuru } from '../api/tipler.ts';
import { haversineKm, koordinatlariAyristir, type Nokta } from './harita.ts';

/** Akış ve Rotalar listelerinin filtreleri (sunucudaki ListeFiltresi) */
export type Siralama = 'varsayilan' | 'yeni' | 'baslangic' | 'bitis';
export type KisiSecimi = 'hepsi' | '3' | '4' | '5' | '6' | 'yok';
export type Filtre = { tur: AktiviteTuru | null; il: number | null; arkadaslar: boolean; kisi: KisiSecimi; sirala: Siralama };
export const BOS_FILTRE: Filtre = { tur: null, il: null, arkadaslar: false, kisi: 'hepsi', sirala: 'varsayilan' };

/** Tür düğmeleri dışında seçilmiş bir filtre var mı? */
export const seciliMi = (f: Filtre) => f.il !== null || f.arkadaslar || f.kisi !== 'hepsi' || f.sirala !== 'varsayilan';

/** Sunucuya giden sorgu. En yakına göre sıralama telefonda yapılır, konum sunucuya gönderilmez. */
export function filtreSorgusu(f: Filtre): string {
  const p: string[] = [];
  if (f.tur) p.push(`tur=${f.tur}`);
  if (f.il !== null) p.push(`il=${f.il}`);
  if (f.arkadaslar) p.push('arkadaslar=true');
  if (f.kisi !== 'hepsi') p.push(`kisi=${f.kisi}`);
  if (f.sirala === 'yeni') p.push('sirala=yeni');
  return p.length ? `?${p.join('&')}` : '';
}

/** En yakına göre sıralama telefonda yapılır; bunun için listenin tamamı gerekir. */
export const yakinaGoreMi = (f: Filtre) => f.sirala === 'baslangic' || f.sirala === 'bitis';

/** Akış bir seferde bu kadar gönderi okur. */
export const AKIS_PARCASI = 10;

/** Akışın bir parçasının adresi. once: yalnızca bu numaralı gönderiden eskiler */
export function akisAdresi(f: Filtre, adet: number, once?: number): string {
  const sorgu = filtreSorgusu(f);
  if (yakinaGoreMi(f)) return `/api/posts${sorgu}`;
  return `/api/posts${sorgu}${sorgu ? '&' : '?'}adet=${adet}${once === undefined ? '' : `&once=${once}`}`;
}

/** Yeni parçayı listenin sonuna ekler; listede zaten olanı ikinci kez eklemez. */
export function parcaEkle<T extends { id: number }>(liste: T[], parca: T[]): T[] {
  const varolan = new Set(liste.map((o) => o.id));
  return [...liste, ...parca.filter((o) => !varolan.has(o.id))];
}

export type Uzakliklar = Map<number, number>;

/** Rotanın seçilen ucu en yakın olandan uzağa dizer. Sıralama yakına göre değilse liste aynen döner. */
export function yakinaGore<T extends { id: number }>(liste: T[], sirala: Siralama, konum: Nokta | null, rota: (o: T) => string | null): { liste: T[]; uzakliklar: Uzakliklar } {
  const uzakliklar: Uzakliklar = new Map();
  if (!konum || (sirala !== 'baslangic' && sirala !== 'bitis')) return { liste, uzakliklar };
  for (const o of liste) {
    const nokta = koordinatlariAyristir(rota(o)).at(sirala === 'bitis' ? -1 : 0);
    if (nokta) uzakliklar.set(o.id, haversineKm(konum, nokta));
  }
  const km = (o: T) => uzakliklar.get(o.id) ?? Number.MAX_VALUE;
  return { liste: [...liste].sort((a, b) => km(a) - km(b)), uzakliklar };
}

export function uzaklikMetni(km: number | undefined, sirala: Siralama): string | null {
  if (km === undefined) return null;
  const sayi = km < 1 ? "1 km'den yakın" : `${(km < 10 ? km.toFixed(1).replace(/\.0$/, '') : String(Math.round(km))).replace('.', ',')} km`;
  return `📍 ${sirala === 'bitis' ? 'Bitişi' : 'Başlangıcı'} sana yaklaşık ${sayi}`;
}
