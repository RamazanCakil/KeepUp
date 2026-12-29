import { Feather } from '@expo/vector-icons';
import { useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { Pencere } from '@/guvenlik/Pencere';
import { suankiKonum } from '@/konum/konumIzleme';
import { BOS_FILTRE, seciliMi, type Filtre, type KisiSecimi, type Siralama } from '@/ortak/filtre';
import type { Nokta } from '@/ortak/harita';
import { ILLER } from '@/ortak/iller';
import { useGirisGerekli } from '@/oturum/Oturum';
import { renk } from '@/tema';
import { useBildirim } from './Bildirim';
import { Yazi } from './temel';

type Secenek = { yazi: string; secili: boolean; sec: () => void };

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
  const [buyuk, setBuyuk] = useState(false);
  const [acik, setAcik] = useState<string | null>(null);
  const girisGerekli = useGirisGerekli();
  const { filtre, degis } = f;
  const siralar: [Siralama, string][] = [
    ['varsayilan', rotaMi ? 'Tarihi en yakın' : 'En son'], ...(rotaMi ? [['yeni', 'En son paylaşılan'] as [Siralama, string]] : []),
    ['baslangic', 'Başlangıcı en yakın'], ['bitis', 'Bitişi en yakın'],
  ];
  const kisiler: [KisiSecimi, string][] = [['hepsi', 'Hepsi'], ...(['3', '4', '5', '6'] as const).map((k) => [k, `${k} kişi`] as [KisiSecimi, string]), ['yok', 'Yok']];

  const kutular: { ad: string; deger: string; aktif: boolean; secenekler: Secenek[] }[] = [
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
  const pencere = kutular.find((k) => k.ad === acik);
  const secilenler = kutular.filter((k) => k.aktif).map((k) => (k.ad === 'Kişi sayısı' && k.deger === 'Yok' ? 'Kişi sayısı yok' : k.deger));
  const ozet = f.konumAliniyor ? 'Konumun alınıyor...' : secilenler.join(' · ') || 'Filtrele';

  return (
    <View style={{ gap: 8 }}>
      <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
        <Pressable onPress={() => setBuyuk(!buyuk)} hitSlop={6} accessibilityRole="button" accessibilityLabel={secilenler.length ? `Filtrele, seçili: ${ozet}` : 'Filtrele'} accessibilityState={{ expanded: buyuk }}
          style={[s.dugme, secilenler.length > 0 && s.aktif]}>
          <Feather name="sliders" size={14} color={secilenler.length ? renk.anaKoyu : renk.metin} />
          <Yazi kalinlik="kalin" boyut={13} renkli={secilenler.length ? renk.anaKoyu : renk.metin} numberOfLines={1} style={{ flexShrink: 1 }}>{ozet}</Yazi>
          <Feather name={buyuk ? 'chevron-up' : 'chevron-down'} size={15} color={renk.soluk} />
        </Pressable>
        {seciliMi(filtre) && (
          <Pressable onPress={f.temizle} hitSlop={10} accessibilityRole="button" accessibilityLabel="Filtreleri temizle"><Feather name="x" size={18} color={renk.soluk} /></Pressable>
        )}
      </View>
      {buyuk && <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 8 }}>
        {kutular.map((k) => (
          <Pressable key={k.ad} onPress={() => setAcik(k.ad)} accessibilityRole="button" accessibilityLabel={`${k.ad}: ${k.deger}`} style={[s.kutu, k.aktif && s.aktif]}>
            <View style={{ flex: 1 }}>
              <Yazi boyut={11} renkli={renk.soluk}>{k.ad}</Yazi>
              <Yazi kalinlik="kalin" boyut={13} renkli={k.aktif ? renk.anaKoyu : renk.metin} numberOfLines={1}>{k.deger}</Yazi>
            </View>
            <Feather name="chevron-down" size={16} color={renk.soluk} />
          </Pressable>
        ))}
      </View>}
      {pencere && (
        <Pencere baslik={pencere.ad} kapat={() => setAcik(null)}>
          <View accessibilityRole="radiogroup">
            {pencere.secenekler.map((o) => (
              <Pressable key={o.yazi} onPress={() => { setAcik(null); o.sec(); }} accessibilityRole="radio" accessibilityState={{ checked: o.secili }} style={s.satir}>
                <Yazi kalinlik={o.secili ? 'kalin' : 'normal'} boyut={15} renkli={o.secili ? renk.anaKoyu : renk.metin} style={{ flex: 1 }}>{o.yazi}</Yazi>
                {o.secili && <Feather name="check" size={18} color={renk.anaKoyu} />}
              </Pressable>
            ))}
          </View>
        </Pencere>
      )}
    </View>
  );
}

/** Kartın üstündeki "sana yaklaşık 3 km" satırı */
export const UzaklikSatiri = ({ metin }: { metin: string | null }) =>
  metin ? <Yazi kalinlik="kalin" boyut={13} renkli={renk.anaKoyu} style={{ paddingHorizontal: 4, paddingBottom: 6 }}>{metin}</Yazi> : null;

const s = StyleSheet.create({
  dugme: { flexShrink: 1, minHeight: 36, flexDirection: 'row', alignItems: 'center', gap: 7, backgroundColor: '#fff', borderWidth: 1.5, borderColor: renk.cizgi, borderRadius: 999, paddingHorizontal: 14, paddingVertical: 6 },
  kutu: { flexGrow: 1, flexBasis: '45%', minHeight: 48, flexDirection: 'row', alignItems: 'center', gap: 6, backgroundColor: '#fff', borderWidth: 1.5, borderColor: renk.cizgi, borderRadius: 12, paddingHorizontal: 12, paddingVertical: 6 },
  aktif: { borderColor: renk.ana, backgroundColor: '#f0fdf4' },
  satir: { flexDirection: 'row', alignItems: 'center', minHeight: 46, borderBottomWidth: 1, borderColor: renk.cizgi },
});
