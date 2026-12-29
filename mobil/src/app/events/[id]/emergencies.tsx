import { router, useLocalSearchParams } from 'expo-router';
import { useEffect, useRef } from 'react';
import { StyleSheet, View } from 'react-native';
import { api, hataMetni } from '@/api/istemci';
import type { AcilGecmisi, AcilKaydi } from '@/api/tipler';
import { okunmamislariOku } from '@/bildirim/okunmamis';
import { useBildirim } from '@/bilesenler/Bildirim';
import { Ekran } from '@/bilesenler/Ekran';
import { Harita } from '@/bilesenler/Harita';
import type { HaritaRef } from '@/bilesenler/haritaKuyrugu';
import { BosDurum, Buton, Etiket, Yazi, Yukleniyor } from '@/bilesenler/temel';
import { yuzOnIkiyiAra } from '@/guvenlik/AcilPenceresi';
import { kaydinYeri, koordinatMetni, UYARI_KALDIRMA_SORUSU, yasMetni } from '@/guvenlik/metinler';
import { gunAy, ilkAd, saat } from '@/ortak/bicim';
import { onayla } from '@/ortak/diyalog';
import { useAralik, useVeri } from '@/ortak/kancalar';
import { renk } from '@/tema';

/** Acil durum bildiriminden açılır: düğmeye basılan yerler. Uyarı açıkken kişinin canlı konumu da görünür. */
export default function AcilDurumlar() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const kok = `/api/events/${id}`;
  const bildir = useBildirim();
  const harita = useRef<HaritaRef>(null);
  const { veri, hata, oku, yenile, yenileniyor, setVeri } = useVeri(() => api<AcilGecmisi>(`${kok}/emergencies`), id);
  const acikVar = !!veri?.kayitlar.some((k) => k.guncel);
  // Aktivite sürerken yeni uyarı da gelebilir; bittiyse ve açık uyarı yoksa yoklama gerekmez
  useAralik(oku, veri && (acikVar || !veri.silinebilir) ? 5000 : null);

  const isaretler = (kayitlar: AcilKaydi[]) => ({
    tur: 'acil' as const,
    kisiler: kayitlar.flatMap((k) => (k.guncel?.lat != null && k.guncel.lng != null ? [{ ad: k.benMi ? 'Sen' : ilkAd(k.adSoyad), konum: [k.guncel.lat, k.guncel.lng] as [number, number] }] : [])),
    ilkler: kayitlar.flatMap((k) => (k.lat != null && k.lng != null ? [{ yazi: `${k.benMi ? 'Sen' : ilkAd(k.adSoyad)} bastı ${saat(k.zaman)}`, konum: [k.lat, k.lng] as [number, number], bitti: !k.guncel }] : [])),
  });
  useEffect(() => { if (veri) harita.current?.komut(isaretler(veri.kayitlar)); }, [veri]);

  if (!veri) return <Yukleniyor hata={hata} tekrar={oku} />;
  const ilkYer = veri.kayitlar.map(kaydinYeri).find((y) => y);
  const calistir = async (is: () => Promise<unknown>) => { try { await is(); } catch (e) { bildir(hataMetni(e), 'hata'); } };
  const gordum = (k: AcilKaydi) => calistir(async () => { await api(`${kok}/emergency/${k.guncel!.id}/seen`, { method: 'POST' }); await oku(); });
  const gizle = async (k: AcilKaydi) => {
    if (!(await onayla('Uyarı kaldırılsın mı?', UYARI_KALDIRMA_SORUSU, 'Kaldır'))) return;
    calistir(async () => { await api(`${kok}/emergency/${k.guncel!.id}/dismiss`, { method: 'POST' }); okunmamislariOku(); await oku(); });
  };
  const sil = async (k: AcilKaydi) => {
    if (!(await onayla('Kayıt silinsin mi?', `Kayıt ve bildirimi ${k.benMi ? 'gruptaki herkesten' : 'yalnızca senden'} silinir. Geri alınamaz.`, 'Sil', true))) return;
    calistir(async () => { const yeni = await api<AcilGecmisi>(`${kok}/emergencies/${k.id}`, { method: 'DELETE' }); setVeri(() => yeni); okunmamislariOku(); });
  };

  return (
    <View style={{ flex: 1 }}>
      {ilkYer && <View style={{ height: '42%' }}><Harita ref={harita} ilkKomutlar={() => [isaretler(veri.kayitlar), { tur: 'merkez', konum: ilkYer, yakinlik: 15 }]} /></View>}
      <Ekran yenile={yenile} yenileniyor={yenileniyor}>
        <Yazi kalinlik="kalin" boyut={16}>{veri.etkinlikBasligi}</Yazi>
        {!veri.kayitlar.length && <BosDurum ikon="🆘" baslik="Gösterilecek uyarı yok" alt="Bu aktivitede acil durum uyarısı verilmemiş ya da kayıt silinmiş." />}
        {veri.kayitlar.map((k) => {
          const yer = kaydinYeri(k), a = k.guncel;
          return (
            <View key={k.id} style={[s.kayit, !!a && { borderLeftColor: '#b91c1c' }]}>
              <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
                <Yazi kalinlik="kalin" boyut={15} style={{ flexShrink: 1 }}>{k.benMi ? 'Senin uyarın' : k.adSoyad}</Yazi>
                {a ? <Etiket yazi="Açık" zemin="#b91c1c" renkli="#fff" /> : <Etiket yazi="Kapandı" />}
              </View>
              <Yazi selectable style={{ lineHeight: 20 }}>{gunAy(k.zaman)} {saat(k.zaman)} • {k.lat != null && k.lng != null ? `Düğmeye basılan yer: ${koordinatMetni([k.lat, k.lng])}` : 'Düğmeye bastığı yer alınamadı'}</Yazi>
              {a?.lat != null && a.lng != null && <Yazi selectable style={{ lineHeight: 20 }}>Canlı konum: {koordinatMetni([a.lat, a.lng])} ({yasMetni(a.konumYasiSn ?? 0)})</Yazi>}
              <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 8, marginTop: 4 }}>
                {a && <Buton kucuk tur="tehlike" yazi="📞 112" onPress={yuzOnIkiyiAra} />}
                {yer && <Buton kucuk tur="cerceve" yazi="Haritada" onPress={() => harita.current?.komut({ tur: 'merkez', konum: yer, yakinlik: 16 })} />}
                {a && k.benMi && <Buton kucuk tur="cerceve" yazi="Uyarına git" onPress={() => router.push({ pathname: '/live/[id]', params: { id } })} />}
                {a && !k.benMi && !a.gordumMu && <Buton kucuk tur="cerceve" yazi="Gördüm" onPress={() => gordum(k)} />}
                {a && !k.benMi && a.gordumMu && !a.gizledimMi && <Buton kucuk tur="cerceve" yazi="Ekranımdan Kaldır" onPress={() => gizle(k)} />}
                {veri.silinebilir && !(a && k.benMi) && <Buton kucuk tur="cerceve" yazi="🗑️ Sil" onPress={() => sil(k)} />}
              </View>
            </View>
          );
        })}
        {!!veri.kayitlar.length && <Yazi boyut={13} renkli={renk.soluk} style={{ lineHeight: 19 }}>
          {veri.silinebilir
            ? 'Kendi kaydını silersen herkesten silinir. Başkasının kaydını silersen yalnızca senden kalkar. Silinmeyen kayıtlar 90 gün sonra kendiliğinden silinir.'
            : 'Kayıtlar aktivite bittikten sonra silinebilir.'}
        </Yazi>}
      </Ekran>
    </View>
  );
}

const s = StyleSheet.create({
  kayit: { backgroundColor: '#fff', borderRadius: 16, borderWidth: 1, borderColor: renk.cizgi, borderLeftWidth: 4, borderLeftColor: '#475569', padding: 14, gap: 6 },
});
