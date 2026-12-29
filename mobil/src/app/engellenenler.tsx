import { useState } from 'react';
import { View } from 'react-native';
import { api, hataMetni } from '@/api/istemci';
import type { ApiYaniti, Kullanici } from '@/api/tipler';
import { useBildirim } from '@/bilesenler/Bildirim';
import { Ekran } from '@/bilesenler/Ekran';
import { Avatar, BosDurum, Buton, Kart, Yazi, Yukleniyor } from '@/bilesenler/temel';
import { useVeri } from '@/ortak/kancalar';
import { renk } from '@/tema';

export default function Engellenenler() {
  const bildir = useBildirim();
  const [bekleyen, setBekleyen] = useState<number | null>(null);
  const kisiler = useVeri(async () => (await api<ApiYaniti<Kullanici[]>>('/api/users/me/blocked')).veri, 'engellenenler');
  if (!kisiler.veri) return <Yukleniyor hata={kisiler.hata} tekrar={kisiler.oku} />;

  const kaldir = async (k: Kullanici) => {
    setBekleyen(k.id);
    try { await api(`/api/users/${k.id}/block`, { method: 'DELETE' }); await kisiler.oku(); bildir(`${k.adSoyad} için engel kaldırıldı.`); }
    catch (e) { bildir(hataMetni(e), 'hata'); }
    finally { setBekleyen(null); }
  };
  return (
    <Ekran yenile={kisiler.yenile} yenileniyor={kisiler.yenileniyor}>
      {kisiler.veri.length === 0 ? <BosDurum ikon="🤝" baslik="Kimseyi engellemedin" /> : (
        <Kart style={{ gap: 14 }}>
          {kisiler.veri.map((k) => (
            <View key={k.id} style={{ flexDirection: 'row', alignItems: 'center', gap: 12 }}>
              <Avatar url={k.avatarUrl} boyut={40} kisi={{ id: k.id, ad: k.adSoyad }} />
              <View style={{ flex: 1 }}><Yazi kalinlik="orta">{k.adSoyad}</Yazi><Yazi boyut={12} renkli={renk.soluk}>@{k.kullaniciAdi}</Yazi></View>
              <Buton kucuk tur="cerceve" yazi="Engeli Kaldır" onPress={() => kaldir(k)} bekliyor={bekleyen === k.id} />
            </View>
          ))}
        </Kart>
      )}
    </Ekran>
  );
}
