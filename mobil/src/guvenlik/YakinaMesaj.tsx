import * as SMS from 'expo-sms';
import { useState } from 'react';
import { Linking, Platform, Share, View } from 'react-native';
import type { AcilKisi } from '@/api/tipler';
import { Buton, FormHatasi, Yazi } from '@/bilesenler/temel';
import { renk } from '@/tema';

/** Telefonun mesaj uygulamasını alıcılar ve metin hazır açar; gönderen üyenin kendisidir. Açılamazsa false */
export async function mesajiAc(telefonlar: string[], metin: string): Promise<boolean> {
  try {
    if (!(await SMS.isAvailableAsync())) return false;
    await SMS.sendSMSAsync(telefonlar, metin);
    return true;
  } catch { return false; }
}

/** Acil durum penceresinin, uyarı gittikten sonraki hali. metin: açıldığı andaki bağlantı ve konumla kurulur */
export function YakinaMesaj({ kisiler, metin, baglantiVar }: { kisiler: AcilKisi[]; metin: () => string; baglantiVar: boolean }) {
  const [hata, setHata] = useState('');
  const yaz = async (telefonlar: string[]) => setHata((await mesajiAc(telefonlar, metin())) ? '' : 'Mesaj uygulaması açılamadı. "Başka Uygulamayla Gönder"i dene.');
  const ara = (telefon: string) => { Linking.openURL(`tel:${telefon}`).catch(() => setHata('Arama açılamadı.')); };
  const baska = () => { Share.share({ message: metin() }).catch(() => { if (Platform.OS === 'web') window.prompt('Kopyala:', metin()); }); };
  return (
    <>
      <View style={{ backgroundColor: '#fef2f2', borderRadius: 12, padding: 12 }}>
        <Yazi renkli="#991b1b" style={{ lineHeight: 21 }}><Yazi kalinlik="cokKalin" renkli="#991b1b">Mesaj kendiliğinden gitmez:</Yazi> mesaj uygulaması açılınca Gönder'e bas.</Yazi>
      </View>
      {kisiler.length
        ? <Buton tur="canli" yazi={`💬 Mesajı Aç: ${kisiler.map((k) => k.ad).join(', ')}`} onPress={() => yaz(kisiler.map((k) => k.telefon))} />
        : <Yazi>Kayıtlı acil durum numaran yok, mesajı kime yazacağını kendin seç.</Yazi>}
      {kisiler.map((k) => (
        <View key={k.telefon} style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
          <Yazi kalinlik="kalin" numberOfLines={1} style={{ flex: 1 }}>{k.ad}</Yazi>
          <Buton kucuk tur="cerceve" yazi="Mesaj" onPress={() => yaz([k.telefon])} />
          <Buton kucuk tur="cerceve" yazi="Ara" onPress={() => ara(k.telefon)} />
        </View>
      ))}
      <Buton tur={kisiler.length ? 'cerceve' : 'ana'} yazi={kisiler.length ? 'Başka Uygulamayla Gönder' : '💬 Mesajı Gönder'} onPress={baska} />
      <FormHatasi mesaj={hata} />
      <Yazi boyut={13} selectable style={{ backgroundColor: renk.zemin, borderRadius: 10, padding: 10, lineHeight: 19 }}>{metin()}</Yazi>
      {baglantiVar && <Yazi boyut={13} renkli={renk.soluk} style={{ lineHeight: 19 }}>
        Bağlantıyı açan, KeepUp üyesi olmasa da seni haritada izler. Aktiviten bitince ya da uyarını kapatınca, hangisi sonraysa, bağlantı kapanır.
      </Yazi>}
    </>
  );
}
