import { router } from 'expo-router';
import { useState } from 'react';
import { api, hataMetni } from '@/api/istemci';
import type { ApiYaniti, AuthYaniti } from '@/api/tipler';
import { GirisDuzeni } from '@/bilesenler/GirisDuzeni';
import { BilgiKutusu, Buton, FormHatasi, Girdi, OnayKutusu, Yazi } from '@/bilesenler/temel';
import { siteSayfasiAc } from '@/bilesenler/Yasal';
import { useOturum } from '@/oturum/Oturum';

const BOS = { adSoyad: '', kullaniciAdi: '', email: '', sifre: '', sifreTekrar: '', konum: '', bio: '', davetKodu: '' };

export default function Kayit() {
  const { girisYap } = useOturum();
  const [f, setF] = useState(BOS);
  const [okudum, setOkudum] = useState(false);
  const [kabul, setKabul] = useState(false);
  const [yetiskin, setYetiskin] = useState(false);
  const [gonderildi, setGonderildi] = useState('');
  const [hata, setHata] = useState('');
  const [bekliyor, setBekliyor] = useState(false);
  const alan = (ad: keyof typeof BOS) => ({ value: f[ad], onChangeText: (v: string) => setF((o) => ({ ...o, [ad]: v })) });

  const gonder = async () => {
    if (f.sifre !== f.sifreTekrar) { setHata('Şifreler birbiriyle eşleşmiyor.'); return; }
    setHata('');
    setBekliyor(true);
    try {
      const { veri, mesaj } = await api<ApiYaniti<AuthYaniti | null>>('/api/auth/register', {
        method: 'POST',
        body: {
          adSoyad: f.adSoyad.trim(), kullaniciAdi: f.kullaniciAdi.trim(), email: f.email.trim(), sifre: f.sifre,
          konum: f.konum.trim() || null, bio: f.bio.trim() || null, aydinlatmaOkundu: okudum, kosullarKabul: kabul,
          onSekizYasinda: yetiskin, davetKodu: f.davetKodu.trim() || null,
        },
      });
      if (veri) await girisYap(veri);
      else setGonderildi(mesaj ?? 'E-postana bir doğrulama bağlantısı gönderdik.'); // önce adresini doğrulaması gerekir
    } catch (e) {
      setHata(hataMetni(e));
      setBekliyor(false);
    }
  };

  if (gonderildi) {
    return (
      <GirisDuzeni baslik="E-postanı Doğrula" alt="Hesabını açmak için son bir adım kaldı">
        <BilgiKutusu mesaj={gonderildi} />
        <Yazi boyut={13} renkli="#374151" style={{ lineHeight: 20 }}>Bağlantı sitede açılır ve kayıt olurken belirlediğin şifreyi sorar. Sonra buraya dönüp giriş yapabilirsin.</Yazi>
        <Buton yazi="Giriş ekranına git" onPress={() => router.replace('/giris')} />
      </GirisDuzeni>
    );
  }

  return (
    <GirisDuzeni baslik="KeepUp'a Katıl" alt="Doğada birlikte daha güçlüyüz" sekme="kayit">
      <Girdi etiket="Ad Soyad" placeholder="Ramazan Demir" autoComplete="name" maxLength={150} {...alan('adSoyad')} />
      <Girdi etiket="Kullanıcı Adı" placeholder="ramazan_outdoor" autoCapitalize="none" autoCorrect={false} autoComplete="username-new" maxLength={50} {...alan('kullaniciAdi')} />
      <Girdi etiket="E-posta" placeholder="ramazan@example.com" keyboardType="email-address" autoCapitalize="none" autoCorrect={false} autoComplete="email" maxLength={150} {...alan('email')} />
      <Girdi etiket="Şifre" placeholder="En az 8 karakter" secureTextEntry autoCapitalize="none" autoComplete="new-password" textContentType="newPassword" maxLength={72} {...alan('sifre')} />
      <Girdi etiket="Şifre Tekrar" placeholder="••••••••" secureTextEntry autoCapitalize="none" autoComplete="new-password" textContentType="newPassword" maxLength={72} {...alan('sifreTekrar')} />
      <Girdi etiket="Şehir / Konum (İsteğe bağlı)" placeholder="İstanbul, Türkiye" maxLength={120} {...alan('konum')} />
      <Girdi etiket="Kısa Biyografi (İsteğe bağlı)" placeholder="Doğa tutkunu, hafta sonu koşucusu 🌲" cokSatir={2} maxLength={500} {...alan('bio')} />
      <Girdi etiket="Davet Kodu (varsa)" autoCapitalize="none" autoCorrect={false} maxLength={100} {...alan('davetKodu')} />
      <OnayKutusu secili={okudum} degis={setOkudum}>
        <Yazi boyut={13} renkli="#374151">
          <Yazi boyut={13} renkli="#15803d" accessibilityRole="link" onPress={() => siteSayfasiAc('/gizlilik')} style={{ textDecorationLine: 'underline' }}>Gizlilik ve Aydınlatma Metni</Yazi>
          {"'ni okudum ve anladım."}
        </Yazi>
      </OnayKutusu>
      <OnayKutusu secili={kabul} degis={setKabul}>
        <Yazi boyut={13} renkli="#374151">
          <Yazi boyut={13} renkli="#15803d" accessibilityRole="link" onPress={() => siteSayfasiAc('/kullanim-kosullari')} style={{ textDecorationLine: 'underline' }}>Kullanım Koşulları</Yazi>
          {"'nı okudum, kabul ediyorum. Spor yaparken kendi sağlığımdan ve güvenliğimden sorumlu olduğumu biliyorum."}
        </Yazi>
      </OnayKutusu>
      <OnayKutusu secili={yetiskin} degis={setYetiskin}><Yazi boyut={13} renkli="#374151">18 yaşımı doldurdum.</Yazi></OnayKutusu>
      <FormHatasi mesaj={hata} />
      <Buton yazi="Hesabımı Oluştur →" onPress={gonder} bekliyor={bekliyor} />
    </GirisDuzeni>
  );
}
