import { Feather } from '@expo/vector-icons';
import { Image } from 'expo-image';
import { LinearGradient } from 'expo-linear-gradient';
import { router } from 'expo-router';
import { useState, type ComponentProps, type ReactNode } from 'react';
import {
  ActivityIndicator, Pressable, StyleSheet, Text, TextInput, View,
  type StyleProp, type TextInputProps, type TextProps, type TextStyle, type ViewStyle,
} from 'react-native';
import Svg, { Circle, Path, Rect } from 'react-native-svg';
import { tamAdres } from '@/api/adres';
import { gecis, golge, renk, yaziTipi } from '@/tema';

export type IkonAdi = ComponentProps<typeof Feather>['name'];

/** Uygulamadaki bütün yazılar: sitedeki Plus Jakarta Sans */
export function Yazi({ kalinlik = 'normal', boyut = 14, renkli = renk.metin, style, ...p }:
  TextProps & { kalinlik?: keyof typeof yaziTipi; boyut?: number; renkli?: string }) {
  return <Text {...p} style={[{ fontFamily: yaziTipi[kalinlik], fontSize: boyut, color: renkli }, style]} />;
}

/** kisi verilirse fotoğrafa basınca o kişinin profili açılır (zaten profile giden bir satırın içindeyse gerekmez) */
export function Avatar({ kisi, ...p }: AvatarBilgisi & { kisi?: { id: number | null | undefined; ad: string } }) {
  if (!kisi?.id) return <AvatarResmi {...p} />;
  return (
    <Pressable onPress={() => profileGit(kisi.id)} hitSlop={6} accessibilityRole="link" accessibilityLabel={`${kisi.ad} profili`}>
      <AvatarResmi {...p} />
    </Pressable>
  );
}

type AvatarBilgisi = { url?: string | null; boyut?: number; premium?: boolean };
function AvatarResmi({ url, boyut = 44, premium = false }: AvatarBilgisi) {
  const [bozuk, setBozuk] = useState<string | null>(null);
  const cember: ViewStyle = { width: boyut, height: boyut, borderRadius: boyut / 2, overflow: 'hidden' };
  return (
    <View style={[cember, premium && { borderWidth: Math.max(2, boyut / 20), borderColor: renk.altin }]}>
      {url && bozuk !== url ? (
        <Image source={{ uri: tamAdres(url) }} style={{ flex: 1 }} contentFit="cover" onError={() => setBozuk(url)} />
      ) : (
        <Svg width="100%" height="100%" viewBox="0 0 64 64">
          <Rect width="64" height="64" fill={renk.anaAcik} />
          <Circle cx="32" cy="25" r="11" fill={renk.anaKoyu} />
          <Path d="M12 56c2-11 10-17 20-17s18 6 20 17" fill={renk.anaKoyu} />
        </Svg>
      )}
    </View>
  );
}

export const PremiumRozet = ({ goster }: { goster?: boolean }) =>
  goster ? <Text accessibilityLabel="Premium üye" style={{ fontSize: 13 }}> 👑</Text> : null;

type ButonTuru = 'ana' | 'canli' | 'cerceve' | 'beyaz' | 'saydam' | 'tehlike' | 'metin' | 'metinTehlike';
const butonYazisi: Record<ButonTuru, string> = {
  ana: '#fff', canli: '#fff', cerceve: renk.anaKoyu, beyaz: renk.anaKoyu, saydam: '#fff', tehlike: '#fff', metin: renk.soluk, metinTehlike: '#dc2626',
};

export function Buton({ yazi, onPress, tur = 'ana', kucuk, bekliyor, pasif, ikon, style }: {
  yazi: string; onPress: () => void; tur?: ButonTuru; kucuk?: boolean; bekliyor?: boolean; pasif?: boolean; ikon?: IkonAdi; style?: StyleProp<ViewStyle>;
}) {
  const kapali = pasif || bekliyor;
  const arka = tur === 'ana' ? gecis.ana : tur === 'canli' ? gecis.canli : null;
  return (
    <Pressable accessibilityRole="button" accessibilityLabel={yazi} accessibilityState={{ disabled: !!kapali, busy: !!bekliyor }}
      disabled={kapali} onPress={onPress} hitSlop={kucuk ? 6 : 0}
      style={({ pressed }) => [s.buton, kucuk && s.butonKucuk, s[`b_${tur}`], (kapali || pressed) && { opacity: kapali ? 0.55 : 0.85 }, style]}>
      {arka && <LinearGradient colors={arka} start={{ x: 0, y: 0 }} end={{ x: 1, y: 1 }} style={StyleSheet.absoluteFill} />}
      {bekliyor ? <ActivityIndicator size="small" color={butonYazisi[tur]} /> : ikon && <Feather name={ikon} size={kucuk ? 15 : 18} color={butonYazisi[tur]} />}
      <Yazi kalinlik="kalin" boyut={kucuk ? 13 : 15} renkli={butonYazisi[tur]} style={{ textAlign: 'center', flexShrink: 1 }}>{yazi}</Yazi>
    </Pressable>
  );
}

