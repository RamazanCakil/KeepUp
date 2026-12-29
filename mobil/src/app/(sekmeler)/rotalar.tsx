import { router } from 'expo-router';
import { useState } from 'react';
import { FlatList, Modal, RefreshControl, ScrollView, StyleSheet, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api } from '@/api/istemci';
import type { Etkinlik, Rota } from '@/api/tipler';
import { EtkinlikKarti } from '@/bilesenler/EtkinlikKarti';
import { ListeFiltresi, UzaklikSatiri, useListeFiltresi } from '@/bilesenler/ListeFiltresi';
import { Banner, BosDurum, Buton, Kart, Yazi, Yukleniyor } from '@/bilesenler/temel';
import { TurFiltresi } from '@/bilesenler/TurFiltresi';
import { km } from '@/ortak/bicim';
import { filtreSorgusu, seciliMi, uzaklikMetni, yakinaGore } from '@/ortak/filtre';
import { useVeri } from '@/ortak/kancalar';
import { turMetni } from '@/ortak/tur';
import { useGirisGerekli, useOturum } from '@/oturum/Oturum';
import { renk } from '@/tema';

/** Paylaşılan rotalar: herkes görebilir, giriş yapan katılabilir */
export default function Rotalar() {
  const { ben } = useOturum();
  const girisGerekli = useGirisGerekli();
  const f = useListeFiltresi();
  const [secimAcik, setSecimAcik] = useState(false);
  const sorgu = filtreSorgusu(f.filtre);
  const etkinlikler = useVeri(() => api<Etkinlik[]>(`/api/events${sorgu}`), `${sorgu}-${ben?.id}`);
  const { liste, uzakliklar } = yakinaGore(etkinlikler.veri ?? [], f.filtre.sirala, f.konum, (e) => e.rota.rotaKoordinatlariJson, (e) => e.durum === 'COMPLETED');
  const paylas = () => { if (girisGerekli()) setSecimAcik(true); };

  return (
    <>
      <FlatList
        data={liste} keyExtractor={(e) => String(e.id)} contentContainerStyle={{ padding: 16, gap: 16 }} initialNumToRender={3} windowSize={7}
        refreshControl={<RefreshControl refreshing={etkinlikler.yenileniyor} onRefresh={etkinlikler.yenile} tintColor={renk.ana} colors={[renk.ana]} />}
        renderItem={({ item }) => <View><UzaklikSatiri metin={uzaklikMetni(uzakliklar.get(item.id), f.filtre.sirala)} /><EtkinlikKarti etkinlik={item} benimId={ben?.id} /></View>}
        ListHeaderComponent={
          <View style={{ gap: 16 }}>
          <Banner baslik="Paylaşılan Rotalar" alt="Topluluğun paylaştığı rotalar. Detayları incele, gruba katıl, birlikte tamamla.">
            <TurFiltresi secili={f.filtre.tur} degis={(tur) => f.degis({ tur })} />
            <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10, marginTop: 12 }}>
              <Buton kucuk tur="beyaz" ikon="plus-circle" yazi="Rotamı Paylaş" onPress={paylas} />
              <Buton kucuk tur="saydam" yazi="🗺️ Yeni Rota Çiz" onPress={() => { if (girisGerekli()) router.push('/routes/create'); }} />
            </View>
          </Banner>
          <ListeFiltresi f={f} rotaMi />
          </View>
        }
        ListEmptyComponent={etkinlikler.veri && seciliMi(f.filtre)
          ? <BosDurum ikon="🔍" baslik="Bu filtrelere uyan sonuç yok" alt={f.filtre.arkadaslar ? 'Arkadaşlarım, takip ettiğin kişileri gösterir.' : undefined} buton="Filtreleri Temizle" onPress={f.temizle} />
          : etkinlikler.veri
          ? <BosDurum ikon="🗺️" baslik="Henüz paylaşılan bir rota yok" alt="Kayıtlı rotalarından birini seçip ilk grup etkinliğini sen başlat!" buton="Rotamı Paylaş" onPress={paylas} />
          : <Yukleniyor hata={etkinlikler.hata} tekrar={etkinlikler.oku} />}
      />
      <Modal visible={secimAcik && !!ben} animationType="slide" transparent onRequestClose={() => setSecimAcik(false)}>
        <RotaSec kapat={() => setSecimAcik(false)} />
      </Modal>
    </>
  );
}

/** Kayıtlı rotalarımdan seç */
function RotaSec({ kapat }: { kapat: () => void }) {
  const { bottom } = useSafeAreaInsets();
  const rotalar = useVeri(() => api<Rota[]>('/api/routes'), 'rotalarim');
  const yeniCiz = () => { kapat(); router.push('/routes/create'); };
  return (
    <View style={s.perde}>
      <View style={[s.pencere, { paddingBottom: bottom + 16 }]}>
        <Yazi kalinlik="cokKalin" boyut={18}>Kayıtlı Rotalarımdan Seç</Yazi>
        <Yazi boyut={13} renkli={renk.soluk}>Paylaşmak istediğin rotayı seç; ardından başlık, yer, zaman ve açıklama ekle.</Yazi>
        <ScrollView contentContainerStyle={{ gap: 10, paddingVertical: 12 }}>
          {!rotalar.veri ? <Yukleniyor hata={rotalar.hata} tekrar={rotalar.oku} /> : rotalar.veri.length === 0 ? (
            <Yazi renkli={renk.soluk} style={{ textAlign: 'center', padding: 20 }}>Henüz kayıtlı bir rotan yok. Önce haritadan bir rota çiz.</Yazi>
          ) : rotalar.veri.map((r) => (
            <Kart key={r.id} style={{ gap: 8, padding: 12 }}>
              <Yazi boyut={12} renkli={renk.soluk}>{turMetni(r.aktiviteTuru)} • {km(r.mesafeKm)} • ~{r.tahminiDakika} dk</Yazi>
              <Yazi kalinlik="kalin" boyut={15}>{r.baslik}</Yazi>
              {r.aciklama ? <Yazi boyut={13} renkli={renk.soluk} numberOfLines={2}>{r.aciklama}</Yazi> : null}
              <Buton kucuk yazi="Seç & Paylaş" onPress={() => { kapat(); router.push({ pathname: '/routes/[id]/share', params: { id: String(r.id) } }); }} />
            </Kart>
          ))}
        </ScrollView>
        <View style={{ flexDirection: 'row', gap: 10 }}>
          <Buton kucuk tur="cerceve" yazi="+ Yeni Rota Çiz" onPress={yeniCiz} style={{ flex: 1 }} />
          <Buton kucuk tur="metin" yazi="Kapat" onPress={kapat} style={{ flex: 1 }} />
        </View>
      </View>
    </View>
  );
}
const s = StyleSheet.create({
  perde: { flex: 1, backgroundColor: 'rgba(15,23,42,0.6)', justifyContent: 'flex-end' },
  pencere: { backgroundColor: '#fff', borderTopLeftRadius: 24, borderTopRightRadius: 24, padding: 20, gap: 4, maxHeight: '80%' },
});
