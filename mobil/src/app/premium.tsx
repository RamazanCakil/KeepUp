import { LinearGradient } from 'expo-linear-gradient';
import { router } from 'expo-router';
import { useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { api, hataMetni } from '@/api/istemci';
import type { ApiYaniti, OdemeDurumu, PremiumDurum, ProfilTemasi } from '@/api/tipler';
import { useBildirim } from '@/bilesenler/Bildirim';
import { Ekran } from '@/bilesenler/Ekran';
import { Buton, Kart, Yazi, Yukleniyor } from '@/bilesenler/temel';
import { saat, uzunTarih } from '@/ortak/bicim';
import { useVeri } from '@/ortak/kancalar';
import { odemeTakibi, tl } from '@/ortak/odeme';
import { useOturum } from '@/oturum/Oturum';
import { profilTemalari, renk } from '@/tema';

const AYRICALIKLAR = [
  ['👑', 'Premium rozeti ve altın çerçeve', 'Akışta, gönderilerinde, yorumlarında ve profilinde adının yanında görünür.'],
  ['🎨', 'Profil temaları', 'Profil kapağın için beş renkten birini seç.'],
  ['📊', 'Gelişmiş istatistikler', 'Son 8 haftanın mesafe grafiği, aylık karşılaştırma ve kişisel rekorların.'],
  ['📥', 'GPX indirme', 'Kayıtlı rotalarını saatine veya başka bir harita uygulamasına aktar.'],
];

/** false ise uygulamada satın alma, fiyat ve siteye bağlantı görünmez (bir mağaza kendi ödeme sistemini şart koşarsa). */
const SATIS_ACIK = process.env.EXPO_PUBLIC_PREMIUM_SATISI !== 'kapali';

const SONUCLAR: Record<OdemeDurumu, { yazi: string; zemin: string; renkli: string }> = {
  BASARILI: { yazi: '✅ Ödemen alındı, Premium üyeliğin başladı.', zemin: '#dcfce7', renkli: '#166534' },
  BASARISIZ: { yazi: 'Ödeme tamamlanamadı, üyelik açılmadı. Başka bir kartla tekrar deneyebilirsin.', zemin: '#fee2e2', renkli: '#991b1b' },
  INCELENIYOR: { yazi: '⏳ Ödemen iyzico tarafından inceleniyor. Onaylanınca üyeliğin kendiliğinden açılacak; yeniden ödeme yapma.', zemin: '#fef3c7', renkli: '#92400e' },
  BEKLIYOR: { yazi: '⏳ Ödeme tamamlanmadı ya da sonucu henüz gelmedi. Kartından para çekildiyse yeniden ödeme yapma, üyeliğin birkaç dakika içinde açılır.', zemin: '#fef3c7', renkli: '#92400e' },
};

export default function Premium() {
  const { ben, beniYenile } = useOturum();
  const bildir = useBildirim();
  const [secilen, setSecilen] = useState<ProfilTemasi | null>(null);
  const [sonuc, setSonuc] = useState<OdemeDurumu | null>(null);
  const premium = useVeri(async () => {
    // Ödeme sayfasından nasıl çıkılırsa çıkılsın sonuç iyzico'ya sorulur
    if (ben && odemeTakibi.sonucBekleniyor) {
      const { veri: durum } = await api<ApiYaniti<OdemeDurumu>>('/api/premium/check', { method: 'POST' });
      setSonuc(durum);
      odemeTakibi.sonucBekleniyor = durum === 'BEKLIYOR' || durum === 'INCELENIYOR';
      if (durum === 'BASARILI') await beniYenile().catch(() => {});
    }
    return (await api<ApiYaniti<PremiumDurum>>('/api/premium')).veri;
  }, String(ben?.id));
  if (!premium.veri) return <Yukleniyor hata={premium.hata} tekrar={premium.oku} />;
  const d = premium.veri;
  const aktifTema = secilen ?? d.aktifTema;

  const temaSec = async (tema: ProfilTemasi) => {
    setSecilen(tema);
    try { await api('/api/premium/theme', { method: 'PUT', body: { tema } }); bildir('Profil teman güncellendi.'); await premium.oku(); }
    catch (e) { bildir(hataMetni(e), 'hata'); }
    finally { setSecilen(null); }
  };

  return (
    <Ekran yenile={premium.yenile} yenileniyor={premium.yenileniyor}>
      <LinearGradient colors={['#0f172a', '#334155']} style={s.ust}>
        <Yazi kalinlik="cokKalin" boyut={26} renkli="#fde047" accessibilityRole="header">👑 KeepUp Premium</Yazi>
        <Yazi boyut={15} renkli="#e2e8f0" style={{ textAlign: 'center' }}>
          {d.premiumMu && d.bitis ? `Üyeliğin ${uzunTarih(d.bitis)} tarihine kadar aktif.` : 'Profilini öne çıkar, gelişimini takip et, rotalarını yanında götür.'}
        </Yazi>
      </LinearGradient>

      {sonuc && (sonuc === 'BASARILI') === d.premiumMu && (
        <View style={[s.sonuc, { backgroundColor: SONUCLAR[sonuc].zemin }]} accessibilityRole="alert"><Yazi kalinlik="orta" renkli={SONUCLAR[sonuc].renkli}>{SONUCLAR[sonuc].yazi}</Yazi></View>
      )}

      {!d.premiumMu && (SATIS_ACIK ? (
        <Kart style={{ gap: 12, alignItems: 'center' }}>
          <Yazi kalinlik="cokKalin" boyut={30}>{tl(d.fiyat)}<Yazi boyut={15} renkli={renk.soluk}> / {d.sureGun} gün</Yazi></Yazi>
          {!ben ? <Buton yazi="Giriş yap ve Premium'a geç" onPress={() => router.push('/giris')} style={{ alignSelf: 'stretch' }} />
            : d.odemeAcik ? <Buton yazi="Premium'a Geç" onPress={() => { setSonuc(null); router.push('/premium-al'); }} style={{ alignSelf: 'stretch' }} />
              : <Yazi renkli={renk.soluk}>Premium satışı çok yakında açılacak.</Yazi>}
          <Yazi boyut={13} renkli={renk.soluk} style={{ textAlign: 'center' }}>Tek seferlik ödeme, iyzico ile. Süre bitince kendiliğinden yenilenmez.</Yazi>
          {d.odemeAcik && d.testModu && <Yazi boyut={13} renkli={renk.soluk}>🧪 Test modu: gerçek para çekilmez.</Yazi>}
        </Kart>
      ) : (
        <Kart style={{ gap: 12 }}>
          <Yazi style={{ textAlign: 'center' }}>Premium üyelik bu uygulamadan satın alınamaz. Hesabında Premium varsa ayrıcalıkların burada da açılır.</Yazi>
          {!ben && <Buton yazi="Giriş Yap" onPress={() => router.push('/giris')} />}
        </Kart>
      ))}

      {d.premiumMu && (
        <Kart style={{ gap: 14 }}>
          <Yazi kalinlik="kalin" boyut={17}>Profil temanı seç</Yazi>
          <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10 }} accessibilityRole="radiogroup" accessibilityLabel="Profil teması">
            {(Object.keys(profilTemalari) as ProfilTemasi[]).map((t) => (
              <Pressable key={t} onPress={() => temaSec(t)} disabled={!!secilen} accessibilityRole="radio" accessibilityState={{ checked: aktifTema === t }} accessibilityLabel={profilTemalari[t].ad} style={[s.tema, aktifTema === t && { borderColor: renk.ana }]}>
                <LinearGradient colors={profilTemalari[t].renkler} start={{ x: 0, y: 0 }} end={{ x: 1, y: 1 }} style={{ height: 44, borderRadius: 8 }} />
                <Yazi kalinlik="orta" boyut={12} style={{ textAlign: 'center' }}>{profilTemalari[t].ad}</Yazi>
              </Pressable>
            ))}
          </View>
          <Buton kucuk tur="cerceve" yazi="Profilimde gör →" onPress={() => router.dismissTo('/profil')} />
        </Kart>
      )}

      <Kart style={{ gap: 16 }}>
        <Yazi kalinlik="kalin" boyut={17}>{d.premiumMu ? 'Ayrıcalıkların' : 'Premium ayrıcalıkları'}</Yazi>
        {AYRICALIKLAR.map(([ikon, baslik, alt]) => (
          <View key={baslik} style={{ flexDirection: 'row', gap: 12 }}>
            <Yazi boyut={24}>{ikon}</Yazi>
            <View style={{ flex: 1, gap: 2 }}><Yazi kalinlik="kalin" boyut={15}>{baslik}</Yazi><Yazi boyut={13} renkli={renk.soluk}>{alt}</Yazi></View>
          </View>
        ))}
      </Kart>

      {!!d.odemeler?.length && (
        <Kart style={{ gap: 10 }}>
          <Yazi kalinlik="kalin" boyut={17}>Ödeme geçmişi</Yazi>
          {d.odemeler.map((o) => (
            <View key={o.zaman} style={s.odeme}>
              <Yazi boyut={13}>{uzunTarih(o.zaman)} {saat(o.zaman)}</Yazi>
              <Yazi kalinlik="orta" boyut={13}>{o.tutar.toFixed(2).replace('.', ',')} TL{o.test ? ' (test)' : ''}{o.inceleniyor ? ' • inceleniyor' : ''}</Yazi>
            </View>
          ))}
        </Kart>
      )}
    </Ekran>
  );
}

const s = StyleSheet.create({
  sonuc: { borderRadius: 14, padding: 14 },
  ust: { borderRadius: 20, padding: 24, gap: 8, alignItems: 'center' },
  tema: { flexGrow: 1, flexBasis: '28%', borderWidth: 3, borderColor: 'transparent', borderRadius: 14, padding: 6, gap: 6, backgroundColor: renk.zemin },
  odeme: { flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'space-between', gap: 8, borderTopWidth: 1, borderColor: renk.cizgi, paddingTop: 10 },
});
