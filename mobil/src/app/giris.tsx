import { router } from 'expo-router';
import { useState } from 'react';
import { api, hataMetni } from '@/api/istemci';
import type { ApiYaniti, AuthYaniti } from '@/api/tipler';
import { GirisDuzeni } from '@/bilesenler/GirisDuzeni';
import { Buton, FormHatasi, Girdi, Yazi } from '@/bilesenler/temel';
import { useOturum } from '@/oturum/Oturum';

export default function Giris() {
  const { girisYap } = useOturum();
  const [ad, setAd] = useState('');
  const [sifre, setSifre] = useState('');
  const [hata, setHata] = useState('');
  const [bekliyor, setBekliyor] = useState(false);

  const gonder = async () => {
    if (!ad.trim() || !sifre) { setHata('Kullanıcı adını (ya da e-postanı) ve şifreni yaz.'); return; }
    setHata('');
    setBekliyor(true);
    try {
      const { veri } = await api<ApiYaniti<AuthYaniti>>('/api/auth/login', { method: 'POST', body: { kullaniciAdiVeyaEmail: ad.trim(), sifre, beniHatirla: true } });
      await girisYap(veri); // bu ekran kendiliğinden kapanır, geldiğin ekrana dönülür
    } catch (e) {
      setHata(hataMetni(e));
      setBekliyor(false);
    }
  };

  return (
    <GirisDuzeni baslik="KeepUp" alt="Doğada birlikte daha güçlüyüz" sekme="giris">
      <FormHatasi mesaj={hata} />
      <Girdi etiket="Kullanıcı Adı veya E-posta" placeholder="kullaniciadi veya ornek@eposta.com" value={ad} onChangeText={setAd} autoCapitalize="none" autoCorrect={false} autoComplete="username" textContentType="username" returnKeyType="next" />
      <Girdi etiket="Şifre" placeholder="••••••••" value={sifre} onChangeText={setSifre} secureTextEntry autoCapitalize="none" autoComplete="current-password" textContentType="password" returnKeyType="go" onSubmitEditing={gonder} />
      <Yazi kalinlik="orta" boyut={13} renkli="#15803d" accessibilityRole="link" onPress={() => router.push('/sifremi-unuttum')} style={{ alignSelf: 'flex-end', paddingVertical: 6 }}>Şifremi unuttum</Yazi>
      <Buton yazi="Giriş Yap →" onPress={gonder} bekliyor={bekliyor} />
    </GirisDuzeni>
  );
}
