import type { Gorunurluk } from '@/api/tipler';

export const GORUNURLUKLER: { deger: Gorunurluk; yazi: string }[] = [
  { deger: 'PUBLIC', yazi: '🌍 Herkese Açık' },
  { deger: 'FOLLOWERS', yazi: '👥 Takipçiler' },
  { deger: 'PRIVATE', yazi: '🔒 Yalnızca Ben' },
];

/** Gönderinin yanında yazan kısa etiket; herkese açıksa bir şey yazılmaz. */
export const gorunurlukEtiketi = (g: Gorunurluk) => (g === 'PUBLIC' ? null : GORUNURLUKLER.find((x) => x.deger === g)!.yazi);
