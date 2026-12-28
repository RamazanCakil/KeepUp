import { Feather } from '@expo/vector-icons';
import { Image } from 'expo-image';
import { router, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, View } from 'react-native';
import { api, gorselYukle, hataMetni } from '@/api/istemci';
import type { Aktivite, ApiYaniti, Gorunurluk } from '@/api/tipler';
import { useBildirim } from '@/bilesenler/Bildirim';
import { Ekran } from '@/bilesenler/Ekran';
import { RotaOnizleme } from '@/bilesenler/RotaOnizleme';
import { Banner, Bilgi, Buton, Etiket, FormHatasi, Girdi, Kart, Secenekler, Yazi, Yukleniyor } from '@/bilesenler/temel';
import { gunAy, km } from '@/ortak/bicim';
import { fotografSec } from '@/ortak/fotograf';
import { useVeri } from '@/ortak/kancalar';
import { GORUNURLUKLER } from '@/ortak/gorunurluk';
import { turMetni } from '@/ortak/tur';
import { renk } from '@/tema';

const EN_FAZLA = 6;

/** Tamamlanan aktiviteyi fotoğraf ve hikayeyle akışta paylaşır */
export default function AktiviteyiPaylas() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const aktivite = useVeri(async () => (await api<ApiYaniti<Aktivite>>(`/api/activities/${id}`)).veri, id);
  return aktivite.veri ? <Form aktivite={aktivite.veri} /> : <Yukleniyor hata={aktivite.hata} tekrar={aktivite.oku} />;
}