export const Kart = ({ children, style }: { children: ReactNode; style?: StyleProp<ViewStyle> }) => <View style={[s.kart, style]}>{children}</View>;

/** Sayfa başındaki yeşil geçişli kutu */
export function Banner({ baslik, alt, children, ust }: { baslik: string; alt?: string | null; ust?: ReactNode; children?: ReactNode }) {
  return (
    <LinearGradient colors={gecis.hikaye} start={{ x: 0, y: 0 }} end={{ x: 1, y: 1 }} style={s.banner}>
      {ust}
      <Yazi kalinlik="cokKalin" boyut={24} renkli="#fff" accessibilityRole="header">{baslik}</Yazi>
      {alt ? <Yazi boyut={14} renkli="rgba(255,255,255,0.92)">{alt}</Yazi> : null}
      {children}
    </LinearGradient>
  );
}

export const Etiket = ({ yazi, zemin = '#f1f5f9', renkli = renk.metin }: { yazi: string; zemin?: string; renkli?: string }) => (
  <View style={[s.etiket, { backgroundColor: zemin }]}><Yazi kalinlik="orta" boyut={12} renkli={renkli}>{yazi}</Yazi></View>
);

export function Girdi({ etiket, hata, style, cokSatir, ...p }: TextInputProps & { etiket?: string; hata?: boolean; cokSatir?: number; style?: StyleProp<TextStyle> }) {
  const [odak, setOdak] = useState(false);
  return (
    <View style={{ gap: 6 }}>
      {etiket && <Yazi kalinlik="orta" boyut={13} renkli="#374151">{etiket}</Yazi>}
      <TextInput accessibilityLabel={etiket ?? p.placeholder} placeholderTextColor={renk.acikMetin} multiline={!!cokSatir} {...p}
        onFocus={(e) => { setOdak(true); p.onFocus?.(e); }} onBlur={(e) => { setOdak(false); p.onBlur?.(e); }}
        style={[s.girdi, odak && { borderColor: renk.ana }, hata && { borderColor: renk.kirmizi }, !!cokSatir && { minHeight: cokSatir * 24 + 24, textAlignVertical: 'top' }, style]} />
    </View>
  );
}

/** Birkaç seçenekten biri (sitedeki <select> ve tür düğmeleri) */
export function Secenekler<T extends string>({ etiket, secenekler, secili, degis }: {
  etiket: string; secenekler: { deger: T; yazi: string }[]; secili: T; degis: (d: T) => void;
}) {
  return (
    <View style={{ gap: 6 }} accessibilityRole="radiogroup" accessibilityLabel={etiket}>
      <Yazi kalinlik="orta" boyut={13} renkli="#374151">{etiket}</Yazi>
      <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 8 }}>
        {secenekler.map((o) => {
          const aktif = o.deger === secili;
          return (
            <Pressable key={o.deger} accessibilityRole="radio" accessibilityState={{ checked: aktif }} onPress={() => degis(o.deger)}
              style={[s.secenek, aktif && { borderColor: renk.ana, backgroundColor: renk.anaAcik }]}>
              <Yazi kalinlik="orta" boyut={13} renkli={aktif ? renk.anaKoyu : renk.metin}>{o.yazi}</Yazi>
            </Pressable>
          );
        })}
      </View>
    </View>
  );
}

export function OnayKutusu({ secili, degis, children }: { secili: boolean; degis: (s: boolean) => void; children: ReactNode }) {
  return (
    <Pressable accessibilityRole="checkbox" accessibilityState={{ checked: secili }} onPress={() => degis(!secili)} hitSlop={8} style={{ flexDirection: 'row', gap: 10, alignItems: 'center' }}>
      <Feather name={secili ? 'check-square' : 'square'} size={22} color={secili ? renk.anaKoyu : renk.soluk} />
      <View style={{ flex: 1 }}>{children}</View>
    </Pressable>
  );
}

