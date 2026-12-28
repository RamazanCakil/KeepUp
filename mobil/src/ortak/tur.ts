import type { AktiviteTuru, EtkinlikDurumu } from '@/api/tipler';

export const TURLER: Record<AktiviteTuru, { ad: string; emoji: string; hizKmSa: number }> = {
  RUNNING: { ad: 'Koşu', emoji: '🏃‍♂️', hizKmSa: 10 },
  CYCLING: { ad: 'Bisiklet', emoji: '🚴‍♂️', hizKmSa: 20 },
  HIKING: { ad: 'Doğa Yürüyüşü', emoji: '🥾', hizKmSa: 4 },
  WALKING: { ad: 'Yürüyüş', emoji: '🚶‍♂️', hizKmSa: 5 },
};
export const TUR_LISTESI = Object.keys(TURLER) as AktiviteTuru[];
export const turMetni = (t: AktiviteTuru) => `${TURLER[t].emoji} ${TURLER[t].ad}`;

export const ZORLUKLAR = ['Kolay', 'Orta', 'Zor'];

export const DURUM_ADI: Record<EtkinlikDurumu, string> = { PLANNED: 'Planlandı', ACTIVE: 'Şu an aktif', COMPLETED: 'Tamamlandı', CANCELLED: 'İptal edildi' };
