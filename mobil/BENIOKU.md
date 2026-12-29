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

## Telefon bildirimleri

Zil simgesindeki bildirim listesi kurulum istemez. Uygulama kapalıyken telefona düşen bildirimler ise varsayılan olarak kapalıdır ve **Expo Go'da çalışmaz**; yukarıdaki gibi derlenmiş uygulama gerekir. Açmak için:

1. `npx eas-cli init` ile Expo projesini oluştur ve `projectId`'yi yukarıda anlatıldığı gibi `app.config.js` dosyasına ekle.
2. **Android:** [Firebase](https://console.firebase.google.com) üzerinde ücretsiz bir proje aç, `com.ramazan.keepup` adıyla Android uygulaması ekle ve `google-services.json` dosyasını indir. Dosyayı EAS'e tanıt:
   ```
   npx eas-cli env:set --name GOOGLE_SERVICES_JSON --type file --value ./google-services.json --environment production --environment preview --visibility secret
   ```
   Sonra Firebase'de *Project settings → Service accounts → Generate new private key* ile inen dosyayı `npx eas-cli credentials` komutunda *Android → Google Service Account → Push Notifications (FCM V1)* bölümüne yükle. Bu iki dosyayı kimseyle paylaşma ve git'e ekleme.
3. **iPhone:** ücretli Apple Developer üyeliği gerekir. `eas build` sırasında "Push Notifications" sorusuna evet de, anahtarı EAS kendisi oluşturur.
4. Sunucudaki `gizli.properties` dosyasına `keepup.telefon-bildirimi.acik=true` yaz. Gizlilik metnine Expo, Google ve Apple'a aktarım kendiliğinden eklenir.
5. **Yayından önce:** bu firmalar ABD'dedir. KVKK 9. madde gereği standart sözleşme imzalanıp 5 iş günü içinde KVKK'ya bildirilmelidir; sonra `keepup.telefon-bildirimi.standart-sozlesme=evet` yaz. Yayın profili bu olmadan telefon bildirimleriyle açılmaz.

Bundan sonra her üye, uygulamanın Bildirimler ekranındaki "Telefon Bildirimlerini Aç" düğmesiyle kendisi açar.

## Güvenlik uyarıları

Canlı takip sürerken telefon kilitliyse, gruptaki acil durum uyarıları ve gruptan uzaklaşma telefonun kendi bildirimiyle haber verilir. Bunun için Expo projesi, Firebase ya da Apple hesabı ayarı gerekmez, ama **Expo Go'da çalışmaz**; derlenmiş uygulama gerekir. Takibi başlatmamış olanlara, uygulama kapalıyken yalnızca yukarıdaki telefon bildirimleri açıksa haber gider.

## Siteden farkları

| Konu | Uygulamada |
| --- | --- |
| Premium | Sitedeki gibi iyzico ile satın alınır: iyzico'nun kendi ödeme sayfası uygulamanın içinde açılır. Üyelik iki yerde de geçerlidir. |
| E-posta doğrulama | Kayıttan sonra gelen bağlantı sitede açılır; sonra uygulamadan giriş yapılır. |
| Şifre yenileme | İstek uygulamadan yapılır, e-postadaki bağlantı sitede açılır. |
| Yönetici sekmeleri (Şikayetler, Veritabanı) | Yalnızca sitede. |
| Gizlilik, Kullanım Koşulları, Hakkımızda, İade | Sitedeki sayfalar uygulama içinde açılır; metin tek yerde durur. |

## Mağazaya göndermeden önce

- **Şikayetleri takip et.** Apple ve Google şikayetlere hızlı yanıt bekler. Şikayetler sitede yönetici hesabının Profil → Şikayetler sekmesine düşer; `gizli.properties` içinde satıcı e-postası ve posta ayarları doluysa e-posta da gelir. Yeni veritabanında yönetici yoktur: `UPDATE users SET role='ADMIN' WHERE username='...'` ile verilir. Yönetici sekmeleri, sitede `/iki-adim` sayfasından iki adımlı giriş kurulunca açılır. Telefon kaybolursa sunucuda `UPDATE users SET totp_secret=NULL WHERE username='...'` ile sıfırlanır.
- **Apple ve iyzico:** App Store kuralı 3.1.1, uygulama içinde açılan özelliklerin Apple'ın kendi ödeme sistemiyle satılmasını şart koşar ve Türkiye için istisna yazmaz. iyzico'lu iPhone sürümü büyük olasılıkla reddedilir. App Store derlemesinde satışı gizlemek için EAS'e `EXPO_PUBLIC_PREMIUM_SATISI=kapali` ekle ya da Apple uygulama içi satın almasını kurdur.
- **Google Play ve iyzico:** Google, Türkiye'deki geliştiricilerin 31 Aralık 2026'ya kadar kendi ödeme sistemini kullanabileceğini duyurdu. Göndermeden önce Play Console'daki kayıt ve ücret koşullarına bak.
- **Kullanım koşulları:** Kayıt ekranında kabul ettirilir, metni sitededir (`/kullanim-kosullari`). Metin mevzuata göre yazıldı, site sahibi onaylayana kadar taslaktır. Üyelik 18 yaşından büyüklere açıktır; kayıtta beyan istenir.
- **Harita:** OpenStreetMap'in ücretsiz karoları ve `routing.openstreetmap.de` az kullanıcı için uygundur. Kullanıcı artınca ücretli bir harita sağlayıcısına geçmek gerekir.

## Klasörler

- `src/app`: ekranlar. Dosya adı ekranın adresidir (`events/[id].tsx` = rota detayı).
- `src/bilesenler`: ortak parçalar (düğme, kart, harita, profil).
- `src/api`: sunucuyla konuşan kod ve veri tipleri.
- `src/bildirim`: zildeki sayı ve telefon bildirimleri.
- `src/guvenlik`: acil durum uyarısı, yakına mesaj (`expo-sms`; mesajı telefonun kendi uygulaması gönderir), yakınla konum paylaşma, gruptan uzaklaşma.
- `src/konum`: GPS izleme ve mesafe/hız/ilerleme hesapları.
- `src/oturum`: giriş bilgisi (telefonun güvenli deposunda saklanır).
- `src/ortak`: tarih, tür adları, harita hesapları.
- `*.web.tsx` dosyaları yalnızca ekranları tarayıcıda otomatik denemek içindir.

Denetim: `npm run tip-kontrol` ve `npm test`.
