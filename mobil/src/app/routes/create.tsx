import { Feather } from '@expo/vector-icons';
import { router } from 'expo-router';
import { useEffect, useRef, useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { api, hataMetni } from '@/api/istemci';
import type { AktiviteTuru } from '@/api/tipler';
import { useBildirim } from '@/bilesenler/Bildirim';
import { Ekran } from '@/bilesenler/Ekran';
import { Harita } from '@/bilesenler/Harita';
import type { HaritaRef } from '@/bilesenler/haritaKuyrugu';
import { Buton, FormHatasi, Girdi, Kart, OnayKutusu, Secenekler, Yazi, type IkonAdi } from '@/bilesenler/temel';
import { suankiKonum } from '@/konum/konumIzleme';
import { km } from '@/ortak/bicim';
import { seyrelt, yolUzunluguKm, type Nokta } from '@/ortak/harita';
import { TUR_LISTESI, TURLER, turMetni, ZORLUKLAR } from '@/ortak/tur';
import { renk } from '@/tema';

/** OSM tabanlı açık rota servisi (yaya / bisiklet). Ulaşılamazsa null döner, düz çizgi kullanılır. */
async function yolaUydur(noktalar: Nokta[], tur: AktiviteTuru): Promise<Nokta[] | null> {
  const profil = tur === 'CYCLING' ? 'routed-bike' : 'routed-foot';
  const koordinatlar = noktalar.map((p) => `${p[1].toFixed(6)},${p[0].toFixed(6)}`).join(';');
  try {
    const yanit = await fetch(`https://routing.openstreetmap.de/${profil}/route/v1/driving/${koordinatlar}?overview=full&geometries=geojson`, { credentials: 'omit' });
    if (!yanit.ok) return null;
    const cizgi = (await yanit.json()).routes?.[0]?.geometry?.coordinates as Nokta[] | undefined;
    return cizgi && cizgi.length > 1 ? cizgi.map(([lng, lat]) => [lat, lng]) : null;
  } catch { return null; }
}

/** Haritadan rota çiz ve kaydet */
export default function RotaOlustur() {
  const bildir = useBildirim();
  const harita = useRef<HaritaRef>(null);
  const [noktalar, setNoktalar] = useState<Nokta[]>([]);
  const [rota, setRota] = useState<Nokta[]>([]); // yola uydurulmuş tam çizgi
  const [hesaplaniyor, setHesaplaniyor] = useState(false);
  const [uydur, setUydur] = useState(true);
  const [tur, setTur] = useState<AktiviteTuru>('RUNNING');
  const [zorluk, setZorluk] = useState('Orta');
  const [f, setF] = useState({ baslik: '', baslangic: '', bitis: '', aciklama: '' });
  const [hata, setHata] = useState('');
  const [kaydediliyor, setKaydediliyor] = useState(false);
  const alan = (ad: keyof typeof f) => ({ value: f[ad], onChangeText: (v: string) => setF((o) => ({ ...o, [ad]: v })) });
  const bisikletMi = tur === 'CYCLING';

  const konumaGit = async (sessiz?: boolean) => {
    const konum = await suankiKonum();
    if (konum) harita.current?.komut({ tur: 'merkez', konum, yakinlik: sessiz ? 14 : 15 });
    else if (!sessiz) bildir('Konum alınamadı, telefonunun konum iznini kontrol et.', 'hata');
  };
  useEffect(() => { konumaGit(true); }, []); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    let guncelMi = true;
    harita.current?.komut({ tur: 'isaretler', noktalar });
    (async () => {
      setHesaplaniyor(uydur && noktalar.length > 1);
      const cizgi = (uydur && noktalar.length > 1 && (await yolaUydur(noktalar, bisikletMi ? 'CYCLING' : 'WALKING'))) || noktalar;
      if (!guncelMi) return; // bu arada nokta eklendi ya da silindi
      setRota(cizgi);
      setHesaplaniyor(false);
      harita.current?.komut({ tur: 'rota', noktalar: cizgi });
    })();
    return () => { guncelMi = false; };
  }, [noktalar, uydur, bisikletMi]);

  const mesafe = yolUzunluguKm(rota);
  const dakika = Math.round((mesafe / TURLER[tur].hizKmSa) * 60);

  const kaydet = async () => {
    if (rota.length < 2) { setHata('Rotayı oluşturmak için haritada en az 2 nokta seç.'); return; }
    if (!f.baslik.trim()) { setHata('Rotana bir başlık yaz.'); return; }
    setHata('');
    setKaydediliyor(true);
    const cizgi = seyrelt(rota);
    const [ilk, son] = [cizgi[0], cizgi[cizgi.length - 1]];
    try {
      await api('/api/routes', {
        method: 'POST',
        body: {
          baslik: f.baslik.trim(), aciklama: f.aciklama.trim(), aktiviteTuru: tur, zorluk,
          mesafeKm: Number(mesafe.toFixed(2)), tahminiDakika: Math.max(1, dakika),
          baslangicKonumAdi: f.baslangic.trim(), bitisKonumAdi: f.bitis.trim(),
          baslangicLat: ilk[0], baslangicLng: ilk[1], bitisLat: son[0], bitisLng: son[1],
          rotaKoordinatlariJson: JSON.stringify(cizgi),
        },
      });
      bildir('Rota kaydedildi! “Paylaş” ile tarih ve saat ekleyebilirsin.');
      router.dismissTo({ pathname: '/profil', params: { sekme: 'routes' } });
    } catch (e) {
      setHata(hataMetni(e));
      setKaydediliyor(false);
    }
  };

  return (
    <View style={{ flex: 1 }}>
      {/* Harita kaydırılan alanın dışında: parmakla gezdirirken sayfa kaymasın */}
      <View style={s.harita}>
        <Harita ref={harita} dokunuldu={(p) => setNoktalar((o) => [...o, p])} ilkKomutlar={() => [{ tur: 'isaretler', noktalar }, { tur: 'rota', noktalar: rota }]} />
        <View style={s.dugmeler}>
          <HaritaDugmesi ikon="crosshair" ad="Konumuma git" onPress={() => konumaGit()} />
          <HaritaDugmesi ikon="corner-up-left" ad="Son noktayı geri al" onPress={() => setNoktalar((o) => o.slice(0, -1))} />
          <HaritaDugmesi ikon="trash-2" ad="Tümünü temizle" onPress={() => setNoktalar([])} />
        </View>
        <View style={s.olculer}>
          <Olcu ad="Mesafe" deger={hesaplaniyor ? '...' : km(mesafe, 2)} />
          <Olcu ad="Tahmini Süre" deger={hesaplaniyor ? '...' : `${dakika} dk`} />
          <Olcu ad="Nokta" deger={String(noktalar.length)} />
        </View>
      </View>
      <Ekran>
        <Yazi boyut={13} renkli={renk.soluk} style={{ lineHeight: 20 }}>💡 Haritaya dokun: ilk dokunuş <Yazi kalinlik="kalin" boyut={13}>başlangıç</Yazi>, son dokunuş <Yazi kalinlik="kalin" boyut={13}>bitiş</Yazi> noktasıdır. Aradakiler rotanın geçeceği yerlerdir.</Yazi>
        <OnayKutusu secili={uydur} degis={setUydur}><Yazi kalinlik="orta">Yollara / patikalara uydur</Yazi></OnayKutusu>
        <Kart style={{ gap: 16 }}>
          <Girdi etiket="Rota Başlığı *" placeholder="Örn: Belgrad Ormanı Neşet Suyu Turu" maxLength={120} {...alan('baslik')} />
          <Secenekler etiket="Aktivite Türü *" secenekler={TUR_LISTESI.map((t) => ({ deger: t, yazi: turMetni(t) }))} secili={tur} degis={setTur} />
          <Secenekler etiket="Zorluk" secenekler={ZORLUKLAR.map((z) => ({ deger: z, yazi: z }))} secili={zorluk} degis={setZorluk} />
          <Girdi etiket="Başlangıç Yeri" placeholder="Örn: Neşet Suyu Otoparkı" maxLength={150} {...alan('baslangic')} />
          <Girdi etiket="Bitiş Yeri" placeholder="Örn: Bentler" maxLength={150} {...alan('bitis')} />
          <Girdi etiket="Açıklama" placeholder="Zemin durumu, manzara, parkur detayları..." cokSatir={2} {...alan('aciklama')} />
          <FormHatasi mesaj={hata} />
          <Buton yazi="Rotayı Kaydet" onPress={kaydet} bekliyor={kaydediliyor} pasif={hesaplaniyor} />
          <Yazi boyut={12} renkli={renk.soluk}>Kaydedilen rotalar yalnızca sana görünür. Sonra “Paylaş” ile tarih/saat ekleyip herkese açabilirsin.</Yazi>
        </Kart>
      </Ekran>
    </View>
  );
}