function Form({ aktivite: a }: { aktivite: Aktivite }) {
  const bildir = useBildirim();
  const [baslik, setBaslik] = useState(a.baslik);
  const [hikaye, setHikaye] = useState('');
  const [fotograflar, setFotograflar] = useState<{ uri: string; url: string | null }[]>([]); // url gelene kadar yükleniyor
  const [gorunurluk, setGorunurluk] = useState<Gorunurluk>('PUBLIC');
  const [hata, setHata] = useState('');
  const [bekliyor, setBekliyor] = useState(false);
  const yukleniyor = fotograflar.some((f) => !f.url);

  const ekle = async () => {
    try {
      const secilen = (await fotografSec(EN_FAZLA - fotograflar.length)).filter((uri) => !fotograflar.some((f) => f.uri === uri));
      setFotograflar((o) => [...o, ...secilen.map((uri) => ({ uri, url: null }))]);
      for (const uri of secilen) {
        try {
          const url = await gorselYukle(uri);
          setFotograflar((o) => o.map((f) => (f.uri === uri ? { uri, url } : f)));
        } catch (e) {
          setFotograflar((o) => o.filter((f) => f.uri !== uri));
          bildir(hataMetni(e), 'hata');
        }
      }
    } catch (e) { bildir(hataMetni(e), 'hata'); }
  };

  const paylas = async () => {
    if (!fotograflar.length) { setHata('Paylaşmak için en az bir fotoğraf ekle.'); return; }
    if (!baslik.trim()) { setHata('Bir başlık yaz.'); return; }
    setHata('');
    setBekliyor(true);
    try {
      const { veri } = await api<ApiYaniti<Aktivite>>(`/api/activities/${a.id}/share`, { method: 'POST', body: { baslik: baslik.trim(), hikaye: hikaye.trim(), gorseller: fotograflar.map((f) => f.url), gorunurluk } });
      router.replace({ pathname: '/posts/[id]', params: { id: String(veri.postId) } });
    } catch (e) {
      setHata(hataMetni(e));
      setBekliyor(false);
    }
  };

  return (
    <Ekran>
      <Banner baslik="Aktiviteni Paylaş" alt="Fotoğraf ekle, hikayeni yaz; rota haritan ve istatistiklerinle birlikte paylaş." ust={<Etiket yazi={turMetni(a.aktiviteTuru)} zemin="rgba(255,255,255,0.9)" />} />
      <RotaOnizleme koordinatlar={a.rotaKoordinatlariJson} yazi={`${km(a.mesafeKm, 2)} • ${a.sureMetni}`} />
      <Kart style={{ gap: 16 }}>
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10 }}>
          <Bilgi etiket="Ort. Hız" deger={a.ortHiz ?? '-'} /><Bilgi etiket="Tempo" deger={a.tempo ?? '-'} />
          <Bilgi etiket="Kalori" deger={`${a.kalori ?? 0} kcal`} /><Bilgi etiket="Tarih" deger={gunAy(a.tamamlanmaZamani)} />
        </View>
        <Girdi etiket="Başlık" value={baslik} onChangeText={setBaslik} maxLength={120} />
        <View style={{ gap: 6 }}>
          <Yazi kalinlik="orta" boyut={13} renkli="#374151">Fotoğraflar * <Yazi boyut={12} renkli={renk.soluk}>(en fazla 6, ilk fotoğraf kapak olur)</Yazi></Yazi>
          <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10 }}>
            {fotograflar.map((f, i) => (
              <View key={f.uri} style={s.karo}>
                <Image source={{ uri: f.uri }} style={StyleSheet.absoluteFill} contentFit="cover" accessibilityLabel={`Fotoğraf ${i + 1}`} />
                {f.url ? (
                  <Pressable onPress={() => setFotograflar((o) => o.filter((x) => x.uri !== f.uri))} hitSlop={10} accessibilityRole="button" accessibilityLabel={`Fotoğraf ${i + 1}, kaldır`} style={s.kaldir}><Feather name="x" size={14} color="#fff" /></Pressable>
                ) : <View style={s.yukleniyor}><ActivityIndicator color="#fff" /></View>}
              </View>
            ))}
            {fotograflar.length < EN_FAZLA && !yukleniyor && (
              <Pressable onPress={ekle} accessibilityRole="button" accessibilityLabel="Fotoğraf ekle" style={[s.karo, s.ekle]}><Feather name="plus" size={24} color={renk.anaKoyu} /><Yazi boyut={11} renkli={renk.anaKoyu}>Fotoğraf ekle</Yazi></Pressable>
            )}
          </View>
        </View>
        <Girdi etiket="Hikayen" placeholder="Rota nasıldı? Neler gördün, nasıl hissettin?" cokSatir={4} maxLength={4000} value={hikaye} onChangeText={setHikaye} />
        <Secenekler etiket="Kimler görebilir?" secenekler={GORUNURLUKLER} secili={gorunurluk} degis={setGorunurluk} />
        <Yazi boyut={12} renkli={renk.soluk} style={{ lineHeight: 18 }}>Takip isteği onay beklemez: "Takipçiler" seçersen seni takip eden herkes görür. Bunu sonradan gönderinin sayfasından değiştirebilirsin.</Yazi>
        <Yazi boyut={12} renkli={renk.soluk} style={{ lineHeight: 18 }}>🔒 Rotanın başlangıç ve bitiş çevresi başkalarına gösterilmez. Fotoğraflarında evin ya da adresin görünmediğinden emin ol.</Yazi>
        <FormHatasi mesaj={hata} />
        <Buton yazi={yukleniyor ? 'Fotoğraflar yükleniyor' : 'Akışta Paylaş'} onPress={paylas} bekliyor={bekliyor} pasif={yukleniyor} />
      </Kart>
    </Ekran>
  );
}

const s = StyleSheet.create({
  karo: { width: 92, height: 92, borderRadius: 14, overflow: 'hidden', backgroundColor: renk.cizgi },
  ekle: { borderWidth: 2, borderStyle: 'dashed', borderColor: renk.ana, backgroundColor: '#f0fdf4', alignItems: 'center', justifyContent: 'center', gap: 2 },
  kaldir: { position: 'absolute', right: 5, top: 5, width: 24, height: 24, borderRadius: 12, backgroundColor: 'rgba(15,23,42,0.75)', alignItems: 'center', justifyContent: 'center' },
  yukleniyor: { ...StyleSheet.absoluteFill, backgroundColor: 'rgba(15,23,42,0.5)', alignItems: 'center', justifyContent: 'center' },
});
