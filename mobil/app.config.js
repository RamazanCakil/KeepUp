// Uygulama ayarları. Sitenin adresi .env dosyasındaki EXPO_PUBLIC_SITE_URL ile verilir (bkz. BENIOKU.md).
const siteUrl = process.env.EXPO_PUBLIC_SITE_URL || '';

if (process.env.EAS_BUILD_PROFILE === 'production' && !siteUrl.startsWith('https://')) {
  throw new Error('Mağaza derlemesi için EXPO_PUBLIC_SITE_URL https:// ile başlayan canlı site adresi olmalı.');
}

module.exports = {
  expo: {
    name: 'KeepUp',
    slug: 'keepup',
    version: '1.0.0',
    orientation: 'portrait',
    icon: './assets/images/icon.png',
    scheme: 'keepup',
    userInterfaceStyle: 'light',
    ios: {
      bundleIdentifier: 'com.ramazan.keepup',
      supportsTablet: true,
      infoPlist: { ITSAppUsesNonExemptEncryption: false },
    },
    android: {
      package: 'com.ramazan.keepup',
      // Telefon bildirimleri için Firebase dosyası (bkz. BENIOKU.md); yoksa uygulama bildirimsiz derlenir
      ...(process.env.GOOGLE_SERVICES_JSON && { googleServicesFile: process.env.GOOGLE_SERVICES_JSON }),
      adaptiveIcon: {
        backgroundColor: '#059669',
        foregroundImage: './assets/images/android-icon-foreground.png',
        monochromeImage: './assets/images/android-icon-monochrome.png',
      },
    },
    web: { output: 'single', favicon: './assets/images/favicon.png' },
    plugins: [
      ['expo-router', { root: './src/app' }],
      ['expo-splash-screen', { backgroundColor: '#0f4c2a', image: './assets/images/splash-icon.png', imageWidth: 140 }],
      '@react-native-community/datetimepicker',
      'expo-secure-store',
      'expo-font',
      'expo-image',
      'expo-sharing',
      'expo-web-browser',
      ['expo-notifications', { icon: './assets/images/android-icon-monochrome.png', color: '#059669', defaultChannel: 'etkinlik' }],
      [
        'expo-image-picker',
        {
          photosPermission: 'Aktivite ve profil fotoğrafı seçebilmen için galerine erişim gerekiyor.',
          cameraPermission: false,
          microphonePermission: false,
        },
      ],
      [
        'expo-location',
        {
          locationWhenInUsePermission:
            'Aktivite sırasında mesafeni ve hızını hesaplamak, konumunu gruptakilere göstermek, sana en yakın rotaları bulmak ve rota çizerken haritayı bulunduğun yere getirmek için kullanılır.',
          locationAlwaysAndWhenInUsePermission: false,
          locationAlwaysPermission: false,
          motionUsagePermission: false,
          locationFullAccuracyPermission: 'Mesafe ve hızının doğru hesaplanması için kesin konum gerekiyor.',
          isIosBackgroundLocationEnabled: true, // telefon kilitliyken de takip sürsün
          isAndroidForegroundServiceEnabled: true, // "takip sürüyor" bildirimiyle çalışır
        },
      ],
    ],
  },
};
