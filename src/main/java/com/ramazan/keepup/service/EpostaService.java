package com.ramazan.keepup.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.util.Properties;

/**
 * Üyelere e-posta gönderir (SMTP). Ayarları gizli.properties dosyasındadır (keepup.posta.*).
 * Bilgisayarda denerken e-posta ayarı yoksa mesaj gönderilmez, konsola yazılır.
 */
@Service
@Slf4j
public class EpostaService {

    private final JavaMailSenderImpl gonderici;
    private final String gonderen;
    private final boolean yereldeMi;

    public EpostaService(@Value("${keepup.posta.sunucu:}") String sunucu,
                         @Value("${keepup.posta.port:587}") int port,
                         @Value("${keepup.posta.kullanici:}") String kullanici,
                         @Value("${keepup.posta.sifre:}") String sifre,
                         @Value("${keepup.posta.gonderen:}") String gonderen,
                         @Value("${keepup.site-url:}") String siteUrl) {
        this.gonderen = gonderen.isBlank() ? kullanici.trim() : gonderen.trim();
        this.yereldeMi = !siteUrl.trim().startsWith("https://");
        this.gonderici = sunucu.isBlank() ? null : new JavaMailSenderImpl();
        if (gonderici == null) return;

        gonderici.setHost(sunucu.trim());
        gonderici.setPort(port);
        gonderici.setUsername(kullanici.trim());
        gonderici.setPassword(sifre.trim());
        gonderici.setDefaultEncoding("UTF-8");
        Properties p = gonderici.getJavaMailProperties();
        p.put("mail.smtp.auth", "true");
        // Bağlantı her zaman şifreli: 465 baştan şifrelidir, diğer portlar STARTTLS ile şifrelenir
        p.put(port == 465 ? "mail.smtp.ssl.enable" : "mail.smtp.starttls.enable", "true");
        if (port != 465) p.put("mail.smtp.starttls.required", "true");
        p.put("mail.smtp.ssl.checkserveridentity", "true");
        for (String sure : new String[]{"connectiontimeout", "timeout", "writetimeout"}) p.put("mail.smtp." + sure, "15000");
    }

    /** Arka planda gönderir: sayfa beklemez, yanıt süresinden e-postanın gidip gitmediği anlaşılmaz. */
    public void gonder(String alici, String konu, String metin) {
        if (gonderici == null) {
            if (yereldeMi) log.warn("E-posta ayarlanmamış, mesaj gönderilmedi. İçeriği:\n{}\n{}", konu, metin);
            else log.error("E-posta ayarlanmamış (keepup.posta.*), mesaj gönderilemedi: {}", konu);
            return;
        }
        Thread.startVirtualThread(() -> {
            try {
                var mesaj = gonderici.createMimeMessage();
                MimeMessageHelper yardimci = new MimeMessageHelper(mesaj, "UTF-8");
                yardimci.setFrom(gonderen, "KeepUp");
                yardimci.setTo(alici);
                yardimci.setSubject(konu);
                yardimci.setText(metin);
                gonderici.send(mesaj);
                log.info("E-posta gönderildi: {}", konu);
            } catch (Exception e) {
                log.error("E-posta gönderilemedi: {}", konu, e);
            }
        });
    }
}
