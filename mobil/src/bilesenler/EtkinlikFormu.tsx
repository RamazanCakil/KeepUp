import { router } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';
import { api, hataMetni } from '@/api/istemci';
import type { Etkinlik, Rota } from '@/api/tipler';
import { km, sunucuSaati, sunucuTarihi, tarihAyristir } from '@/ortak/bicim';
import { TUR_LISTESI, turMetni, ZORLUKLAR } from '@/ortak/tur';
import { renk } from '@/tema';
import { useBildirim } from './Bildirim';
import { Ekran } from './Ekran';
import { RotaOnizleme } from './RotaOnizleme';
import { TarihSaat } from './TarihSaat';
import { Banner, Buton, FormHatasi, Girdi, Kart, Secenekler, Yazi } from './temel';

const KISI_SARTLARI = ['3', '4', '5', '6', 'yok'] as const;

const yarinDokuz = () => { const d = new Date(); d.setDate(d.getDate() + 1); d.setHours(9, 0, 0, 0); return d; };

/** Rotayı etkinlik olarak paylaşma formu; `etkinlik` verilirse var olan etkinliği düzenler. */
export function EtkinlikFormu({ rota, etkinlik }: { rota: Rota; etkinlik?: Etkinlik }) {
  const bildir = useBildirim();
  const [zaman, setZaman] = useState(() => (etkinlik?.baslangicZamani ? tarihAyristir(etkinlik.baslangicZamani) : yarinDokuz()));
  const [tur, setTur] = useState(etkinlik?.aktiviteTuru ?? rota.aktiviteTuru);
  const [zorluk, setZorluk] = useState(etkinlik?.zorluk ?? rota.zorluk);
  const [kisiSarti, setKisiSarti] = useState<(typeof KISI_SARTLARI)[number]>('yok');
  const [f, setF] = useState(etkinlik
    ? { baslik: etkinlik.baslik, yer: etkinlik.bulusmaNoktasi ?? '', aciklama: etkinlik.uzunAciklama ?? '' }
    : { baslik: rota.baslik, yer: rota.baslangicKonumAdi ?? '', aciklama: rota.aciklama ?? '' });
  const [hata, setHata] = useState('');
  const [bekliyor, setBekliyor] = useState(false);
  const alan = (ad: keyof typeof f) => ({ value: f[ad], onChangeText: (v: string) => setF((o) => ({ ...o, [ad]: v })) });

  const kaydet = async () => {
    if (!f.baslik.trim() || !f.yer.trim() || !f.aciklama.trim()) { setHata('Başlık, buluşma noktası ve açıklama gerekli.'); return; }
    if (zaman.getTime() < Date.now() - 5 * 60_000) { setHata('Tarih ve saat geçmişte olamaz.'); return; }
    setHata('');
    setBekliyor(true);
    try {
      const sonuc = await api<Etkinlik>(etkinlik ? `/api/events/${etkinlik.id}` : '/api/events', {
        method: etkinlik ? 'PUT' : 'POST',
        body: {
          rotaId: rota.id, baslik: f.baslik.trim(), etkinlikTarihi: sunucuTarihi(zaman), etkinlikSaati: sunucuSaati(zaman),
          bulusmaNoktasi: f.yer.trim(), uzunAciklama: f.aciklama.trim(), aktiviteTuru: tur, zorluk,
          kisiSarti: kisiSarti === 'yok' ? null : Number(kisiSarti), // düzenlerken sunucu dikkate almaz
        },
      });
      if (etkinlik) {
        bildir('Etkinlik güncellendi.');
        router.back();
      } else {
        bildir(sonuc.kisiBekleniyor ? 'Rotan paylaşıldı! Kişi sayısı tamamlanınca grup sohbeti açılır.' : 'Rotan paylaşıldı! Katılanlar grup sohbetine eklenir.');
        router.replace({ pathname: '/events/[id]', params: { id: String(sonuc.id) } });
      }
    } catch (e) {
      setHata(hataMetni(e));
      setBekliyor(false);
    }
  };

  return (
    <Ekran>
      <Banner baslik={etkinlik ? 'Etkinliği Düzenle' : 'Rotayı Paylaş'} alt={`${etkinlik ? 'Rota' : 'Seçilen rota'}: ${rota.baslik}`} />
      <RotaOnizleme koordinatlar={rota.rotaKoordinatlariJson} yazi={`${km(rota.mesafeKm)} • ~${rota.tahminiDakika} dk`} />
      <Kart style={{ gap: 16 }}>
        <Girdi etiket="Başlık *" maxLength={120} {...alan('baslik')} />
        <TarihSaat deger={zaman} degis={setZaman} />
        <Girdi etiket="Yer / Buluşma Noktası *" placeholder="Örn: Neşet Suyu Otopark Girişi" maxLength={200} {...alan('yer')} />
        <Secenekler etiket="Aktivite Türü *" secenekler={TUR_LISTESI.map((t) => ({ deger: t, yazi: turMetni(t) }))} secili={tur} degis={setTur} />
        <Secenekler etiket="Zorluk" secenekler={ZORLUKLAR.map((z) => ({ deger: z, yazi: z }))} secili={zorluk} degis={setZorluk} />
        {!etkinlik && (
          <View style={{ gap: 6 }}>
            <Secenekler etiket="Kaç kişi olunca başlasın?" secenekler={KISI_SARTLARI.map((k) => ({ deger: k, yazi: k === 'yok' ? 'Yok' : k }))} secili={kisiSarti} degis={setKisiSarti} />
            <Yazi boyut={12} renkli={renk.soluk}>{kisiSarti === 'yok'
              ? 'Kişi sayısı şartı yok: katılan herkes hemen sohbete girer ve katılımcıları görür.'
              : `Sen dahil ${kisiSarti} kişi olunca grup sohbeti açılır ve aktivite başlayabilir. O zamana kadar katılanların profilleri gizli kalır. Paylaştıktan sonra değiştirilemez.`}</Yazi>
          </View>
        )}
        <Girdi etiket="Açıklama *" placeholder="Tempo nasıl olacak? Yanına ne almalı? Buluşma detayları..." cokSatir={4} maxLength={5000} {...alan('aciklama')} />
        <FormHatasi mesaj={hata} />
        <Buton yazi={etkinlik ? 'Değişiklikleri Kaydet' : 'Rotayı Paylaş'} onPress={kaydet} bekliyor={bekliyor} />
        {etkinlik ? (
          <Yazi boyut={12} renkli={renk.soluk}>Katılımcılara neyin değiştiği bildirilir ve grup sohbetine yazılır. Rota ve kişi sayısı şartı değiştirilemez; bunlar için yeni etkinlik paylaş.</Yazi>
        ) : (
          <>
            <Yazi boyut={12} renkli={renk.soluk}>Paylaşınca herkes rotanın tamamını görüp katılabilir; başlangıcı ya da bitişi evin olmasın. Katılanlar otomatik olarak grup sohbetine eklenir; saat geldiğinde canlı takip başlar.</Yazi>
            <Yazi boyut={12} renkli={renk.soluk}>Etkinliği sen düzenlersin: rotanın uygunluğundan ve gereken izinlerden sen sorumlusun. Ücretli etkinlik düzenlenemez.</Yazi>
          </>
        )}
      </Kart>
    </Ekran>
  );
}
