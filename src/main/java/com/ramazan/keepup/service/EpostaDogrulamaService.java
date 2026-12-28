package com.ramazan.keepup.service;

import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.repository.KullaniciRepository;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

/** Kayıtta yazılan e-posta adresinin gerçekten o kişinin olduğunu bağlantı göndererek doğrular. */
@Service
@RequiredArgsConstructor
public class EpostaDogrulamaService {

    /** Bu sürede onaylanmayan hesap silinir (scheduler/HesapTemizleyici) */
    public static final Duration SILINME_SURESI = Duration.ofDays(2);

    private static final Duration SAAT = Duration.ofHours(1);

    private final KullaniciRepository kullaniciRepository;
    private final PasswordEncoder sifreKodlayici;
    private final TokenService tokenService;
    private final DenemeSinirlayici denemeSinirlayici;
    private final EpostaService epostaService;

    @Value("${keepup.site-url:http://localhost:8080}")
    private String siteUrl;

    /** Yalnızca e-posta ayarı olmayan deneme sunucusunda kapatılır; yayin profili kapalıyken açılmaz. */
    @Getter
    @Value("${keepup.eposta-dogrulama:true}")
    private boolean acik;

    public void baglantiGonder(Kullanici k) {
        epostaService.gonder(k.getEmail(), "KeepUp e-posta adresini doğrula", """
                Merhaba,

                Bu adresle @%s kullanıcı adlı bir KeepUp hesabı açıldı. Hesabını kullanmaya başlamak için adresini bu bağlantıdan doğrula:

                %s/eposta-dogrula#%s

                Bağlantı %d saat geçerlidir. Açılan sayfada kayıt olurken belirlediğin şifre sorulur.
                Bu hesabı sen açmadıysan hiçbir şey yapma: doğrulanmayan hesap %d gün içinde silinir.

                KeepUp
                """.formatted(k.getKullaniciAdi(), siteUrl.trim().replaceAll("/+$", ""), tokenService.dogrulamaTokeniUret(k),
                TokenService.DOGRULAMA_SURESI.toHours(), SILINME_SURESI.toDays()));
    }

    /** Hesap yoksa ya da zaten doğrulanmışsa da hata vermez; yoksa kimin üye olduğu buradan öğrenilebilirdi. */
    public void yenidenGonder(String kullaniciAdiVeyaEmail, String ip) {
        String ipAnahtari = "dogrulama:" + ip;
        denemeSinirlayici.kontrolEt(ipAnahtari, 20);
        denemeSinirlayici.say(ipAnahtari, SAAT);
        String sorgu = kullaniciAdiVeyaEmail.trim().toLowerCase();
        kullaniciRepository.findByKullaniciAdi(sorgu).or(() -> kullaniciRepository.findByEmail(sorgu))
                .filter(Kullanici::isDogrulamaBekliyor)
                .ifPresent(k -> {
                    String hesapAnahtari = "dogrulama-hesap:" + k.getEmail();
                    denemeSinirlayici.kontrolEt(hesapAnahtari, 5); // kimsenin posta kutusu doldurulmasın
                    denemeSinirlayici.say(hesapAnahtari, SAAT);
                    baglantiGonder(k);
                });
    }

    /**
     * Bağlantı ve şifre birlikte doğruysa hesabı açar. Şifre de sorulur, çünkü başkası senin adresinle hesap açmış olabilir:
     * yalnızca bağlantıya tıklamak yetseydi, şifresini onun bildiği bir hesabı kendi adresinle onaylamış olurdun.
     */
    @Transactional
    public Kullanici dogrula(String token, String sifre, String ip) {
        String ipAnahtari = "eposta-dogrula:" + ip;
        denemeSinirlayici.kontrolEt(ipAnahtari, 30);
        denemeSinirlayici.say(ipAnahtari, SAAT);
        Kullanici k = tokenService.baglantidakiKullanici(token)
                .flatMap(kullaniciRepository::kilitleyerekBul)
                .filter(x -> tokenService.dogrulamaTokeniGecerliMi(token, x))
                .orElseThrow(() -> new HataliIstekException("Bu bağlantı geçersiz ya da süresi dolmuş. Giriş sayfasından yeni bağlantı iste ya da yeniden kayıt ol."));
        if (!k.isDogrulamaBekliyor()) throw new HataliIstekException("Bu adres zaten doğrulanmış. Giriş yapabilirsin.");
        if (!sifreKodlayici.matches(sifre, k.getSifre())) {
            throw new HataliIstekException("Şifre hatalı. Kayıt olurken belirlediğin şifreyi yaz.");
        }
        k.setEpostaDogrulanmadi(false);
        return k;
    }
}
