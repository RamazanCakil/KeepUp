# KeepUp: Her Buton Hangi Koda Gidiyor?

Bu doküman, sitedeki her link ve butonun arkasındaki yolu adım adım gösterir:

**Buton → URL + HTTP metodu → Controller sınıfı.metodu → Service sınıfı.metodu → Repository metodu → Tablo**

Kod, `/mnt/project-files/KeepUp` klasöründeki güncel hâline göre yazıldı (Aralık 2026).

---

## 0. Önce bilmen gereken 4 şey

### 0.1 İki tür controller var

| Tür | Ne döndürür | Nasıl çağrılır | Örnek |
|---|---|---|---|
| `@Controller` | HTML sayfa adı (Thymeleaf) | Linke tıklayınca tarayıcı sayfayı açar (GET) | `RotaController.rotalarSayfasi()` → `rotalar.html` |
| `@RestController` | JSON veri | Sayfadaki JavaScript `KeepUp.api(...)` ile `fetch` yapar | `GrupEtkinligiRestController.etkinligeKatil()` |

`KeepUp.api()` fonksiyonu `static/js/uygulama.js` içindedir. JSON gönderir, cevap 401 olursa giriş sayfasına yönlendirir.

### 0.2 Her istekte önce güvenlik filtresi çalışır

Hangi butona basılırsa basılsın, istek controller'a varmadan önce şu yol izlenir:

1. **`JwtKimlikDogrulamaFiltresi.doFilterInternal()`**: istekteki oturum çerezinden (veya `Authorization: Bearer`) token'ı alır (`tokenAyikla()`).
2. **`TokenService.dogrula(token)`**: token'ın imzasını ve süresini kontrol eder, içindeki kullanıcı id'sini ve şifre izini verir.
3. **`KullaniciRepository.findById(id)`** → tablo `users`: kullanıcıyı veritabanından okur. **`TokenService.oturumGecerliMi()`** ile token alındıktan sonra şifrenin değişip değişmediğine bakar; değiştiyse oturum geçersizdir. Silinmiş, askıya alınmış ya da e-postası doğrulanmamış hesap da giriş yapmış sayılmaz.
4. **`kimlikDogrula()`**: kullanıcıyı `SecurityContextHolder`'a koyar (artık "giriş yapmış" sayılır). `ROLE_ADMIN` yetkisi yalnızca iki adımlı girişle açılmış yönetici oturumuna verilir.
5. **`GuvenlikConfig`** kuralları kontrol edilir: ör. `/profile`, `/chat/**`, `/live/**` ve çoğu `/api/**` giriş ister; `/api/database/**` yalnızca ADMIN.

Sonraki adımlarda geçen **`AuthService.kullaniciGerekli()`** ve **`AuthService.mevcutKullaniciVeyaNull()`** veritabanına gitmez; sadece bu filtrenin `SecurityContext`'e koyduğu kullanıcıyı okur. `kullaniciGerekli()` kullanıcı yoksa 401 hatası atar.

### 0.3 Her HTML sayfada ortak çalışan kod

**`AktifKullaniciAdvice.mevcutKullanici()`** her `@Controller` sayfasında otomatik çalışır, `AuthService.mevcutKullaniciVeyaNull()` ile giriş yapan kullanıcıyı modele `mevcutKullanici` adıyla koyar. Üst menüde "Giriş Yap" mı yoksa profil resmi mi görüneceğine bu karar verir.

### 0.3.1 Gönderi ve etkinlikler kişiye göre hazırlanır

Entity'ler dışarıya doğrudan verilmez. Hem sayfalar hem mobil uygulama şu iki dönüşümden geçmiş hallerini alır:

- **`PostService.yanitlaraDonustur(postlar, bakan)`** → `PostYaniti`: sahibinden başkasına rotanın başı ve sonu kesilmiş gider, konum yazısı gitmez. Giriş yapmayan, birlikte tamamlayanların adını görmez, yalnızca sayısını görür.
- **`GrupEtkinligiService.yanitaDonustur(etkinlik, bakan)`** → `EtkinlikYaniti`: rotanın tamamını herkes görür. Giriş yapmayan buluşma yerini, açıklamayı ve katılımcıları görmez.
- Gönderilerde kesme işini **`KonumGizliligi.kirp(koordinatlar)`** yapar: başlangıç ve bitişin en az 200 metre çevresi çıkarılır.
- Hangi gönderinin görüneceğine **`PostService.gorunenler(postlar, bakan)`** karar verir (görünürlük seçimi, engel, askı).

### 0.4 Repository metotları nereden geliyor?

- `findById`, `findAll`, `save`, `delete`, `count`, `flush`: Spring Data `JpaRepository`'den **hazır** gelir, biz yazmadık.
- `findByKullaniciIdOrderBy...` gibi uzun isimli metotlar: **isimden otomatik SQL** üretilir.
- `@Query` yazanlar (ör. `sumMesafeByKullaniciId`, `findByKatilimciKullaniciId`): SQL'i (JPQL) elle yazdık.

**Tablo isimleri:** `users`, `routes`, `group_events` (+ `event_participants`), `chat_messages`, `activities`, `posts` (+ `post_gallery_images`, `post_participants`), `post_likes`, `comments`, `follows`.

---

## 1. Sayfa açan adresler (GET, `@Controller`)

Linklerin çoğu sadece bu sayfalardan birini açar. Aşağıda her sayfa bir kez anlatılıyor; sonraki bölümlerde "→ **S3**" gibi kısaltmayla bunlara atıf yapılıyor.

### S1. Akış: `GET /` veya `GET /feed` (opsiyonel `?tur=RUNNING&il=34&arkadaslar=true&sirala=baslangic`)
- **Controller:** `AnasayfaController.akis(filtre, model)`: adresteki seçimler `ListeFiltresi` nesnesine dolar.
- **Service:** `AuthService.mevcutKullaniciVeyaNull()`: giriş yapan kullanıcıyı alır (yoksa null).
- **Service:** `PostService.getAkisParcasi(filtre, ben, once, 11)`: 10'ar gönderi, sayfanın sonuna yaklaşınca `uygulama.js > akisiSurdur` devamını ister (en yakına göre sıralamada hepsi: `getAkis`); herkese açık gönderileri ve takip ettiklerimin takipçilerine açtığı gönderileri getirir.
  - **Repository:** tür yoksa `PostRepository.findByGorunurlukInOrderByOlusturulmaZamaniDesc([PUBLIC, FOLLOWERS])`, tür varsa `findByGorunurlukInAndAktiviteTuruOrderByOlusturulmaZamaniDesc([PUBLIC, FOLLOWERS], tur)` → `posts`
  - "Arkadaşlarım" seçiliyse yalnızca takip ettiklerim kalır: `TakipRepository.findTakipEdilenKullaniciIdleri(benId)` → `follows`
  - İl seçiliyse `IlService.ildeMi(koordinatlar, plaka)`: rotanın başlangıcı ya da bitişi o ilin sınırları içinde mi? Sınırlar `resources/iller.txt` dosyasındadır, veritabanına ya da dışarıya sorulmaz.
- **Service:** `PostService.begenilenPostIdleri(ben)`: kalp ikonunu dolu göstermek için.
  - **Repository:** `PostBegeniRepository.findBegenilenPostIdleri(kullaniciId)` → `post_likes`
- **Service (giriş yaptıysa):** `AktiviteService.getKullaniciAktiviteleri(id)`: "Aktiviteni paylaş" kutusu için henüz paylaşılmamış aktiviteler.
  - **Repository:** `AktiviteRepository.findByKullaniciIdOrderByTamamlanmaZamaniDesc(id)` → `activities`
- **Sonuç:** `index.html`

### S2. Gönderi detayı: `GET /posts/{id}`
- **Controller:** `AnasayfaController.postDetay(id, model)`
- **Service:** `PostService.getPostById(id, ben)`: gönderiyi bulur; yoksa ya da ben göremiyorsam 404.
  - **Repository:** `PostRepository.findById(id)` → `posts` (yorumlar `post.yorumlar` ilişkisiyle `comments` tablosundan gelir)
- **Service:** `PostService.begenilenPostIdleri(ben)` → `PostBegeniRepository.findBegenilenPostIdleri` → `post_likes`
- Controller ayrıca `sahibiMi` hesaplar ("Gönderiyi Sil" butonu sadece sahibine görünür).
- **Sonuç:** `post-detay.html`

### S3. Kendi profilim: `GET /profile` (opsiyonel `?sekme=activities|routes|stats|events|posts|db`) *(giriş gerekir)*
- **Controller:** `AnasayfaController.profilim(sekme, model)` → içeride `profiliDoldur(ben, ben, model)`
- **Service:** `AuthService.kullaniciGerekli()`: giriş yoksa login'e atar.
- **Service:** `AktiviteService.getKullaniciAktiviteleri(id)` → `AktiviteRepository.findByKullaniciIdOrderByTamamlanmaZamaniDesc` → `activities`. `getProfilAktiviteleri(sahip, bakan)` içinden çağrılır; controller sonucu `tamamlananlar` ve `tamamlanmayanlar` diye ikiye ayırır (`route_completed`)
- **Service:** `GrupEtkinligiService.getKullaniciEtkinlikleri(kullanici)` → `GrupEtkinligiRepository.findByKatilimciKullaniciId` (`@Query`) → `group_events` + `event_participants`
- **Repository (controller doğrudan):** `AktiviteRepository.sumMesafeByKullaniciId` ve `sumSureDakikaByKullaniciId` → `activities` (toplam km / saat)
- **Service:** `RotaService.getProfilRotalari(kullanici, ben)` → `getKullaniciRotalari(kullanici)` → `RotaRepository.findByKullaniciIdOrderByOlusturulmaZamaniDesc` → `routes`
- **Service:** `PostService.getKullaniciPostlari(id, ben)` → `PostRepository.findByKullaniciIdOrderByOlusturulmaZamaniDesc` → `posts`
- **Service:** `TakipService.getTakipciSayisi(id)` → `TakipRepository.gorunenTakipciSayisi` → `follows` + `users`
- **Service:** `TakipService.getTakipEdilenSayisi(id)` → `TakipRepository.gorunenTakipEdilenSayisi` → `follows` + `users`
- **Sonuç:** `profil.html`
- **"takipçi" / "takip" sayısına basınca** (yalnızca kendi profilinde): `GET /profile/followers` ya da `GET /profile/following` → **S3b**

