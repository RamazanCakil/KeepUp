package com.ramazan.keepup.service;

import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.model.Kullanici;
import com.ramazan.keepup.repository.KullaniciRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

/** "Şifremi unuttum": e-postayla tek kullanımlık bağlantı gönderir ve o bağlantıyla yeni şifre belirletir. */
@Service
@RequiredArgsConstructor
public class SifreSifirlamaService {

    private static final Duration SAAT = Duration.ofHours(1);

    private final KullaniciRepository kullaniciRepository;
    private final PasswordEncoder sifreKodlayici;
    private final TokenService tokenService;
    private final DenemeSinirlayici denemeSinirlayici;
    private final EpostaService epostaService;

    @Value("${keepup.site-url:http://localhost:8080}")
    private String siteUrl;

    /** Adres kayıtlı değilse de hata vermez; yoksa kimin üye olduğu buradan öğrenilebilirdi. */
    public void baglantiGonder(String email, String ip) {
        String adres = email.trim().toLowerCase();
        String ipAnahtari = "sifirla:" + ip, adresAnahtari = "sifirla-adres:" + adres;
        denemeSinirlayici.kontrolEt(ipAnahtari, 20);
        denemeSinirlayici.kontrolEt(adresAnahtari, 5); // kimsenin posta kutusu doldurulmasın
        denemeSinirlayici.say(ipAnahtari, SAAT);
        denemeSinirlayici.say(adresAnahtari, SAAT);

        kullaniciRepository.findByEmail(adres).ifPresent(k -> epostaService.gonder(k.getEmail(), "KeepUp şifreni yenile", """
                Merhaba,

                @%s kullanıcı adlı KeepUp hesabın için yeni şifre belirleme isteği aldık. Yeni şifreni bu bağlantıdan belirleyebilirsin:

                %s/sifre-yenile#%s

                Bağlantı %d dakika geçerlidir ve bir kez kullanılabilir.
                Bu isteği sen yapmadıysan bu e-postayı dikkate alma, şifren değişmez.

                KeepUp
                """.formatted(k.getKullaniciAdi(), siteUrl.trim().replaceAll("/+$", ""),
                tokenService.sifirlamaTokeniUret(k), TokenService.SIFIRLAMA_SURESI.toMinutes())));
    }

    @Transactional
    public void yeniSifreBelirle(String token, String yeniSifre, String ip) {
        denemeSinirlayici.kontrolEt("sifre-yenile:" + ip, 30);
        denemeSinirlayici.say("sifre-yenile:" + ip, SAAT);
        AuthService.sifreUzunlugunuKontrolEt(yeniSifre);

        // Satır kilitlenir: aynı bağlantı aynı anda iki kez kullanılamaz
        Kullanici kullanici = tokenService.baglantidakiKullanici(token)
                .flatMap(kullaniciRepository::kilitleyerekBul)
                .filter(k -> tokenService.sifirlamaTokeniGecerliMi(token, k))
                .orElseThrow(() -> new HataliIstekException("Bu bağlantı geçersiz ya da süresi dolmuş. Yeni bir bağlantı iste."));
        kullanici.setSifre(sifreKodlayici.encode(yeniSifre));
        kullanici.setEpostaDogrulanmadi(false); // bağlantıyı açabildiğine göre adres onun

        // Şifresini unutan üye önceki yanlış denemeleri yüzünden beklemesin
        denemeSinirlayici.sifirla("giris:" + ip + ":" + kullanici.getKullaniciAdi());
        denemeSinirlayici.sifirla("giris:" + ip + ":" + kullanici.getEmail());
    }
}
