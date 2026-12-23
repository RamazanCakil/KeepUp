import { useRef } from 'react';
import { View } from 'react-native';
import { WebView } from 'react-native-webview';
import { odemeBittiMi } from '@/ortak/odeme';
import { renk } from '@/tema';
import { BosDurum, Yukleniyor } from './temel';

export type OdemeSayfasiOzellikleri = { adres: string; bitti: () => void; adresDegisti: (adres: string) => void };

/** iyzico'nun kendi ödeme sayfası. Kart bilgisi iyzico'ya yazılır, uygulamaya ve KeepUp sunucusuna gelmez. */
export function OdemeSayfasi({ adres, bitti, adresDegisti }: OdemeSayfasiOzellikleri) {
  const kapandi = useRef(false);
  const web = useRef<WebView<object>>(null);
  return (
    <WebView<object> ref={web} source={{ uri: adres }} style={{ flex: 1 }} startInLoadingState setSupportMultipleWindows={false}
      renderLoading={() => <View style={{ position: 'absolute', inset: 0, backgroundColor: renk.zemin }}><Yukleniyor hata={null} tekrar={() => {}} /></View>}
      renderError={() => <View style={{ position: 'absolute', inset: 0, backgroundColor: renk.zemin, padding: 16 }}><BosDurum ikon="📡" baslik="Ödeme sayfası açılamadı" alt="İnternetini kontrol edip tekrar dene." buton="Tekrar dene" onPress={() => web.current?.reload()} /></View>}
      onNavigationStateChange={(d) => {
        if (kapandi.current) return;
        // Dönüş adresine POST ile gelinir; sunucu sonucu işlesin diye sayfanın yüklenmesi beklenir
        if (odemeBittiMi(d.url)) { if (!d.loading) { kapandi.current = true; bitti(); } } else adresDegisti(d.url);
      }}
      onError={(e) => { if (!kapandi.current && odemeBittiMi(e.nativeEvent.url)) { kapandi.current = true; bitti(); } }} />
  );
}