### S3b. Kişi arama ve takip listeleri: `GET /search`, `GET /profile/followers`, `GET /profile/following` *(giriş gerekir)*
- **Controller:** `AnasayfaController.kisiAramaSayfasi`, `takipcilerimSayfasi`, `takipEttiklerimSayfasi` → hepsi `kisiler.html`; kişileri sayfadaki JS okur.
- **Arama:** `GET /api/users/search?q=` → `KullaniciRestController.kisiAra(q)` → `TakipService.kisiAra(metin, ben)`
  - En az 2 harf ister, ad soyad ve kullanıcı adında arar, e-postada aramaz. Türkçe karakter ve büyük/küçük harf fark etmez. En çok 30 kişi döner.
  - **Repository:** `KullaniciRepository.aramaSatirlari` → `users`; `EngellemeService.gizliIdler(ben)` ile engelli, askıdaki ve e-postası onaylanmamış hesaplar çıkarılır.
- **Takipçilerim:** `GET /api/users/me/followers` → `getTakipcilerim()` → `TakipService.getTakipcilerim(ben)` → `TakipRepository.findByTakipEdilenIdOrderByIdDesc` → `follows`
- **Takip Ettiklerim:** `GET /api/users/me/following` → `getTakipEttiklerim()` → `TakipService.getTakipEttiklerim(ben)` → `TakipRepository.findByTakipciIdOrderByIdDesc` → `follows`
- Satırdaki **"+ Takip Et" / "Takipten Çık"**: `POST` / `DELETE /api/users/{id}/follow` (→ 14. bölüm, Başkasının profilinde)

### S4. Başkasının profili: `GET /users/{kullaniciAdi}`
- **Controller:** `AnasayfaController.kullaniciProfili(kullaniciAdi, model)`
- **Service:** `KullaniciService.getByKullaniciAdi(kullaniciAdi)` → `KullaniciRepository.findByKullaniciAdi` → `users`
- Kendi adınsa `redirect:/profile` (→ **S3**).
- Değilse **S3**'teki `profiliDoldur(...)` aynı şekilde çalışır (rotalar gizlenir), ek olarak:
  - **Service:** `AktiviteService.getProfilAktiviteleri(sahip, bakan)` → `ProfilGorunurlukService.gorebilirMi`: aktivite geçmişi yalnızca sahibinin seçtiği kişilere görünür (`users.activity_visibility`; seçim yoksa yalnızca sahibi). Başkasına rotanın iki ucu ve saatler gönderilmez.
  - **Service:** `TakipService.takipEdiyorMu(benId, onunId)` → `TakipRepository.existsByTakipciIdAndTakipEdilenId` → `follows` ("Takip Et / Takipten Çık" yazısı için)
- **Sonuç:** `profil.html`
- **Profil fotoğrafına basınca** (akış, rotalar, sohbet, yorumlar, canlı takip): `GET /users/id/{id}` → `AnasayfaController.numaraylaProfil(id)` → `KullaniciRepository.findById` → `redirect:/users/{kullaniciAdi}`

### S5. Giriş sayfası: `GET /login`
- **Controller:** `AnasayfaController.loginSayfasi()`
- **Service:** `AuthService.mevcutKullaniciVeyaNull()`: zaten giriş yaptıysan `redirect:/`.
- Repository yok. **Sonuç:** `login.html`

### S6. Kayıt sayfası: `GET /register`
- **Controller:** `AnasayfaController.kayitSayfasi()`. Mantık S5 ile aynı. **Sonuç:** `kayit.html`

### S7. Paylaşılan rotalar: `GET /routes` (opsiyonel `?tur=...&il=34&arkadaslar=true&kisi=3&sirala=yeni`)
- **Controller:** `RotaController.rotalarSayfasi(filtre, model)`
- **Service:** `GrupEtkinligiService.getTumEtkinlikler(filtre, ben)`: yalnızca vakti gelmemiş etkinlikler; başlayan, saati geçen, tamamlanan ve iptal edilenler listelenmez (katılanlar sohbetinden ve profilinden ulaşır). İl S1'deki gibi süzülür. "Arkadaşlarım" organizatöre bakar. `kisi=3..6` o kişi sayısı şartını, `kisi=yok` şartı olmayanları getirir.
  - **Repository:** `GrupEtkinligiRepository.findAllByOrderByEtkinlikTarihiAscEtkinlikSaatiAsc()` → `group_events`
- **Service:** `RotaService.getKullaniciRotalari(ben)`: "Rotamı Paylaş" penceresindeki kayıtlı rotalarım.
  - **Repository:** `RotaRepository.findByKullaniciIdOrderByOlusturulmaZamaniDesc` → `routes`
- **Sonuç:** `rotalar.html`

### S8. Rota çiz: `GET /routes/create` *(giriş gerekir)*
- **Controller:** `RotaController.rotaOlusturSayfasi(model)`: sadece aktivite türlerini (`AktiviteTuru.values()`) modele koyar.
- Service/Repository yok. **Sonuç:** `rota-olustur.html`

### S9. Rotayı paylaş formu: `GET /routes/{id}/share` *(giriş gerekir)*
- **Controller:** `RotaController.rotaPaylasSayfasi(id, model)`
- **Service:** `RotaService.getSahipOlunanRota(id, ben)`: rota senin değilse 403.
  - **Repository:** `RotaRepository.findById(id)` → `routes`
- **Sonuç:** `rota-paylas.html`

### S10. Etkinlik (paylaşılan rota) detayı: `GET /events/{id}`
- **Controller:** `RotaController.etkinlikDetaySayfasi(id, model)`
- **Service:** `GrupEtkinligiService.getEtkinlikById(id)` → `GrupEtkinligiRepository.findById` → `group_events`
- **Service:** `GrupEtkinligiService.durumuGuncelle(etkinlik)`: saati geldiyse PLANNED → ACTIVE, herkes bitirdiyse/12 saat geçtiyse → COMPLETED.
  - **Repository:** `AktiviteRepository.bitirenIdler` → `activities`; durum değişirse `GrupEtkinligiRepository.save` → `group_events` ve `ChatService.sistemMesajiGonder` → `ChatMesajiRepository.save` → `chat_messages`
- **Service:** `GrupEtkinligiService.bitirdiMi(etkinlik, ben)` → `AktiviteRepository.existsByGrupEtkinligiIdAndKullaniciId` → `activities`
- Entity metotları: `etkinlik.katilimciMi(ben)`, `etkinlik.organizatorMu(ben)` (hangi butonların görüneceğini belirler).
- **Sonuç:** `etkinlik-detay.html`

### S10a. Etkinliği düzenle formu: `GET /events/{id}/edit` *(giriş gerekir, yalnızca organizatör)*
- **Controller:** `RotaController.etkinlikDuzenleSayfasi(id, model)`
- **Service:** `GrupEtkinligiService.getDuzenlenebilirEtkinlik(id, ben)` → `GrupEtkinligiRepository.kilitleyerekBul` → `group_events` (organizatör değilsen 403; başladıysa ya da iptal edildiyse 400)
- **Sonuç:** `rota-paylas.html` (S9 ile aynı sayfa; `etkinlik` doluysa düzenleme formu olur)

### S10b. Bildirimler: `GET /bildirimler` *(giriş gerekir)*
- **Controller:** `BildirimController.bildirimlerSayfasi(model)`
- **Service:** `BildirimService.getBildirimler(ben)`: son 50 bildirim; engellediğin kişilerin ve ayrıldığın grupların bildirimleri gelmez
  - **Repository:** `BildirimRepository.gorunenler` → `notifications`
- **Sonuç:** `bildirimler.html`. Sayfa açılınca JS `POST /api/notifications/read?sonId=...` ile gördüklerini okunmuş yapar → `BildirimRepository.okundu`

### S11. Sohbet menüsü: `GET /chat` *(giriş gerekir)*
- **Controller:** `ChatController.chatAnasayfa(model)`
- **Service:** `GrupEtkinligiService.getKullaniciEtkinlikleri(ben)` → `GrupEtkinligiRepository.findByKatilimciKullaniciId` → `group_events`
- Grubun varsa ilk (bitmemiş) grubun sohbetine `redirect:/chat/{id}` (→ **S12**); yoksa boş `chat.html`.

