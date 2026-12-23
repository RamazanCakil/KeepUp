import { useRef } from 'react';
import { odemeBittiMi } from '@/ortak/odeme';
import type { OdemeSayfasiOzellikleri } from './OdemeSayfasi';

/** Yalnızca tarayıcıda deneme için; telefonda OdemeSayfasi.tsx kullanılır. */
export function OdemeSayfasi({ adres, bitti }: OdemeSayfasiOzellikleri) {
  const cerceve = useRef<HTMLIFrameElement>(null);
  const yuklendi = () => {
    try { if (odemeBittiMi(cerceve.current!.contentWindow!.location.href)) bitti(); } catch { /* başka sitenin sayfası */ }
  };
  return <iframe ref={cerceve} src={adres} onLoad={yuklendi} title="iyzico ödeme sayfası" style={{ border: 0, width: '100%', height: '100%' }} />;
}
