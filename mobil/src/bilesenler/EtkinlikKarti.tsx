import { Feather } from '@expo/vector-icons';
import { router } from 'expo-router';
import { Pressable, StyleSheet, View } from 'react-native';
import type { Etkinlik } from '@/api/tipler';
import { km, saat, uzunTarih } from '@/ortak/bicim';
import { turMetni } from '@/ortak/tur';
import { renk } from '@/tema';
import { DurumRozeti } from './DurumRozeti';
import { SabitHarita } from './SabitHarita';
import { Avatar, Etiket, Kart, PremiumRozet, profileGit, Yazi } from './temel';

export const katilimciMi = (e: Etkinlik, benimId: number | undefined) => benimId != null && e.katilimcilar.some((k) => k.kullaniciId === benimId);

/** Rotalar sayfasındaki paylaşılan rota */
export function EtkinlikKarti({ etkinlik: e, benimId }: { etkinlik: Etkinlik; benimId?: number }) {
  const benimMi = benimId != null && e.organizator?.id === benimId;
  const katildim = katilimciMi(e, benimId);
  const ac = () => router.push({ pathname: '/events/[id]', params: { id: String(e.id) } });
  return (
    <Kart style={[{ padding: 0, overflow: 'hidden' }, e.durum === 'COMPLETED' && { opacity: 0.72 }]}>
      <View style={s.ust}>
        <Pressable onPress={() => profileGit(e.organizator?.id)} style={s.yazar} accessibilityRole="link" accessibilityLabel={`${e.organizatorAdSoyad} profili`}>
          <Avatar url={e.organizatorAvatarUrl} premium={e.organizator?.premiumMu} />
          <View style={{ flex: 1, gap: 2 }}>
            <Yazi kalinlik="kalin" boyut={15} numberOfLines={1}>{e.organizatorAdSoyad}<PremiumRozet goster={e.organizator?.premiumMu} /></Yazi>
            <Yazi boyut={12} renkli={renk.soluk} numberOfLines={1}>{turMetni(e.aktiviteTuru)} • Zorluk: {e.zorluk}</Yazi>
          </View>
        </Pressable>
        <DurumRozeti durum={e.durum} />
      </View>

      <Pressable onPress={ac} accessibilityRole="link" accessibilityLabel={`${e.baslik}, rota detayını aç`}>
        <View style={{ paddingHorizontal: 14, paddingBottom: 12, gap: 6 }}>
          <Yazi kalinlik="cokKalin" boyut={18}>{e.baslik}</Yazi>
          {benimMi ? <Etiket yazi="🌟 Senin paylaşımın" zemin="#fef9c3" renkli="#854d0e" /> : katildim ? <Etiket yazi="✓ Katıldın" zemin={renk.anaAcik} renkli={renk.anaKoyu} /> : null}
        </View>
        <SabitHarita koordinatlar={e.rota.rotaKoordinatlariJson} boy={180} />
        <View style={s.haritaUstu}><Yazi kalinlik="kalin" boyut={12} renkli="#fff">{km(e.rota.mesafeKm)} • ~{e.rota.tahminiDakika} dk</Yazi></View>

        <View style={{ padding: 14, gap: 10 }}>
          <Satir ikon="📅" etiket="Tarih & Saat" deger={`${uzunTarih(e.etkinlikTarihi)} • ${saat(e.etkinlikSaati)}`} />
          <Satir ikon="📍" etiket="Buluşma Noktası" deger={e.girisGerekli ? 'Görmek için giriş yap' : e.bulusmaNoktasi ?? '-'} />
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 10 }}>
            <View style={{ flexDirection: 'row' }}>
              {e.katilimcilar.slice(0, 6).map((k, i) => (
                <View key={k.kullaniciId ?? `y${i}`} style={{ marginLeft: i ? -10 : 0, borderRadius: 17, borderWidth: 2, borderColor: '#fff' }}><Avatar url={k.avatarUrl} boyut={30} kisi={{ id: k.kullaniciId, ad: k.adSoyad }} /></View>
              ))}
            </View>
            <Yazi kalinlik="orta" boyut={13} renkli={renk.soluk}>{e.kisiBekleniyor && e.durum === 'PLANNED' ? `${e.katilimciSayisi}/${e.kisiSarti} kişi • ${e.kisiSarti} kişi olunca başlar` : `${e.katilimciSayisi} katılımcı`}</Yazi>
          </View>
        </View>

        <View style={s.detay}>
          <View style={{ flex: 1 }}>
            <Yazi kalinlik="kalin" boyut={13} renkli={renk.anaKoyu}>{katildim ? (e.kisiBekleniyor ? '👥 Detayları gör' : '💬 Detaylar & grup sohbeti') : '🗺️ Detayları incele & gruba katıl'}</Yazi>
            <Yazi boyut={12} renkli={renk.soluk}>{e.girisGerekli ? 'Buluşma yeri ve katılımcılar üyelere açık' : 'Rota haritası, açıklama ve katılımcılar'}</Yazi>
          </View>
          <Feather name="chevron-right" size={20} color={renk.anaKoyu} />
        </View>
      </Pressable>
    </Kart>
  );
}

const Satir = ({ ikon, etiket, deger }: { ikon: string; etiket: string; deger: string }) => (
  <View style={s.satir}>
    <Yazi boyut={18}>{ikon}</Yazi>
    <View style={{ flex: 1 }}><Yazi boyut={11} renkli={renk.soluk}>{etiket}</Yazi><Yazi kalinlik="kalin" boyut={13}>{deger}</Yazi></View>
  </View>
);

const s = StyleSheet.create({
  ust: { flexDirection: 'row', alignItems: 'center', gap: 8, padding: 14 },
  yazar: { flex: 1, flexDirection: 'row', alignItems: 'center', gap: 10 },
  haritaUstu: { alignSelf: 'flex-start', marginTop: -36, marginLeft: 10, marginBottom: 8, backgroundColor: 'rgba(15,23,42,0.8)', borderRadius: 999, paddingHorizontal: 10, paddingVertical: 5 },
  satir: { flexDirection: 'row', alignItems: 'center', gap: 10, backgroundColor: renk.zemin, borderRadius: 12, padding: 10 },
  detay: { flexDirection: 'row', alignItems: 'center', padding: 14, borderTopWidth: 1, borderColor: renk.cizgi, backgroundColor: '#f0fdf4' },
});
