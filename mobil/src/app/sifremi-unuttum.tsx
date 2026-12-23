import { useState } from 'react';
import { View } from 'react-native';
import { api, hataMetni } from '@/api/istemci';
import type { ApiYaniti } from '@/api/tipler';
import { GirisDuzeni } from '@/bilesenler/GirisDuzeni';
import { Buton, FormHatasi, Girdi, Yazi } from '@/bilesenler/temel';

/** Yenileme bağlantısı e-postayla gelir; yeni şifre sitede belirlenir. */
export default function SifremiUnuttum() {
  const [email, setEmail] = useState('');
  const [hata, setHata] = useState('');
  const [tamam, setTamam] = useState('');
  const [bekliyor, setBekliyor] = useState(false);
  const gonder = async () => {
    setHata('');
    setBekliyor(true);
    try { setTamam((await api<ApiYaniti<null>>('/api/auth/sifremi-unuttum', { method: 'POST', body: { email: email.trim() } })).mesaj ?? 'Bağlantı gönderildi.'); }
    catch (e) { setHata(hataMetni(e)); }
    finally { setBekliyor(false); }
  };
  return (
    <GirisDuzeni baslik="Şifremi Unuttum" alt="E-postana yeni şifre bağlantısı gönderelim">
      {tamam ? (
        <View style={{ backgroundColor: '#f0fdf4', borderRadius: 10, padding: 14 }} accessibilityLiveRegion="polite"><Yazi renkli="#15803d">{tamam}</Yazi></View>
      ) : (
        <>
          <FormHatasi mesaj={hata} />
          <Girdi etiket="Hesabının e-posta adresi" placeholder="ornek@eposta.com" value={email} onChangeText={setEmail} keyboardType="email-address" autoCapitalize="none" autoComplete="email" maxLength={150} onSubmitEditing={gonder} />
          <Buton yazi="Bağlantı Gönder" onPress={gonder} bekliyor={bekliyor} />
        </>
      )}
    </GirisDuzeni>
  );
}
