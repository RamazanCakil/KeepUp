import { Feather } from '@expo/vector-icons';
import { Image } from 'expo-image';
import { router } from 'expo-router';
import { Pressable, StyleSheet, View } from 'react-native';
import { tamAdres } from '@/api/adres';
import type { Post } from '@/api/tipler';
import { gunAy, km } from '@/ortak/bicim';
import { gorunurlukEtiketi } from '@/ortak/gorunurluk';
import { turMetni } from '@/ortak/tur';
import { renk } from '@/tema';
import { GonderiEylemleri } from './GonderiEylemleri';
import { IcerikMenusu } from './IcerikMenusu';
import { SabitHarita } from './SabitHarita';
import { Avatar, Kart, PremiumRozet, profileGit, Yazi } from './temel';

/** Akıştaki gönderi */
export function GonderiKarti({ post, degisti }: { post: Post; degisti: (p: Post) => void }) {
  const ac = (yorum?: boolean) => router.push({ pathname: '/posts/[id]', params: { id: String(post.id), ...(yorum && { yorum: '1' }) } });
  const istatistikler = [
    post.mesafeKm != null && ['Mesafe', km(post.mesafeKm)],
    post.sureDakika != null && ['Süre', `${post.sureDakika} dk`],
    post.ortHiz && ['Ort. Hız', post.ortHiz],
  ].filter(Boolean) as [string, string][];

  return (
    <Kart style={{ padding: 0, overflow: 'hidden' }}>
      <View style={s.ust}>
        <Pressable onPress={() => profileGit(post.kullaniciId)} style={s.yazar} accessibilityRole="link" accessibilityLabel={`${post.kullaniciAdSoyad} profili`}>
          <Avatar url={post.kullaniciAvatarUrl} premium={post.kullaniciPremiumMu} />
          <View style={{ flex: 1 }}>
            <Yazi kalinlik="kalin" boyut={15} numberOfLines={1}>{post.kullaniciAdSoyad}<PremiumRozet goster={post.kullaniciPremiumMu} /></Yazi>
            <Yazi boyut={12} renkli={renk.soluk} numberOfLines={1}>{turMetni(post.aktiviteTuru)}{gorunurlukEtiketi(post.gorunurluk) ? ` • ${gorunurlukEtiketi(post.gorunurluk)}` : ''}{post.konum ? ` • ${post.konum}` : ''}</Yazi>
          </View>
        </Pressable>
        <Yazi boyut={12} renkli={renk.soluk}>{gunAy(post.olusturulmaZamani)}</Yazi>
        <IcerikMenusu tur="GONDERI" hedefId={post.id} kullaniciId={post.kullaniciId} ad={post.kullaniciAdSoyad} />
      </View>

      <Pressable onPress={() => ac()} accessibilityRole="link" accessibilityLabel={`${post.baslik}, gönderiyi aç`}>
        {post.gorselUrl ? (
          <View>
            <Image source={{ uri: tamAdres(post.gorselUrl) }} style={{ width: '100%', aspectRatio: 4 / 3, backgroundColor: renk.cizgi }} contentFit="cover" transition={150} />
            {post.galeriGorselleri.length > 1 && <View style={s.fotoSayisi}><Yazi kalinlik="orta" boyut={12} renkli="#fff">📷 {post.galeriGorselleri.length} fotoğraf</Yazi></View>}
          </View>
        ) : <SabitHarita koordinatlar={post.rotaKoordinatlariJson} uclariGizli={post.uclariGizli} boy={260} />}
      </Pressable>

      {post.mesafeKm != null && (
        <View style={s.istatistik}>
          {istatistikler.map(([ad, deger]) => (
            <View key={ad} style={{ alignItems: 'center' }}><Yazi boyut={11} renkli={renk.soluk}>{ad}</Yazi><Yazi kalinlik="kalin">{deger}</Yazi></View>
          ))}
        </View>
      )}

      <GonderiEylemleri post={post} begeniDegisti={(b) => degisti({ ...post, ...b })} yorumaGit={() => ac(true)} />

      <Pressable onPress={() => ac()} style={{ paddingHorizontal: 16, paddingBottom: 14, gap: 4 }}>
        <Yazi kalinlik="cokKalin" boyut={17}>{post.baslik}</Yazi>
        {post.hikaye ? <Yazi renkli="#334155" numberOfLines={3} style={{ lineHeight: 21 }}>{post.hikaye}</Yazi> : null}
      </Pressable>

      <Pressable onPress={() => ac()} style={s.detay}>
        <View style={{ flex: 1 }}>
          <Yazi kalinlik="kalin" boyut={13} renkli={renk.anaKoyu}>🗺️ Rota haritası, istatistikler ve hikaye</Yazi>
          <Yazi boyut={12} renkli={renk.soluk}>{post.katilimciSayisi ? `${post.katilimciSayisi} kişiyle birlikte tamamlandı` : 'Detaylar için dokun'}</Yazi>
        </View>
        <Feather name="chevron-right" size={20} color={renk.anaKoyu} />
      </Pressable>
    </Kart>
  );
}

const s = StyleSheet.create({
  ust: { flexDirection: 'row', alignItems: 'center', gap: 8, padding: 14 },
  yazar: { flex: 1, flexDirection: 'row', alignItems: 'center', gap: 10 },
  fotoSayisi: { position: 'absolute', right: 12, bottom: 12, backgroundColor: 'rgba(15,23,42,0.75)', borderRadius: 999, paddingHorizontal: 10, paddingVertical: 5 },
  istatistik: { flexDirection: 'row', justifyContent: 'space-around', paddingVertical: 12, borderBottomWidth: 1, borderColor: renk.cizgi },
  detay: { flexDirection: 'row', alignItems: 'center', padding: 14, borderTopWidth: 1, borderColor: renk.cizgi, backgroundColor: '#f0fdf4' },
});
