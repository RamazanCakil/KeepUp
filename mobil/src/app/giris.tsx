import { router } from 'expo-router';
import { useState } from 'react';
import { api, ApiHatasi, hataMetni } from '@/api/istemci';
import type { ApiYaniti, AuthYaniti } from '@/api/tipler';
import { GirisDuzeni } from '@/bilesenler/GirisDuzeni';
import { BilgiKutusu, Buton, FormHatasi, Girdi, OnayKutusu, Yazi } from '@/bilesenler/temel';
import { siteSayfasiAc } from '@/bilesenler/Yasal';
import { useOturum } from '@/oturum/Oturum';

export default function Giris() {
  const { girisYap } = useOturum();
  const [ad, setAd] = useState('');
  const [sifre, setSifre] = useState('');
  const [kod, setKod] = useState<string | null>(null); // yalnızca iki adımlı girişi olan yönetici hesabında sorulur
  const [kosulSor, setKosulSor] = useState(false); // koşullar değiştiyse ya da 18 yaş beyanı hiç verilmediyse
  const [kabul, setKabul] = useState(false);
  const [yetiskin, setYetiskin] = useState(false);
  const [dogrulanmadi, setDogrulanmadi] = useState(false);
  const [bilgi, setBilgi] = useState('');
  const [hata, setHata] = useState('');
  const [bekliyor, setBekliyor] = useState(false);

  const gonder = async () => {
    if (!ad.trim() || !sifre) { setHata('Kullanıcı adını (ya da e-postanı) ve şifreni yaz.'); return; }
    setHata('');
    setBilgi('');
    setBekliyor(true);
    try {
      const { veri } = await api<ApiYaniti<AuthYaniti>>('/api/auth/login', { method: 'POST', body: { kullaniciAdiVeyaEmail: ad.trim(), sifre, kod: kod?.trim() || null, beniHatirla: true, kosullarKabul: kabul, onSekizYasinda: yetiskin } });
      await girisYap(veri); // bu ekran kendiliğinden kapanır, geldiğin ekrana dönülür
    } catch (e) {
      const neden = e instanceof ApiHatasi ? e.neden : undefined;
      setDogrulanmadi(neden === 'EPOSTA_DOGRULANMADI');
      if ((neden === 'IKI_ADIM' && kod === null) || (neden === 'KOSULLAR_ONAYLANMADI' && !kosulSor)) setBilgi(hataMetni(e));
      else setHata(hataMetni(e));
      if (neden === 'IKI_ADIM') setKod('');
      if (neden === 'KOSULLAR_ONAYLANMADI') setKosulSor(true);
      setBekliyor(false);
    }
  };
  const baglantiGonder = async () => {
    setBekliyor(true);
    try {
      const yanit = await api<ApiYaniti<null>>('/api/auth/dogrulama-gonder', { method: 'POST', body: { kullaniciAdiVeyaEmail: ad.trim() } });
      setHata('');
      setDogrulanmadi(false);
      setBilgi(yanit.mesaj ?? 'Bağlantı gönderildi.');
    } catch (e) { setHata(hataMetni(e)); }
    finally { setBekliyor(false); }
  };

  return (
    <GirisDuzeni baslik="KeepUp" alt="Doğada birlikte daha güçlüyüz" sekme="giris">
      <BilgiKutusu mesaj={bilgi} />
      <FormHatasi mesaj={hata} />
      {dogrulanmadi && <Buton tur="cerceve" yazi="Doğrulama bağlantısını yeniden gönder" onPress={baglantiGonder} bekliyor={bekliyor} />}
      <Girdi etiket="Kullanıcı Adı veya E-posta" placeholder="kullaniciadi veya ornek@eposta.com" value={ad} onChangeText={setAd} autoCapitalize="none" autoCorrect={false} autoComplete="username" textContentType="username" returnKeyType="next" />
      <Girdi etiket="Şifre" placeholder="••••••••" value={sifre} onChangeText={setSifre} secureTextEntry autoCapitalize="none" autoComplete="current-password" textContentType="password" returnKeyType="go" onSubmitEditing={gonder} />
      {kod !== null && <Girdi etiket="Doğrulama kodu" placeholder="6 haneli kod" value={kod} onChangeText={setKod} keyboardType="number-pad" autoComplete="one-time-code" textContentType="oneTimeCode" maxLength={7} autoFocus onSubmitEditing={gonder} />}
      <Yazi kalinlik="orta" boyut={13} renkli="#15803d" accessibilityRole="link" onPress={() => router.push('/sifremi-unuttum')} style={{ alignSelf: 'flex-end', paddingVertical: 6 }}>Şifremi unuttum</Yazi>
      {kosulSor && (
        <>
          <OnayKutusu secili={kabul} degis={setKabul}>
            <Yazi boyut={13} renkli="#374151">
              <Yazi boyut={13} renkli="#15803d" accessibilityRole="link" onPress={() => siteSayfasiAc('/kullanim-kosullari')} style={{ textDecorationLine: 'underline' }}>Kullanım Koşulları</Yazi>
              {"'nı okudum, kabul ediyorum. Spor yaparken kendi sağlığımdan ve güvenliğimden sorumlu olduğumu biliyorum."}
            </Yazi>
          </OnayKutusu>
          <OnayKutusu secili={yetiskin} degis={setYetiskin}><Yazi boyut={13} renkli="#374151">18 yaşımı doldurdum.</Yazi></OnayKutusu>
        </>
      )}
      <Buton yazi="Giriş Yap →" onPress={gonder} bekliyor={bekliyor} />
    </GirisDuzeni>
  );
}
