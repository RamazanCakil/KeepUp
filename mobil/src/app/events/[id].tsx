import { router, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { Pressable, View } from 'react-native';
import { api, hataMetni } from '@/api/istemci';
import type { Etkinlik, EtkinlikDurumYaniti } from '@/api/tipler';
import { useBildirim } from '@/bilesenler/Bildirim';
import { DurumRozeti } from '@/bilesenler/DurumRozeti';
import { Ekran } from '@/bilesenler/Ekran';
import { katilimciMi } from '@/bilesenler/EtkinlikKarti';
import { IcerikMenusu } from '@/bilesenler/IcerikMenusu';
import { RotaOnizleme } from '@/bilesenler/RotaOnizleme';
import { Avatar, Banner, Bilgi, Buton, Etiket, Kart, profileGit, Yazi, Yukleniyor } from '@/bilesenler/temel';
import { kalanSure, km, saat, tarihAyristir, uzunTarih } from '@/ortak/bicim';
import { onayla } from '@/ortak/diyalog';
import { useAralik, useVeri } from '@/ortak/kancalar';
import { turMetni } from '@/ortak/tur';
import { useOturum } from '@/oturum/Oturum';
import { renk } from '@/tema';

/** Paylaşılan rota detayı ve gruba katılma */
export default function EtkinlikDetay() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { ben } = useOturum();
  const bildir = useBildirim();
  const [bekliyor, setBekliyor] = useState(false);
  const veri = useVeri(async () => {
    // Durum sorgusu, saati gelen etkinliği sunucuda başlatır; o yüzden önce o okunur
    const durum = await api<EtkinlikDurumYaniti>(`/api/events/${id}/status`);
    return { durum, etkinlik: await api<Etkinlik>(`/api/events/${id}`) };
  }, `${id}-${ben?.id}`);
  if (!veri.veri) return <Yukleniyor hata={veri.hata} tekrar={veri.oku} />;

  const { etkinlik: e, durum: { bitirdiMi } } = veri.veri;
  const katildim = katilimciMi(e, ben?.id);
  const organizatorMu = !!ben && e.organizator?.id === ben.id;
  const sohbeteGit = () => router.push({ pathname: '/chat/[id]', params: { id } });
  const canliyaGit = () => router.push({ pathname: '/live/[id]', params: { id } });

  const yap = async (is: () => Promise<unknown>, sonra?: () => void) => {
    setBekliyor(true);
    try { await is(); await veri.oku(); sonra?.(); }
    catch (h) { bildir(hataMetni(h), 'hata'); }
    finally { setBekliyor(false); }
  };
  const katil = () => yap(() => api(`/api/events/${id}/join`, { method: 'POST' }), sohbeteGit);
  const ayril = async () => {
    if (await onayla('Gruptan ayrıl', 'Bu rotadan ve grup sohbetinden ayrılmak istediğine emin misin?', 'Ayrıl', true)) yap(() => api(`/api/events/${id}/leave`, { method: 'POST' }));
  };
  const baslat = async () => {
    if (await onayla('Etkinlik şimdi başlatılsın mı?', 'Tüm katılımcılar için canlı takip açılır.', 'Başlat')) yap(() => api(`/api/events/${id}/start`, { method: 'POST' }), canliyaGit);
  };

  return (
    <Ekran yenile={veri.yenile} yenileniyor={veri.yenileniyor}>
      <Banner baslik={e.baslik} ust={
        <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' }}>
          <Etiket yazi={turMetni(e.aktiviteTuru)} zemin="rgba(255,255,255,0.9)" />
          <IcerikMenusu tur="ETKINLIK" hedefId={e.id} kullaniciId={e.organizator?.id} ad={e.organizatorAdSoyad} renkli="#fff" />
        </View>}>
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 10, marginTop: 4 }}>
          <DurumRozeti durum={e.durum} />
          {e.durum === 'PLANNED' && e.baslangicZamani && <GeriSayim zaman={e.baslangicZamani} saatGeldi={veri.oku} />}
        </View>
      </Banner>

      <RotaOnizleme koordinatlar={e.rota.rotaKoordinatlariJson} yazi={`${km(e.rota.mesafeKm)} • ~${e.rota.tahminiDakika} dk${e.rota.yukseklikKazanci ? ` • +${e.rota.yukseklikKazanci} m` : ''}`} />

      <Kart style={{ gap: 14 }}>
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10 }}>
          <Bilgi etiket="Tarih" deger={uzunTarih(e.etkinlikTarihi)} /><Bilgi etiket="Saat" deger={saat(e.etkinlikSaati)} />
          <Bilgi etiket="Zorluk" deger={e.zorluk} /><Bilgi etiket="Mesafe" deger={km(e.rota.mesafeKm)} />
        </View>
        <View style={{ flexDirection: 'row', gap: 10 }}>
          <Yazi boyut={22}>📍</Yazi>
          <View style={{ flex: 1 }}>
            <Yazi boyut={12} renkli={renk.soluk}>Yer / Buluşma Noktası</Yazi>
            <Yazi kalinlik="kalin" boyut={15}>{e.bulusmaNoktasi}</Yazi>
            {e.rota.bitisKonumAdi && <Yazi boyut={12} renkli={renk.soluk}>Bitiş: {e.rota.bitisKonumAdi}</Yazi>}
          </View>
        </View>
        {e.uzunAciklama?.trim() ? <View style={{ gap: 4 }}><Yazi kalinlik="kalin" boyut={16}>Açıklama</Yazi><Yazi style={{ lineHeight: 22 }}>{e.uzunAciklama}</Yazi></View> : null}
      </Kart>

      <Kart style={{ gap: 12 }}>
        <Yazi kalinlik="kalin" boyut={16}>Katılımcılar ({e.katilimciSayisi})</Yazi>
        <Yazi boyut={12} renkli={renk.soluk}>💬 Katılanlar grup sohbetinde</Yazi>
        {e.katilimcilar.map((k, i) => (
          <Pressable key={k.kullaniciId ?? `y${i}`} onPress={() => profileGit(k.kullaniciId)} style={{ flexDirection: 'row', alignItems: 'center', gap: 10 }} accessibilityRole="link">
            <Avatar url={k.avatarUrl} boyut={38} />
            <View><Yazi kalinlik="orta">{k.adSoyad}</Yazi><Yazi boyut={12} renkli={renk.soluk}>{e.organizator?.id === k.kullaniciId ? 'Organizatör' : k.etiket}</Yazi></View>
          </Pressable>
        ))}
      </Kart>

      <View style={{ gap: 10 }}>
        {e.durum === 'COMPLETED' ? (
          <>
            <Not>🏁 Bu etkinlik tamamlandı.</Not>
            {katildim && <Buton yazi="💬 Grup Sohbeti" onPress={sohbeteGit} />}
            {bitirdiMi && <Buton tur="cerceve" yazi="Aktivite geçmişimde gör" onPress={() => router.push('/profil')} />}
          </>
        ) : !ben ? (
          <Buton yazi="Giriş yap ve gruba katıl" onPress={() => router.push('/giris')} />
        ) : !katildim ? (
          <Buton yazi="Gruba Katıl" onPress={katil} bekliyor={bekliyor} />
        ) : (
          <>
            {e.durum === 'ACTIVE' && !bitirdiMi && <Buton tur="canli" yazi="🔴 Canlı Takibe Katıl" onPress={canliyaGit} />}
            {bitirdiMi && <Not>✅ Bu rotayı tamamladın, aktivite geçmişine kaydedildi.</Not>}
            <Buton yazi="💬 Grup Sohbetine Git" onPress={sohbeteGit} />
            {organizatorMu && e.durum === 'PLANNED' && <Buton tur="cerceve" yazi="▶️ Şimdi Başlat (organizatör)" onPress={baslat} bekliyor={bekliyor} />}
            {!organizatorMu && <Buton tur="metinTehlike" yazi="Gruptan Ayrıl" onPress={ayril} bekliyor={bekliyor} />}
          </>
        )}
        {e.durum === 'PLANNED' && <Yazi boyut={12} renkli={renk.soluk} style={{ textAlign: 'center' }}>{katildim ? 'Gruptasın.' : 'Katıldığında grup sohbetine eklenirsin.'} Etkinlik saati gelince canlı takip otomatik başlar.</Yazi>}
      </View>
    </Ekran>
  );
}

const Not = ({ children }: { children: string }) => <View style={{ backgroundColor: '#f0fdf4', borderRadius: 14, padding: 14 }}><Yazi kalinlik="orta" style={{ textAlign: 'center' }}>{children}</Yazi></View>;

function GeriSayim({ zaman, saatGeldi }: { zaman: string; saatGeldi: () => Promise<void> }) {
  const hesapla = () => Math.floor((tarihAyristir(zaman).getTime() - Date.now()) / 1000);
  const [kalan, setKalan] = useState(hesapla);
  useAralik(() => setKalan(hesapla()), 1000);
  useAralik(saatGeldi, kalan <= 0 ? 4000 : null); // sunucu başlatana kadar sor
  return <Yazi kalinlik="orta" boyut={13} renkli="#fff">{kalan > 0 ? `Başlamasına ${kalanSure(kalan)}` : 'Başlıyor...'}</Yazi>;
}
