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
import { gruptanAyril } from '@/ortak/gruptanAyril';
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
    setBekliyor(true);
    try {
      const sonuc = await gruptanAyril(e, ben?.id);
      if (sonuc?.etkinlikSilindi) router.dismissTo('/rotalar');
      else if (sonuc) await veri.oku();
    } catch (h) { bildir(hataMetni(h), 'hata'); }
    finally { setBekliyor(false); }
  };
  const baslat = async () => {
    if (await onayla('Etkinlik şimdi başlatılsın mı?', 'Tüm katılımcılar için canlı takip açılır.', 'Başlat')) yap(() => api(`/api/events/${id}/start`, { method: 'POST' }), canliyaGit);
  };

  const iptalEt = async () => {
    const digerleri = e.katilimciSayisi - 1;
    const mesaj = `Bu geri alınamaz.${digerleri > 0 ? ` Diğer ${digerleri} katılımcıya bildirim gider.` : ''} Grup sohbeti açık kalır, nedenini oradan yazabilirsin.`;
    if (await onayla('Etkinlik iptal edilsin mi?', mesaj, 'İptal Et', true)) yap(() => api(`/api/events/${id}/cancel`, { method: 'POST' }));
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

      {/* key: katılınca tam rota gelir, harita yeniden çizilsin */}
      <RotaOnizleme key={String(e.rota.uclariGizli)} koordinatlar={e.rota.rotaKoordinatlariJson} uclariGizli={e.rota.uclariGizli} yazi={`${km(e.rota.mesafeKm)} • ~${e.rota.tahminiDakika} dk${e.rota.yukseklikKazanci ? ` • +${e.rota.yukseklikKazanci} m` : ''}`} />

      <Kart style={{ gap: 14 }}>
        {e.rota.uclariGizli && <Yazi boyut={12} renkli={renk.soluk}>🔒 Rotanın başlangıç ve bitiş çevresi gizli. Tam rotayı yalnızca gruba katılanlar görür.</Yazi>}
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10 }}>
          <Bilgi etiket="Tarih" deger={uzunTarih(e.etkinlikTarihi)} /><Bilgi etiket="Saat" deger={saat(e.etkinlikSaati)} />
          <Bilgi etiket="Zorluk" deger={e.zorluk} /><Bilgi etiket="Mesafe" deger={km(e.rota.mesafeKm)} />
        </View>
        <View style={{ flexDirection: 'row', gap: 10 }}>
          <Yazi boyut={22}>{e.girisGerekli ? '🔒' : '📍'}</Yazi>
          <View style={{ flex: 1 }}>
            <Yazi boyut={12} renkli={renk.soluk}>Yer / Buluşma Noktası</Yazi>
            <Yazi kalinlik="kalin" boyut={15}>{e.girisGerekli ? 'Buluşma yerini ve katılımcıları görmek için giriş yap' : e.bulusmaNoktasi}</Yazi>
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
        ) : e.durum === 'CANCELLED' ? (
          <>
            <Not>❌ Organizatör bu etkinliği iptal etti.</Not>
            {katildim && <Buton yazi="💬 Grup Sohbeti" onPress={sohbeteGit} />}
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
            {organizatorMu && e.durum === 'PLANNED' && (
              <>
                <Buton tur="cerceve" yazi="✏️ Etkinliği Düzenle" onPress={() => router.push({ pathname: '/events/[id]/edit', params: { id } })} />
                <Buton tur="metinTehlike" yazi="Etkinliği İptal Et" onPress={iptalEt} bekliyor={bekliyor} />
              </>
            )}
          </>
        )}
        {katildim && <Buton tur="metinTehlike" yazi="Gruptan Ayrıl" onPress={ayril} bekliyor={bekliyor} />}
        {!katildim && (e.durum === 'PLANNED' || e.durum === 'ACTIVE') && (
          <Yazi boyut={12} renkli={renk.soluk} style={{ textAlign: 'center' }}>Etkinliği KeepUp değil, paylaşan üye düzenler. Sağlığının ve hava durumunun uygun olduğundan emin ol.</Yazi>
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
