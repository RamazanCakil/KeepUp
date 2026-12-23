import * as WebBrowser from 'expo-web-browser';
import { useRef, useState } from 'react';
import { WebView } from 'react-native-webview';
import { SITE } from '@/api/adres';
import { useHaritaKuyrugu, type HaritaOzellikleri } from './haritaKuyrugu';
import { haritaSayfasi } from './haritaSayfasi';

/** Yakınlaştırılıp kaydırılabilen harita. Bulunduğu kutuyu doldurur. */
export function Harita(p: HaritaOzellikleri) {
  const web = useRef<WebView<object>>(null);
  const [surum, setSurum] = useState(0);
  const mesajGeldi = useHaritaKuyrugu(p, (json) => web.current?.injectJavaScript(`window.komut(${json});true;`));
  const yenidenAc = () => setSurum((n) => n + 1);
  return (
    <WebView<object> key={surum} ref={web} source={{ html: haritaSayfasi, baseUrl: SITE }} originWhitelist={['*']} style={{ flex: 1, backgroundColor: '#e2e8f0' }}
      onMessage={(e) => mesajGeldi(e.nativeEvent.data)} nestedScrollEnabled scrollEnabled={false} overScrollMode="never" setSupportMultipleWindows={false}
      onRenderProcessGone={yenidenAc} onContentProcessDidTerminate={yenidenAc}
      onShouldStartLoadWithRequest={(istek) => {
        // Haritadaki kaynak bağlantıları uygulamanın içinde değil, tarayıcıda açılsın
        if (istek.navigationType !== 'click') return true;
        WebBrowser.openBrowserAsync(istek.url);
        return false;
      }} />
  );
}
