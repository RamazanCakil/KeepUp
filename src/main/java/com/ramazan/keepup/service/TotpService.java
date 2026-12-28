package com.ramazan.keepup.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.OptionalLong;

/**
 * Telefondaki doğrulama uygulamasının (Google Authenticator, Microsoft Authenticator...) 30 saniyede bir değişen
 * 6 haneli kodları. Standart TOTP (RFC 6238): SHA-1, 6 hane, 30 saniye.
 */
@Component
public class TotpService {

    private static final String HARFLER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int ADIM_SN = 30;

    private final SecureRandom rastgele = new SecureRandom();

    public String anahtarUret() {
        byte[] baytlar = new byte[20];
        rastgele.nextBytes(baytlar);
        StringBuilder sb = new StringBuilder();
        int tampon = 0, bit = 0;
        for (byte b : baytlar) {
            tampon = (tampon << 8) | (b & 0xFF);
            bit += 8;
            while (bit >= 5) {
                sb.append(HARFLER.charAt((tampon >> (bit - 5)) & 31));
                bit -= 5;
            }
        }
        return sb.toString(); // 160 bit tam 32 harf eder
    }

    /** Kod doğruysa ait olduğu zaman adımını döndürür. Telefonun saati 30 saniye ileri ya da geri olabilir. */
    public OptionalLong eslesenAdim(String anahtar, String kod) {
        String temiz = kod == null ? "" : kod.replaceAll("\\s", "");
        if (!temiz.matches("[0-9]{6}")) return OptionalLong.empty();
        long simdi = Instant.now().getEpochSecond() / ADIM_SN;
        for (long adim = simdi - 1; adim <= simdi + 1; adim++) {
            if (MessageDigest.isEqual(kodUret(anahtar, adim).getBytes(StandardCharsets.US_ASCII), temiz.getBytes(StandardCharsets.US_ASCII))) {
                return OptionalLong.of(adim);
            }
        }
        return OptionalLong.empty();
    }

    public String kodUret(String anahtar, long adim) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(base32Coz(anahtar), "HmacSHA1"));
            byte[] ozet = mac.doFinal(ByteBuffer.allocate(8).putLong(adim).array());
            int kayma = ozet[ozet.length - 1] & 0xF;
            int sayi = ByteBuffer.wrap(ozet, kayma, 4).getInt() & 0x7FFFFFFF;
            return "%06d".formatted(sayi % 1_000_000);
        } catch (Exception e) {
            throw new IllegalStateException("Doğrulama kodu hesaplanamadı", e);
        }
    }

    private static byte[] base32Coz(String metin) {
        ByteBuffer sonuc = ByteBuffer.allocate(metin.length() * 5 / 8);
        int tampon = 0, bit = 0;
        for (char c : metin.toCharArray()) {
            tampon = (tampon << 5) | HARFLER.indexOf(c);
            bit += 5;
            if (bit >= 8) {
                sonuc.put((byte) (tampon >> (bit - 8)));
                bit -= 8;
            }
        }
        return sonuc.array();
    }

    /** Doğrulama uygulamasının okutacağı karekod, sayfada doğrudan gösterilebilen bir resim adresi olarak. */
    public String karekod(String anahtar, String kullaniciAdi) {
        String adres = "otpauth://totp/KeepUp:" + URLEncoder.encode(kullaniciAdi, StandardCharsets.UTF_8) + "?secret=" + anahtar + "&issuer=KeepUp";
        try {
            BitMatrix m = new QRCodeWriter().encode(adres, BarcodeFormat.QR_CODE, 0, 0, Map.of(EncodeHintType.MARGIN, 4));
            StringBuilder yol = new StringBuilder();
            for (int y = 0; y < m.getHeight(); y++) {
                for (int x = 0; x < m.getWidth(); x++) {
                    if (m.get(x, y)) yol.append('M').append(x).append(' ').append(y).append("h1v1h-1z");
                }
            }
            String svg = "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 %d %d' shape-rendering='crispEdges'><rect width='100%%' height='100%%' fill='#fff'/><path d='%s'/></svg>"
                    .formatted(m.getWidth(), m.getHeight(), yol);
            return "data:image/svg+xml;base64," + Base64.getEncoder().encodeToString(svg.getBytes(StandardCharsets.UTF_8));
        } catch (WriterException e) {
            throw new IllegalStateException("Karekod oluşturulamadı", e);
        }
    }
}