### S12. Bir grubun sohbeti: `GET /chat/{etkinlikId}` *(giriş gerekir)*
- **Controller:** `ChatController.etkinlikChatSayfasi(etkinlikId, model)`
- **Service:** `GrupEtkinligiService.getEtkinlikById` → `GrupEtkinligiRepository.findById` → `group_events`
- Katılımcı değilsen `redirect:/events/{id}` (→ **S10**).
- **Service:** `GrupEtkinligiService.durumuGuncelle(etkinlik)` (S10'daki gibi)
- **Service:** `ChatService.getMesajlar(etkinlikId, ben)`: önce `katilimciGerekli()` kontrolü yapar.
  - **Repository:** `GrupEtkinligiRepository.findById` + `ChatMesajiRepository.findByGrupEtkinligiIdOrderByGonderilmeZamaniAsc` → `chat_messages`
- **Service:** `GrupEtkinligiService.getKullaniciEtkinlikleri(ben)`: üstteki grup çipleri için.
- **Sonuç:** `chat.html`

### S13. Canlı takip ekranı: `GET /live/{etkinlikId}` *(giriş gerekir)*
- **Controller:** `RotaController.canliAktivite(etkinlikId, model)`
- **Service:** `GrupEtkinligiService.getEtkinlikById` + `durumuGuncelle` (S10'daki gibi)
- Katılımcı değilsen `redirect:/events/{id}`.
- **Service:** `GrupEtkinligiService.bitirdiMi(etkinlik, ben)` → `AktiviteRepository.existsByGrupEtkinligiIdAndKullaniciId` → `activities`
- **Sonuç:** `canli-aktivite.html`
- Not: `GET /live` (id'siz) → `RotaController.canliAnasayfa()` → `redirect:/chat`.

### S14. Aktiviteyi paylaş formu: `GET /activities/{id}/share` *(giriş gerekir)*
- **Controller:** `AnasayfaController.aktivitePaylasSayfasi(id, model)`
- **Service:** `AktiviteService.getSahipOlunanAktivite(id, ben)`: aktivite senin değilse 403.
  - **Repository:** `AktiviteRepository.findById(id)` → `activities`
- Zaten paylaşıldıysa `redirect:/posts/{postId}` (→ **S2**).
- **Service:** `AktiviteService.ozeteDonustur(aktivite)`: entity'yi ekrana uygun DTO'ya (`AktiviteOzetiYaniti`) çevirir.
- **Sonuç:** `aktivite-paylas.html`

### Yönlendirme adresleri (sadece başka sayfaya atar)
- `GET /stories`, `GET /photos-stories` → `AnasayfaController.hikayeler()` → `redirect:/feed`
- `GET /activity-history` → `AnasayfaController.aktiviteGecmisi()` → `redirect:/profile?sekme=activities`

---

## 2. Üst menü ve alt menü (her sayfada, `fragments/layout.html`)

| Buton | Adres | Gittiği yer |
|---|---|---|
| KeepUp logosu | `GET /` | → **S1** |
| Akış | `GET /` | → **S1** |
| Rotalar | `GET /routes` | → **S7** |
| Sohbet | `GET /chat` | → **S11** |
| 🔍 (Kişi ara) | `GET /search` | → **S3b** |
| Telefonda alt menü ortadaki + (Rota çiz) | `GET /routes/create` | → **S8** |
| 🔔 Zil (giriş yaptıysan) | `GET /bildirimler` | → **S10b** |
| Profil resmi / alt menü Profil | `GET /profile` (giriş yoksa `/login`) | → **S3** (veya **S5**) |
| 👑 Premium | `GET /premium` | → **Bölüm 18** |
| Giriş Yap | `GET /login` | → **S5** |
| Kayıt Ol | `GET /register` | → **S6** |

**Zildeki sayı (otomatik, 45 saniyede bir):** `GET /api/notifications/count`
- **JS:** `KeepUp.bildirimSayisiniOku()` (`uygulama.js`)
- **Controller:** `BildirimRestController.getSayi()` → **Service:** `BildirimService.getOkunmamisSayisi(ben)` → **Repository:** `BildirimRepository.okunmamisSayisi` → `notifications`

**Bildirim nasıl oluşuyor?** `BildirimService` metotlarını diğer servisler çağırır; kayıt, asıl işlem veritabanına yazıldıktan sonra arka planda yapılır.

| Ne olunca | Kim çağırır | Kime gider |
|---|---|---|
| Mesaj yazılınca | `ChatService.mesajGonder` → `mesajGeldi` | Gruptaki diğerlerine (okunmamışlar tek bildirimde toplanır) |
| Biri katılınca | `etkinligeKatil` → `katildi` | Organizatöre |
| Aktivite başlayınca | `aktiflestir` → `basladi` | Gruba (elle başlatan organizatör hariç) |
| Etkinlik değişince / iptal olunca | `etkinligiDuzenle` → `degisti`, `etkinligiIptalEt` → `iptalEdildi` | Organizatör dışındaki gruba |
| Organizatörlük geçince | `etkinliktenAyril` → `organizatorOldu` | Yeni organizatöre |
| Etkinlik tamamen silinince | `HesapSilmeService`, `etkinlikKaldir` → `kaldirilacak` | Kalan katılımcılara |

---

## 3. Akış sayfası (`index.html`)

**Tür filtreleri (Tümü / Koşu / Bisiklet...)**: `GET /feed?tur=...` → **S1**

**Filtre kutuları (Kimden / İl / Sırala)**: "Filtrele" düğmesine basınca açılır. **Uygula**ya basınca `uygulama.js > filtreleriBaslat()` sayfayı yeni adresle açar: `GET /feed?il=...&arkadaslar=true...` → **S1**
- **Başlangıcı / Bitişi en yakın**: `yakinaGoreSirala()` tarayıcıdan konum izni ister ve gelen kartları uzaklığa göre dizer. Konum sunucuya gönderilmez.

**Giriş Yap** (giriş yapmamışsan): `GET /login?redirect=/feed` → **S5**

**Paylaşılmamış aktivite çipi**: `GET /activities/{id}/share` → **S14**

**Rotaları Keşfet / Paylaşılan Rotalara Göz At**: `GET /routes` → **S7**

**Kullanıcı adı / avatar**: `GET /users/{kullaniciAdi}` → **S4**

**Gönderi fotoğrafı, başlığı, "Detay"**: `GET /posts/{id}` → **S2**

**Yorum ikonu**: `GET /posts/{id}#comments` → **S2** (giriş yoksa login)

**❤️ Beğen**: `POST /api/posts/{id}/like`
- **JS:** `KeepUp.begeniDegistir(postId, buton)` (uygulama.js)
- **Controller:** `PostRestController.begeniDegistir(id)`
- **Service:** `AuthService.kullaniciGerekli()`: giriş şart.
- **Service:** `PostService.begeniDegistir(postId, kullanici)`: beğendiysen geri alır, beğenmediysen beğenir.
  - **Repository:** `PostRepository.findById` → `posts` (gönderi var mı)
  - **Repository:** `PostBegeniRepository.findByKullaniciIdAndPostId` → `post_likes` (daha önce beğenmiş mi)
  - **Repository:** varsa `PostBegeniRepository.delete`, yoksa `PostBegeniRepository.save` → `post_likes`
  - **Repository:** `PostBegeniRepository.flush()` + `countByPostId` → yeni beğeni sayısı
  - **Repository:** `PostRepository.save(post)` → `posts.begeni_sayisi` güncellenir
- **Sonuç:** JSON `{begeniSayisi, benBegendim}`; kalp ikonu ve sayı güncellenir.

**🔗 Paylaş (bağlantı)**: sunucuya gitmez. `KeepUp.postBaglantisiniPaylas(id)` linki panoya kopyalar.

---

## 4. Giriş sayfası (`login.html`)

**Giriş Yap / Kayıt Ol sekmeleri**: `GET /login` → **S5**, `GET /register` → **S6**

**"Giriş Yap →" (form)**: `POST /api/auth/login`
- **JS:** `girisYap(kullaniciAdiVeyaEmail, sifre)`
- **Controller:** `AuthRestController.login(GirisIstegi istek, HttpServletRequest http)`
- **Service:** `AuthService.login(istek, ip)` (çok fazla hatalı denemede geçici olarak durdurur)
  - **Repository:** `KullaniciRepository.findByKullaniciAdi(sorgu)`, bulamazsa `findByEmail(sorgu)` → `users`
  - Şifre kontrolü: `PasswordEncoder.matches(...)` (BCrypt)
  - E-postası doğrulanmamışsa giriş olmaz (`neden: EPOSTA_DOGRULANMADI`); sayfada "Doğrulama bağlantısını yeniden gönder" düğmesi çıkar → `POST /api/auth/dogrulama-gonder` → `EpostaDogrulamaService.yenidenGonder`
  - Yönetici hesabında iki adımlı giriş kuruluysa kod istenir (`neden: IKI_ADIM`) → `IkiAdimService.koduDogrula` → `TotpService`
  - `TokenService.uret(kullanici, ikiAdimli)`: imzalı token üretir
- **Controller:** `oturumCerezi(token)`: token'ı HttpOnly çerez olarak `Set-Cookie` ile gönderir.
- **Sonuç:** tarayıcı `redirect` parametresindeki sayfaya ya da `/`'a gider.

**"Şifremi unuttum"**: `GET /sifremi-unuttum` → `AnasayfaController.sifremiUnuttumSayfasi()` → `sifremi-unuttum.html`

**"Bağlantı Gönder" (`sifremi-unuttum.html`)**: `POST /api/auth/sifremi-unuttum`
- **Controller:** `AuthRestController.sifremiUnuttum(SifremiUnuttumIstegi istek, HttpServletRequest http)`
- **Service:** `SifreSifirlamaService.baglantiGonder(email, ip)`
  - **Repository:** `KullaniciRepository.findByEmail` → `users` (yoksa da aynı yanıt döner, kimin üye olduğu anlaşılmaz)
  - `TokenService.sifirlamaTokeniUret(kullanici)`: 30 dakika geçerli, tek kullanımlık anahtar (veritabanına yazılmaz)
  - `EpostaService.gonder(...)`: SMTP ile e-posta yollar. E-posta ayarı yoksa bilgisayarında bağlantıyı konsola yazar.

**"Şifremi Değiştir" (`sifre-yenile.html`, e-postadaki bağlantıyla açılır)**: `POST /api/auth/sifre-yenile`
- **Controller:** `AuthRestController.sifreYenile(SifreYenilemeIstegi istek, HttpServletRequest http)`
- **Service:** `SifreSifirlamaService.yeniSifreBelirle(token, yeniSifre, ip)`
  - **Repository:** `KullaniciRepository.kilitleyerekBul` → `users`
  - `TokenService.sifirlamaTokeniGecerliMi(...)`: imza ve süre kontrolü
  - `PasswordEncoder.encode` ile yeni şifre kaydedilir (UPDATE). Eski oturumların hepsi kapanır.

**"← Giriş yapmadan akışa göz at"**: `GET /` → **S1**

---

## 5. Kayıt sayfası (`kayit.html`)

**"Hesabımı Oluştur →"**: `POST /api/auth/register`
- **Controller:** `AuthRestController.kayitOl(KayitIstegi istek, HttpServletRequest http)` (`@Valid` ile alanlar doğrulanır)
- **Service:** `AuthService.kayitOl(istek, ip)`
  - Kullanıcı adını temizler ve kurala uyuyor mu bakar.
  - **Repository:** `KullaniciRepository.findByEmail` → `users` (e-posta kayıtlı mı; doğrulanmamış eski kayıt varsa silinir)
  - **Repository:** `KullaniciRepository.existsByKullaniciAdi` → `users` (ad alınmış mı)
  - Şifreyi `PasswordEncoder.encode` ile hash'ler.
  - **Repository:** `KullaniciRepository.save(kullanici)` → `users` (INSERT)
  - `EpostaDogrulamaService.baglantiGonder(kullanici)`: 24 saat geçerli doğrulama bağlantısını e-postayla yollar (bilgisayarında e-posta ayarı yoksa konsola yazar).
- **Sonuç:** "bağlantı gönderdik" mesajı. Adres doğrulanana kadar giriş yapılamaz. 2 gün içinde doğrulanmazsa `HesapTemizleyici` hesabı siler.

**"Hesabımı Aç" (`eposta-dogrula.html`, e-postadaki bağlantıyla açılır)**: `POST /api/auth/eposta-dogrula`
- **Controller:** `AuthRestController.epostaDogrula(...)`
- **Service:** `AuthService.epostaDogrula` → `EpostaDogrulamaService.dogrula(token, sifre, ip)`
  - **Repository:** `KullaniciRepository.kilitleyerekBul` → `users`; bağlantı ve şifre doğruysa hesap açılır (UPDATE)
- **Controller:** oturum çerezini koyar, kullanıcı giriş yapmış olur.

**"İki adımlı girişi kur" (yalnızca yönetici, `iki-adim.html`)**: `GET /iki-adim`, sonra
- `POST /api/auth/iki-adim/baslat` → `IkiAdimService.baslat`: şifreyi yeniden sorar, karekod üretir.
- `POST /api/auth/iki-adim/onayla` → `IkiAdimService.onayla`: telefondaki kod doğruysa `users.totp_secret` kaydedilir, yeni oturum açılır.

**Giriş Yap sekmesi / akışa göz at**: → **S5** / **S1**

---

## 6. Rotalar sayfası (`rotalar.html`)

**Tür filtreleri**: `GET /routes?tur=...` → **S7**

**Filtre kutuları (Kimden / İl / Kişi sayısı / Sırala)**: "Filtrele" düğmesine basınca açılır. **Uygula**ya basınca `uygulama.js > filtreleriBaslat()` sayfayı yeni adresle açar: `GET /routes?il=...&arkadaslar=true...` → **S7**
- **Başlangıcı / Bitişi en yakın**: `yakinaGoreSirala()` tarayıcıdan konum izni ister ve gelen kartları uzaklığa göre dizer. Konum sunucuya gönderilmez.

**"Rotamı Paylaş"** butonları: sunucuya gitmez, kayıtlı rotalarını gösteren pencereyi açar (`rotaSecimPenceresiniAc()`). Liste S7 açılırken zaten modele konmuştu.
- Pencerede **rota seç ve paylaş**: `GET /routes/{id}/share` → **S9**
- Pencerede **+ Yeni Rota Çiz**: `GET /routes/create` → **S8**
- **Kapat / ×**: sadece pencereyi kapatır.

**"🗺️ Yeni Rota Çiz"**: `GET /routes/create` → **S8**

**Organizatör adı**: `GET /users/{kullaniciAdi}` → **S4**

**Etkinlik başlığı / harita / Detay**: `GET /events/{id}` → **S10**

---

## 7. Rota çizme sayfası (`rota-olustur.html`)

**← Geri**: `GET /profile?sekme=routes` → **S3**

**📍 Konumuma git, ↶ Geri al, 🗑️ Temizle, "yola yapıştır" anahtarı**: sunucuya gitmez. Harita tarayıcıda (Leaflet) değişir. "Yola yapıştır" açıksa yol çizgisi **dış servis** `routing.openstreetmap.de`'den alınır (bizim controller değil).

**"Rotayı Kaydet"**: `POST /api/routes`
- **JS:** `rotayiKaydet()`; başlık, tür, noktalar, mesafe vb. gönderir.
- **Controller:** `RotaRestController.rotaOlustur(RotaOlusturmaIstegi istek)`
- **Service:** `AuthService.kullaniciGerekli()`
- **Service:** `RotaService.rotaOlustur(istek, sahip)`
  - Başlık boş mu, en az 2 nokta var mı kontrol eder.
  - Süre verilmediyse `dakikaTahminEt(km, tur)` ile hesaplar.
  - **Repository:** `RotaRepository.save(rota)` → `routes` (INSERT)
- **Sonuç:** `/profile?sekme=routes&saved=1` → **S3**

---

## 8. Rota paylaşma sayfası (`rota-paylas.html`)

**← Geri**: `GET /profile?sekme=routes` → **S3**

**Aktivite türü butonları**: sunucuya gitmez, seçimi gizli alana yazar.

**"Paylaş" (yayınla)**: `POST /api/events`
- **JS:** `yayinla()`; rotaId, başlık, tarih, saat, buluşma noktası, açıklama, tür, zorluk gönderir.
- **Controller:** `GrupEtkinligiRestController.etkinlikOlustur(EtkinlikOlusturmaIstegi istek)`
- **Service:** `AuthService.kullaniciGerekli()`
- **Service:** `GrupEtkinligiService.etkinlikOlustur(istek, organizator)`
  - **Service:** `RotaService.getSahipOlunanRota(rotaId, organizator)` → `RotaRepository.findById` → `routes` (rota senin mi)
  - Tarih geçmişte mi kontrol eder; organizatörü ilk katılımcı yapar; durum = PLANNED.
  - **Repository:** `GrupEtkinligiRepository.save(etkinlik)` → `group_events` + `event_participants`
  - **Service:** `ChatService.sistemMesajiGonder(...)`: "🗺️ ... bu rotayı paylaştı" mesajı.
    - **Repository:** `ChatMesajiRepository.save` → `chat_messages` (+ WebSocket `/topic/event.{id}.chat` yayını)
- **Sonuç:** `/events/{id}?shared=1` → **S10**

---

## 9. Etkinlik detay sayfası (`etkinlik-detay.html`)

**← Geri**: `GET /routes` → **S7**

**Katılımcı kartı**: `GET /users/{kullaniciAdi}` → **S4**

**"Giriş yap ve gruba katıl"** (giriş yoksa): `GET /login?redirect=/events/{id}` → **S5**

**"Gruba Katıl"**: `POST /api/events/{id}/join`
- **JS:** `grupEtkinligineKatil(etkinlikId)`
- **Controller:** `GrupEtkinligiRestController.etkinligeKatil(id)`
- **Service:** `AuthService.kullaniciGerekli()`
- **Service:** `GrupEtkinligiService.etkinligeKatil(etkinlikId, kullanici)`
  - **Repository:** `GrupEtkinligiRepository.findById` → `group_events`
  - Tamamlanmışsa hata; zaten katılımcı değilsen listeye ekler.
  - **Repository:** `GrupEtkinligiRepository.save` → `event_participants` (yeni satır)
  - **Service:** `ChatService.sistemMesajiGonder("👋 ... gruba katıldı!")` → `ChatMesajiRepository.save` → `chat_messages`
- **Sonuç:** JSON içinde `chatUrl` → tarayıcı `/chat/{id}`'ye gider → **S12**

**"💬 Grup Sohbeti / Grup Sohbetine Git"**: `GET /chat/{id}` → **S12**

**"🔴 Canlı Takibe Katıl"** (etkinlik ACTIVE ise): `GET /live/{id}` → **S13**

**"Aktivite geçmişimde gör"**: `GET /profile?sekme=activities` → **S3**

**"▶️ Şimdi Başlat (organizatör)"**: `POST /api/events/{id}/start`
- **JS:** `simdiBaslat(etkinlikId)`
- **Controller:** `GrupEtkinligiRestController.etkinligiBaslat(id)`
- **Service:** `GrupEtkinligiService.etkinligiBaslat(etkinlikId, kullanici)`
  - **Repository:** `GrupEtkinligiRepository.findById` → `group_events`
  - Organizatör değilsen 403; tamamlandıysa hata.
  - `aktiflestir(etkinlik)`: durum = ACTIVE, başlama zamanı = şimdi.
    - **Repository:** `GrupEtkinligiRepository.save` → `group_events`
    - **Service:** `ChatService.sistemMesajiGonder("🚀 Aktivite başladı!")` → `ChatMesajiRepository.save` → `chat_messages`
    - `durumuBildir()`: WebSocket `/topic/event.{id}.system` yayını
- **Sonuç:** tarayıcı `/live/{id}`'ye gider → **S13**

**"✏️ Etkinliği Düzenle"** (organizatör, etkinlik başlamadan): `GET /events/{id}/edit` → **S10a**. Formdaki **"Değişiklikleri Kaydet"**: `PUT /api/events/{id}`
- **JS:** `yayinla(e)` (`rota-paylas.html`; `data-etkinlik-id` doluysa PUT gönderir)
- **Controller:** `GrupEtkinligiRestController.etkinligiDuzenle(id, EtkinlikOlusturmaIstegi istek)`
- **Service:** `GrupEtkinligiService.etkinligiDuzenle(etkinlikId, istek, kullanici)`: yetki, tarih ve uzunluk kontrolü; neyin değiştiğini bulur
  - **Repository:** `GrupEtkinligiRepository.save` → `group_events`
  - **Service:** `ChatService.sistemMesajiGonder("✏️ Etkinlik değişti. ...")`, `BildirimService.degisti(...)` → `notifications`
- **Sonuç:** `/events/{id}?changed=1` → **S10**

**"❌ Etkinliği İptal Et"** (organizatör, etkinlik başlamadan): `POST /api/events/{id}/cancel`
- **Controller:** `GrupEtkinligiRestController.etkinligiIptalEt(id)`
- **Service:** `GrupEtkinligiService.etkinligiIptalEt(etkinlikId, kullanici)` → `etkinlik.iptalEt()`: `cancelled_at` dolar, `getDurum()` artık `CANCELLED` döner
  - **Repository:** `GrupEtkinligiRepository.save` → `group_events`; ardından sohbet mesajı ve `BildirimService.iptalEdildi(...)`
- **Sonuç:** sayfa yenilenir. Etkinlik Rotalar listesinden kalkar, sohbeti açık kalır.

**"Gruptan Ayrıl"** (katılan herkese, etkinliğin her durumunda; S12 ve S13'te de var): `POST /api/events/{id}/leave`
- **JS:** `KeepUp.ayrilDugmesi(...)` → `KeepUp.gruptanAyril(etkinlik)` (`uygulama.js`): duruma göre onay sorusu, sonra istek
- **Controller:** `GrupEtkinligiRestController.etkinliktenAyril(id)`
- **Service:** `GrupEtkinligiService.etkinliktenAyril(etkinlikId, kullanici)`
  - **Repository:** `GrupEtkinligiRepository.kilitleyerekBul` → `group_events` (aynı anda gelen ikinci istek bekler)
  - `etkinlik.katilimciCikar(kullanici)` listeden çıkarır; `CanliKonumService.kullaniciKonumunuKaldir` canlı konumunu siler.
  - Ayrılan organizatörse ve etkinlik bitmemişse organizatörlük sıradaki katılımcıya geçer.
  - Grupta kimse kalmadıysa etkinlik ve sohbeti silinir; aktiviteler geçmişte kalır (`AktiviteRepository.etkinlikBaginiKopar`).
  - **Repository:** `GrupEtkinligiRepository.save` → `event_participants` (satır silinir)
  - **Service:** `ChatService.sistemMesajiGonder("... gruptan ayrıldı.")` → `ChatMesajiRepository.save` → `chat_messages`
- **Sonuç:** `/events/{id}` açılır → **S10**; etkinlik silindiyse `/routes` → **S7**

---

## 10. Sohbet sayfası (`chat.html`)

**"Paylaşılan Rotaları Keşfet"** (hiç grubun yoksa): `GET /routes` → **S7**

**Üstteki grup çipleri**: `GET /chat/{id}` → **S12**

**← (etkinliğe dön)**: `GET /events/{id}` → **S10**

**"🔴 Canlı Takip"** (ACTIVE ise): `GET /live/{id}` → **S13**

**Gönder (mesaj formu)**: `POST /api/events/{etkinlikId}/messages`
- **JS:** form `submit` → `KeepUp.api(..., {method:'POST', body:{icerik}})`
- **Controller:** `ChatRestController.mesajGonder(etkinlikId, ChatMesajiGondermeIstegi istek)`
- **Service:** `ChatService.mesajGonder(etkinlikId, icerik, gonderen)`
  - `katilimciGerekli()` → **Repository:** `GrupEtkinligiRepository.findById` → `group_events` (katılımcı değilsen 403)
  - Boş mu, 1000 karakteri geçiyor mu kontrol eder.
  - **Repository:** `ChatMesajiRepository.save(mesaj)` → `chat_messages` (INSERT)
  - `yayinla()`: WebSocket `/topic/event.{id}.chat`
  - `BildirimService.mesajGeldi(...)` → `notifications` (gruptaki diğerlerine)
- **Sonuç:** mesaj ekrana eklenir.

**Otomatik (sohbet ekrandayken): "yeni mesaj" bildirimini okunmuş yap**: `POST /api/events/{etkinlikId}/messages/read` → `ChatRestController.okundu` → `BildirimService.sohbetOkundu` → `BildirimRepository.etkinliktekiOkundu`

**Otomatik (her 3 saniyede): yeni mesajları çek**: `GET /api/events/{etkinlikId}/messages?sonra={sonMesajId}`
- **JS:** `yokla()` (`setInterval(yokla, 3000)`)
- **Controller:** `ChatRestController.getMesajlar(etkinlikId, sonra)`
- **Service:** `ChatService.getSonrakiMesajlar(etkinlikId, sonra, kullanici)`
  - `katilimciGerekli()` → `GrupEtkinligiRepository.findById` → `group_events`
  - **Repository:** `ChatMesajiRepository.findByGrupEtkinligiIdAndIdGreaterThanOrderByIdAsc` → `chat_messages` (sadece yeni mesajlar)

---

## 11. Canlı takip sayfası (`canli-aktivite.html`)

**← (rota detayı)**: `GET /events/{id}` → **S10**

**💬 (sohbeti yeni sekmede aç)**: `GET /chat/{id}` → **S12**

**"▶️ Şimdi Başlat (organizatör)"**: `POST /api/events/{id}/start`. Zincir **Bölüm 9**'daki "Şimdi Başlat" ile aynı (`GrupEtkinligiRestController.etkinligiBaslat` → `GrupEtkinligiService.etkinligiBaslat` → `GrupEtkinligiRepository.save` + `ChatMesajiRepository.save`). Bu sayfada yönlendirme yapmaz, ekranı ACTIVE moduna geçirir.

**"📍 GPS ile Takibi Başlat" / "🧪 Simülasyon"**: tıklayınca sunucuya gitmez (`takibiBaslat()`), ama her yeni konumda şu çağrı yapılır:

**Konum gönder (otomatik, her GPS noktasında)**: `POST /api/events/{etkinlikId}/live-locations`
- **JS:** `konumGonder(lat, lng, rakim)`
- **Controller:** `CanliKonumController.konumGuncelle(etkinlikId, KonumGuncellemeIstegi istek)`
- **Service:** `ChatService.katilimciGerekli(etkinlikId, ben)` → `GrupEtkinligiRepository.findById` → `group_events`
- Controller: etkinlik ACTIVE değilse veya lat/lng boşsa hata.
- **Service:** `CanliKonumService.konumGuncelle(etkinlikId, kullanici, istek)`
  - **Repository YOK:** konum veritabanına yazılmaz, bellekteki `ConcurrentHashMap`'te tutulur (hızlı ve geçici).
  - WebSocket `/topic/event.{id}.location` yayını.

**Diğer katılımcıları çek (otomatik, her 4 saniyede)**: `GET /api/events/{etkinlikId}/live-locations`
- **JS:** `digerleriniYokla()`
- **Controller:** `CanliKonumController.getEtkinlikKonumlari(etkinlikId)`
- **Service:** `ChatService.katilimciGerekli` → `GrupEtkinligiRepository.findById` → `group_events`
- **Service:** `CanliKonumService.getEtkinlikAktifKonumlari(etkinlikId)`: son 2 dakikada konum gönderenler (bellekten, repository yok).

**Durum kontrolü (otomatik, her 5 saniyede)**: `GET /api/events/{id}/status`
- **JS:** `durumuYokla()`
- **Controller:** `GrupEtkinligiRestController.getEtkinlikDurumu(id)`
- **Service:** `GrupEtkinligiService.getEtkinlikById` → `GrupEtkinligiRepository.findById` → `group_events`
- **Service:** `GrupEtkinligiService.durumuGuncelle(etkinlik)` (S10'daki gibi; gerekirse `save` + sistem mesajı)
- **Service:** `GrupEtkinligiService.bitirdiMi` → `AktiviteRepository.existsByGrupEtkinligiIdAndKullaniciId` → `activities`
- **Sonuç:** JSON `{durum, baslangicZamani, katilimciSayisi, bitirdiMi}` ile ekran PLANNED/ACTIVE/COMPLETED'e göre değişir.

**"Bitir 🏁"** (veya bitiş noktasına varınca otomatik): `POST /api/activities/finish`
- **JS:** `bitisiOnayla()` → `aktiviteyiBitir(bitiseUlasildi)`; mesafe, süre, hız, tempo, iz koordinatları gönderilir.
- **Controller:** `AktiviteRestController.aktiviteyiBitir(AktiviteBitirmeIstegi istek)`
- **Service:** `AuthService.kullaniciGerekli()`
- **Service:** `AktiviteService.aktiviteyiBitir(kullanici, istek)`
  - **Service:** `GrupEtkinligiService.getEtkinlikById` → `GrupEtkinligiRepository.findById` → `group_events`
  - Katılımcı değilsen 403.
  - **Repository:** `AktiviteRepository.findFirstByGrupEtkinligiIdAndKullaniciId` → `activities` (zaten bitirdiysen eski kaydı döner, çift kayıt olmaz)
  - Tempo, kalori (`kaloriTahminEt`), ortalama hız (`hiziBicimlendir`) eksikse hesaplanır.
  - **Repository:** `AktiviteRepository.save(aktivite)` → `activities` (INSERT, aktivite geçmişine kayıt)
  - **Service:** `CanliKonumService.kullaniciKonumunuKaldir(...)`: bellekteki konumunu siler.
  - **Service:** `GrupEtkinligiService.durumuGuncelle(etkinlik)`: herkes bitirdiyse etkinlik COMPLETED olur (`GrupEtkinligiRepository.save` + "🏁 Aktivite tamamlandı!" mesajı → `chat_messages`).
  - `ozeteDonustur()`: DTO'ya çevirir.
- **Sonuç:** "Rota tamamlandı!" penceresi açılır.

**Bitiş penceresinde "📸 Fotoğraf ekle & akışta paylaş"**: `GET /activities/{id}/share` → **S14**

**"Aktivite geçmişime git"**: `GET /profile?sekme=activities` → **S3**

### Güvenlik düğmeleri (`static/js/guvenlik.js`)

Sayfa her 4 saniyede `GET /api/events/{id}/safety` çağırır: `GuvenlikRestController.getDurum` → `GuvenlikService.getDurum`. Açık acil durum uyarıları, gruptan uzaklaşanlar ve açık paylaşım bağlantısı tek yanıtta gelir.

**"🆘 Acil Durum"**: pencereyi açar, sunucuya gitmez. "112'yi Ara" telefonun kendi uygulamasını açar. Acil durum numaraları sayfa açılırken `GET /api/users/me/emergency-contacts` ile okunmuştur.

**"🆘 Gruba ve Yakınlarına Haber Ver"** (numara kayıtlı değilse "Gruba Uyarı Gönder"): `POST /api/events/{id}/emergency`
- **Service:** `GuvenlikService.acilDurumBildir(etkinlikId, ben, konum)`
  - **Repository:** `AcilDurumRepository.save` → `emergency_alerts` (kişi başına bir açık uyarı; ikinci istek konumu yeniler)
  - **Repository:** `AcilNoktaRepository.save` → `emergency_points` (düğmeye basılan yer; uyarı kapansa da 90 gün durur)
  - Canlı konum bağlantısını açar → `location_shares`; yanıttaki `paylasimYolu`
  - **Service:** `BildirimService.acilDurum` → gruptakilere `notifications`
- **Sonuç:** telefonun mesaj uygulaması, kayıtlı numaralar ve canlı konum bağlantısıyla açılır (`sms:` adresi). Mesajı üye gönderir; sunucu SMS göndermez.
- Diğer sayfalardaki kırmızı şerit `GET /api/notifications/count` yanıtındaki `acilDurumlar` listesinden çizilir.

**"Gördüm"**: `POST /api/events/{id}/emergency/{acilId}/seen` → `AcilDurumGorenRepository.save` → `emergency_alert_views`

**"Kaldır"** (kapatılmamış uyarıyı yalnızca kendi ekranından): `POST /api/events/{id}/emergency/{acilId}/dismiss` → `GuvenlikService.gizle` → `emergency_alert_views.hidden_at`. Diğer sayfalardaki şeridin çarpısı da bunu çağırır.

**"İyiyim, Uyarıyı Kapat"**: `DELETE /api/events/{id}/emergency` → `AcilDurumRepository.kapat` (satır konumuyla silinir, basılan yer durur)

**Acil durum bildirimi**: `GET /events/{id}/emergencies` (`acil-durumlar.html`). Sayfa `GET /api/events/{id}/emergencies` ile basılan yerleri okur, uyarı açıkken 5 saniyede bir tazeler.
- **"🗑️ Sil"** (aktivite bittikten sonra): `DELETE /api/events/{id}/emergencies/{noktaId}` → `GuvenlikService.acilKaydiniSil`. Uyarıyı veren silerse herkesten, başkası silerse yalnızca ondan (`emergency_point_hides`) kalkar; ilgili bildirimler de silinir.

**Profilde "🆘 Acil Durum Numaralarım" → "Kaydet"**: `PUT /api/users/me/emergency-contacts` → `AcilKisiRestController` → `AcilKisiService` → `emergency_contacts` (en çok 5 numara)

**"📡 Yakınımla Paylaş" → "Bağlantı Oluştur" / "Durdur"**: `POST` / `DELETE /api/events/{id}/location-share`
- **Service:** `GuvenlikService.paylasimBaslat` / `paylasimDurdur` → `KonumPaylasimiRepository` → `location_shares`
- Yakının açtığı sayfa: `GET /konum#anahtar` (`paylasilan-konum.html`, giriş gerekmez). Sayfa 10 saniyede bir `POST /api/shared-location` çağırır → `GuvenlikService.izle(anahtar)`.

**Gruptan uzaklaşma**: düğmesi yoktur. `UzaklasmaTakibi`, bellekteki canlı konumlardan en kalabalık kümeyi bulur; 1 dakikadır dışında olanlar (yürüyüş ve doğa yürüyüşü 400 m, koşu 600 m, bisiklet 1500 m) hem kendilerine hem gruba gösterilir.

---

## 12. Aktivite paylaşma sayfası (`aktivite-paylas.html`)

**← Geri**: `GET /profile?sekme=activities` → **S3**

**Fotoğraf seç (dosya alanı)**: `POST /api/upload` (multipart, alan adı `dosya`)
- **JS:** `KeepUp.gorselYukle(dosya)` (uygulama.js), fotoğrafı göndermeden önce 1280 piksele küçültür
- **Controller:** `DosyaYuklemeController.dosyaYukle(MultipartFile dosya)`
- **Service:** `DosyaDepolamaService.gorselKaydet(dosya, kullaniciId, enFazla)`: `GorselTemizleyici` gizli bilgileri siler, `GorselKucultucu` büyükse küçültür
  - Sadece JPG/PNG/WEBP/GIF kabul eder, rastgele (UUID) dosya adı verir.
  - **Repository YOK:** dosya diskteki `uploads/` klasörüne yazılır, veritabanına değil.
- **Sonuç:** JSON `{url: "/uploads/xxx.jpg"}`; fotoğraf önizlemede görünür.

**✕ (fotoğrafı kaldır)**: sunucuya gitmez, listeden çıkarır.

**"Akışta Paylaş"**: `POST /api/activities/{id}/share`
- **JS:** form `submit`; başlık, hikaye, fotoğraf URL'leri gönderir.
- **Controller:** `AktiviteRestController.postOlarakPaylas(id, govde)`
- **Service:** `AktiviteService.aktiviteyiPostOlarakPaylas(aktiviteId, kullanici, baslik, hikaye, gorseller)`
  - `getSahipOlunanAktivite()` → **Repository:** `AktiviteRepository.findById` → `activities` (senin mi)
  - Zaten paylaşıldıysa veya fotoğraf yoksa hata.
  - Grup etkinliğiyse diğer katılımcıları gönderiye etiketler.
  - **Service:** `PostService.postOlustur(postIstegi, kullanici)`
    - **Repository:** `PostRepository.save(post)` → `posts` + `post_gallery_images` + `post_participants`
  - Aktiviteye `post` bağlanır, `postOlarakPaylasildi = true`.
  - **Repository:** `AktiviteRepository.save(aktivite)` → `activities` (post_id güncellenir)
- **Sonuç:** `/posts/{postId}` → **S2**

---

## 13. Gönderi detay sayfası (`post-detay.html`)

**← Geri**: sunucuya gitmez, `history.back()` (geçmiş yoksa `/` → **S1**).

**Kullanıcı adı / etiketli katılımcı kartı**: `GET /users/{kullaniciAdi}` → **S4**

**❤️ Beğen**: `POST /api/posts/{id}/like`. Zincir **Bölüm 3**'teki ile aynı.

**💬 Yorum ikonu**: sunucuya gitmez, yorum kutusuna odaklanır (`yorumAlaninaOdaklan()`).

**🔗 Paylaş**: sunucuya gitmez (bağlantıyı kopyalar).

**Yorum "Gönder"**: `POST /api/posts/{id}/comments`
- **JS:** `yorumGonder(event, postId)`
- **Controller:** `PostRestController.yorumEkle(id, YorumOlusturmaIstegi istek)`
- **Service:** `AuthService.kullaniciGerekli()`
- **Service:** `PostService.yorumEkle(postId, icerik, kullanici)`
  - **Repository:** `PostRepository.findById` → `posts`
  - Boş mu / 1000 karakteri geçiyor mu kontrol eder.
  - **Repository:** `YorumRepository.save(yorum)` → `comments` (INSERT)
- **Sonuç:** yorum listeye eklenir, sayaç +1.

**Yorum ✕ (sil)**: `DELETE /api/comments/{yorumId}`
- **JS:** `yorumSil(yorumId, buton)`
- **Controller:** `YorumRestController.yorumSil(yorumId)`
- **Service:** `PostService.yorumSil(yorumId, kullanici)`
  - **Repository:** `YorumRepository.findById` → `comments`
  - Sadece yorumu yazan **veya** gönderi sahibi silebilir; değilse 403.
  - **Repository:** `YorumRepository.delete(yorum)` → `comments` (DELETE)

**"Yorum yapmak için giriş yap"**: `GET /login?redirect=/posts/{id}#comments` → **S5**

**"Gönderiyi Sil"** (sadece sahibi görür): `DELETE /api/posts/{id}`
- **JS:** `postSil(postId)`
- **Controller:** `PostRestController.postSil(id)`
- **Service:** `PostService.postSil(postId, kullanici)`
  - **Repository:** `PostRepository.findById` → `posts`; sahibi değilsen 403.
  - **Repository:** `AktiviteRepository.findByPostId` → `activities`; bağlı aktivitenin `post`'u boşaltılır, `postOlarakPaylasildi=false`, `AktiviteRepository.save` (aktivite tekrar paylaşılabilir olur).
  - **Repository:** `PostBegeniRepository.deleteByPostId` → `post_likes`
  - **Repository:** `PostRepository.delete(post)` → `posts` (yorumlar ve galeri ilişkiyle birlikte silinir)
- **Sonuç:** `/profile?sekme=posts` → **S3**

---

## 14. Profil sayfası (`profil.html`)

**Sekmeler (Aktivite Geçmişi / Rotalarım / Etkinlikler / Gönderiler / Veritabanı)**: sunucuya gitmez; tüm veriler S3 açılırken zaten yüklendi, JS (`sekmeGoster()`) sadece göster/gizle yapar.

### Kendi profilinde

**"✏️ Profili Düzenle"**: pencereyi açar (`duzenlemePenceresiniAc()`), sunucuya gitmez.

**Pencerede profil fotoğrafı seç**: `POST /api/upload`. Zincir **Bölüm 12**'deki fotoğraf yükleme ile aynı (`DosyaYuklemeController.dosyaYukle` → `DosyaDepolamaService.gorselKaydet`, diske yazar).

**Pencerede "Kaldır" (avatar) / "Vazgeç" / ×**: sunucuya gitmez.

**Pencerede "Kaydet"**: `PUT /api/users/me`
- **Controller:** `KullaniciRestController.beniGuncelle(govde)`
- **Service:** `AuthService.kullaniciGerekli()`
- **Service:** `KullaniciService.profilGuncelle(kullaniciId, govde)`
  - **Repository:** `KullaniciRepository.findById` → `users`
  - Ad Soyad boş olamaz; bio, konum, avatarUrl güncellenir.
  - **Repository:** `KullaniciRepository.save(kullanici)` → `users` (UPDATE)
- **Sonuç:** sayfa yenilenir → **S3**

**Pencerede "Hesabımı sil"**: onay penceresini açar (`hesapSilmePenceresiniAc()`), sunucuya gitmez.

**"Hesabımı Kalıcı Olarak Sil"**: `POST /api/auth/hesabimi-sil`
- **Controller:** `AuthRestController.hesabimiSil(HesapSilmeIstegi istek)`
- **Service:** `HesapSilmeService.sil(kullaniciId, sifre)` (tek işlemde; bir adım başarısız olursa hiçbiri silinmez)
  - Şifre kontrolü: `PasswordEncoder.matches(...)`
  - **Repository:** sırayla `ChatMesajiRepository`, `AktiviteRepository`, `GrupEtkinligiRepository`, `RotaRepository`, `PostRepository`, `PostBegeniRepository`, `YorumRepository`, `TakipRepository`, `PremiumOdemeRepository` içindeki silme metotları
  - **Repository:** `KullaniciRepository.delete` → `users`. Ödenmiş siparişi varsa satır silinmez, kişisel bilgileri boşaltılır.
  - `DosyaDepolamaService.kullanicininTumDosyalariniSil`: fotoğrafları diskten siler.
- **Sonuç:** oturum kapanır → **S1**

**"🚪 Çıkış Yap"**: `POST /api/auth/logout`
- **JS:** `KeepUp.logout()` (`data-logout` özelliği)
- **Controller:** `AuthRestController.logout()`: oturum çerezini boş ve süresi 0 olarak gönderir (siler).
- Service/Repository yok (token sunucuda saklanmadığı için silinecek kayıt yok).
- **Sonuç:** `/` → **S1**

**Aktivite Geçmişi sekmesi**
- "✓ Tamamlanan / Tamamlanmayan": sunucuya gitmez, JS (`gecmisGoster()`) göster/gizle yapar.
- **"... kimler görebilir?"** (geçmiş, rotalar, planlanan etkinlikler, tamamlanan etkinlikler, istatistikler; hepsi sekmelerin üstündeki "Kimler görebilir?" düğmesinde açılır, seçince hemen kaydedilir): `PUT /api/users/me/profile-visibility`, gövde `{bolum, gorunurluk}`
  - **JS:** `gorunurlukDegistir(secim)`; düğmedeki "3 bölüm açık" yazısı: `gorunurlukOzetiniYaz()`
  - **Controller:** `KullaniciRestController.gorunurlukDegistir(istek)`
  - **Service:** `ProfilGorunurlukService.degistir(id, bolum, gorunurluk)` → `KullaniciRepository.findById` → `users` (UPDATE: `activity_visibility`, `planned_events_visibility`, `completed_events_visibility`, `routes_visibility` ya da `statistics_visibility`)
  - Seçim yapılmadıysa `ProfilBolumu` içindeki varsayılan geçerlidir: etkinlikler herkese açık (giriş yapmış üyelere), diğerleri yalnızca sahibine.
- **"Sil"**: `DELETE /api/activities/{id}`
  - **JS:** `aktiviteSil(id, buton)` (önce onay sorar)
  - **Controller:** `AktiviteRestController.sil(id)`
  - **Service:** `AktiviteService.aktiviteSil(id, kullanici)`: aktivite senin mi, grubun etkinliği hâlâ sürüyor mu (sürüyorsa silinmez) → `AktiviteRepository.delete` → `activities` (DELETE). Paylaşılan gönderi silinmez.
- "👥 Grup etkinliği": `GET /events/{id}` → **S10**
- "📸 Fotoğrafla Paylaş": `GET /activities/{id}/share` → **S14**
- "Gönderiyi gör": `GET /posts/{postId}` → **S2**
- "Bir rotaya katıl → / Rotaları Keşfet": `GET /routes` → **S7**

**Rotalarım sekmesi**
- "+ Yeni Rota Çiz / Haritadan Rota Çiz": `GET /routes/create` → **S8**
- "🚀 Paylaş": `GET /routes/{id}/share` → **S9**
- **"🗑️ Rotayı sil"**: önce `GET /api/routes/{id}/deletion` (onay metni), onaylanınca `DELETE /api/routes/{id}`
  - **JS:** `rotaSil(id)`
  - **Controller:** `RotaRestController.rotaSilmeOzeti(id)`, sonra `RotaRestController.rotaSil(id)`
  - **Service:** `GrupEtkinligiService.rotaSilmeOzeti(id, kullanici)` ve `GrupEtkinligiService.rotaSil(id, kullanici)`
    - `RotaService.getSahipOlunanRota()` → **Repository:** `RotaRepository.findById` → `routes` (senin mi)
    - **Repository:** `GrupEtkinligiRepository.findByRotaId` → `group_events` (bu rotayla paylaşılan etkinlikler)
    - Başlamamış etkinlik: başka katılan varsa `etkinligiIptalEt()` (katılanlara haber gider), yoksa `sohbetiyleSil()`
    - **Repository:** `RotaRepository.save(rota)` → `routes` (`deleted_at` dolar, rota listelerden kalkar)
    - Rotayı kullanan etkinlik kalmadıysa `silinmisRotayiKaldir()` → `RotaRepository.deleteById` → `routes` (DELETE). Kaldıysa kayıt, katılanların etkinliği bozulmasın diye durur; son etkinlik silinince kalkar.

**Etkinlikler sekmesi**
- "Görüntüle →": `GET /events/{id}` → **S10**
- "Tüm Rotalar → / Rotaları Keşfet": `GET /routes` → **S7**

**Gönderiler sekmesi**
- Gönderi kartı / "Detaylar →": `GET /posts/{id}` → **S2**

**Veritabanı sekmesi (sadece ADMIN)**
- **"📥 SQL Dosyasını İndir"**: `GET /api/database/export-sql`
  - **Controller:** `VeritabaniController.veritabaniSqlDisaAktar()`
  - **Service:** `VeritabaniYedekService.sqlDokumuUret()`
    - **Repository:** her tablonun `findAll()`'u: `KullaniciRepository`, `RotaRepository`, `PostRepository`, `AktiviteRepository`, `TakipRepository`, `YorumRepository`, `GrupEtkinligiRepository`, `ChatMesajiRepository` (+ `PostBegeniRepository`)
    - Hepsini `INSERT INTO ...` satırlarına çevirir.
  - **Sonuç:** `keepup_mysql_dump.sql` dosyası indirilir.
- **"💾 Projedeki SQL Yedeğini Güncelle"**: `POST /api/database/save-dump`
  - **JS:** `projeDokumunuGuncelle(buton)`
  - **Controller:** `VeritabaniController.dokumuDiskeKaydet()`
  - **Service:** `VeritabaniYedekService.dokumuDosyayaKaydet(yol)` → içeride `sqlDokumuUret()` (yukarıdaki repository'ler) → dosyayı proje klasörüne yazar.

### Başkasının profilinde

**Hangi sekmeler görünür?** `ProfilGorunurlukService.acikBolumler(sahip, bakan)`: sahibinin seçimine, takip edip etmediğine ve aradaki engele bakar (→ `follows`, `user_blocks`). Kapalı bölümün sekmesi de verisi de gelmez.
- Rotaları: `RotaService.getProfilRotalari(sahip, bakan)`: rotanın iki ucu `KonumGizliligi.kirp` ile çıkarılır, yer adları gönderilmez.
- İstatistikler: `PremiumService.getProfilIstatistikleri(sahip, bakan)`: sahibi Premium değilse yoktur; bakanın Premium olması gerekmez.
- Etkinlikler: `GrupEtkinligiService.getKullaniciEtkinlikleri(sahip, bakan)`: süren ve iptal edilenler "Planlanan" seçimine uyar.

**"Takip Et"**: `POST /api/users/{id}/follow`
- **JS:** `takibiDegistir(kullaniciId)` (takip etmiyorsan POST)
- **Controller:** `KullaniciRestController.kullaniciTakipEt(id)`
- **Service:** `TakipService.kullaniciTakipEt(takipciId, hedefId)`
  - Kendini takip edemezsin.
  - **Repository:** `KullaniciRepository.findById` (iki kez: sen ve hedef) → `users`
  - **Repository:** `TakipRepository.existsByTakipciIdAndTakipEdilenId` → `follows` (zaten takip ediyor mu)
  - **Repository:** `TakipRepository.save(takip)` → `follows` (INSERT)
- **Service:** `TakipService.getTakipciSayisi(id)` → `TakipRepository.gorunenTakipciSayisi` → `follows` + `users`
- **Sonuç:** JSON `{takipEdiliyorMu: true, takipciSayisi}`

**"Takipten Çık"**: `DELETE /api/users/{id}/follow`
- **Controller:** `KullaniciRestController.kullaniciTakiptenCik(id)`
- **Service:** `TakipService.kullaniciTakiptenCik(takipciId, hedefId)`
  - **Repository:** `TakipRepository.existsByTakipciIdAndTakipEdilenId` → `follows`
  - **Repository:** `TakipRepository.deleteByTakipciIdAndTakipEdilenId` → `follows` (DELETE)
- **Service:** `TakipService.getTakipciSayisi(id)` → `TakipRepository.gorunenTakipciSayisi`

---

## 15. Hata sayfası (`error.html`)

**"Akışa Dön"**: `GET /` → **S1**

API (`@RestController`) hatalarını `GenelHataYoneticisi` (`@RestControllerAdvice`) yakalar ve JSON döner (`{basarili:false, mesaj}`): `KaynakBulunamadiException` → 404, `ErisimEngellendiException` → 403, `YetkisizException` → 401, `HataliIstekException` → 400. Sayfa açan `@Controller`'larda bir hata olursa Spring Boot'un varsayılan hata mekanizması `error.html` sayfasını gösterir.

---

## 16. Butonsuz çalışan arka plan işi

**`EtkinlikZamanlayici.etkinlikDurumlariniGuncelle()`**: kimse tıklamadan her 30 saniyede bir çalışır (`@Scheduled`).
- **Repository:** `GrupEtkinligiRepository.findByDurumIn(PLANNED, ACTIVE)` → `group_events`
- Her biri için **Service:** `GrupEtkinligiService.durumuGuncelle(etkinlik)`: saati gelen etkinliği ACTIVE yapar, süresi dolanı COMPLETED yapar (`save` + sohbete sistem mesajı).

**`GuvenlikTemizleyici.bitenleriSil()`**: 15 dakikada bir, 24 saati dolan acil durum uyarılarını, 90 günü dolan basılan yerleri ve biten konum paylaşımlarını siler.

---

## 17. Kodda olup hiçbir butonun kullanmadığı API'ler

Bunlar çalışıyor ama arayüzden çağrılmıyor (Postman ile denenebilir; sunumda "ileride mobil uygulama için" diye anlatılabilir):

| Adres | Controller.metot | Service / Repository |
|---|---|---|
| `GET /api/auth/me` | `AuthRestController.getMevcutKullanici` | `AuthService.kullaniciGerekli` |
| `GET /api/activities/my` | `AktiviteRestController.getAktivitelerim` | `AktiviteService.getKullaniciAktiviteleri` → `AktiviteRepository.findByKullaniciIdOrderByTamamlanmaZamaniDesc` |
| `GET /api/activities/{id}` | `AktiviteRestController.getAktiviteById` | `AktiviteService.getSahipOlunanAktivite` → `AktiviteRepository.findById` |
| `DELETE /api/activities/{id}` | `AktiviteRestController.sil` | `AktiviteService.aktiviteSil` → `AktiviteRepository.delete` |
| `GET /api/events` | `GrupEtkinligiRestController.getEtkinlikler` | `GrupEtkinligiService.getTumEtkinlikler` → `GrupEtkinligiRepository.findAllByOrderBy...` |
| `GET /api/events/{id}` | `GrupEtkinligiRestController.getEtkinlikById` | `GrupEtkinligiService.getEtkinlikById` → `findById` |
| `GET /api/routes` | `RotaRestController.getRotalarim` | `RotaService.getKullaniciRotalari` → `RotaRepository.findByKullaniciIdOrderBy...` |
| `GET /api/routes/{id}` | `RotaRestController.getRotaById` | `RotaService.getSahipOlunanRota` → `RotaRepository.findById` |
| `GET /api/posts` | `PostRestController.getPostlar` | `PostService.getAkisParcasi` (adet verilirse) ya da `getAkis` → `PostRepository` |
| `GET /api/posts/{id}` | `PostRestController.getPostById` | `PostService.getPostById` → `PostRepository.findById` |
| `GET /api/comments/post/{postId}` | `YorumRestController.getPostYorumlari` | (service yok) `YorumRepository.findByPostIdOrderByOlusturulmaZamaniAsc` |
| `GET /api/users/{id}/profile` | `KullaniciRestController.getKullaniciProfili` | `KullaniciService.idIleBul`, `TakipService`, `AktiviteRepository.sum...`, `RotaRepository` |
| `GET /api/users/{id}/activities` | `KullaniciRestController.getKullaniciAktiviteleri` | `AktiviteService.getProfilAktiviteleri` → `AktiviteRepository.findByKullaniciIdOrderBy...` |
| `GET /api/users/{id}/routes` | `KullaniciRestController.getKullaniciRotalari` | `RotaService.getProfilRotalari` → `RotaRepository.findByKullaniciIdAnd...` |
| `GET /api/users/{id}/statistics` | `KullaniciRestController.getKullaniciIstatistikleri` | `PremiumService.getProfilIstatistikleri` → `AktiviteRepository.findByKullaniciIdOrderBy...` |
| `GET /api/users/feed/following` | `KullaniciRestController.getTakipAkisi` | `TakipService.getTakipAkisi` → `TakipRepository.findTakipEdilenKullaniciIdleri` + `PostRepository.findAllByOrderByOlusturulmaZamaniDesc` |
| `GET /api/database/status` | `VeritabaniController.getVeritabaniDurumu` | (service yok) 4 repository'nin `count()`'u |

---

## 18. Premium (`premium.html`)

Fiyat ve süre `application.properties` içindedir: `keepup.premium.fiyat=1.00`, `keepup.premium.sure-gun=30`. Ödeme **iyzico Ödeme Formu** ile alınır; anahtarlar `gizli.properties` dosyasındadır, anahtar yoksa satış kapalıdır.

Üyelik `users.premium_until` sütununda tutulur. `Kullanici.isPremiumMu()` bu tarihin gelecekte olup olmadığına bakar; süre dolunca üyelik kendiliğinden biter. Rozet `layout.html` içindeki `premiumRozet` parçasıdır.

**Sayfanın açılması**: `GET /premium` (giriş gerekmez)
- **Controller:** `PremiumController.premiumSayfasi(odeme, model)`
- **Service:** `PremiumService.getOdemeler(ben)` → `PremiumOdemeRepository` → `premium_orders`

**"iyzico ile Öde"**: `POST /api/premium/buy`
- **Controller:** `PremiumRestController.odemeBaslat(bilgi, istek)`
- **Service:** `PremiumService.odemeBaslat(kullanici, bilgi, ip)`
  - **Repository:** `PremiumOdemeRepository.save` → `premium_orders` (INSERT, durum BEKLIYOR)
  - **Service:** `IyzicoService.odemeSayfasiAc()` → iyzico'dan ödeme sayfası adresi ve token alır. TC kimlik no ve adres yalnızca iyzico'ya gider, kaydedilmez.
- **Sonuç:** tarayıcı iyzico'nun sayfasına gider, kart bilgisi orada girilir. Üyelik henüz AÇILMAZ.

**Ödeme bitince iyzico'nun geri göndermesi**: `POST /premium/odeme-sonucu`
- **Controller:** `PremiumController.odemeSonucu(token)`
- **Service:** `PremiumService.sonucuIsle(token)`
  - `IyzicoService.sonucuSorgula(token)`: gerçek sonucu iyzico'ya sorar, imzayı doğrular.
  - **Repository:** `PremiumOdemeRepository.kilitleyerekBul(token)` → tutar ve sipariş no uyuyorsa durum BASARILI
  - **Repository:** `KullaniciRepository.kilitleyerekBul(id)` → `users.premium_until` 30 gün uzar
- Aynı `sonucuIsle` metodunu iki yer daha çağırır: iyzico bildirimi (`POST /api/premium/iyzico-webhook`) ve kullanıcı sayfayı kapattıysa her 5 dakikada bir çalışan `OdemeZamanlayici`. Kaç kez çağrılırsa çağrılsın süre bir kez eklenir.

**Tema seçme**: `PUT /api/premium/theme`
- **JS:** `temaSec(buton)`
- **Controller:** `PremiumRestController.temaSec(istek)`
- **Service:** `PremiumService.temaSec(kullanici, tema)`: Premium değilse 403. `KullaniciRepository.findById` + `save` → `users.profile_theme`

**Profil → "📊 İstatistikler" sekmesi**: veriler S3 açılırken yüklenir.
- **Service:** `PremiumService.getIstatistikler(kullanici)` → `AktiviteRepository.findByKullaniciIdOrderByTamamlanmaZamaniDesc` → `activities`

**Profil → Rotalarım → "📥 GPX"**: `GET /routes/{id}/gpx`
- **Controller:** `PremiumController.gpxIndir(id)`: Premium değilse `/premium` sayfasına yönlendirir.
- **Service:** `RotaService.getSahipOlunanRota()` (senin mi) → `GpxService.rotadanGpx(rota)` → `.gpx` dosyası

---

## Sunumda dikkat çekebileceğin 3 nokta

1. **Katmanlar her zaman aynı sırada:** Controller isteği alır ve kimin yaptığını sorar (`AuthService`), Service kuralları uygular (sahibi mi, boş mu, geçmiş tarih mi), Repository sadece veritabanı işini yapar.
2. **Bazı yerlerde controller service'i atlayıp repository'yi direkt çağırıyor:** `AnasayfaController.profiliDoldur` (`AktiviteRepository.sum...`), `KullaniciRestController.getKullaniciProfili`, `YorumRestController.getPostYorumlari`, `VeritabaniController.getVeritabaniDurumu`. Hoca sorarsa: "sadece okuma ve basit sayım olduğu için" denebilir; daha temiz olanı bunları da service'e taşımaktır.
3. **Veritabanına gitmeyen iki özel durum:** canlı konumlar bellekte (`CanliKonumService`), yüklenen fotoğraflar diskte (`DosyaDepolamaService`) tutulur.
