import '@/konum/konumIzleme'; // arka plan konum görevi uygulama açılırken tanımlanmalı
import { PlusJakartaSans_400Regular, PlusJakartaSans_600SemiBold, PlusJakartaSans_700Bold, PlusJakartaSans_800ExtraBold, useFonts } from '@expo-google-fonts/plus-jakarta-sans';
import { Stack } from 'expo-router';
import * as SplashScreen from 'expo-splash-screen';
import { StatusBar } from 'expo-status-bar';
import { useEffect } from 'react';
import { KeyboardProvider } from 'react-native-keyboard-controller';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { BildirimSaglayici } from '@/bilesenler/Bildirim';
import { useTelefonBildirimi } from '@/bildirim/telefonBildirimi';
import { AcilSeridi } from '@/guvenlik/AcilSeridi';
import { OturumSaglayici, useOturum } from '@/oturum/Oturum';
import { renk, yaziTipi } from '@/tema';

SplashScreen.preventAutoHideAsync();

// Bildirim ya da bağlantıyla iç ekrana girilse bile altta sekmeler dursun
export const unstable_settings = { initialRouteName: '(sekmeler)' };

export default function KokDuzen() {
  return (
    <SafeAreaProvider>
      <KeyboardProvider>
        <OturumSaglayici>
          <BildirimSaglayici><Ekranlar /></BildirimSaglayici>
        </OturumSaglayici>
      </KeyboardProvider>
    </SafeAreaProvider>
  );
}

function Ekranlar() {
  const { hazir, ben } = useOturum();
  const [yazilar, yaziHatasi] = useFonts({ PlusJakartaSans_400Regular, PlusJakartaSans_600SemiBold, PlusJakartaSans_700Bold, PlusJakartaSans_800ExtraBold });
  const acilabilir = hazir && (yazilar || !!yaziHatasi);
  useEffect(() => { if (acilabilir) SplashScreen.hideAsync(); }, [acilabilir]);
  useTelefonBildirimi(acilabilir && !!ben);
  if (!acilabilir) return null;

  return (
    <>
      <StatusBar style="dark" />
      <Stack screenOptions={{ headerBackButtonDisplayMode: 'minimal', headerTintColor: renk.anaKoyu, headerTitleStyle: { fontFamily: yaziTipi.kalin, color: renk.metin }, contentStyle: { backgroundColor: renk.zemin } }}>
        <Stack.Screen name="(sekmeler)" options={{ headerShown: false }} />
        <Stack.Screen name="posts/[id]" options={{ title: 'Gönderi' }} />
        <Stack.Screen name="events/[id]" options={{ title: 'Rota Detayı' }} />
        <Stack.Screen name="users/[id]" options={{ title: 'Profil' }} />
        <Stack.Screen name="premium" options={{ title: 'Premium' }} />

        <Stack.Protected guard={!ben}>
          <Stack.Screen name="giris" options={{ headerShown: false, presentation: 'modal' }} />
          <Stack.Screen name="kayit" options={{ headerShown: false, presentation: 'modal' }} />
          <Stack.Screen name="sifremi-unuttum" options={{ headerShown: false, presentation: 'modal' }} />
        </Stack.Protected>

        <Stack.Protected guard={!!ben}>
          <Stack.Screen name="kisi-ara" options={{ title: 'Kişi Ara' }} />
          <Stack.Screen name="takip/[liste]" options={{ title: 'Takip' }} />
          <Stack.Screen name="bildirimler" options={{ title: 'Bildirimler' }} />
          <Stack.Screen name="events/[id]/edit" options={{ title: 'Etkinliği Düzenle' }} />
          <Stack.Screen name="events/[id]/emergencies" options={{ title: 'Acil Durum' }} />
          <Stack.Screen name="chat/[id]" options={{ title: 'Grup Sohbeti' }} />
          <Stack.Screen name="live/[id]" options={{ headerShown: false }} />
          <Stack.Screen name="routes/create" options={{ title: 'Rota Oluştur' }} />
          <Stack.Screen name="routes/[id]/share" options={{ title: 'Rotayı Paylaş' }} />
          <Stack.Screen name="activities/[id]/share" options={{ title: 'Aktiviteni Paylaş' }} />
          <Stack.Screen name="profil-duzenle" options={{ title: 'Profili Düzenle' }} />
          <Stack.Screen name="acil-numaralar" options={{ title: 'Acil Durum Numaralarım' }} />
          <Stack.Screen name="premium-al" options={{ title: 'Premium Satın Al' }} />
          <Stack.Screen name="sikayet" options={{ title: '', presentation: 'modal' }} />
          <Stack.Screen name="engellenenler" options={{ title: 'Engellediğim Kişiler' }} />
          <Stack.Screen name="hesap-sil" options={{ title: 'Hesabımı Sil' }} />
        </Stack.Protected>
      </Stack>
      {ben && <AcilSeridi />}
    </>
  );
}
