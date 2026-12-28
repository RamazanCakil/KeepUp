import { ScrollView, StyleSheet, View } from 'react-native';
import type { Acil, Guvenlik } from '@/api/tipler';
import { Buton, Yazi } from '@/bilesenler/temel';
import { haversineKm, type Nokta } from '@/ortak/harita';
import { yuzOnIkiyiAra } from './AcilPenceresi';
import { acilKonumu, koordinatMetni, mesafeMetni, yasMetni } from './metinler';

/** Canlı takip ekranının üstünde duran acil durum ve gruptan uzaklaşma uyarıları */
export function GuvenlikBandi({ guvenlik, konumum, goster, gordum, uyarimiKapat }: {
  guvenlik: Guvenlik; konumum: Nokta | null; goster: (k: Nokta) => void; gordum: (a: Acil) => void; uyarimiKapat: () => void;
}) {
  if (!guvenlik.acilDurumlar.length && !guvenlik.uzaklasanlar.length) return null;
  return (
    <ScrollView style={{ flexGrow: 0, maxHeight: '40%' }} accessibilityLiveRegion="assertive">
      {guvenlik.acilDurumlar.map((a) => {
        const konum = acilKonumu(a);
        const gorenler = a.gorenler.length ? `Gördü: ${a.gorenler.join(', ')}.` : 'Henüz kimse "Gördüm" demedi.';
        if (a.benMi) return (
          <View key={a.id} style={s.acil}>
            <Baslik>🆘 Acil durum uyarın açık</Baslik>
            <Satir>{gorenler} {konum ? `Gruba gösterilen konumun ${yasMetni(a.konumYasiSn ?? 0)} yenilendi.` : 'Konumun alınamadı.'} KeepUp yardım çağırmaz.</Satir>
            <View style={s.dugmeler}><Buton kucuk tur="beyaz" yazi="📞 112" onPress={yuzOnIkiyiAra} /><Buton kucuk tur="beyaz" yazi="İyiyim, Uyarıyı Kapat" onPress={uyarimiKapat} /></View>
          </View>
        );
        return (
          <View key={a.id} style={s.acil}>
            <Baslik>{`🆘 ${a.adSoyad} acil durum uyarısı verdi`}</Baslik>
            <Satir>{yasMetni(a.yasSn)}. {konum ? <>Konumu: <Yazi kalinlik="kalin" boyut={13} renkli="#fff" selectable>{koordinatMetni(konum)}</Yazi> ({yasMetni(a.konumYasiSn ?? 0)}{konumum ? `, sana ${mesafeMetni(haversineKm(konumum, konum) * 1000)}` : ''})</> : 'Konumu alınamadı.'}</Satir>
            <Satir>Ona ulaşmaya çalış. Hayati tehlike varsa 112'yi ara ve konumu söyle. {gorenler}</Satir>
            <View style={s.dugmeler}>
              {konum && <Buton kucuk tur="beyaz" yazi="Haritada Göster" onPress={() => goster(konum)} />}
              <Buton kucuk tur="beyaz" yazi="📞 112" onPress={yuzOnIkiyiAra} />
              {!a.gordumMu && <Buton kucuk tur="beyaz" yazi="Gördüm" onPress={() => gordum(a)} />}
            </View>
          </View>
        );
      })}
      {guvenlik.uzaklasanlar.map((u) => (
        <View key={u.kullaniciId} style={s.uzak}>
          <Yazi kalinlik="kalin" renkli="#451a03">{u.benMi ? `⚠️ Gruptan ${mesafeMetni(u.mesafeM)} uzaklaştın` : `⚠️ ${u.adSoyad} gruptan ${mesafeMetni(u.mesafeM)} uzakta`}</Yazi>
          {u.benMi && <Yazi boyut={13} renkli="#451a03">Gruptakiler de bunu görüyor.</Yazi>}
        </View>
      ))}
    </ScrollView>
  );
}

const Baslik = ({ children }: { children: string }) => <Yazi kalinlik="cokKalin" boyut={15} renkli="#fff">{children}</Yazi>;
const Satir = ({ children }: { children: React.ReactNode }) => <Yazi boyut={13} renkli="#fff" style={{ lineHeight: 19 }}>{children}</Yazi>;

const s = StyleSheet.create({
  acil: { backgroundColor: '#b91c1c', paddingHorizontal: 14, paddingVertical: 10, gap: 4, borderTopWidth: 1, borderTopColor: 'rgba(255,255,255,0.25)' },
  uzak: { backgroundColor: '#fde68a', paddingHorizontal: 14, paddingVertical: 10, borderTopWidth: 1, borderTopColor: 'rgba(0,0,0,0.1)' },
  dugmeler: { flexDirection: 'row', flexWrap: 'wrap', gap: 8, marginTop: 6 },
});
