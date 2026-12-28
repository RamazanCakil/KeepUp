package com.ramazan.keepup.scheduler;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Biten günlerin trafik kaydı dosyalarının özetini (SHA-256) ozetler.txt'ye yazar: dosya sonradan değişirse özet tutmaz.
 * Her satırın zinciri bir öncekine bağlıdır, aradan satır çıkarılırsa o da anlaşılır.
 *
 * Satır: tarih dosyaOzeti zincir   (zincir = SHA-256(önceki zincir + tarih + dosyaOzeti))
 *
 * Bu, yetkili bir firmadan alınan zaman damgasının yerine geçmez: sunucuyu ele geçiren biri dosyaları ve özetleri
 * baştan yazabilir. Zaman damgası alınacaksa her günün zincir değeri damgalatılır.
 */
@Component
@Profile("yayin")
@Slf4j
public class TrafikKaydiMuhurleyici {

    private static final Pattern DOSYA_ADI = Pattern.compile("trafik\\.(\\d{4}-\\d{2}-\\d{2})\\.log");

    private final Path klasor;

    public TrafikKaydiMuhurleyici(@Value("${keepup.trafik.klasor}") String klasor) {
        this.klasor = Path.of(klasor);
    }

    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 10 0 * * *")
    public void bitenGunleriMuhurle() {
        muhurle(LocalDate.now());
    }

    synchronized void muhurle(LocalDate bugun) {
        if (!Files.isDirectory(klasor)) return;
        Path ozetler = klasor.resolve("ozetler.txt");
        try (Stream<Path> dosyalar = Files.list(klasor)) {
            List<String> satirlar = Files.exists(ozetler) ? Files.readAllLines(ozetler, StandardCharsets.UTF_8) : List.of();
            String zincir = satirlar.isEmpty() ? "" : satirlar.getLast().split(" ")[2];
            List<String> yeniler = new ArrayList<>();
            for (Path dosya : dosyalar.sorted().toList()) {
                Matcher m = DOSYA_ADI.matcher(dosya.getFileName().toString());
                if (!m.matches() || !LocalDate.parse(m.group(1)).isBefore(bugun)) continue;
                String tarih = m.group(1);
                if (satirlar.stream().anyMatch(s -> s.startsWith(tarih + " "))) continue;
                String ozet = dosyaOzeti(dosya);
                zincir = HexFormat.of().formatHex(sha256().digest((zincir + tarih + ozet).getBytes(StandardCharsets.UTF_8)));
                yeniler.add(tarih + " " + ozet + " " + zincir);
            }
            if (!yeniler.isEmpty()) Files.write(ozetler, yeniler, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException | UncheckedIOException e) {
            log.error("Trafik kayıtlarının özeti yazılamadı", e);
        }
    }

    private static String dosyaOzeti(Path dosya) throws IOException {
        MessageDigest ozet = sha256();
        try (InputStream girdi = new DigestInputStream(Files.newInputStream(dosya), ozet)) {
            girdi.transferTo(OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(ozet.digest());
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
