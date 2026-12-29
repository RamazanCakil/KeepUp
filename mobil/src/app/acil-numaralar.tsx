import { Feather } from '@expo/vector-icons';
import { router } from 'expo-router';
import { useState } from 'react';
import { Pressable, View } from 'react-native';
import { api, hataMetni } from '@/api/istemci';
import type { AcilKisi } from '@/api/tipler';
import { useBildirim } from '@/bilesenler/Bildirim';
import { Ekran } from '@/bilesenler/Ekran';
import { Buton, FormHatasi, Girdi, Kart, Yazi, Yukleniyor } from '@/bilesenler/temel';
import { useVeri } from '@/ortak/kancalar';
import { renk } from '@/tema';

const NUMARALAR = '/api/users/me/emergency-contacts', EN_COK = 5;

/** Acil durum düğmesine basınca mesaj yazılacak yakınlar */
export default function AcilNumaralar() {
  const liste = useVeri(() => api<AcilKisi[]>(NUMARALAR), 'numaralar');
  // Ekran öne geldikçe veri yenilenir; yazılanlar silinmesin diye ilk hali kullanılır
  const [ilk, setIlk] = useState<AcilKisi[] | null>(null);
  if (!ilk && liste.veri) setIlk(liste.veri);
  return ilk ? <Form ilk={ilk} /> : <Yukleniyor hata={liste.hata} tekrar={liste.oku} />;
}

function Form({ ilk }: { ilk: AcilKisi[] }) {
  const bildir = useBildirim();
  const [satirlar, setSatirlar] = useState(() => (ilk.length ? ilk : [{ ad: '', telefon: '' }]).map((k, no) => ({ ...k, no })));
  const [hata, setHata] = useState('');
  const [bekliyor, setBekliyor] = useState(false);
  const yaz = (no: number, d: Partial<AcilKisi>) => setSatirlar((s) => s.map((k) => (k.no === no ? { ...k, ...d } : k)));
  const ekle = () => setSatirlar((s) => [...s, { ad: '', telefon: '', no: Math.max(-1, ...s.map((k) => k.no)) + 1 }]);
  const kaydet = async () => {
    setHata('');
    setBekliyor(true);
    try {
      const body = satirlar.map((k) => ({ ad: k.ad.trim(), telefon: k.telefon.trim() })).filter((k) => k.ad || k.telefon); // boş bırakılan satır sayılmaz
      const yeni = await api<AcilKisi[]>(NUMARALAR, { method: 'PUT', body });
      bildir(yeni.length ? 'Acil durum numaraların kaydedildi.' : 'Acil durum numaraların silindi.');
      router.back();
    } catch (e) { setHata(hataMetni(e)); setBekliyor(false); }
  };
  return (
    <Ekran>
      <Kart style={{ gap: 14 }}>
        <Yazi style={{ lineHeight: 21 }}>Acil durum düğmesine bastığında bu kişilere yazılacak mesaj, konumunla birlikte hazır açılır. Göndermek için mesaj uygulamasında <Yazi kalinlik="kalin">Gönder</Yazi>'e sen basarsın; KeepUp kendisi mesaj göndermez.</Yazi>
        {satirlar.map((k) => (
          <View key={k.no} style={{ flexDirection: 'row', alignItems: 'center', gap: 10 }}>
            <View style={{ flex: 1, gap: 8 }}>
              <Girdi placeholder="Adı (ör. Annem)" maxLength={60} value={k.ad} onChangeText={(ad) => yaz(k.no, { ad })} />
              <Girdi placeholder="0532 123 45 67" accessibilityLabel="Telefon numarası" keyboardType="phone-pad" maxLength={24} value={k.telefon} onChangeText={(telefon) => yaz(k.no, { telefon })} />
            </View>
            <Pressable onPress={() => setSatirlar((s) => s.filter((x) => x.no !== k.no))} hitSlop={10} accessibilityRole="button" accessibilityLabel="Bu numarayı çıkar"><Feather name="x" size={24} color={renk.soluk} /></Pressable>
          </View>
        ))}
        {satirlar.length < EN_COK && <Buton kucuk tur="cerceve" yazi="+ Numara Ekle" onPress={ekle} />}
        <Yazi boyut={13} renkli={renk.soluk} style={{ lineHeight: 19 }}>Numaraları yalnızca sen görürsün. Yakınına, numarasını buraya yazdığını söyle.</Yazi>
        <FormHatasi mesaj={hata} />
        <Buton yazi="Kaydet" onPress={kaydet} bekliyor={bekliyor} />
      </Kart>
    </Ekran>
  );
}
