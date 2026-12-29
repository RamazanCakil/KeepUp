import { Feather } from '@expo/vector-icons';
import { Image } from 'expo-image';
import { useState } from 'react';
import { FlatList, Modal, Pressable, StyleSheet, useWindowDimensions, View, type NativeScrollEvent, type NativeSyntheticEvent } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { tamAdres } from '@/api/adres';
import { gorunenSira } from '@/ortak/fotografSirasi';
import { renk } from '@/tema';
import { Yazi } from './temel';

type Kaydirma = NativeSyntheticEvent<NativeScrollEvent>;

/** Akıştaki fotoğraflar: yana kayar, dokununca tam ekran açılır. */
export function FotoSeridi({ fotograflar, baslik }: { fotograflar: string[]; baslik: string }) {
  const [en, setEn] = useState(0);
  const [sira, setSira] = useState(0);
  const [acik, setAcik] = useState<number | null>(null);
  return (
    <View style={{ width: '100%', aspectRatio: 4 / 3, backgroundColor: renk.cizgi }} onLayout={(e) => setEn(e.nativeEvent.layout.width)}>
      {en > 0 && (
        <FlatList
          data={fotograflar} keyExtractor={(_, i) => String(i)} horizontal pagingEnabled showsHorizontalScrollIndicator={false}
          scrollEnabled={fotograflar.length > 1} initialNumToRender={1} windowSize={3} getItemLayout={(_, i) => ({ length: en, offset: en * i, index: i })}
          onScroll={(e: Kaydirma) => setSira(gorunenSira(e.nativeEvent.contentOffset.x, en, fotograflar.length))} scrollEventThrottle={32}
          renderItem={({ item, index }) => (
            <Pressable onPress={() => setAcik(index)} accessibilityRole="imagebutton" accessibilityLabel={`${baslik}, fotoğraf ${index + 1} / ${fotograflar.length}, büyüt`}>
              <Image source={{ uri: tamAdres(item) }} style={{ width: en, height: (en * 3) / 4 }} contentFit="cover" transition={150} />
            </Pressable>
          )}
        />
      )}
      {fotograflar.length > 1 && <View style={s.sayac} pointerEvents="none"><Yazi kalinlik="orta" boyut={12} renkli="#fff">{sira + 1} / {fotograflar.length}</Yazi></View>}
      {acik != null && <FotoGoruntuleyici fotograflar={fotograflar} ilk={acik} kapat={() => setAcik(null)} />}
    </View>
  );
}

/** Tam ekran fotoğraf; yana kaydırınca diğerleri gelir. */
export function FotoGoruntuleyici({ fotograflar, ilk, kapat }: { fotograflar: string[]; ilk: number; kapat: () => void }) {
  const { width, height } = useWindowDimensions();
  const kenar = useSafeAreaInsets();
  const [sira, setSira] = useState(ilk);
  return (
    <Modal visible animationType="fade" onRequestClose={kapat} supportedOrientations={['portrait', 'landscape']}>
      <View style={{ flex: 1, backgroundColor: '#000' }}>
        <FlatList
          key={width} // ekran dönünce aynı fotoğrafta kalsın
          data={fotograflar} keyExtractor={(_, i) => String(i)} horizontal pagingEnabled showsHorizontalScrollIndicator={false}
          initialScrollIndex={sira} initialNumToRender={1} windowSize={3} getItemLayout={(_, i) => ({ length: width, offset: width * i, index: i })}
          onScroll={(e: Kaydirma) => setSira(gorunenSira(e.nativeEvent.contentOffset.x, width, fotograflar.length))} scrollEventThrottle={32}
          renderItem={({ item, index }) => <Image source={{ uri: tamAdres(item) }} style={{ width, height }} contentFit="contain" accessibilityLabel={`Fotoğraf ${index + 1}`} />}
        />
        {fotograflar.length > 1 && <View style={[s.ustSayac, { top: kenar.top + 18 }]} pointerEvents="none"><Yazi kalinlik="kalin" renkli="#fff">{sira + 1} / {fotograflar.length}</Yazi></View>}
        <Pressable onPress={kapat} hitSlop={10} style={[s.kapat, { top: kenar.top + 10 }]} accessibilityRole="button" accessibilityLabel="Kapat"><Feather name="x" size={24} color="#fff" /></Pressable>
      </View>
    </Modal>
  );
}

const s = StyleSheet.create({
  sayac: { position: 'absolute', right: 12, bottom: 12, backgroundColor: 'rgba(15,23,42,0.75)', borderRadius: 999, paddingHorizontal: 10, paddingVertical: 5 },
  ustSayac: { position: 'absolute', alignSelf: 'center', backgroundColor: 'rgba(15,23,42,0.6)', borderRadius: 999, paddingHorizontal: 12, paddingVertical: 4 },
  kapat: { position: 'absolute', right: 12, width: 44, height: 44, borderRadius: 22, backgroundColor: 'rgba(15,23,42,0.6)', alignItems: 'center', justifyContent: 'center' },
});
