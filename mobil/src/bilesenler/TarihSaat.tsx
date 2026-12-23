import DateTimePicker, { DateTimePickerAndroid } from '@react-native-community/datetimepicker';
import { Platform, View } from 'react-native';
import { sunucuSaati, sunucuTarihi, uzunTarih } from '@/ortak/bicim';
import { Buton, Yazi } from './temel';

/** Etkinliğin günü ve saati. Android'de takvim penceresi, iPhone'da satır içi seçici açılır. */
export function TarihSaat({ deger, degis }: { deger: Date; degis: (d: Date) => void }) {
  const secim = (mode: 'date' | 'time') => {
    const enErken = mode === 'date' ? new Date(new Date().setHours(0, 0, 0, 0)) : undefined;
    if (Platform.OS === 'ios') {
      return <DateTimePicker value={deger} mode={mode} locale="tr-TR" minuteInterval={1} minimumDate={enErken} display="compact" onValueChange={(_, d) => degis(d)} style={{ alignSelf: 'flex-start' }} />;
    }
    return (
      <Buton tur="cerceve" ikon={mode === 'date' ? 'calendar' : 'clock'} yazi={mode === 'date' ? uzunTarih(sunucuTarihi(deger)) : sunucuSaati(deger)}
        onPress={() => DateTimePickerAndroid.open({ value: deger, mode, is24Hour: true, minimumDate: enErken, onValueChange: (_, d) => degis(d) })} />
    );
  };
  return (
    <View style={{ flexDirection: 'row', gap: 12 }}>
      <View style={{ flex: 3, gap: 6 }}><Yazi kalinlik="orta" boyut={13} renkli="#374151">Tarih *</Yazi>{secim('date')}</View>
      <View style={{ flex: 2, gap: 6 }}><Yazi kalinlik="orta" boyut={13} renkli="#374151">Başlangıç Saati *</Yazi>{secim('time')}</View>
    </View>
  );
}
