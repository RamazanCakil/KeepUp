import { LinearGradient } from 'expo-linear-gradient';
import { router } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import type { ReactNode } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { KeyboardAwareScrollView } from 'react-native-keyboard-controller';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { gecis, golge, renk } from '@/tema';
import { Yazi } from './temel';

/** Giriş, kayıt ve şifre ekranlarının ortak çerçevesi */
export function GirisDuzeni({ baslik, alt, sekme, children }: { baslik: string; alt: string; sekme?: 'giris' | 'kayit'; children: ReactNode }) {
  const kenar = useSafeAreaInsets();
  return (
    <LinearGradient colors={gecis.giris} start={{ x: 0, y: 0 }} end={{ x: 1, y: 1 }} style={{ flex: 1 }}>
      <StatusBar style="light" />
      <KeyboardAwareScrollView bottomOffset={24} keyboardShouldPersistTaps="handled" contentContainerStyle={{ flexGrow: 1, justifyContent: 'center', padding: 20, paddingTop: kenar.top + 20, paddingBottom: kenar.bottom + 20 }}>
        <View style={s.kutu}>
          <View style={{ alignItems: 'center' }}>
            <Yazi boyut={44}>⛰️</Yazi>
            <Yazi kalinlik="cokKalin" boyut={26} renkli="#0f4c2a" accessibilityRole="header">{baslik}</Yazi>
            <Yazi renkli={renk.soluk}>{alt}</Yazi>
          </View>
          {sekme && (
            <View style={s.sekmeler}>
              {([['giris', 'Giriş Yap'], ['kayit', 'Kayıt Ol']] as const).map(([ad, yazi]) => (
                <Pressable key={ad} accessibilityRole="tab" accessibilityState={{ selected: ad === sekme }} style={[s.sekme, ad === sekme && s.aktif]} onPress={() => { if (ad !== sekme) router.replace(`/${ad}`); }}>
                  <Yazi kalinlik="orta" renkli={ad === sekme ? '#0f4c2a' : renk.soluk}>{yazi}</Yazi>
                </Pressable>
              ))}
            </View>
          )}
          {children}
          <Yazi accessibilityRole="link" onPress={() => (router.canGoBack() ? router.back() : router.replace('/'))} boyut={13} renkli={renk.soluk} style={{ textAlign: 'center', padding: 8 }}>
            {sekme ? '← Giriş yapmadan akışa göz at' : '← Giriş sayfasına dön'}
          </Yazi>
        </View>
      </KeyboardAwareScrollView>
    </LinearGradient>
  );
}
const s = StyleSheet.create({
  kutu: { backgroundColor: '#fff', borderRadius: 24, padding: 24, gap: 18, width: '100%', maxWidth: 460, alignSelf: 'center' },
  sekmeler: { flexDirection: 'row', backgroundColor: '#f1f5f9', borderRadius: 12, padding: 4 },
  sekme: { flex: 1, alignItems: 'center', paddingVertical: 11, borderRadius: 10 },
  aktif: { backgroundColor: '#fff', ...golge },
});
