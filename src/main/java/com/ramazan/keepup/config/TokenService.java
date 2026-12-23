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
 * Format:  base64url(kullaniciId:kullaniciAdi:expiresEpochSec:sifreIzi) + "." + base64url(HMAC-SHA256)
 * İmza sayesinde token elle üretilemez / başka kullanıcıya çevrilemez.
 * sifreIzi şifre değişince değişir; böylece şifre yenilenince eski oturumların hepsi kapanır.
 */
@Component
@Slf4j
public class TokenService {

    public static final String CEREZ_ADI = "keepup_token";
    public static final Duration GECERLILIK_SURESI = Duration.ofDays(7);

    public static final Duration SIFIRLAMA_SURESI = Duration.ofMinutes(30);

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

    public String uret(Kullanici kullanici) {
        long bitisZamani = Instant.now().plus(GECERLILIK_SURESI).getEpochSecond();
        String payload = kullanici.getId() + ":" + kullanici.getKullaniciAdi() + ":" + bitisZamani + ":" + sifreIzi(kullanici);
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
            if (parcalar.length != 4) return Optional.empty();
            if (Long.parseLong(parcalar[2]) < Instant.now().getEpochSecond()) return Optional.empty();
            return Optional.of(new Oturum(Long.parseLong(parcalar[0]), parcalar[3]));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public record Oturum(Long kullaniciId, String sifreIzi) {}

    /** Oturum açıldıktan sonra şifre değiştiyse false. */
    public boolean oturumGecerliMi(Oturum oturum, Kullanici kullanici) {
        return oturum.sifreIzi().equals(sifreIzi(kullanici));
    }

    private String sifreIzi(Kullanici kullanici) {
        return b64(imzala("oturum|" + kullanici.getSifre())).substring(0, 16);
    }

    /**
     * Şifre sıfırlama bağlantısının anahtarı: kullaniciId.bitis.imza
     * İmzaya mevcut şifrenin özeti de katılır, bu yüzden şifre bir kez değişince bağlantı geçersiz olur.
     */
    public String sifirlamaTokeniUret(Kullanici kullanici) {
        String icerik = kullanici.getId() + "." + Instant.now().plus(SIFIRLAMA_SURESI).getEpochSecond();
        return icerik + "." + sifirlamaImzasi(icerik, kullanici);
    }

    /** Yalnızca kimin olduğunu okur; güvenmek için sifirlamaTokeniGecerliMi gerekir. */
    public Optional<Long> sifirlamaTokenindekiKullanici(String token) {
        return token.matches("\\d{1,18}\\.\\d{1,12}\\.[\\w-]{43}") ? Optional.of(Long.valueOf(token.split("\\.")[0])) : Optional.empty();
    }

    public boolean sifirlamaTokeniGecerliMi(String token, Kullanici kullanici) {
        String[] parcalar = token.split("\\.");
        if (parcalar.length != 3 || !parcalar[0].equals(String.valueOf(kullanici.getId()))) return false;
        String beklenen = sifirlamaImzasi(parcalar[0] + "." + parcalar[1], kullanici);
        return MessageDigest.isEqual(beklenen.getBytes(StandardCharsets.UTF_8), parcalar[2].getBytes(StandardCharsets.UTF_8))
                && Long.parseLong(parcalar[1]) >= Instant.now().getEpochSecond();
    }

    private String sifirlamaImzasi(String icerik, Kullanici kullanici) {
        return b64(imzala("sifre-sifirla|" + icerik + "|" + kullanici.getSifre()));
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
