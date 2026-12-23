import { Feather } from '@expo/vector-icons';
import { router, Stack, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { Pressable, StyleSheet } from 'react-native';
import { api, hataMetni } from '@/api/istemci';
import type { ApiYaniti, SikayetTuru } from '@/api/tipler';
import { useBildirim } from '@/bilesenler/Bildirim';
import { Ekran } from '@/bilesenler/Ekran';
import { Buton, FormHatasi, Girdi, Kart, Yazi, type IkonAdi } from '@/bilesenler/temel';
import { renk } from '@/tema';

const TURLER: Record<SikayetTuru, string> = { GONDERI: 'Gönderiyi', YORUM: 'Yorumu', MESAJ: 'Mesajı', ETKINLIK: 'Etkinliği', KULLANICI: 'Kullanıcıyı' };
const NEDENLER = [
  ['SPAM', 'Spam veya reklam'],
  ['HAKARET', 'Hakaret, taciz veya nefret söylemi'],
  ['CINSEL', 'Cinsel içerik'],
  ['SIDDET', 'Şiddet veya tehlikeli davranış'],
  ['SAHTE', 'Sahte hesap ya da izinsiz kişisel bilgi'],
  ['DIGER', 'Başka bir neden'],
];

/** "⋯" düğmesinin açtığı pencere: içeriği şikayet et ya da sahibini engelle */
export default function SikayetVeEngel() {
  const p = useLocalSearchParams<{ tur: SikayetTuru; hedefId: string; kullaniciId: string; ad: string }>();
  const [adim, setAdim] = useState<'menu' | 'sikayet' | 'engel'>('menu');
  return (
    <Ekran>
      <Stack.Screen options={{ title: adim === 'menu' ? p.ad : adim === 'sikayet' ? `${TURLER[p.tur]} Şikayet Et` : 'Kullanıcıyı Engelle' }} />
      {adim === 'menu' && (
        <Kart style={{ padding: 6 }}>
          <Satir ikon="flag" yazi={`${TURLER[p.tur]} şikayet et`} onPress={() => setAdim('sikayet')} />
          <Satir ikon="slash" yazi={`${p.ad} adlı kişiyi engelle`} onPress={() => setAdim('engel')} />
        </Kart>
      )}
      {adim === 'sikayet' && <Sikayet tur={p.tur} hedefId={Number(p.hedefId)} />}
      {adim === 'engel' && <Engel tur={p.tur} kullaniciId={p.kullaniciId} ad={p.ad} />}
    </Ekran>
  );
}

const Satir = ({ ikon, yazi, onPress }: { ikon: IkonAdi; yazi: string; onPress: () => void }) => (
  <Pressable accessibilityRole="button" onPress={onPress} style={({ pressed }) => [s.satir, pressed && { backgroundColor: renk.zemin }]}>
    <Feather name={ikon} size={20} color={renk.metin} /><Yazi kalinlik="orta" boyut={15} style={{ flex: 1 }}>{yazi}</Yazi>
  </Pressable>
);

function Sikayet({ tur, hedefId }: { tur: SikayetTuru; hedefId: number }) {
  const bildir = useBildirim();
  const [neden, setNeden] = useState('');
  const [aciklama, setAciklama] = useState('');
  const [hata, setHata] = useState('');
  const [bekliyor, setBekliyor] = useState(false);
  const gonder = async () => {
    setHata('');
    setBekliyor(true);
    try {
      const { mesaj } = await api<ApiYaniti<null>>('/api/reports', { method: 'POST', body: { tur, hedefId, neden, aciklama } });
      bildir(mesaj ?? 'Şikayetin alındı.');
      router.back();
    } catch (e) {
      setHata(hataMetni(e));
      setBekliyor(false);
    }
  };
  return (
    <Kart style={{ gap: 14 }}>
      {NEDENLER.map(([kod, yazi]) => (
        <Pressable key={kod} accessibilityRole="radio" accessibilityState={{ checked: neden === kod }} onPress={() => setNeden(kod)} style={s.neden}>
          <Feather name={neden === kod ? 'check-circle' : 'circle'} size={22} color={neden === kod ? renk.anaKoyu : renk.soluk} />
          <Yazi boyut={15} style={{ flex: 1 }}>{yazi}</Yazi>
        </Pressable>
      ))}
      <Girdi etiket="Eklemek istediğin (isteğe bağlı)" value={aciklama} onChangeText={setAciklama} maxLength={500} cokSatir={3} />
      <Yazi boyut={13} renkli={renk.soluk}>Şikayet ettiğin kişi bunu senin yaptığını görmez.</Yazi>
      <FormHatasi mesaj={hata} />
      <Buton yazi="Gönder" onPress={gonder} bekliyor={bekliyor} pasif={!neden} />
    </Kart>
  );
}

function Engel({ tur, kullaniciId, ad }: { tur: SikayetTuru; kullaniciId: string; ad: string }) {
  const bildir = useBildirim();
  const [hata, setHata] = useState('');
  const [bekliyor, setBekliyor] = useState(false);
  const engelle = async () => {
    setHata('');
    setBekliyor(true);
    try {
      await api(`/api/users/${kullaniciId}/block`, { method: 'POST' });
      bildir(`${ad} engellendi.`);
      // Gönderi ya da etkinlik onunsa o sayfa artık açılmaz, akışa dönülür
      if (tur === 'GONDERI' || tur === 'ETKINLIK') router.dismissTo('/'); else router.back();
    } catch (e) {
      setHata(hataMetni(e));
      setBekliyor(false);
    }
  };
  return (
    <Kart style={{ gap: 12 }}>
      <Yazi boyut={15}><Yazi kalinlik="kalin" boyut={15}>{ad}</Yazi> adlı kişiyi engellersen:</Yazi>
      <Madde>Birbirinizin profilini, gönderilerini, yorumlarını, sohbet mesajlarını ve canlı konumunu görmezsiniz.</Madde>
      <Madde>Takipleşmeniz biter. Birbirinizin düzenlediği, henüz başlamamış etkinliklerden çıkarılırsınız.</Madde>
      <Madde>Ona haber verilmez. Engeli Profili Düzenle → "Engellediğim kişiler" bölümünden kaldırabilirsin.</Madde>
      <Yazi boyut={13} renkli={renk.soluk}>Akış herkese açık olduğu için, giriş yapmadan bakan biri gönderilerini yine görebilir.</Yazi>
      <FormHatasi mesaj={hata} />
      <Buton tur="tehlike" yazi="Engelle" onPress={engelle} bekliyor={bekliyor} />
      <Buton tur="metin" yazi="Vazgeç" onPress={() => router.back()} />
    </Kart>
  );
}
const Madde = ({ children }: { children: string }) => <Yazi style={{ lineHeight: 21 }}>•  {children}</Yazi>;

const s = StyleSheet.create({
  satir: { flexDirection: 'row', alignItems: 'center', gap: 14, minHeight: 52, paddingHorizontal: 12, borderRadius: 14 },
  neden: { flexDirection: 'row', alignItems: 'center', gap: 12, minHeight: 36 },
});
