package com.ramazan.keepup.service;

import com.ramazan.keepup.exception.HataliIstekException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collection;
import java.util.UUID;

/**
 * Yüklenen fotoğrafları yerel diskte (keepup.upload-dir) saklar, /uploads/... adresinden sunulur.
 * Dosya adı "kullaniciId-rastgele.uzanti" biçimindedir; böylece fotoğrafın sahibi adından bellidir.
 */
@Service
@Slf4j
public class DosyaDepolamaService {

    private static final String ADRES = "/uploads/";

    private final Path yuklemeKlasoru;

    public DosyaDepolamaService(@Value("${keepup.upload-dir:uploads}") String klasor) {
        this.yuklemeKlasoru = Paths.get(klasor).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.yuklemeKlasoru);
            log.info("Yükleme klasörü: {}", yuklemeKlasoru);
        } catch (IOException e) {
            log.error("Yükleme dizini oluşturulamadı: {}", yuklemeKlasoru, e);
        }
    }

    public Path getYuklemeKlasoru() {
        return yuklemeKlasoru;
    }

    public String gorselKaydet(MultipartFile dosya, Long kullaniciId) {
        if (dosya == null || dosya.isEmpty()) {
            throw new HataliIstekException("Lütfen bir fotoğraf seçin.");
        }
        try {
            GorselTemizleyici.Gorsel gorsel = GorselTemizleyici.temizle(dosya.getBytes());
            String dosyaAdi = kullaniciId + "-" + UUID.randomUUID() + gorsel.uzanti();
            Files.write(yuklemeKlasoru.resolve(dosyaAdi), gorsel.icerik());
            return ADRES + dosyaAdi;
        } catch (IOException ex) {
            log.error("Fotoğraf kaydedilemedi", ex);
            throw new IllegalStateException("Fotoğraf yüklenirken bir hata oluştu.");
        }
    }

    /** Bu adres, bu kullanıcının kendi yüklediği bir fotoğraf mı? */
    public boolean kendiDosyasiMi(String url, Long kullaniciId) {
        return url != null && url.matches(ADRES + kullaniciId + "-[0-9a-f-]{36}\\.(jpg|png|webp|gif)");
    }

    /** Gönderi silinince fotoğrafları da diskten silinir. Başkasının dosyasına dokunulmaz. */
    public void kendiDosyalariniSil(Collection<String> urller, Long kullaniciId) {
        for (String url : urller) {
            if (!kendiDosyasiMi(url, kullaniciId)) continue;
            try {
                Files.deleteIfExists(yuklemeKlasoru.resolve(url.substring(ADRES.length())));
            } catch (IOException e) {
                log.warn("Fotoğraf silinemedi: {}", url, e);
            }
        }
    }

    /** Hesap silinince: paylaşılmamış olanlar dahil yüklediği bütün fotoğraflar. */
    public void kullanicininTumDosyalariniSil(Long kullaniciId) {
        try (DirectoryStream<Path> dosyalar = Files.newDirectoryStream(yuklemeKlasoru, kullaniciId + "-*")) {
            for (Path dosya : dosyalar) Files.deleteIfExists(dosya);
        } catch (IOException e) {
            log.error("Silinen hesabın fotoğrafları temizlenemedi, kullanıcı no {}", kullaniciId, e);
        }
    }
}
