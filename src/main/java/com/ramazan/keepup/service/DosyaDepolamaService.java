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
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/**
 * Yüklenen fotoğrafları yerel diskte (keepup.upload-dir) saklar, /uploads/... adresinden sunulur.
 * Dosya adı "kullaniciId-rastgele.uzanti" biçimindedir; böylece fotoğrafın sahibi adından bellidir.
 */
@Service
@Slf4j
public class DosyaDepolamaService {

    private static final String ADRES = "/uploads/";

    /** Eski fotoğraflar küçültülürken diskte en az bu kadar yer kalmalı */
    private static final long EN_AZ_BOS_ALAN = 500L * 1024 * 1024;

    private final Path yuklemeKlasoru;
    /** Sonradan küçültülen eski fotoğrafların asılları. Siteden açılmaz; fotoğraf silinince buradan da silinir. */
    private final Path yedekKlasoru;

    public DosyaDepolamaService(@Value("${keepup.upload-dir:uploads}") String klasor) {
        this.yuklemeKlasoru = Paths.get(klasor).toAbsolutePath().normalize();
        this.yedekKlasoru = yuklemeKlasoru.resolveSibling(yuklemeKlasoru.getFileName() + "-yedek");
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

    /** @param enFazla uzun kenarın en fazla kaç piksel olacağı (GorselKucultucu) */
    public String gorselKaydet(MultipartFile dosya, Long kullaniciId, int enFazla) {
        if (dosya == null || dosya.isEmpty()) {
            throw new HataliIstekException("Lütfen bir fotoğraf seçin.");
        }
        try {
            GorselTemizleyici.Gorsel gorsel = GorselKucultucu.kucult(GorselTemizleyici.temizle(dosya.getBytes()), enFazla, false);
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
                String ad = url.substring(ADRES.length());
                Files.deleteIfExists(yuklemeKlasoru.resolve(ad));
                Files.deleteIfExists(yedekKlasoru.resolve(ad));
            } catch (IOException e) {
                log.warn("Fotoğraf silinemedi: {}", url, e);
            }
        }
    }

    /** Hesap silinince: paylaşılmamış olanlar dahil yüklediği bütün fotoğraflar. */
    public void kullanicininTumDosyalariniSil(Long kullaniciId) {
        for (Path klasor : new Path[]{yuklemeKlasoru, yedekKlasoru}) {
            if (!Files.isDirectory(klasor)) continue;
            try (DirectoryStream<Path> dosyalar = Files.newDirectoryStream(klasor, kullaniciId + "-*")) {
                for (Path dosya : dosyalar) Files.deleteIfExists(dosya);
            } catch (IOException e) {
                log.error("Silinen hesabın fotoğrafları temizlenemedi, kullanıcı no {}", kullaniciId, e);
            }
        }
    }

    /** Büyük eski fotoğrafları adlarını değiştirmeden küçültür, asıllarını yedek klasörüne koyar. Küçültülen sayısını döndürür. */
    public int eskileriKucult(Set<String> avatarUrlleri) {
        int adet = 0;
        try (DirectoryStream<Path> dosyalar = Files.newDirectoryStream(yuklemeKlasoru, "*.{jpg,jpeg,png}")) {
            for (Path dosya : dosyalar) {
                if (Files.getFileStore(yuklemeKlasoru).getUsableSpace() < EN_AZ_BOS_ALAN) {
                    log.warn("Diskte yer az, eski fotoğrafların kalanı küçültülmedi");
                    break;
                }
                try {
                    if (eskiyiKucult(dosya, avatarUrlleri.contains(ADRES + dosya.getFileName()))) adet++;
                } catch (IOException | RuntimeException e) {
                    log.warn("Eski fotoğraf küçültülemedi: {} ({})", dosya.getFileName(), e.toString());
                }
            }
        } catch (IOException e) {
            log.error("Eski fotoğraflar okunamadı", e);
        }
        return adet;
    }

    private boolean eskiyiKucult(Path dosya, boolean avatarMi) throws IOException {
        Path yedek = yedekKlasoru.resolve(dosya.getFileName());
        if (Files.exists(yedek)) return false; // daha önce küçültülmüş
        GorselTemizleyici.Gorsel temiz = GorselTemizleyici.temizle(Files.readAllBytes(dosya));
        GorselTemizleyici.Gorsel kucuk = GorselKucultucu.kucult(temiz, avatarMi ? GorselKucultucu.AVATAR : GorselKucultucu.FOTOGRAF, true);
        if (kucuk == temiz) return false;
        Files.createDirectories(yedekKlasoru);
        Path gecici = yedekKlasoru.resolve(dosya.getFileName() + ".yeni");
        Files.write(gecici, kucuk.icerik());
        Files.copy(dosya, yedek);
        if (!Files.exists(dosya)) { // tam bu sırada silindiyse geri gelmesin
            Files.deleteIfExists(yedek);
            Files.deleteIfExists(gecici);
            return false;
        }
        Files.move(gecici, dosya, StandardCopyOption.REPLACE_EXISTING);
        return true;
    }
}
