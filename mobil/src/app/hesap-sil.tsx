import { router } from 'expo-router';
import { useState } from 'react';
import { api, hataMetni } from '@/api/istemci';
import { useBildirim } from '@/bilesenler/Bildirim';
import { Ekran } from '@/bilesenler/Ekran';
import { Buton, FormHatasi, Girdi, Kart, Yazi } from '@/bilesenler/temel';
import { siteSayfasiAc } from '@/bilesenler/Yasal';
import { useOturum } from '@/oturum/Oturum';
import { renk } from '@/tema';

export default function HesapSil() {
  const { ben, cikisYap } = useOturum();
  const bildir = useBildirim();
  const [sifre, setSifre] = useState('');
  const [hata, setHata] = useState('');
  const [bekliyor, setBekliyor] = useState(false);

  const sil = async () => {
    setHata('');
    setBekliyor(true);
    try {
      await api('/api/auth/hesabimi-sil', { method: 'POST', body: { sifre } });
      bildir('Hesabın silindi.');
      router.dismissTo('/');
      await cikisYap();
    } catch (e) {
      setHata(hataMetni(e));
      setBekliyor(false);
    }
  };

  return (
    <Ekran>
      <Kart style={{ gap: 14 }}>
        <Yazi kalinlik="kalin" boyut={16}>Hesabın hemen ve kalıcı olarak silinir, geri alınamaz.</Yazi>
        <Madde>Profilin, rotaların, aktivite geçmişin, gönderilerin, fotoğrafların, yorumların ve mesajların silinir.</Madde>
        <Madde>Düzenlediğin etkinlikler ve sohbetleri katılanlar için de silinir.</Madde>
        {ben?.premiumMu && (
          <Yazi style={{ lineHeight: 21 }}>•  Premium üyeliğin biter, kalan günler için kendiliğinden iade yapılmaz. <Yazi renkli={renk.anaKoyu} accessibilityRole="link" onPress={() => siteSayfasiAc('/iade')} style={{ textDecorationLine: 'underline' }}>İade hakkın</Yazi> varsa önce iade iste.</Yazi>
        )}
        <Madde>Premium sipariş kaydın varsa yasal süre boyunca adın ve e-postan olmadan saklanır.</Madde>
        <Girdi etiket="Onaylamak için şifreni yaz" value={sifre} onChangeText={setSifre} secureTextEntry autoCapitalize="none" autoComplete="current-password" />
        <FormHatasi mesaj={hata} />
        <Buton tur="tehlike" yazi="Hesabımı Kalıcı Olarak Sil" onPress={sil} bekliyor={bekliyor} pasif={!sifre} />
        <Buton tur="metin" yazi="Vazgeç" onPress={() => router.back()} />
      </Kart>
    </Ekran>
  );
}
const Madde = ({ children }: { children: string }) => <Yazi style={{ lineHeight: 21 }}>•  {children}</Yazi>;
