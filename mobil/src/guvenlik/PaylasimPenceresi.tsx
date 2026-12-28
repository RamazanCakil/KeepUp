import { useState } from 'react';
import { Platform, Share, View } from 'react-native';
import { SITE } from '@/api/adres';
import { api, hataMetni } from '@/api/istemci';
import { Buton, FormHatasi, Yazi } from '@/bilesenler/temel';
import { renk } from '@/tema';
import { Pencere } from './Pencere';

/** Canlı konumu, üye olmayan bir yakına bağlantıyla gösterme. Bağlantıyı kime göndereceğini üye kendisi seçer. */
export function PaylasimPenceresi({ etkinlikId, yol, ayarla, kapat }: {
  etkinlikId: number; yol: string | null; ayarla: (yol: string | null) => void; kapat: () => void;
}) {
  const [bekliyor, setBekliyor] = useState(false);
  const [hata, setHata] = useState('');
  const adres = yol && (Platform.OS === 'web' ? window.location.origin : SITE) + yol;

  const calistir = async (is: () => Promise<void>) => {
    setBekliyor(true);
    setHata('');
    try { await is(); } catch (e) { setHata(hataMetni(e)); } finally { setBekliyor(false); }
  };
  const gonder = (a: string) => Share.share({ message: `Canlı konumumu buradan izleyebilirsin: ${a}` }).catch(() => {});
  const olustur = () => calistir(async () => {
    ayarla((await api<{ paylasimYolu: string }>(`/api/events/${etkinlikId}/location-share`, { method: 'POST' })).paylasimYolu);
  });
  const durdur = () => calistir(async () => {
    await api(`/api/events/${etkinlikId}/location-share`, { method: 'DELETE' });
    ayarla(null);
    kapat();
  });

  return (
    <Pencere baslik={yol ? 'Konumun Paylaşılıyor' : 'Konumunu Yakınınla Paylaş'} kapat={kapat}>
      {!yol && <Yazi style={{ lineHeight: 21 }}>Bir bağlantı oluşturulur, onu istediğin kişiye sen gönderirsin. Açmak için KeepUp üyeliği gerekmez.</Yazi>}
      <Madde ad="Kim görür">bağlantıyı bilen herkes. Yalnızca güvendiğin birine gönder.</Madde>
      <Madde ad="Ne görür">ilk adını, canlı konumunu, gittiğin mesafeyi ve varsa acil durum uyarını. Rotan ve gruptakiler görünmez.</Madde>
      <Madde ad="Ne zaman biter">"Durdur"a basınca, aktiviteni bitirince, gruptan ayrılınca ya da etkinlik kapanınca. Yalnızca acil durum uyarın açıksa, sen uyarıyı kapatana kadar (en çok 24 saat) sürer.</Madde>
      {adres && <Yazi boyut={12} selectable style={{ backgroundColor: renk.zemin, borderRadius: 10, padding: 10 }}>{adres}</Yazi>}
      <FormHatasi mesaj={hata} />
      {adres ? (
        <View style={{ gap: 10 }}>
          <Buton yazi="Bağlantıyı Gönder" onPress={() => gonder(adres)} />
          <Buton tur="tehlike" yazi="Paylaşımı Durdur" onPress={durdur} bekliyor={bekliyor} />
        </View>
      ) : <Buton yazi="Bağlantı Oluştur" onPress={olustur} bekliyor={bekliyor} />}
    </Pencere>
  );
}

const Madde = ({ ad, children }: { ad: string; children: string }) => <Yazi style={{ lineHeight: 21 }}>• <Yazi kalinlik="kalin">{ad}:</Yazi> {children}</Yazi>;