const HaritaDugmesi = ({ ikon, ad, onPress }: { ikon: IkonAdi; ad: string; onPress: () => void }) => (
  <Pressable onPress={onPress} accessibilityRole="button" accessibilityLabel={ad} style={({ pressed }) => [s.dugme, pressed && { opacity: 0.7 }]}><Feather name={ikon} size={20} color={renk.metin} /></Pressable>
);
const Olcu = ({ ad, deger }: { ad: string; deger: string }) => (
  <View style={{ alignItems: 'center' }}><Yazi boyut={11} renkli={renk.soluk}>{ad}</Yazi><Yazi kalinlik="cokKalin" boyut={15}>{deger}</Yazi></View>
);

const s = StyleSheet.create({
  harita: { height: '46%', minHeight: 260 },
  dugmeler: { position: 'absolute', right: 12, top: 12, gap: 8 },
  dugme: { width: 44, height: 44, borderRadius: 22, backgroundColor: '#fff', alignItems: 'center', justifyContent: 'center', boxShadow: '0 2px 8px rgba(0,0,0,0.2)' },
  olculer: { position: 'absolute', left: 12, right: 68, bottom: 24, flexDirection: 'row', justifyContent: 'space-around', backgroundColor: 'rgba(255,255,255,0.95)', borderRadius: 16, paddingVertical: 8, pointerEvents: 'none', boxShadow: '0 2px 8px rgba(0,0,0,0.15)' },
});
