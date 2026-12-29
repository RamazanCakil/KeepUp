import { useCallback, useEffect, useRef, useState } from 'react';
import { AppState } from 'react-native';
import { api } from '@/api/istemci';
import type { Acil, EtkinlikDurumu, Guvenlik } from '@/api/tipler';
import { konumuOku } from '@/konum/konumIzleme';
import { useAralik } from '@/ortak/kancalar';
import { kapananlariBul, uyarilar } from './metinler';
import { yerelUyar } from './yerelUyari';

const YOKLAMA_MS = 4000;
const ARKA_PLAN_MS = 8000;
const KONUM_YENILEME_MS = 30_000;
const BOS: Guvenlik = { acilDurumlar: [], uzaklasanlar: [], uyariGorebilecekler: 0, paylasimYolu: null };

/** Etkinliğin güvenlik bilgilerini izler; yeni bir uyarı çıkınca telefonu titretir ya da kilitliyken bildirim gösterir. */
export function useGuvenlik(etkinlikId: number, durum: EtkinlikDurumu, takipteMi: () => boolean, kapali: boolean) {
  const kok = `/api/events/${etkinlikId}`;
  const [guvenlik, setGuvenlik] = useState(BOS);
  const guncel = useRef(BOS);
  const [kapananlar, setKapananlar] = useState<Acil[]>([]);
  const haberVerilen = useRef(new Set<string>());
  const sira = useRef(0);
  const sonYoklama = useRef(0);
  const sonKonum = useRef(0);
  const okundu = useRef(false);

  const uygula = useCallback((yanit: Guvenlik) => {
    const g = { ...yanit, acilDurumlar: yanit.acilDurumlar.filter((a) => !a.gizledimMi) }; // kendi ekranından kaldırdıkları hiç yokmuş gibi
    const eski = guncel.current.acilDurumlar;
    setKapananlar((k) => kapananlariBul(eski, yanit.acilDurumlar, k));
    guncel.current = g;
    setGuvenlik(g);
    const hepsi = uyarilar(g);
    hepsi.filter((u) => !haberVerilen.current.has(u.anahtar)).forEach(yerelUyar);
    haberVerilen.current = new Set(hepsi.map((u) => u.anahtar));
  }, []);

  /** Bir işlem yapıp yeni durumu alır. Bu sırada yola çıkmış eski bir yanıt yenisini ezmez. */
  const iste = useCallback(async (yol: string, method: 'POST' | 'DELETE', body?: object) => {
    const benimSiram = ++sira.current;
    const g = await api<Guvenlik>(kok + yol, { method, body });
    if (benimSiram === sira.current) uygula(g);
  }, [kok, uygula]);
  const paylasimAyarla = (paylasimYolu: string | null) => { sira.current++; uygula({ ...guncel.current, paylasimYolu }); };

  const yokla = useCallback(async () => {
    const bekleyen = sira.current;
    sonYoklama.current = Date.now();
    try {
      const g = await api<Guvenlik>(`${kok}/safety`);
      if (bekleyen === sira.current) uygula(g);
      okundu.current = true;
      // Takip kapalıyken verilen uyarının konumunu da güncel tut
      if (g.acilDurumlar.some((a) => a.benMi) && !takipteMi() && Date.now() - sonKonum.current > KONUM_YENILEME_MS) {
        sonKonum.current = Date.now();
        const k = await konumuOku();
        if (k && guncel.current.acilDurumlar.some((a) => a.benMi)) await iste('/emergency', 'POST', { lat: k[0], lng: k[1] });
      }
    } catch { /* tekrar denenecek */ }
  }, [kok, uygula, iste]);

  const izleniyor = !kapali && durum !== 'PLANNED';
  useEffect(() => { if (izleniyor) yokla(); }, [izleniyor, yokla]); // ilk bilgi beklemeden gelsin
  useAralik(async () => {
    if (durum !== 'ACTIVE' && okundu.current && !guncel.current.acilDurumlar.length) return;
    await yokla();
  }, izleniyor ? YOKLAMA_MS : null);

  /** Telefon kilitliyken zamanlayıcılar durabilir: arka planda gelen her konumla çağrılır */
  const arkaPlandaYokla = () => {
    if (AppState.currentState !== 'active' && Date.now() - sonYoklama.current > ARKA_PLAN_MS) yokla();
  };

  const kapananiKaldir = (acilId: number) => setKapananlar((k) => k.filter((a) => a.id !== acilId));

  return { guvenlik, guncel, kapananlar, kapananiKaldir, iste, paylasimAyarla, arkaPlandaYokla };
}
