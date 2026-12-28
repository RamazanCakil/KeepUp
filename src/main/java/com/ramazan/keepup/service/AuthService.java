package com.ramazan.keepup.service;

import com.ramazan.keepup.exception.GirisEngeliException;
import com.ramazan.keepup.config.JwtKimlikDogrulamaFiltresi;
import com.ramazan.keepup.config.SaticiBilgileri;
import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.data_transfer.AuthYaniti;
import com.ramazan.keepup.data_transfer.GirisIstegi;
import com.ramazan.keepup.data_transfer.KayitIstegi;
import com.ramazan.keepup.exception.ErisimEngellendiException;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.exception.YetkisizException;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.repository.KullaniciRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final KullaniciRepository kullaniciRepository;
    private final PasswordEncoder sifreKodlayici;
    private final TokenService tokenService;
    private final DenemeSinirlayici denemeSinirlayici;
    private final EpostaDogrulamaService epostaDogrulamaService;
    private final IkiAdimService ikiAdimService;
    private final HesapSilmeService hesapSilmeService;

    /** Doluysa yalnızca bu kodu bilenler üye olabilir */
    @Value("${keepup.kayit.davet-kodu:}")
    private String davetKodu;

    public boolean davetGerekliMi() {
        return !davetKodu.isBlank();
    }

    /** Hesabı açar. E-posta doğrulaması açıksa oturum açılmaz (null döner), adrese bağlantı gönderilir. */
    @Transactional
    public AuthYaniti kayitOl(KayitIstegi istek, String ip) {
        // Mobil operatörlerde çok kişi aynı IP'yi paylaşır, o yüzden sınır düşük tutulmadı
        denemeSinirlayici.kontrolEt("kayit:" + ip, 20);
        sifreUzunlugunuKontrolEt(istek.getSifre());
        String temizKullaniciAdi = istek.getKullaniciAdi().trim().toLowerCase().replaceAll("\\s+", "");
        if (!temizKullaniciAdi.matches("[a-z0-9._ğüşöçı-]{3,50}")) {
            throw new HataliIstekException("Kullanıcı adı yalnızca harf, rakam, nokta, alt çizgi ve tire içerebilir.");
        }
        String email = istek.getEmail().trim().toLowerCase();
        String adresAnahtari = "kayit-adres:" + email;
        denemeSinirlayici.kontrolEt(adresAnahtari, 5); // kimsenin posta kutusu doldurulmasın
        davetKodunuKontrolEt(istek.getDavetKodu(), ip);
        kullaniciRepository.findByEmail(email).ifPresent(eski -> {
            // Onaylanmamış hesap adresi kilitlemesin: adresin gerçek sahibi her zaman yeniden kayıt olabilir
            if (!hesapSilmeService.dogrulanmamisiSil(eski.getId())) {
                throw new HataliIstekException("Bu e-posta adresi ile kayıtlı bir hesap zaten var.");
            }
        });
        if (kullaniciRepository.existsByKullaniciAdi(temizKullaniciAdi)) {
            throw new HataliIstekException("Bu kullanıcı adı zaten alınmış: " + temizKullaniciAdi);
        }
        boolean dogrulamaGerekli = epostaDogrulamaService.isAcik();

        Kullanici kullanici = Kullanici.builder()
                .kullaniciAdi(temizKullaniciAdi)
                .adSoyad(istek.getAdSoyad().trim())
                .email(email)
                .sifre(sifreKodlayici.encode(istek.getSifre()))
                .bio(istek.getBio())
                .konum(istek.getKonum())
                .rol("USER")
                .aydinlatmaZamani(LocalDateTime.now())
                .kosullarKabulZamani(LocalDateTime.now())
                .kosullarSurumu(SaticiBilgileri.METIN_SURUMU)
                .yasBeyanZamani(LocalDateTime.now())
                .epostaDogrulanmadi(dogrulamaGerekli)
                .olusturulmaZamani(LocalDateTime.now())
                .build();
        kullanici = kullaniciRepository.saveAndFlush(kullanici);
        denemeSinirlayici.say("kayit:" + ip, Duration.ofHours(1));
        denemeSinirlayici.say(adresAnahtari, Duration.ofHours(1));
        if (!dogrulamaGerekli) return yanitaDonustur(kullanici, false);
        epostaDogrulamaService.baglantiGonder(kullanici);
        return null;
    }

    /** Şifre denemeleri sınırlıdır: 15 dakikada bir IP'den toplam 50, aynı hesaba 10 yanlış deneme. */
    public AuthYaniti login(GirisIstegi istek, String ip) {
        String sorgu = istek.getKullaniciAdiVeyaEmail().trim().toLowerCase();
        String ipAnahtari = "giris:" + ip, hesapAnahtari = "giris:" + ip + ":" + sorgu;
        denemeSinirlayici.kontrolEt(ipAnahtari, 50);
        denemeSinirlayici.kontrolEt(hesapAnahtari, 10);
        try {
            AuthYaniti yanit = sifreyiDogrula(istek, sorgu);
            denemeSinirlayici.sifirla(hesapAnahtari);
            return yanit;
        } catch (YetkisizException e) {
            denemeSinirlayici.say(ipAnahtari, Duration.ofMinutes(15));
            denemeSinirlayici.say(hesapAnahtari, Duration.ofMinutes(15));
            throw e;
        }
    }

    private AuthYaniti sifreyiDogrula(GirisIstegi istek, String sorgu) {

        Kullanici kullanici = kullaniciRepository.findByKullaniciAdi(sorgu)
                .or(() -> kullaniciRepository.findByEmail(sorgu))
                .orElseThrow(() -> new YetkisizException("Kullanıcı adı/e-posta veya şifre hatalı."));

        if (kullanici.getSifre() == null || !sifreKodlayici.matches(istek.getSifre(), kullanici.getSifre())) {
            throw new YetkisizException("Kullanıcı adı/e-posta veya şifre hatalı.");
        }
        if (kullanici.getAskiyaAlinmaZamani() != null) {
            throw new ErisimEngellendiException("Hesabın, kurallara aykırı içerik nedeniyle askıya alındı. İtiraz için Hakkımızda sayfasındaki adrese yazabilirsin.");
        }
        if (kullanici.isDogrulamaBekliyor()) {
            throw new GirisEngeliException(GirisEngeliException.Neden.EPOSTA_DOGRULANMADI,
                    "Önce e-posta adresini doğrula. Kayıt olurken gönderdiğimiz bağlantıyı aç; spam klasörüne de bak.");
        }
        boolean ikiAdimli = kullanici.getTotpAnahtari() != null;
        boolean onayGerekli = !SaticiBilgileri.METIN_SURUMU.equals(kullanici.getKosullarSurumu()) || kullanici.getYasBeyanZamani() == null;
        if (onayGerekli && !(Boolean.TRUE.equals(istek.getKosullarKabul()) && Boolean.TRUE.equals(istek.getOnSekizYasinda()))) {
            throw new GirisEngeliException(GirisEngeliException.Neden.KOSULLAR_ONAYLANMADI,
                    "Kullanım koşulları güncellendi. Devam etmek için aşağıdaki iki kutuyu işaretle.");
        }
        if (ikiAdimli) ikiAdimService.koduDogrula(kullanici, istek.getKod());
        if (onayGerekli) kullaniciRepository.kosullariOnayla(kullanici.getId(), SaticiBilgileri.METIN_SURUMU, LocalDateTime.now());
        return yanitaDonustur(kullanici, ikiAdimli);
    }

    /** E-postadaki bağlantıyı ve şifreyi doğrular, hesabı açar ve oturum başlatır. */
    public AuthYaniti epostaDogrula(String token, String sifre, String ip) {
        return yanitaDonustur(epostaDogrulamaService.dogrula(token, sifre, ip), false);
    }

    /** Oturum iki adımlı girişle açılmış bir yönetici oturumu mu? */
    public boolean yoneticiOturumuMu() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(y -> JwtKimlikDogrulamaFiltresi.YONETICI.equals(y.getAuthority()));
    }

    /** Oturum açmış kullanıcı, yoksa null. */
    public Kullanici mevcutKullaniciVeyaNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Kullanici kullanici) {
            return kullanici;
        }
        return null;
    }

    /** Oturum açmış kullanıcı; yoksa 401 hatası fırlatır. */
    public Kullanici kullaniciGerekli() {
        Kullanici kullanici = mevcutKullaniciVeyaNull();
        if (kullanici == null) {
            throw new YetkisizException("Bu işlem için giriş yapmalısınız.");
        }
        return kullanici;
    }

    private void davetKodunuKontrolEt(String girilen, String ip) {
        String beklenen = davetKodu.trim();
        if (beklenen.isEmpty()) return;
        String anahtar = "davet:" + ip;
        denemeSinirlayici.kontrolEt(anahtar, 10);
        if (girilen != null && MessageDigest.isEqual(beklenen.getBytes(StandardCharsets.UTF_8), girilen.trim().getBytes(StandardCharsets.UTF_8))) return;
        denemeSinirlayici.say(anahtar, Duration.ofHours(1));
        throw new HataliIstekException("KeepUp şu an yalnızca davetle üye kabul ediyor. Davet kodunu kontrol et.");
    }

    /** BCrypt en fazla 72 bayt işler; Türkçe harfler 2 bayttır. */
    static void sifreUzunlugunuKontrolEt(String sifre) {
        if (sifre.getBytes(StandardCharsets.UTF_8).length > 72) throw new HataliIstekException("Şifre çok uzun.");
    }

    private AuthYaniti yanitaDonustur(Kullanici kullanici, boolean ikiAdimli) {
        return AuthYaniti.builder()
                .token(tokenService.uret(kullanici, ikiAdimli))
                .tokenTuru("Bearer")
                .kullaniciId(kullanici.getId())
                .kullaniciAdi(kullanici.getKullaniciAdi())
                .adSoyad(kullanici.getAdSoyad())
                .email(kullanici.getEmail())
                .avatarUrl(kullanici.getAvatarUrl())
                .rol(kullanici.getRol())
                .build();
    }
}
