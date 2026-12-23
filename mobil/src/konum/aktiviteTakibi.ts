import { haversineKm, type Nokta } from '../ortak/harita.ts';

const BITIS_YARICAPI_KM = 0.04; // bitişe 40 m yaklaşınca tamamlandı
const EN_KOTU_DOGRULUK_M = 60;
const TITRESIM_KM = 0.003; // 3 m altı hareket GPS titreşimidir
const EN_YUKSEK_HIZ = 80; // km/sa üstü GPS sıçramasıdır

export type KonumOkumasi = {
  lat: number; lng: number;
  hizMs?: number | null; rakim?: number | null; dogruluk?: number | null;
  saniye: number; // aktivitenin başından beri geçen süre
};

/** Canlı takibin hesapları: mesafe, hız, rotadaki ilerleme ve bitiş kontrolü. Sitedeki canli-aktivite.html ile aynı kurallar. */
export class AktiviteTakibi {
  mesafeKm = 0;
  anlikKmSa = 0;
  maksKmSa = 0;
  yukseklikKazanci = 0;
  iz: Nokta[] = [];
  readonly rotaKm: number;

  private readonly rota: Nokta[];
  private readonly kumulatif: number[] = [0];
  private sonKonum: Nokta | null = null;
  private sonSaniye = 0;
  private sonRakim: number | null = null;
  private enIyiSegment = 0;
  private ilerlemeKm = 0;

  constructor(rota: Nokta[]) {
    this.rota = rota;
    for (let i = 1; i < rota.length; i++) this.kumulatif.push(this.kumulatif[i - 1] + haversineKm(rota[i - 1], rota[i]));
    this.rotaKm = this.kumulatif[this.kumulatif.length - 1];
  }

  /** Yeni konumu işler; konum güvenilir değilse ya da yerinden kıpırdamadıysa false döner. */
  konumAlindi({ lat, lng, hizMs, rakim, dogruluk, saniye }: KonumOkumasi): boolean {
    if (dogruluk != null && dogruluk > EN_KOTU_DOGRULUK_M) return false;
    const konum: Nokta = [lat, lng];
    if (this.sonKonum) {
      const d = haversineKm(this.sonKonum, konum);
      if (d < TITRESIM_KM) { this.anlikKmSa = 0; return false; }
      const dt = Math.max(0.5, saniye - this.sonSaniye);
      const kmSa = hizMs != null && hizMs >= 0 ? hizMs * 3.6 : d / (dt / 3600);
      if (kmSa > EN_YUKSEK_HIZ) return false;
      this.mesafeKm += d;
      this.anlikKmSa = kmSa;
      this.maksKmSa = Math.max(this.maksKmSa, kmSa);
    }
    if (rakim != null) {
      if (this.sonRakim != null && rakim - this.sonRakim > 1) this.yukseklikKazanci += rakim - this.sonRakim;
      this.sonRakim = rakim;
    }
    this.sonKonum = konum;
    this.sonSaniye = saniye;
    this.iz.push([Number(lat.toFixed(6)), Number(lng.toFixed(6))]);
    this.ilerlemeyiGuncelle(konum);
    return true;
  }

  /** Konumu rota parçalarına izdüşürerek ne kadar ilerlendiğini bulur (geri gitmez). */
  private ilerlemeyiGuncelle(konum: Nokta) {
    const { rota, kumulatif } = this;
    if (rota.length < 2) return;
    const ilk = Math.max(0, this.enIyiSegment - 3), son = Math.min(rota.length - 2, this.enIyiSegment + 80);
    const kx = 111.32 * Math.cos((konum[0] * Math.PI) / 180), ky = 110.57;
    let enYakin = Infinity, ilerlenen = this.ilerlemeKm, segment = this.enIyiSegment;
    for (let i = ilk; i <= son; i++) {
      const a = rota[i], b = rota[i + 1];
      const bx = (b[1] - a[1]) * kx, by = (b[0] - a[0]) * ky;
      const px = (konum[1] - a[1]) * kx, py = (konum[0] - a[0]) * ky;
      const boy2 = bx * bx + by * by;
      const t = boy2 > 0 ? Math.max(0, Math.min(1, (px * bx + py * by) / boy2)) : 0;
      const d = Math.hypot(px - t * bx, py - t * by);
      if (d < enYakin) { enYakin = d; segment = i; ilerlenen = kumulatif[i] + t * (kumulatif[i + 1] - kumulatif[i]); }
    }
    if (enYakin < 0.15 && ilerlenen > this.ilerlemeKm) { this.ilerlemeKm = ilerlenen; this.enIyiSegment = segment; }
  }

  get ilerlemeYuzdesi() { return this.rotaKm > 0 ? Math.min(100, Math.round((this.ilerlemeKm / this.rotaKm) * 100)) : 0; }
  get kalanKm() { return Math.max(0, this.rotaKm - this.ilerlemeKm); }

  /** Bitiş noktasına, rotanın çoğu gidilmiş olarak ulaşıldı mı? */
  get bitiseUlasildiMi(): boolean {
    if (!this.sonKonum || this.rota.length < 2) return false;
    return haversineKm(this.sonKonum, this.rota[this.rota.length - 1]) <= BITIS_YARICAPI_KM
      && (this.ilerlemeYuzdesi >= 85 || this.mesafeKm >= this.rotaKm * 0.7);
  }
}

/** "5:30" (dakika:saniye / km) */
export function tempoMetni(saniye: number, km: number): string {
  if (km < 0.05) return '--:--';
  const s = saniye / km;
  return `${Math.floor(s / 60)}:${String(Math.floor(s % 60)).padStart(2, '0')}`;
}

/** Test düğmesi: rota üzerinde verilen hızla ilerleyen sahte konumlar üretir. */
export function* rotaSimulasyonu(rota: Nokta[], adimKm: () => number): Generator<Nokta> {
  if (rota.length < 2) return;
  yield rota[0];
  let segment = 0, ilerlenen = 0;
  while (segment < rota.length - 1) {
    let hareket = adimKm();
    while (hareket > 0 && segment < rota.length - 1) {
      const uzunluk = haversineKm(rota[segment], rota[segment + 1]);
      if (ilerlenen + hareket < uzunluk) { ilerlenen += hareket; hareket = 0; }
      else { hareket -= uzunluk - ilerlenen; segment++; ilerlenen = 0; }
    }
    if (segment >= rota.length - 1) break;
    const a = rota[segment], b = rota[segment + 1];
    const t = ilerlenen / (haversineKm(a, b) || 1);
    yield [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t];
  }
  yield rota[rota.length - 1];
}
