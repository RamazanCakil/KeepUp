import { router, Stack } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { api, hataMetni } from '@/api/istemci';
import type { ApiYaniti, PremiumDurum } from '@/api/tipler';
import { Ekran } from '@/bilesenler/Ekran';
import { OdemeSayfasi } from '@/bilesenler/OdemeSayfasi';
import { Buton, FormHatasi, Girdi, Kart, OnayKutusu, Yazi, Yukleniyor } from '@/bilesenler/temel';
import { siteSayfasiAc } from '@/bilesenler/Yasal';
import { useVeri } from '@/ortak/kancalar';
import { alanAdi, odemeTakibi, tl } from '@/ortak/odeme';
import { renk } from '@/tema';

/** Premium satın alma: fatura bilgileri → iyzico'nun ödeme sayfası. Sonucu Premium ekranı sunucuya sorar. */
export default function PremiumAl() {
  const [odemeAdresi, setOdemeAdresi] = useState('');
  const [site, setSite] = useState('');
  const premium = useVeri(async () => (await api<ApiYaniti<PremiumDurum>>('/api/premium')).veri, 'premium-al');

  if (odemeAdresi) {
    return (
      <View style={{ flex: 1, backgroundColor: '#fff' }}>
        <Stack.Screen options={{ title: `🔒 ${site}` }} />
        <OdemeSayfasi adres={odemeAdresi} adresDegisti={(a) => setSite((o) => alanAdi(a) || o)} bitti={() => router.back()} />
      </View>
    );
  }
  if (!premium.veri) return <Yukleniyor hata={premium.hata} tekrar={premium.oku} />;
  return <FaturaFormu d={premium.veri} sayfaAcildi={(a) => { odemeTakibi.sonucBekleniyor = true; setSite(alanAdi(a)); setOdemeAdresi(a); }} />;
}

function FaturaFormu({ d, sayfaAcildi }: { d: PremiumDurum; sayfaAcildi: (adres: string) => void }) {
  const [f, setF] = useState({ ad: '', soyad: '', tcKimlikNo: '', telefon: '', adres: '', sehir: '' });
  const [sozlesmeOnayi, setSozlesmeOnayi] = useState(false);
  const [hata, setHata] = useState('');
  const [bekliyor, setBekliyor] = useState(false);
  const alan = (ad: keyof typeof f) => ({ value: f[ad], onChangeText: (v: string) => setF((o) => ({ ...o, [ad]: v })) });
  const eksik = Object.values(f).some((v) => !v.trim()) || !sozlesmeOnayi;

  const ode = async () => {
    setHata('');
    setBekliyor(true);
    try {
      const { veri } = await api<ApiYaniti<{ odemeSayfasi: string }>>('/api/premium/buy', { method: 'POST', body: { ...f, sozlesmeOnayi } });
      sayfaAcildi(veri.odemeSayfasi);
    } catch (e) {
      setHata(hataMetni(e));
      setBekliyor(false);
    }
  };

  return (
    <Ekran>
      <Kart style={{ gap: 14 }}>
        <Yazi kalinlik="kalin" boyut={17} accessibilityRole="header">Fatura bilgilerin</Yazi>
        <Girdi etiket="Ad" maxLength={75} autoComplete="given-name" {...alan('ad')} />
        <Girdi etiket="Soyad" maxLength={75} autoComplete="family-name" {...alan('soyad')} />
        <Girdi etiket="TC kimlik no" maxLength={11} keyboardType="number-pad" autoComplete="off" {...alan('tcKimlikNo')} />
        <Girdi etiket="Cep telefonu" maxLength={20} keyboardType="phone-pad" autoComplete="tel" placeholder="05XX XXX XX XX" {...alan('telefon')} />
        <Girdi etiket="Adres" maxLength={300} autoComplete="street-address" {...alan('adres')} />
        <Girdi etiket="Şehir" maxLength={60} autoComplete="address-line2" {...alan('sehir')} />
      </Kart>
      <Kart style={{ gap: 12 }}>
        <Yazi kalinlik="kalin" boyut={17} accessibilityRole="header">Sipariş özeti</Yazi>
        <Yazi>KeepUp Premium üyeliği, {d.sureGun} gün</Yazi>
        <View style={s.toplam}><Yazi kalinlik="kalin" boyut={15} style={{ flex: 1 }}>Toplam (vergiler dahil)</Yazi><Yazi kalinlik="cokKalin" boyut={18}>{tl(d.fiyat)}</Yazi></View>
        <Yazi boyut={13} renkli={renk.soluk}>Ek ücret yok, kendiliğinden yenilenmez. 14 gün içinde neden göstermeden cayabilirsin, paranın tamamı iade edilir. <Bag yazi="Nasıl?" yol="/iade" /></Yazi>
        <OnayKutusu secili={sozlesmeOnayi} degis={setSozlesmeOnayi}>
          <Yazi boyut={13}><Bag yazi="Ön Bilgilendirme Formu'nu ve Mesafeli Satış Sözleşmesi'ni" yol="/mesafeli-satis" /> okudum, onaylıyorum.</Yazi>
        </OnayKutusu>
        <FormHatasi mesaj={hata} />
        <Buton yazi={`Siparişi onayla ve ${tl(d.fiyat)} öde`} onPress={ode} bekliyor={bekliyor} pasif={eksik} />
        <Yazi boyut={12} renkli={renk.soluk}>Bu bilgileri iyzico zorunlu tutuyor; yalnızca iyzico'ya iletilir, KeepUp'ta saklanmaz (<Bag yazi="gizlilik" yol="/gizlilik" />). Kart bilgini sonraki adımda iyzico'nun güvenli sayfasında girersin.</Yazi>
        {d.testModu && <Yazi boyut={12} renkli={renk.soluk}>🧪 Test modu: gerçek para çekilmez.</Yazi>}
      </Kart>
    </Ekran>
  );
}

const Bag = ({ yazi, yol }: { yazi: string; yol: Parameters<typeof siteSayfasiAc>[0] }) => (
  <Yazi boyut={13} renkli={renk.anaKoyu} accessibilityRole="link" onPress={() => siteSayfasiAc(yol)} style={{ textDecorationLine: 'underline' }}>{yazi}</Yazi>
);

const s = StyleSheet.create({ toplam: { flexDirection: 'row', alignItems: 'center', gap: 10 } });
