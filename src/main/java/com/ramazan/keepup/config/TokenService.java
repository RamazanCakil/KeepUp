package com.ramazan.keepup.config;

import com.ramazan.keepup.model.Kullanici;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

/**
 * İmzalı oturum token'ı üretir ve doğrular.
 *
 * Format:  base64url(kullaniciId:kullaniciAdi:expiresEpochSec:sifreIzi:ikiAdim) + "." + base64url(HMAC-SHA256)
 * İmza sayesinde token elle üretilemez / başka kullanıcıya çevrilemez.
 * sifreIzi şifre değişince ya da iki adımlı giriş kurulunca değişir; böylece eski oturumların hepsi kapanır.
 * ikiAdim, girişte telefondaki kod da sorulduysa 1'dir; yönetici yetkisi yalnızca bu oturumlara verilir.
 */
@Component
@Slf4j
public class TokenService {

    public static final String CEREZ_ADI = "keepup_token";
    public static final Duration GECERLILIK_SURESI = Duration.ofDays(7);

    public static final Duration SIFIRLAMA_SURESI = Duration.ofMinutes(30);

    public static final Duration DOGRULAMA_SURESI = Duration.ofHours(24);

    private final byte[] gizliAnahtar;

    public TokenService(@Value("${keepup.auth.secret:}") String gizliAnahtar) {
        if (gizliAnahtar.isBlank()) {
            // Koda yazılı sabit bir anahtar olsaydı kodu gören herkes başkasının oturumunu üretebilirdi
            log.warn("keepup.auth.secret girilmemiş: geçici anahtar üretildi, uygulama her yeniden başladığında herkesin oturumu kapanır (gizli.properties)");
            this.gizliAnahtar = new byte[32];
            new SecureRandom().nextBytes(this.gizliAnahtar);
        } else {
            this.gizliAnahtar = gizliAnahtar.trim().getBytes(StandardCharsets.UTF_8);
        }
    }

    public String uret(Kullanici kullanici, boolean ikiAdimli) {
        long bitisZamani = Instant.now().plus(GECERLILIK_SURESI).getEpochSecond();
        String payload = kullanici.getId() + ":" + kullanici.getKullaniciAdi() + ":" + bitisZamani + ":" + sifreIzi(kullanici) + ":" + (ikiAdimli ? 1 : 0);
        String kodlanmis = b64(payload.getBytes(StandardCharsets.UTF_8));
        return kodlanmis + "." + b64(imzala(kodlanmis));
    }

    /** İmzası ve süresi geçerliyse token içindeki bilgileri döndürür. */
    public Optional<Oturum> dogrula(String token) {
        try {
            int nokta = token.indexOf('.');
            if (nokta <= 0) return Optional.empty();
            String kodlanmis = token.substring(0, nokta);
            byte[] verilenImza = Base64.getUrlDecoder().decode(token.substring(nokta + 1));
            if (!MessageDigest.isEqual(verilenImza, imzala(kodlanmis))) return Optional.empty();

            String payload = new String(Base64.getUrlDecoder().decode(kodlanmis), StandardCharsets.UTF_8);
            String[] parcalar = payload.split(":");
            // 4 parçalı olanlar bu özellikten önce açılmış oturumlardır
            if (parcalar.length != 4 && parcalar.length != 5) return Optional.empty();
            if (Long.parseLong(parcalar[2]) < Instant.now().getEpochSecond()) return Optional.empty();
            return Optional.of(new Oturum(Long.parseLong(parcalar[0]), parcalar[3], parcalar.length == 5 && parcalar[4].equals("1")));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public record Oturum(Long kullaniciId, String sifreIzi, boolean ikiAdimli) {}

    /** Oturum açıldıktan sonra şifre değiştiyse false. */
    public boolean oturumGecerliMi(Oturum oturum, Kullanici kullanici) {
        return oturum.sifreIzi().equals(sifreIzi(kullanici));
    }

    private String sifreIzi(Kullanici kullanici) {
        String totp = kullanici.getTotpAnahtari() != null ? "|" + kullanici.getTotpAnahtari() : "";
        return b64(imzala("oturum|" + kullanici.getSifre() + totp)).substring(0, 16);
    }

    /**
     * Şifre sıfırlama bağlantısının anahtarı: kullaniciId.bitis.imza
     * İmzaya mevcut şifrenin özeti de katılır, bu yüzden şifre bir kez değişince bağlantı geçersiz olur.
     */
    public String sifirlamaTokeniUret(Kullanici kullanici) {
        return baglantiTokeniUret("sifre-sifirla", SIFIRLAMA_SURESI, kullanici);
    }

    public boolean sifirlamaTokeniGecerliMi(String token, Kullanici kullanici) {
        return baglantiTokeniGecerliMi("sifre-sifirla", token, kullanici);
    }

    /** Kayıttan sonra e-postayla gönderilen doğrulama bağlantısının anahtarı. */
    public String dogrulamaTokeniUret(Kullanici kullanici) {
        return baglantiTokeniUret("eposta-dogrula", DOGRULAMA_SURESI, kullanici);
    }

    public boolean dogrulamaTokeniGecerliMi(String token, Kullanici kullanici) {
        return baglantiTokeniGecerliMi("eposta-dogrula", token, kullanici);
    }

    private String baglantiTokeniUret(String amac, Duration sure, Kullanici kullanici) {
        String icerik = kullanici.getId() + "." + Instant.now().plus(sure).getEpochSecond();
        return icerik + "." + baglantiImzasi(amac, icerik, kullanici);
    }

    /** Yalnızca kimin olduğunu okur; güvenmek için ...GecerliMi gerekir. */
    public Optional<Long> baglantidakiKullanici(String token) {
        return token.matches("\\d{1,18}\\.\\d{1,12}\\.[\\w-]{43}") ? Optional.of(Long.valueOf(token.split("\\.")[0])) : Optional.empty();
    }

    private boolean baglantiTokeniGecerliMi(String amac, String token, Kullanici kullanici) {
        String[] parcalar = token.split("\\.");
        if (parcalar.length != 3 || !parcalar[0].equals(String.valueOf(kullanici.getId()))) return false;
        String beklenen = baglantiImzasi(amac, parcalar[0] + "." + parcalar[1], kullanici);
        return MessageDigest.isEqual(beklenen.getBytes(StandardCharsets.UTF_8), parcalar[2].getBytes(StandardCharsets.UTF_8))
                && Long.parseLong(parcalar[1]) >= Instant.now().getEpochSecond();
    }

    private String baglantiImzasi(String amac, String icerik, Kullanici kullanici) {
        return b64(imzala(amac + "|" + icerik + "|" + kullanici.getSifre()));
    }

    private byte[] imzala(String veri) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(gizliAnahtar, "HmacSHA256"));
            return mac.doFinal(veri.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("Token imzalanamadı", e);
        }
    }

    private static String b64(byte[] baytlar) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(baytlar);
    }
}
