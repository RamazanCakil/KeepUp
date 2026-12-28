import type { Acil, Guvenlik } from '../api/tipler.ts';
import type { Nokta } from '../ortak/harita.ts';

/** Güvenlik ekranlarının metinleri; sitedeki guvenlik.js ile aynı. */
export const koordinatMetni = ([lat, lng]: Nokta) => `${lat.toFixed(5)}, ${lng.toFixed(5)}`;
export const mesafeMetni = (m: number) => (m < 1000 ? `${Math.round(m / 10) * 10} m` : `${(m / 1000).toFixed(1).replace('.', ',')} km`);
export const yasMetni = (sn: number) => (sn < 60 ? 'az önce' : sn < 3600 ? `${Math.floor(sn / 60)} dk önce` : `${Math.floor(sn / 3600)} sa önce`);
export const acilKonumu = (a: Acil): Nokta | null => (a.lat === null || a.lng === null ? null : [a.lat, a.lng]);

export const ilkNokta = (a: Acil): Nokta | null => (a.ilkLat == null || a.ilkLng == null ? null : [a.ilkLat, a.ilkLng]);

/** Ekran açıkken biten uyarılar çarpıya basılana kadar durur; aynı kişi yeniden uyarı verirse eskisi kalkar. */
export function kapananlariBul(eski: Acil[], yeni: Acil[], kapananlar: Acil[]): Acil[] {
  const bitenler = eski.filter((a) => !a.benMi && !yeni.some((y) => y.id === a.id));
  if (!bitenler.length && !kapananlar.length) return kapananlar;
  return [...kapananlar, ...bitenler].filter((k) => !yeni.some((y) => y.kullaniciId === k.kullaniciId));
}

/** Yakına yazılacak mesaj. Telefonun kendi mesaj uygulamasından gider, KeepUp göndermez. */
export function yardimMesaji(konum: Nokta | null): string {
  if (!konum) return 'Acil durumdayım, bana ulaşmaya çalış.';
  const [lat, lng] = konum.map((x) => x.toFixed(5));
  return `Acil durumdayım, bana ulaşmaya çalış. Konumum: ${lat}, ${lng} https://www.openstreetmap.org/?mlat=${lat}&mlon=${lng}#map=17/${lat}/${lng}`;
}

export type Uyari = { anahtar: string; baslik: string; metin: string };

/** Telefonun titreyeceği ve kilitliyken bildirim düşeceği olaylar; kişinin kendi verdiği uyarı bunlardan değildir. */
export const uyarilar = (g: Guvenlik): Uyari[] => [
  ...g.acilDurumlar.filter((a) => !a.benMi).map((a) => ({
    anahtar: `a${a.id}`, baslik: `🆘 ${a.adSoyad} acil durum uyarısı verdi`, metin: 'Konumunu gör, ona ulaşmaya çalış. Hayati tehlike varsa 112\'yi ara.',
  })),
  ...g.uzaklasanlar.map((u) => ({
    anahtar: `u${u.kullaniciId}`,
    baslik: u.benMi ? `⚠️ Gruptan ${mesafeMetni(u.mesafeM)} uzaklaştın` : `⚠️ ${u.adSoyad} gruptan ${mesafeMetni(u.mesafeM)} uzakta`,
    metin: 'Haritada görmek için aç.',
  })),
];
