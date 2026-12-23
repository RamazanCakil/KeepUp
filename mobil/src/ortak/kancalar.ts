import { useFocusEffect } from 'expo-router';
import { useCallback, useEffect, useRef, useState } from 'react';
import { ApiHatasi, hataMetni } from '@/api/istemci';

// Silinmiş ya da engel yüzünden artık açılmayan içeriğin eskisi ekranda kalmasın
const silinmis = (e: unknown) => e instanceof ApiHatasi && e.durum === 404;

/**
 * Ekran her öne geldiğinde veriyi sunucudan okur. Eski veri, yenisi gelene kadar ekranda kalır.
 * `anahtar` değişince (ör. filtre, kullanıcı) eski veri silinip yeniden okunur.
 */
export function useVeri<T>(getir: () => Promise<T>, anahtar: string) {
  const [durum, setDurum] = useState<{ anahtar: string; veri: T | null; hata: string | null }>({ anahtar, veri: null, hata: null });
  const [yenileniyor, setYenileniyor] = useState(false);
  const getirRef = useRef(getir);
  const sira = useRef(0);
  useEffect(() => { getirRef.current = getir; });

  const oku = useCallback(async () => {
    const benimSiram = ++sira.current;
    try {
      const veri = await getirRef.current();
      if (benimSiram === sira.current) setDurum({ anahtar, veri, hata: null });
    } catch (e) {
      if (benimSiram === sira.current) setDurum((o) => ({ anahtar, veri: o.anahtar === anahtar && !silinmis(e) ? o.veri : null, hata: hataMetni(e) }));
    }
  }, [anahtar]);

  useFocusEffect(useCallback(() => { oku(); return () => { sira.current++; }; }, [oku]));

  const yenile = useCallback(async () => {
    setYenileniyor(true);
    await oku();
    setYenileniyor(false);
  }, [oku]);

  const guncel = durum.anahtar === anahtar;
  return {
    veri: guncel ? durum.veri : null,
    hata: guncel ? durum.hata : null,
    yenileniyor, yenile, oku,
    setVeri: (f: (eski: T) => T) => setDurum((o) => (o.veri === null ? o : { ...o, veri: f(o.veri) })),
  };
}

/** Bileşen ekranda olduğu sürece `f`yi belirli aralıkla çağırır; önceki çağrı bitmeden yenisi başlamaz. ms=null ise durur. */
export function useAralik(f: () => void | Promise<void>, ms: number | null) {
  const ref = useRef(f);
  useEffect(() => { ref.current = f; });
  useEffect(() => {
    if (ms === null) return;
    let calisiyor = false;
    const z = setInterval(async () => {
      if (calisiyor) return;
      calisiyor = true;
      try { await ref.current(); } finally { calisiyor = false; }
    }, ms);
    return () => clearInterval(z);
  }, [ms]);
}