export const FormHatasi = ({ mesaj }: { mesaj: string }) =>
  mesaj ? <View style={s.hata} accessibilityRole="alert"><Yazi boyut={13} renkli="#dc2626">{mesaj}</Yazi></View> : null;

export const BilgiKutusu = ({ mesaj }: { mesaj: string }) =>
  mesaj ? <View style={{ backgroundColor: '#f0fdf4', borderRadius: 10, padding: 14 }} accessibilityLiveRegion="polite"><Yazi renkli="#15803d" style={{ lineHeight: 20 }}>{mesaj}</Yazi></View> : null;

export function BosDurum({ ikon, baslik, alt, buton, onPress }: { ikon: string; baslik: string; alt?: string; buton?: string; onPress?: () => void }) {
  return (
    <Kart style={{ alignItems: 'center', gap: 8, padding: 28 }}>
      <Text style={{ fontSize: 40 }}>{ikon}</Text>
      <Yazi kalinlik="kalin" boyut={16} style={{ textAlign: 'center' }}>{baslik}</Yazi>
      {alt && <Yazi renkli={renk.soluk} style={{ textAlign: 'center' }}>{alt}</Yazi>}
      {buton && onPress && <Buton yazi={buton} onPress={onPress} style={{ marginTop: 8 }} />}
    </Kart>
  );
}

/** Veri gelmeden önce: dönen simge ya da hata + tekrar dene */
export function Yukleniyor({ hata, tekrar }: { hata: string | null; tekrar: () => void }) {
  if (hata) return <View style={{ padding: 16 }}><BosDurum ikon="📡" baslik={hata} buton="Tekrar dene" onPress={tekrar} /></View>;
  return <View style={{ padding: 48 }}><ActivityIndicator size="large" color={renk.ana} accessibilityLabel="Yükleniyor" /></View>;
}

export const Bilgi = ({ etiket, deger }: { etiket: string; deger: string }) => (
  <View style={{ flexGrow: 1, flexBasis: '45%', backgroundColor: renk.zemin, borderRadius: 10, padding: 10 }}>
    <Yazi boyut={12} renkli={renk.soluk}>{etiket}</Yazi>
    <Yazi kalinlik="kalin" boyut={15}>{deger}</Yazi>
  </View>
);

export const profileGit = (kullaniciId: number | null | undefined) => {
  if (kullaniciId) router.push({ pathname: '/users/[id]', params: { id: String(kullaniciId) } });
};

const s = StyleSheet.create({
  buton: { minHeight: 48, borderRadius: 999, paddingHorizontal: 20, paddingVertical: 10, flexDirection: 'row', gap: 8, alignItems: 'center', justifyContent: 'center', overflow: 'hidden' },
  butonKucuk: { minHeight: 38, paddingHorizontal: 14, paddingVertical: 7 },
  b_ana: {}, b_canli: {}, b_metin: { backgroundColor: 'transparent' }, b_metinTehlike: { backgroundColor: 'transparent' },
  b_cerceve: { borderWidth: 1.5, borderColor: renk.ana, backgroundColor: '#fff' },
  b_beyaz: { backgroundColor: '#fff' },
  b_saydam: { backgroundColor: 'rgba(255,255,255,0.18)', borderWidth: 1.5, borderColor: 'rgba(255,255,255,0.5)' },
  b_tehlike: { backgroundColor: '#dc2626' },
  kart: { backgroundColor: renk.kart, borderRadius: 20, borderWidth: 1, borderColor: renk.cizgi, padding: 16, ...golge },
  banner: { borderRadius: 20, padding: 20, gap: 6 },
  etiket: { paddingHorizontal: 10, paddingVertical: 4, borderRadius: 999, alignSelf: 'flex-start' },
  girdi: { borderWidth: 2, borderColor: renk.cizgi, borderRadius: 12, paddingHorizontal: 14, paddingVertical: 12, fontSize: 15, fontFamily: yaziTipi.normal, color: renk.metin, backgroundColor: '#fff' },
  secenek: { borderWidth: 2, borderColor: renk.cizgi, borderRadius: 12, paddingHorizontal: 12, paddingVertical: 10, backgroundColor: '#fff' },
  hata: { backgroundColor: '#fef2f2', borderWidth: 1, borderColor: '#fecaca', borderRadius: 10, padding: 12 },
});
