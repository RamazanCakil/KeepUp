import { useState } from 'react';
import { api, hataMetni } from '@/api/istemci';
import type { ApiYaniti, AuthYaniti } from '@/api/tipler';
import { GirisDuzeni } from '@/bilesenler/GirisDuzeni';
import { Buton, FormHatasi, Girdi, OnayKutusu, Yazi } from '@/bilesenler/temel';
import { siteSayfasiAc } from '@/bilesenler/Yasal';
import { useOturum } from '@/oturum/Oturum';

const BOS = { adSoyad: '', kullaniciAdi: '', email: '', sifre: '', sifreTekrar: '', konum: '', bio: '' };

export default function Kayit() {
  const { girisYap } = useOturum();
  const [f, setF] = useState(BOS);
  const [okudum, setOkudum] = useState(false);
  const [hata, setHata] = useState('');
  const [bekliyor, setBekliyor] = useState(false);
  const alan = (ad: keyof typeof BOS) => ({ value: f[ad], onChangeText: (v: string) => setF((o) => ({ ...o, [ad]: v })) });

  const gonder = async () => {
    if (f.sifre !== f.sifreTekrar) { setHata('Şifreler birbiriyle eşleşmiyor.'); return; }
    setHata('');
    setBekliyor(true);
    try {
      const { veri } = await api<ApiYaniti<AuthYaniti>>('/api/auth/register', {
        method: 'POST',
        body: {
          adSoyad: f.adSoyad.trim(), kullaniciAdi: f.kullaniciAdi.trim(), email: f.email.trim(), sifre: f.sifre,
          konum: f.konum.trim() || null, bio: f.bio.trim() || null, aydinlatmaOkundu: okudum,
        },
      });
      await girisYap(veri);
    } catch (e) {
      setHata(hataMetni(e));
      setBekliyor(false);
    }
  };

  return (
    <GirisDuzeni baslik="KeepUp'a Katıl" alt="Doğada birlikte daha güçlüyüz" sekme="kayit">
      <Girdi etiket="Ad Soyad" placeholder="Ramazan Demir" autoComplete="name" maxLength={150} {...alan('adSoyad')} />
      <Girdi etiket="Kullanıcı Adı" placeholder="ramazan_outdoor" autoCapitalize="none" autoCorrect={false} autoComplete="username-new" maxLength={50} {...alan('kullaniciAdi')} />
      <Girdi etiket="E-posta" placeholder="ramazan@example.com" keyboardType="email-address" autoCapitalize="none" autoCorrect={false} autoComplete="email" maxLength={150} {...alan('email')} />
      <Girdi etiket="Şifre" placeholder="En az 8 karakter" secureTextEntry autoCapitalize="none" autoComplete="new-password" textContentType="newPassword" maxLength={72} {...alan('sifre')} />
      <Girdi etiket="Şifre Tekrar" placeholder="••••••••" secureTextEntry autoCapitalize="none" autoComplete="new-password" textContentType="newPassword" maxLength={72} {...alan('sifreTekrar')} />
      <Girdi etiket="Şehir / Konum (İsteğe bağlı)" placeholder="İstanbul, Türkiye" maxLength={120} {...alan('konum')} />
      <Girdi etiket="Kısa Biyografi (İsteğe bağlı)" placeholder="Doğa tutkunu, hafta sonu koşucusu 🌲" cokSatir={2} maxLength={500} {...alan('bio')} />
      <OnayKutusu secili={okudum} degis={setOkudum}>
        <Yazi boyut={13} renkli="#374151">
          <Yazi boyut={13} renkli="#15803d" accessibilityRole="link" onPress={() => siteSayfasiAc('/gizlilik')} style={{ textDecorationLine: 'underline' }}>Gizlilik ve Aydınlatma Metni</Yazi>
          {"'ni okudum ve anladım."}
        </Yazi>
      </OnayKutusu>
      <FormHatasi mesaj={hata} />
      <Buton yazi="Hesabımı Oluştur →" onPress={gonder} bekliyor={bekliyor} />
    </GirisDuzeni>
  );
}
