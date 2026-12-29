import { useEffect, useRef, useState } from 'react';
import { Linking, View } from 'react-native';
import { ApiHatasi } from '@/api/istemci';
import type { AcilKisi } from '@/api/tipler';
import { Buton, FormHatasi, Yazi } from '@/bilesenler/temel';
import { konumuOku } from '@/konum/konumIzleme';
import type { Nokta } from '@/ortak/harita';
import { renk } from '@/tema';
import { koordinatMetni, yardimMesaji } from './metinler';
import { Pencere } from './Pencere';
import { mesajiAc, YakinaMesaj } from './YakinaMesaj';

export const yuzOnIkiyiAra = () => { Linking.openURL('tel:112').catch(() => {}); };

/**
 * KeepUp yardım çağırmaz: önce 112, sonra gruba uyarı, ardından yakınlara mesaj.
 * konum: takip sürüyorsa bilinen son konum. baglanti: canlı konum bağlantısı; uyarı verilince sunucu açar.
 * yalnizMesaj: uyarı zaten açık, doğrudan mesaj bölümü gösterilir
 */
export function AcilPenceresi({ kapat, konum: bilinen, gorebilecekler, paylasimAcik, kisiler, baglanti, gonder, yalnizMesaj = false }: {
  kapat: () => void; konum: Nokta | null; gorebilecekler: number; paylasimAcik: boolean; kisiler: AcilKisi[]; baglanti: () => string | null;
  gonder: (konum: Nokta | null) => Promise<void>; yalnizMesaj?: boolean;
}) {
  const [okunanKonum, setOkunanKonum] = useState<Nokta | null>(null);
  const konum = bilinen ?? okunanKonum;
  const [araniyor, setAraniyor] = useState(!bilinen);
  const [gidiyor, setGidiyor] = useState(false);
  const [gonderildi, setGonderildi] = useState(false);
  const [mesajda, setMesajda] = useState(yalnizMesaj);
  const [hata, setHata] = useState('');
  const okuma = useRef<Promise<Nokta | null>>(undefined);
  useEffect(() => {
    if (bilinen) return;
    okuma.current = konumuOku();
    okuma.current.then((k) => { setOkunanKonum(k); setAraniyor(false); });
  }, []);
  const metin = () => yardimMesaji(konum, baglanti());

  const uyar = async () => {
    setGidiyor(true);
    setHata('');
    try {
      await gonder(konum); // konum beklenmez: uyarı hemen gider, konum sonra bulunursa eklenir
      if (!konum) okuma.current?.then((k) => { if (k) gonder(k).catch(() => {}); });
      setGonderildi(true);
      setMesajda(true);
      if (kisiler.length) mesajiAc(kisiler.map((k) => k.telefon), metin());
    } catch (e) {
      const neden = e instanceof ApiHatasi && e.durum ? e.message : 'internet bağlantısı yok.';
      setHata(`Uyarı gönderilemedi: ${neden} 112'yi ve mesajı internet olmadan da kullanabilirsin.`);
      setGidiyor(false);
    }
  };

  if (mesajda) return (
    <Pencere baslik={gonderildi ? 'Uyarın Gruba Gönderildi' : 'Yakınına Mesaj'} kapat={kapat}>
      <YakinaMesaj kisiler={kisiler} metin={metin} baglantiVar={!!baglanti()} />
      <Buton tur="cerceve" yazi="📞 112'yi Ara" onPress={yuzOnIkiyiAra} />
    </Pencere>
  );
  return (
    <Pencere baslik="Acil Durum" kapat={kapat}>
      <View style={{ backgroundColor: '#fef2f2', borderRadius: 12, padding: 12 }}>
        <Yazi renkli="#991b1b" style={{ lineHeight: 21 }}><Yazi kalinlik="cokKalin" renkli="#991b1b">KeepUp yardım çağırmaz.</Yazi> Hayati tehlike varsa önce 112'yi ara.</Yazi>
      </View>
      <Buton tur="tehlike" yazi="📞 112'yi Ara" onPress={yuzOnIkiyiAra} />
      <Yazi>Konumun: <Yazi kalinlik="kalin" selectable>{konum ? koordinatMetni(konum) : araniyor ? 'aranıyor...' : 'alınamadı'}</Yazi></Yazi>
      <Buton tur="canli" yazi={hata ? '🆘 Tekrar Dene' : kisiler.length ? '🆘 Gruba ve Yakınlarına Haber Ver' : '🆘 Gruba Uyarı Gönder'} onPress={uyar} bekliyor={gidiyor} />
      <FormHatasi mesaj={hata} />
      {!!hata && <Buton tur="cerceve" yazi="💬 Yakınına Mesaj Yaz" onPress={() => setMesajda(true)} />}
      <Yazi boyut={13} renkli={renk.soluk} style={{ lineHeight: 19 }}>
        {gorebilecekler
          ? `Uyarın ve konumun gruptaki ${gorebilecekler} kişiye gösterilir. Canlı takibi süren ya da ekranı açık olanlar birkaç saniyede, diğerleri KeepUp'ı açınca görür. Birinin gördüğünden emin olmak için "Gördü" yazısını bekle.`
          : 'Grupta uyarını görecek başka kimse yok.'}
        {paylasimAcik ? ' Paylaştığın bağlantıyı açan yakının da görür.' : ''}
      </Yazi>
      <Yazi boyut={13} renkli={renk.soluk} style={{ lineHeight: 19 }}>
        {kisiler.length
          ? `Ardından ${kisiler.map((k) => k.ad).join(', ')} için canlı konum bağlantılı mesajın açılır, Gönder'e sen basarsın.`
          : 'Kayıtlı acil durum numaran yok. Uyarıdan sonra mesajını kime yazacağını kendin seçersin.'}
      </Yazi>
    </Pencere>
  );
}
