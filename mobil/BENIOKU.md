# KeepUp mobil uygulaması

React Native (Expo SDK 58, TypeScript) ile yazıldı. Android ve iPhone'da çalışır. Kendi veritabanı yoktur: sitenin kullandığı Spring Boot sunucusuna bağlanır. Aynı hesapla hem siteden hem uygulamadan girilir.

## Telefonunda dene

Gerekenler: [Node.js](https://nodejs.org) 22.13 veya üstü, telefonunda **Expo Go** (Google Play / App Store), telefon ile bilgisayar aynı Wi-Fi'da.

1. **Sunucuyu başlat.** IDE'de projeyi *Rebuild* edip çalıştır ya da `KeepUp` klasöründe `mvnw clean spring-boot:run`. Sunucuya mobil uygulama için yeni uçlar eklendi, eski derlemeyle bazı ekranlar açılmaz.
2. **Uygulamayı başlat.** Yeni bir terminalde:
   ```
   cd mobil
   npm install
   npm start
   ```
   `npm install` yalnızca ilk seferde gerekir.
3. **Kodu okut.** Terminaldeki QR kodu Android'de Expo Go ile, iPhone'da kamera ile okut.

Uygulama, `npm start` çalışan bilgisayarın 8080 portuna kendiliğinden bağlanır.

**"Sunucuya bağlanılamadı" yazarsa:** telefonun tarayıcısında `http://BILGISAYARIN_IP_ADRESI:8080` adresini aç. Açılmıyorsa Windows Güvenlik Duvarı'nda Java'ya ve Node.js'e özel ağ izni ver (8080 ve 8081 portları).

**Canlı takibi evde denemek:** etkinlik başlayınca çıkan "Test: Rota üzerinde simülasyon" düğmesi rotayı 10 kat hızla gezer. Sunucuda `keepup.simulasyon=false` olunca (yayın profilinde öyledir) düğme görünmez.

**Expo Go sınırı:** Expo Go'da konum yalnızca ekran açıkken alınır; canlı takip sırasında ekran kendiliğinden kapanmaz. Telefon kilitliyken takip, aşağıdaki gibi derlenen uygulamada çalışacak şekilde yazıldı.

## Kurulabilir uygulama (APK / mağaza)

Derleme Expo'nun bulut hizmeti EAS ile yapılır; Expo hesabı gerekir. iPhone derlemesi için Mac gerekmez ama ücretli Apple Developer üyeliği gerekir.

1. Site HTTPS ile yayında olmalı. Derlenen uygulama `http://` adreslere bağlanmaz.
2. Site adresini EAS'e tanıt (adres gizli değildir):
   ```
   npx eas-cli login
   npx eas-cli init
   npx eas-cli env:set --name EXPO_PUBLIC_SITE_URL --value https://SITE_ADRESIN --environment production --environment preview --visibility plaintext
   ```
   `init` sana bir `projectId` gösterir; onu `app.config.js` içinde `expo` bölümüne `extra: { eas: { projectId: '...' } }` olarak ekle.
3. Derle:
   ```
   npx eas-cli build --profile onizleme --platform android      # telefona kurulan APK
   npx eas-cli build --profile production --platform all       # mağaza paketleri
   ```

Uygulama kimliği `com.ramazan.keepup` (`app.config.js`). Mağazaya ilk yüklemeden sonra değiştirilemez, istersen önce değiştir.

## Siteden farkları

| Konu | Uygulamada |
| --- | --- |
| Premium | Sitedeki gibi iyzico ile satın alınır: iyzico'nun kendi ödeme sayfası uygulamanın içinde açılır. Üyelik iki yerde de geçerlidir. |
| Şifre yenileme | İstek uygulamadan yapılır, e-postadaki bağlantı sitede açılır. |
| Yönetici sekmeleri (Şikayetler, Veritabanı) | Yalnızca sitede. |
| Gizlilik, Hakkımızda, İade | Sitedeki sayfalar uygulama içinde açılır; metin tek yerde durur. |

## Mağazaya göndermeden önce

- **Şikayetleri takip et.** Apple ve Google şikayetlere hızlı yanıt bekler. Şikayetler sitede yönetici hesabının Profil → Şikayetler sekmesine düşer; `gizli.properties` içinde satıcı e-postası ve posta ayarları doluysa e-posta da gelir. Yeni veritabanında yönetici yoktur: `UPDATE users SET role='ADMIN' WHERE username='...'` ile verilir.
- **Apple ve iyzico:** App Store kuralı 3.1.1, uygulama içinde açılan özelliklerin Apple'ın kendi ödeme sistemiyle satılmasını şart koşar ve Türkiye için istisna yazmaz. iyzico'lu iPhone sürümü büyük olasılıkla reddedilir. App Store derlemesinde satışı gizlemek için EAS'e `EXPO_PUBLIC_PREMIUM_SATISI=kapali` ekle ya da Apple uygulama içi satın almasını kurdur.
- **Google Play ve iyzico:** Google, Türkiye'deki geliştiricilerin 31 Aralık 2026'ya kadar kendi ödeme sistemini kullanabileceğini duyurdu. Göndermeden önce Play Console'daki kayıt ve ücret koşullarına bak.
- **Kullanım koşulları:** Apple, kullanıcı içeriği olan uygulamalarda kötüye kullanıma izin verilmediğini yazan koşulların kabul edilmesini bekleyebilir; böyle bir sayfa henüz yok.
- **Harita:** OpenStreetMap'in ücretsiz karoları ve `routing.openstreetmap.de` az kullanıcı için uygundur. Kullanıcı artınca ücretli bir harita sağlayıcısına geçmek gerekir.

## Klasörler

- `src/app`: ekranlar. Dosya adı ekranın adresidir (`events/[id].tsx` = rota detayı).
- `src/bilesenler`: ortak parçalar (düğme, kart, harita, profil).
- `src/api`: sunucuyla konuşan kod ve veri tipleri.
- `src/konum`: GPS izleme ve mesafe/hız/ilerleme hesapları.
- `src/oturum`: giriş bilgisi (telefonun güvenli deposunda saklanır).
- `src/ortak`: tarih, tür adları, harita hesapları.
- `*.web.tsx` dosyaları yalnızca ekranları tarayıcıda otomatik denemek içindir.

Denetim: `npm run tip-kontrol` ve `npm test`.
