package com.ramazan.keepup.service;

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
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final KullaniciRepository kullaniciRepository;
    private final PasswordEncoder sifreKodlayici;
    private final TokenService tokenService;
    private final DenemeSinirlayici denemeSinirlayici;

    @Transactional
    public AuthYaniti kayitOl(KayitIstegi istek, String ip) {
        // Mobil operatörlerde çok kişi aynı IP'yi paylaşır, o yüzden sınır düşük tutulmadı
        denemeSinirlayici.kontrolEt("kayit:" + ip, 20);
        sifreUzunlugunuKontrolEt(istek.getSifre());
        String temizKullaniciAdi = istek.getKullaniciAdi().trim().toLowerCase().replaceAll("\\s+", "");
        if (!temizKullaniciAdi.matches("[a-z0-9._ğüşöçı-]{3,50}")) {
            throw new HataliIstekException("Kullanıcı adı yalnızca harf, rakam, nokta, alt çizgi ve tire içerebilir.");
        }
        if (kullaniciRepository.existsByKullaniciAdi(temizKullaniciAdi)) {
            throw new HataliIstekException("Bu kullanıcı adı zaten alınmış: " + temizKullaniciAdi);
        }
        String email = istek.getEmail().trim().toLowerCase();
        if (kullaniciRepository.findByEmail(email).isPresent()) {
            throw new HataliIstekException("Bu e-posta adresi ile kayıtlı bir hesap zaten var.");
        }

        Kullanici kullanici = Kullanici.builder()
                .kullaniciAdi(temizKullaniciAdi)
                .adSoyad(istek.getAdSoyad().trim())
                .email(email)
                .sifre(sifreKodlayici.encode(istek.getSifre()))
                .bio(istek.getBio())
                .konum(istek.getKonum())
                .rol("USER")
                .aydinlatmaZamani(LocalDateTime.now())
                .olusturulmaZamani(LocalDateTime.now())
                .build();

        AuthYaniti yanit = yanitaDonustur(kullaniciRepository.save(kullanici));
        denemeSinirlayici.say("kayit:" + ip, Duration.ofHours(1));
        return yanit;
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
        return yanitaDonustur(kullanici);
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

    /** BCrypt en fazla 72 bayt işler; Türkçe harfler 2 bayttır. */
    static void sifreUzunlugunuKontrolEt(String sifre) {
        if (sifre.getBytes(StandardCharsets.UTF_8).length > 72) throw new HataliIstekException("Şifre çok uzun.");
    }

    private AuthYaniti yanitaDonustur(Kullanici kullanici) {
        return AuthYaniti.builder()
                .token(tokenService.uret(kullanici))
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
