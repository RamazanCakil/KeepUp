import { Feather } from '@expo/vector-icons';
import { useState } from 'react';
import { Pressable, ScrollView, StyleSheet, View } from 'react-native';
import type { Acil, Guvenlik } from '@/api/tipler';
import { Buton, Yazi } from '@/bilesenler/temel';
import { haversineKm, type Nokta } from '@/ortak/harita';
import { yuzOnIkiyiAra } from './AcilPenceresi';
import { acilKonumu, ilkNokta, koordinatMetni, mesafeMetni, yasMetni } from './metinler';

/**
 * Canlı takip ekranının üstünde duran acil durum ve gruptan uzaklaşma uyarıları. Haritaya yer kalsın diye kısa durur,
 * ayrıntısı dokununca açılır. "Kaldır" açık uyarıyı yalnızca bu üyenin ekranından alır; biten uyarı çarpıyla kaldırılır.
 */
export function GuvenlikBandi({ guvenlik, kapananlar, konumum, goster, gordum, gizle, mesaj, uyarimiKapat, kaldir }: {
  guvenlik: Guvenlik; kapananlar: Acil[]; konumum: Nokta | null; goster: (k: Nokta) => void; gordum: (a: Acil) => void; gizle: (a: Acil) => void; mesaj: () => void; uyarimiKapat: () => void; kaldir: (acilId: number) => void;
}) {
  const [acikId, setAcikId] = useState<number | null>(null);
  if (!guvenlik.acilDurumlar.length && !guvenlik.uzaklasanlar.length && !kapananlar.length) return null;
  return (
    <ScrollView style={{ flexGrow: 0, maxHeight: '30%' }} accessibilityLiveRegion="assertive">
      {guvenlik.acilDurumlar.map((a) => {
        const konum = acilKonumu(a);
        const acik = acikId === a.id;
        const gorenler = a.gorenler.length ? `Gördü: ${a.gorenler.join(', ')}` : 'Henüz kimse "Gördüm" demedi';
        const uzaklik = konumum && konum ? ` • sana ${mesafeMetni(haversineKm(konumum, konum) * 1000)}` : '';
        return (
          <View key={a.id} style={s.acil}>
            <Pressable onPress={() => setAcikId(acik ? null : a.id)} accessibilityRole="button" accessibilityState={{ expanded: acik }} style={s.baslik}>
              <View style={{ flex: 1 }}>
                <Yazi kalinlik="cokKalin" boyut={15} renkli="#fff" numberOfLines={1}>{a.benMi ? '🆘 Acil durum uyarın açık' : `🆘 ${a.adSoyad}: acil durum`}</Yazi>
                <Yazi boyut={12} renkli="#fff" numberOfLines={1}>{a.benMi ? gorenler : `${yasMetni(a.yasSn)}${konum ? uzaklik : ' • konumu alınamadı'}`}</Yazi>
              </View>
              <Feather name={acik ? 'chevron-up' : 'chevron-down'} size={22} color="#fff" />
            </Pressable>
            {acik && (a.benMi
              ? <Satir>{konum ? `Gruba gösterilen konumun ${yasMetni(a.konumYasiSn ?? 0)} yenilendi.` : 'Konumun alınamadı.'} KeepUp yardım çağırmaz, hayati tehlike varsa 112'yi ara.</Satir>
              : <Satir>{konum && <>Konumu: <Yazi kalinlik="kalin" boyut={13} renkli="#fff" selectable>{koordinatMetni(konum)}</Yazi> ({yasMetni(a.konumYasiSn ?? 0)}). </>}Ona ulaşmaya çalış. Hayati tehlike varsa 112'yi ara ve konumu söyle. {gorenler}.</Satir>)}
            <View style={s.dugmeler}>
              <Buton kucuk tur="beyaz" yazi="📞 112" onPress={yuzOnIkiyiAra} />
              {!a.benMi && konum && <Buton kucuk tur="beyaz" yazi="Haritada" onPress={() => goster(konum)} />}
              {!a.benMi && !a.gordumMu && <Buton kucuk tur="beyaz" yazi="Gördüm" onPress={() => gordum(a)} />}
              {!a.benMi && (a.gordumMu || acik) && <Buton kucuk tur="beyaz" yazi="Kaldır" onPress={() => gizle(a)} />}
              {a.benMi && <Buton kucuk tur="beyaz" yazi="💬 Yakınına Mesaj" onPress={mesaj} />}
              {a.benMi && <Buton kucuk tur="beyaz" yazi="İyiyim, Uyarıyı Kapat" onPress={uyarimiKapat} />}
            </View>
          </View>
        );
      })}
      {kapananlar.map((k) => (
        <View key={k.id} style={s.kapanan}>
          <View style={{ flex: 1 }}>
            <Yazi kalinlik="kalin" boyut={14} renkli="#fff">{`✅ ${k.adSoyad}: acil durum uyarısı kapandı`}</Yazi>
            {ilkNokta(k) && <Yazi boyut={12} renkli="#cbd5e1">İlk uyarı noktası haritada duruyor.</Yazi>}
          </View>
          <Pressable onPress={() => kaldir(k.id)} accessibilityRole="button" accessibilityLabel="Bildirimi ve haritadaki noktayı kaldır" hitSlop={6} style={s.carpi}><Feather name="x" size={20} color="#fff" /></Pressable>
        </View>
      ))}
      {guvenlik.uzaklasanlar.map((u) => (
        <View key={u.kullaniciId} style={s.uzak}>
          <Yazi kalinlik="kalin" renkli="#451a03">{u.benMi ? `⚠️ Gruptan ${mesafeMetni(u.mesafeM)} uzaklaştın` : `⚠️ ${u.adSoyad} gruptan ${mesafeMetni(u.mesafeM)} uzakta`}</Yazi>
          {u.benMi && <Yazi boyut={13} renkli="#451a03">Gruptakiler de bunu görüyor.</Yazi>}
        </View>
      ))}
    </ScrollView>
  );
}

const Satir = ({ children }: { children: React.ReactNode }) => <Yazi boyut={13} renkli="#fff" style={{ lineHeight: 19 }}>{children}</Yazi>;

const s = StyleSheet.create({
  acil: { backgroundColor: '#b91c1c', paddingHorizontal: 12, paddingVertical: 7, gap: 4, borderTopWidth: 1, borderTopColor: 'rgba(255,255,255,0.25)' },
  baslik: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  kapanan: { flexDirection: 'row', alignItems: 'center', gap: 10, backgroundColor: '#334155', paddingHorizontal: 12, paddingVertical: 7, borderTopWidth: 1, borderTopColor: 'rgba(255,255,255,0.2)' },
  carpi: { width: 40, height: 40, borderRadius: 20, backgroundColor: 'rgba(255,255,255,0.15)', alignItems: 'center', justifyContent: 'center' },
  uzak: { backgroundColor: '#fde68a', paddingHorizontal: 14, paddingVertical: 8, borderTopWidth: 1, borderTopColor: 'rgba(0,0,0,0.1)' },
  dugmeler: { flexDirection: 'row', flexWrap: 'wrap', gap: 8, marginTop: 2 },
});
