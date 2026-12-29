import { useState } from 'react';
import { Pressable, View } from 'react-native';
import { api, hataMetni } from '@/api/istemci';
import type { Kisi } from '@/api/tipler';
import { renk } from '@/tema';
import { useBildirim } from './Bildirim';
import { Avatar, Buton, Kart, PremiumRozet, profileGit, Yazi } from './temel';

/** Kişi araması ve takip listelerindeki satır. Takipten çıkılan kişi, geri alınabilsin diye satırda kalır. */
export function KisiSatiri({ kisi: k, degisti }: { kisi: Kisi; degisti: (yeni: Kisi) => void }) {
  const bildir = useBildirim();
  const [bekliyor, setBekliyor] = useState(false);
  const takip = async () => {
    setBekliyor(true);
    try {
      await api(`/api/users/${k.id}/follow`, { method: k.takipEdiliyorMu ? 'DELETE' : 'POST' });
      degisti({ ...k, takipEdiliyorMu: !k.takipEdiliyorMu });
    } catch (e) { bildir(hataMetni(e), 'hata'); }
    finally { setBekliyor(false); }
  };
  return (
    <Kart style={{ flexDirection: 'row', alignItems: 'center', gap: 12, padding: 12 }}>
      <Pressable onPress={() => profileGit(k.id)} accessibilityRole="link" accessibilityLabel={`${k.adSoyad} profili`} style={{ flex: 1, flexDirection: 'row', alignItems: 'center', gap: 12 }}>
        <Avatar url={k.avatarUrl} boyut={46} premium={k.premiumMu} />
        <View style={{ flex: 1 }}>
          <Yazi kalinlik="kalin" boyut={15}>{k.adSoyad}<PremiumRozet goster={k.premiumMu} /></Yazi>
          <Yazi boyut={13} renkli={renk.soluk}>@{k.kullaniciAdi}</Yazi>
        </View>
      </Pressable>
      <Buton kucuk tur={k.takipEdiliyorMu ? 'cerceve' : 'ana'} yazi={k.takipEdiliyorMu ? 'Takipten Çık' : '+ Takip Et'} onPress={takip} bekliyor={bekliyor} />
    </Kart>
  );
}
