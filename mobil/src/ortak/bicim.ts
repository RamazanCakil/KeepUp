/** Tarih, süre ve sayı biçimleri. Sunucu tarihleri saat dilimi olmadan gönderir ("2026-12-24T09:00:00"), yerel saat sayılır. */
const AYLAR = ['Ocak', 'Şubat', 'Mart', 'Nisan', 'Mayıs', 'Haziran', 'Temmuz', 'Ağustos', 'Eylül', 'Ekim', 'Kasım', 'Aralık'];
const iki = (n: number) => String(n).padStart(2, '0');

export function tarihAyristir(metin: string): Date {
  const p = metin.match(/^(\d{4})-(\d{2})-(\d{2})(?:T(\d{2}):(\d{2})(?::(\d{2}))?)?/);
  if (!p) return new Date(NaN);
  return new Date(+p[1], +p[2] - 1, +p[3], +(p[4] ?? 0), +(p[5] ?? 0), +(p[6] ?? 0));
}

export const ayKisa = (t: string) => AYLAR[tarihAyristir(t).getMonth()].slice(0, 3);
export const gun = (t: string) => iki(tarihAyristir(t).getDate());
/** "24 Ara" */
export const gunAy = (t: string) => `${gun(t)} ${ayKisa(t)}`;
/** "24 Aralık 2026" */
export const uzunTarih = (t: string) => { const d = tarihAyristir(t); return `${iki(d.getDate())} ${AYLAR[d.getMonth()]} ${d.getFullYear()}`; };
/** Hem "2026-12-24T09:05:00" hem "09:05:00" için "09:05" */
export const saat = (t: string) => (t.includes('T') ? t.split('T')[1] : t).slice(0, 5);

/** Sunucuya gönderilecek "2026-12-24" ve "09:05" */
export const sunucuTarihi = (d: Date) => `${d.getFullYear()}-${iki(d.getMonth() + 1)}-${iki(d.getDate())}`;
export const sunucuSaati = (d: Date) => `${iki(d.getHours())}:${iki(d.getMinutes())}`;

export const km = (n: number | null | undefined, basamak = 1) => `${(n ?? 0).toFixed(basamak).replace('.', ',')} km`;

/** "05:09" ya da "1:05:09" */
export function sureyiBicimlendir(toplamSaniye: number): string {
  const s = Math.max(0, Math.floor(toplamSaniye));
  const sa = Math.floor(s / 3600), dk = Math.floor((s % 3600) / 60);
  return sa > 0 ? `${sa}:${iki(dk)}:${iki(s % 60)}` : `${iki(dk)}:${iki(s % 60)}`;
}

/** Etkinlik sayfasındaki geri sayım: "2 gün 3 sa", "3 sa 5 dk", "4 dk 10 sn" */
export function kalanSure(saniye: number): string {
  const g = Math.floor(saniye / 86400), sa = Math.floor((saniye % 86400) / 3600), dk = Math.floor((saniye % 3600) / 60);
  return g > 0 ? `${g} gün ${sa} sa` : sa > 0 ? `${sa} sa ${dk} dk` : `${dk} dk ${saniye % 60} sn`;
}

export const ilkAd = (adSoyad: string) => adSoyad.trim().split(/\s+/)[0] ?? '';
