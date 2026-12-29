import type { Aktivite, Etkinlik } from '@/api/tipler';

/** Aktivite geçmişi: rotanın bitişine ulaşılanlar ve yarıda bırakılanlar */
export const aktiviteleriAyir = <T extends Pick<Aktivite, 'rotaTamamlandi'>>(liste: T[]) => ({
  tamamlanan: liste.filter((a) => a.rotaTamamlandi === true),
  tamamlanmayan: liste.filter((a) => a.rotaTamamlandi !== true),
});
export type GecmisListesi = keyof ReturnType<typeof aktiviteleriAyir>;

/** Profildeki etkinlikler durumuna göre başlıklar altında; boş başlık gösterilmez. */
export const etkinlikleriGrupla = <T extends Pick<Etkinlik, 'durum'>>(liste: T[]) => [
  { baslik: 'Yaklaşan ve sürenler', liste: liste.filter((e) => e.durum === 'PLANNED' || e.durum === 'ACTIVE') },
  { baslik: 'Tamamlananlar', liste: liste.filter((e) => e.durum === 'COMPLETED') },
  { baslik: 'İptal edilenler', liste: liste.filter((e) => e.durum === 'CANCELLED') },
].filter((g) => g.liste.length > 0);
