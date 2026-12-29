import { useState } from 'react';
import { suankiKonum } from '@/konum/konumIzleme';
import { BOS_FILTRE, seciliMi, type Filtre, type KisiSecimi, type Siralama } from '@/ortak/filtre';
import type { Nokta } from '@/ortak/harita';
import { ILLER } from '@/ortak/iller';
import { useGirisGerekli } from '@/oturum/Oturum';
import { renk } from '@/tema';
import { AcilirSecenekler, type Kutu } from './AcilirSecenekler';
import { useBildirim } from './Bildirim';
import { Yazi } from './temel';

/** Bir listenin filtresi; en yakına göre sıralanıyorsa telefonun konumu da burada durur. */
export function useListeFiltresi() {
  const [filtre, setFiltre] = useState<Filtre>(BOS_FILTRE);
  const [konum, setKonum] = useState<Nokta | null>(null);
  const [konumAliniyor, setKonumAliniyor] = useState(false);
  const bildir = useBildirim();
  const degis = (d: Partial<Filtre>) => setFiltre((f) => ({ ...f, ...d }));
  const sirala = async (s: Siralama) => {
    if (s === 'baslangic' || s === 'bitis') {
      setKonumAliniyor(true);
      const k = await suankiKonum();
      setKonumAliniyor(false);
      if (!k) { bildir('En yakını bulmak için konum izni gerekiyor ve telefonun konumu açık olmalı.', 'hata'); return; }
      setKonum(k);
    }
    degis({ sirala: s });
  };
  const temizle = () => setFiltre((f) => ({ ...BOS_FILTRE, tur: f.tur }));
  return { filtre, konum, konumAliniyor, degis, sirala, temizle };
}

/** Akış ve Rotalar başındaki filtre (sitedeki listeFiltresi): kapalıyken tek satırlık düğme, dokununca seçenekler açılır */
export function ListeFiltresi({ f, rotaMi }: { f: ReturnType<typeof useListeFiltresi>; rotaMi?: boolean }) {
  const girisGerekli = useGirisGerekli();
  const { filtre, degis } = f;
  const siralar: [Siralama, string][] = [
    ['varsayilan', rotaMi ? 'Tarihi en yakın' : 'En son'], ...(rotaMi ? [['yeni', 'En son paylaşılan'] as [Siralama, string]] : []),
    ['baslangic', 'Başlangıcı en yakın'], ['bitis', 'Bitişi en yakın'],
  ];
  const kisiler: [KisiSecimi, string][] = [['hepsi', 'Hepsi'], ...(['3', '4', '5', '6'] as const).map((k) => [k, `${k} kişi`] as [KisiSecimi, string]), ['yok', 'Yok']];

  const kutular: Kutu[] = [
    {
      ad: 'Kimden', deger: filtre.arkadaslar ? 'Arkadaşlarım' : 'Herkes', aktif: filtre.arkadaslar,
      secenekler: [
        { yazi: 'Herkes', secili: !filtre.arkadaslar, sec: () => degis({ arkadaslar: false }) },
        { yazi: 'Arkadaşlarım (takip ettiklerim)', secili: filtre.arkadaslar, sec: () => { if (girisGerekli()) degis({ arkadaslar: true }); } },
      ],
    },
    {
      ad: 'İl', deger: ILLER.find(([p]) => p === filtre.il)?.[1] ?? 'Tüm iller', aktif: filtre.il !== null,
      secenekler: [{ yazi: 'Tüm iller', secili: filtre.il === null, sec: () => degis({ il: null }) },
        ...ILLER.map(([plaka, ad]) => ({ yazi: ad, secili: filtre.il === plaka, sec: () => degis({ il: plaka }) }))],
    },
    ...(rotaMi ? [{
      ad: 'Kişi sayısı', deger: kisiler.find(([k]) => k === filtre.kisi)![1], aktif: filtre.kisi !== 'hepsi',
      secenekler: kisiler.map(([k, yazi]) => ({ yazi, secili: filtre.kisi === k, sec: () => degis({ kisi: k }) })),
    }] : []),
    {
      ad: 'Sırala', deger: f.konumAliniyor ? 'Konumun alınıyor...' : siralar.find(([k]) => k === filtre.sirala)![1], aktif: filtre.sirala !== 'varsayilan',
      secenekler: siralar.map(([k, yazi]) => ({ yazi, secili: filtre.sirala === k, sec: () => { f.sirala(k); } })),
    },
  ];
  const secilenler = kutular.filter((k) => k.aktif).map((k) => (k.ad === 'Kişi sayısı' && k.deger === 'Yok' ? 'Kişi sayısı yok' : k.deger));
  const ozet = f.konumAliniyor ? 'Konumun alınıyor...' : secilenler.join(' · ') || 'Filtrele';
  return <AcilirSecenekler ikon="sliders" ozet={ozet} etiket={secilenler.length ? `Filtrele, seçili: ${ozet}` : 'Filtrele'} aktif={secilenler.length > 0} kutular={kutular} temizle={seciliMi(filtre) ? f.temizle : undefined} />;
}

/** Kartın üstündeki "sana yaklaşık 3 km" satırı */
export const UzaklikSatiri = ({ metin }: { metin: string | null }) =>
  metin ? <Yazi kalinlik="kalin" boyut={13} renkli={renk.anaKoyu} style={{ paddingHorizontal: 4, paddingBottom: 6 }}>{metin}</Yazi> : null;
