import { router, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { api, hataMetni } from '@/api/istemci';
import type { Etkinlik, Rota } from '@/api/tipler';
import { useBildirim } from '@/bilesenler/Bildirim';
import { Ekran } from '@/bilesenler/Ekran';
import { RotaOnizleme } from '@/bilesenler/RotaOnizleme';
import { TarihSaat } from '@/bilesenler/TarihSaat';
import { Banner, Buton, FormHatasi, Girdi, Kart, Secenekler, Yazi, Yukleniyor } from '@/bilesenler/temel';
import { km, sunucuSaati, sunucuTarihi } from '@/ortak/bicim';
import { useVeri } from '@/ortak/kancalar';
import { TUR_LISTESI, turMetni, ZORLUKLAR } from '@/ortak/tur';
import { renk } from '@/tema';

/** Kayıtlı rotaya zaman ve yer ekleyip herkese açar */
export default function RotayiPaylas() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const rota = useVeri(() => api<Rota>(`/api/routes/${id}`), id);
  return rota.veri ? <Form rota={rota.veri} /> : <Yukleniyor hata={rota.hata} tekrar={rota.oku} />;
}

const yarinDokuz = () => { const d = new Date(); d.setDate(d.getDate() + 1); d.setHours(9, 0, 0, 0); return d; };

function Form({ rota }: { rota: Rota }) {
  const bildir = useBildirim();
  const [zaman, setZaman] = useState(yarinDokuz);
  const [tur, setTur] = useState(rota.aktiviteTuru);
  const [zorluk, setZorluk] = useState(rota.zorluk);
  const [f, setF] = useState({ baslik: rota.baslik, yer: rota.baslangicKonumAdi ?? '', aciklama: rota.aciklama ?? '' });
  const [hata, setHata] = useState('');
  const [bekliyor, setBekliyor] = useState(false);
  const alan = (ad: keyof typeof f) => ({ value: f[ad], onChangeText: (v: string) => setF((o) => ({ ...o, [ad]: v })) });

  const paylas = async () => {
    if (!f.baslik.trim() || !f.yer.trim() || !f.aciklama.trim()) { setHata('Başlık, buluşma noktası ve açıklama gerekli.'); return; }
    if (zaman.getTime() < Date.now() - 5 * 60_000) { setHata('Tarih ve saat geçmişte olamaz.'); return; }
    setHata('');
    setBekliyor(true);
    try {
      const etkinlik = await api<Etkinlik>('/api/events', {
        method: 'POST',
        body: {
          rotaId: rota.id, baslik: f.baslik.trim(), etkinlikTarihi: sunucuTarihi(zaman), etkinlikSaati: sunucuSaati(zaman),
          bulusmaNoktasi: f.yer.trim(), uzunAciklama: f.aciklama.trim(), aktiviteTuru: tur, zorluk,
        },
      });
      bildir('Rotan paylaşıldı! Katılanlar grup sohbetine eklenir.');
      router.replace({ pathname: '/events/[id]', params: { id: String(etkinlik.id) } });
    } catch (e) {
      setHata(hataMetni(e));
      setBekliyor(false);
    }
  };

  return (
    <Ekran>
      <Banner baslik="Rotayı Paylaş" alt={`Seçilen rota: ${rota.baslik}`} />
      <RotaOnizleme koordinatlar={rota.rotaKoordinatlariJson} yazi={`${km(rota.mesafeKm)} • ~${rota.tahminiDakika} dk`} />
      <Kart style={{ gap: 16 }}>
        <Girdi etiket="Başlık *" maxLength={120} {...alan('baslik')} />
        <TarihSaat deger={zaman} degis={setZaman} />
        <Girdi etiket="Yer / Buluşma Noktası *" placeholder="Örn: Neşet Suyu Otopark Girişi" maxLength={200} {...alan('yer')} />
        <Secenekler etiket="Aktivite Türü *" secenekler={TUR_LISTESI.map((t) => ({ deger: t, yazi: turMetni(t) }))} secili={tur} degis={setTur} />
        <Secenekler etiket="Zorluk" secenekler={ZORLUKLAR.map((z) => ({ deger: z, yazi: z }))} secili={zorluk} degis={setZorluk} />
        <Girdi etiket="Açıklama *" placeholder="Tempo nasıl olacak? Yanına ne almalı? Buluşma detayları..." cokSatir={4} {...alan('aciklama')} />
        <FormHatasi mesaj={hata} />
        <Buton yazi="Rotayı Paylaş" onPress={paylas} bekliyor={bekliyor} />
        <Yazi boyut={12} renkli={renk.soluk}>Paylaşınca herkes rotayı görüp katılabilir. Katılanlar otomatik olarak grup sohbetine eklenir; saat geldiğinde canlı takip başlar.</Yazi>
      </Kart>
    </Ekran>
  );
}
