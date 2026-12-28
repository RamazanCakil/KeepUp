package com.ramazan.keepup.service;

import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.exception.ErisimEngellendiException;
import com.ramazan.keepup.exception.GirisEngeliException;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.repository.KullaniciRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Map;
import java.util.OptionalLong;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Yönetici hesabının iki adımlı girişi: şifreden sonra telefondaki uygulamanın ürettiği kod da istenir.
 * Yönetici araçları (şikayetler, veritabanı) ancak bu kurulduktan sonra açılır.
 */
@Service
@RequiredArgsConstructor
public class IkiAdimService {

    private static final Duration CEYREK = Duration.ofMinutes(15), KURULUM_SURESI = Duration.ofMinutes(10);

    private final KullaniciRepository kullaniciRepository;
    private final PasswordEncoder sifreKodlayici;
    private final TotpService totpService;
    private final TokenService tokenService;
    private final DenemeSinirlayici denemeSinirlayici;
    private final EpostaService epostaService;

    private record Bekleyen(String anahtar, long bitis) {}

    /** Karekodu gösterilmiş ama henüz kodla onaylanmamış kurulumlar */
    private final Map<Long, Bekleyen> bekleyenler = new ConcurrentHashMap<>();

    public record Kurulum(String anahtar, String karekod) {}

    /** Şifreyi (telefon değişiyorsa eski kodu da) yeniden sorar, yeni anahtar üretir. */
    public Kurulum baslat(Kullanici ben, String sifre, String eskiKod) {
        yoneticiOlmali(ben);
        String sayac = "iki-adim-sifre:" + ben.getId();
        denemeSinirlayici.kontrolEt(sayac, 5);
        if (!sifreKodlayici.matches(sifre, ben.getSifre())) {
            denemeSinirlayici.say(sayac, CEYREK);
            throw new HataliIstekException("Şifre hatalı.");
        }
        if (ben.getTotpAnahtari() != null) koduDogrula(ben, eskiKod);
        String anahtar = totpService.anahtarUret();
        bekleyenler.put(ben.getId(), new Bekleyen(anahtar, System.currentTimeMillis() + KURULUM_SURESI.toMillis()));
        return new Kurulum(anahtar, totpService.karekod(anahtar, ben.getKullaniciAdi()));
    }

    /** Telefon doğru kodu üretiyorsa kurulumu bitirir. Diğer cihazlardaki oturumlar kapanır; bu tarayıcı için yeni oturum döner. */
    @Transactional
    public String onayla(Kullanici ben, String kod) {
        yoneticiOlmali(ben);
        String sayac = "iki-adim-kurulum:" + ben.getId();
        denemeSinirlayici.kontrolEt(sayac, 10);
        Bekleyen b = bekleyenler.get(ben.getId());
        if (b == null || b.bitis() < System.currentTimeMillis()) throw new HataliIstekException("Kurulumun süresi doldu. Baştan başla.");
        OptionalLong adim = totpService.eslesenAdim(b.anahtar(), kod);
        if (adim.isEmpty()) {
            denemeSinirlayici.say(sayac, CEYREK);
            throw new HataliIstekException("Kod doğru değil. Uygulamadaki güncel kodu yaz ve telefonunun saatinin otomatik ayarlı olduğundan emin ol.");
        }
        Kullanici kayit = kullaniciRepository.kilitleyerekBul(ben.getId()).orElseThrow();
        kayit.setTotpAnahtari(b.anahtar());
        kayit.setTotpSonAdim(adim.getAsLong());
        bekleyenler.remove(ben.getId());
        epostaService.gonder(kayit.getEmail(), "KeepUp iki adımlı giriş kuruldu", """
                Merhaba,

                @%s yönetici hesabında iki adımlı giriş kuruldu. Bundan sonra girişte telefondaki kod da sorulacak.
                Bunu sen yapmadıysan hemen şifreni yenile ve sunucudaki kayıtları kontrol et.

                KeepUp
                """.formatted(kayit.getKullaniciAdi()));
        return tokenService.uret(kayit, true);
    }

    /** Girişte ya da yeniden kurulumda telefondaki kodu doğrular. Bir kod yalnızca bir kez kullanılabilir. */
    public void koduDogrula(Kullanici k, String kod) {
        if (kod == null || kod.isBlank()) {
            throw new GirisEngeliException(GirisEngeliException.Neden.IKI_ADIM, "Telefonundaki doğrulama uygulamasında yazan 6 haneli kodu gir.");
        }
        String sayac = "iki-adim-kod:" + k.getId(); // farklı IP'lerden denense de hesap başına sınır
        denemeSinirlayici.kontrolEt(sayac, 10);
        OptionalLong adim = totpService.eslesenAdim(k.getTotpAnahtari(), kod);
        if (adim.isEmpty() || kullaniciRepository.totpKodunuKullan(k.getId(), adim.getAsLong()) == 0) {
            denemeSinirlayici.say(sayac, CEYREK);
            throw new GirisEngeliException(GirisEngeliException.Neden.IKI_ADIM, "Kod doğru değil ya da daha önce kullanıldı. Uygulamadaki yeni kodu bekleyip tekrar dene.");
        }
        denemeSinirlayici.sifirla(sayac);
    }

    private static void yoneticiOlmali(Kullanici k) {
        if (!"ADMIN".equals(k.getRol())) throw new ErisimEngellendiException("İki adımlı giriş yalnızca yönetici hesabı içindir.");
    }
}
