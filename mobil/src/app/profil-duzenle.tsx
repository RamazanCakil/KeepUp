import { router } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';
import { api, gorselYukle, hataMetni } from '@/api/istemci';
import type { ApiYaniti, Profil } from '@/api/tipler';
import { useBildirim } from '@/bilesenler/Bildirim';
import { Ekran } from '@/bilesenler/Ekran';
import { Avatar, Buton, FormHatasi, Girdi, Kart, Yukleniyor } from '@/bilesenler/temel';
import { fotografSec } from '@/ortak/fotograf';
import { useVeri } from '@/ortak/kancalar';
import { useOturum } from '@/oturum/Oturum';

export default function ProfilDuzenle() {
  const { ben } = useOturum();
  const profil = useVeri(async () => (await api<ApiYaniti<Profil>>(`/api/users/${ben!.id}/profile`)).veri, 'profil');
  return profil.veri ? <Form profil={profil.veri} /> : <Yukleniyor hata={profil.hata} tekrar={profil.oku} />;
}

function Form({ profil }: { profil: Profil }) {
  const { beniYenile } = useOturum();
  const bildir = useBildirim();
  const [avatar, setAvatar] = useState(profil.avatarUrl);
  const [f, setF] = useState({ adSoyad: profil.adSoyad, konum: profil.konum ?? '', bio: profil.bio ?? '' });
  const [hata, setHata] = useState('');
  const [yukleniyor, setYukleniyor] = useState(false);
  const [bekliyor, setBekliyor] = useState(false);
  const alan = (ad: keyof typeof f) => ({ value: f[ad], onChangeText: (v: string) => setF((o) => ({ ...o, [ad]: v })) });

  const fotografYukle = async () => {
    try {
      const [uri] = await fotografSec(1);
      if (!uri) return;
      setYukleniyor(true);
      setAvatar(await gorselYukle(uri, true));
    } catch (e) { bildir(hataMetni(e), 'hata'); }
    finally { setYukleniyor(false); }
  };
  const kaydet = async () => {
    if (!f.adSoyad.trim()) { setHata('Ad Soyad boş olamaz.'); return; }
    setHata('');
    setBekliyor(true);
    try {
      await api('/api/users/me', { method: 'PUT', body: { ...f, avatarUrl: avatar ?? '' } });
      await beniYenile().catch(() => {});
      bildir('Profilin güncellendi.');
      router.back();
    } catch (e) {
      setHata(hataMetni(e));
      setBekliyor(false);
    }
  };

  return (
    <Ekran>
      <Kart style={{ gap: 16 }}>
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 16 }}>
          <Avatar url={avatar} boyut={80} />
          <View style={{ flex: 1, gap: 6, alignItems: 'flex-start' }}>
            <Buton kucuk tur="cerceve" yazi="📷 Fotoğraf Yükle" onPress={fotografYukle} bekliyor={yukleniyor} />
            {avatar && <Buton kucuk tur="metinTehlike" yazi="Kaldır" onPress={() => setAvatar(null)} />}
          </View>
        </View>
        <Girdi etiket="Ad Soyad *" maxLength={150} {...alan('adSoyad')} />
        <Girdi etiket="Konum" maxLength={120} {...alan('konum')} />
        <Girdi etiket="Biyografi" maxLength={500} cokSatir={3} {...alan('bio')} />
        <FormHatasi mesaj={hata} />
        <Buton yazi="Kaydet" onPress={kaydet} bekliyor={bekliyor} pasif={yukleniyor} />
      </Kart>
      <Buton tur="metin" yazi="Engellediğim kişiler" onPress={() => router.push('/engellenenler')} />
      <Buton tur="metinTehlike" yazi="Hesabımı sil" onPress={() => router.push('/hesap-sil')} />
    </Ekran>
  );
}
