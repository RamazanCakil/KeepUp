import { useEffect, useEffectEvent, useRef } from 'react';
import { useHaritaKuyrugu, type HaritaOzellikleri } from './haritaKuyrugu';
import { haritaSayfasi } from './haritaSayfasi';

/** Yalnızca tarayıcıda deneme için; telefonda Harita.tsx kullanılır. */
export function Harita(p: HaritaOzellikleri) {
  const cerceve = useRef<HTMLIFrameElement>(null);
  const mesajGeldi = useHaritaKuyrugu(p, (json) => cerceve.current?.contentWindow?.postMessage(json, '*'));
  const dinle = useEffectEvent((e: MessageEvent) => { if (e.source === cerceve.current?.contentWindow) mesajGeldi(e.data); });
  useEffect(() => {
    const f = (e: MessageEvent) => dinle(e);
    window.addEventListener('message', f);
    return () => window.removeEventListener('message', f);
  }, []);
  return <iframe ref={cerceve} srcDoc={haritaSayfasi} title="Harita" style={{ border: 0, width: '100%', height: '100%' }} />;
}
