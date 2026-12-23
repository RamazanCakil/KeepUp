/** Harita hesapları: mesafe, koordinat ayrıştırma ve küçük (sabit) harita karoları */
export type Nokta = [number, number]; // [enlem, boylam]

export function koordinatlariAyristir(json: string | null | undefined): Nokta[] {
  try {
    const noktalar = JSON.parse(json ?? '[]');
    return Array.isArray(noktalar)
      ? noktalar.filter((p) => Array.isArray(p) && Number.isFinite(p[0]) && Number.isFinite(p[1])).map((p) => [p[0], p[1]])
      : [];
  } catch { return []; }
}

export function haversineKm(a: Nokta, b: Nokta): number {
  const radyan = (d: number) => (d * Math.PI) / 180;
  const dLat = radyan(b[0] - a[0]), dLng = radyan(b[1] - a[1]);
  const x = Math.sin(dLat / 2) ** 2 + Math.cos(radyan(a[0])) * Math.cos(radyan(b[0])) * Math.sin(dLng / 2) ** 2;
  return 6371 * 2 * Math.atan2(Math.sqrt(x), Math.sqrt(1 - x));
}

export function yolUzunluguKm(noktalar: Nokta[]): number {
  let toplam = 0;
  for (let i = 1; i < noktalar.length; i++) toplam += haversineKm(noktalar[i - 1], noktalar[i]);
  return toplam;
}

/** Çok uzun rotaları sunucuya göndermeden önce en fazla ~800 noktaya indirir; ilk ve son nokta korunur. */
export function seyrelt(noktalar: Nokta[], enFazla = 800): Nokta[] {
  const adim = Math.ceil(noktalar.length / enFazla) || 1;
  return noktalar
    .filter((_, i) => i % adim === 0 || i === noktalar.length - 1)
    .map(([lat, lng]) => [Number(lat.toFixed(6)), Number(lng.toFixed(6))]);
}

const KARO = 256;
function piksel([lat, lng]: Nokta, yakinlik: number): [number, number] {
  const boyut = KARO * 2 ** yakinlik;
  const s = Math.sin((Math.max(-85, Math.min(85, lat)) * Math.PI) / 180);
  return [((lng + 180) / 360) * boyut, (0.5 - Math.log((1 + s) / (1 - s)) / (4 * Math.PI)) * boyut];
}

/** Rotayı verilen kutuya sığdıran OpenStreetMap karolarını ve kutu içindeki çizgi noktalarını hesaplar. */
export function sabitHarita(noktalar: Nokta[], en: number, boy: number, bosluk = 20) {
  if (!noktalar.length || en <= 0 || boy <= 0) return null;
  let yakinlik = 16;
  let p: [number, number][] = [];
  let x0 = 0, x1 = 0, y0 = 0, y1 = 0;
  for (; yakinlik >= 1; yakinlik--) {
    p = noktalar.map((n) => piksel(n, yakinlik));
    x0 = Infinity; y0 = Infinity; x1 = -Infinity; y1 = -Infinity;
    for (const [x, y] of p) { x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y); }
    if (x1 - x0 <= Math.max(1, en - 2 * bosluk) && y1 - y0 <= Math.max(1, boy - 2 * bosluk)) break;
  }
  yakinlik = Math.max(1, yakinlik);
  const sol = (x0 + x1) / 2 - en / 2, ust = (y0 + y1) / 2 - boy / 2;
  const adet = 2 ** yakinlik;
  const karolar: { anahtar: string; url: string; sol: number; ust: number }[] = [];
  for (let kx = Math.floor(sol / KARO); kx * KARO < sol + en; kx++) {
    for (let ky = Math.floor(ust / KARO); ky * KARO < ust + boy; ky++) {
      if (ky < 0 || ky >= adet) continue;
      const x = ((kx % adet) + adet) % adet;
      karolar.push({ anahtar: `${kx}/${ky}`, url: `https://tile.openstreetmap.org/${yakinlik}/${x}/${ky}.png`, sol: kx * KARO - sol, ust: ky * KARO - ust });
    }
  }
  return { karolar, cizgi: p.map(([x, y]) => [x - sol, y - ust] as [number, number]) };
}
