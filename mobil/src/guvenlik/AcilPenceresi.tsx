import { useEffect, useRef, useState } from 'react';
import { Linking, Platform, View } from 'react-native';
import { ApiHatasi } from '@/api/istemci';
import { Buton, FormHatasi, Yazi } from '@/bilesenler/temel';
import { konumuOku } from '@/konum/konumIzleme';
import type { Nokta } from '@/ortak/harita';
import { renk } from '@/tema';
import { koordinatMetni, yardimMesaji } from './metinler';
import { Pencere } from './Pencere';

export const yuzOnIkiyiAra = () => { Linking.openURL('tel:112').catch(() => {}); };

/** KeepUp yardım çağırmaz: önce 112, sonra gruba uyarı. konum: takip sürüyorsa bilinen son konum */
export function AcilPenceresi({ kapat, konum: bilinen, gorebilecekler, paylasimAcik, gonder, gonderildi }: {
  kapat: () => void; konum: Nokta | null; gorebilecekler: number; paylasimAcik: boolean;
  gonder: (konum: Nokta | null) => Promise<void>; gonderildi: () => void;
}) {
  const [konum, setKonum] = useState<Nokta | null>(bilinen);
  const [araniyor, setAraniyor] = useState(!bilinen);
  const [gidiyor, setGidiyor] = useState(false);
  const [hata, setHata] = useState('');
  const okuma = useRef<Promise<Nokta | null>>(undefined);
  useEffect(() => {
    if (bilinen) return;
    okuma.current = konumuOku();
    okuma.current.then((k) => { setKonum(k); setAraniyor(false); });
  }, []);

  const uyar = async () => {
    setGidiyor(true);
    setHata('');
    try {
      await gonder(konum); // konum beklenmez: uyarı hemen gider, konum sonra bulunursa eklenir
      if (!konum) okuma.current?.then((k) => { if (k) gonder(k).catch(() => {}); });
      gonderildi();
    } catch (e) {
      const neden = e instanceof ApiHatasi && e.durum ? e.message : 'internet bağlantısı yok.';
      setHata(`Uyarı gönderilemedi: ${neden} 112'yi internet olmadan da arayabilirsin.`);
      setGidiyor(false);
    }
  };
  const mesajYaz = () => {
    Linking.openURL(`sms:${Platform.OS === 'ios' ? '&' : '?'}body=${encodeURIComponent(yardimMesaji(konum))}`)
      .catch(() => setHata('Mesaj uygulaması açılamadı.'));
  };

  return (
    <Pencere baslik="Acil Durum" kapat={kapat}>
      <View style={{ backgroundColor: '#fef2f2', borderRadius: 12, padding: 12 }}>
        <Yazi renkli="#991b1b" style={{ lineHeight: 21 }}><Yazi kalinlik="cokKalin" renkli="#991b1b">KeepUp yardım çağırmaz.</Yazi> Hayati tehlike varsa önce 112'yi ara.</Yazi>
      </View>
      <Buton tur="tehlike" yazi="📞 112'yi Ara" onPress={yuzOnIkiyiAra} />
      <Yazi>Konumun: <Yazi kalinlik="kalin" selectable>{konum ? koordinatMetni(konum) : araniyor ? 'aranıyor...' : 'alınamadı'}</Yazi></Yazi>
      <Buton tur="canli" yazi="🆘 Gruba Uyarı Gönder" onPress={uyar} bekliyor={gidiyor} />
      <Yazi boyut={13} renkli={renk.soluk} style={{ lineHeight: 19 }}>
        {gorebilecekler
          ? `Uyarın ve konumun gruptaki ${gorebilecekler} kişiye gösterilir. Canlı takibi süren ya da ekranı açık olanlar birkaç saniyede, diğerleri KeepUp'ı açınca görür. Birinin gördüğünden emin olmak için "Gördü" yazısını bekle.`
          : 'Grupta uyarını görecek başka kimse yok.'}
        {paylasimAcik ? ' Paylaştığın bağlantıyı açan yakının da görür.' : ''}
      </Yazi>
      <Buton tur="cerceve" yazi="💬 Bir Yakınına Mesaj Yaz" onPress={mesajYaz} />
      <FormHatasi mesaj={hata} />
    </Pencere>
  );
}
