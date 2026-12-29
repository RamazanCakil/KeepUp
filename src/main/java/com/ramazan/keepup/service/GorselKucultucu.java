package com.ramazan.keepup.service;

import com.ramazan.keepup.service.GorselTemizleyici.Gorsel;
import lombok.extern.slf4j.Slf4j;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Büyük fotoğrafı ekranda gereken boyuta indirir: 5 MB'lık telefon fotoğrafı yaklaşık 250 KB olur, sayfa hızlı açılır.
 * WEBP ve GIF'e dokunulmaz (Java WEBP okuyamaz, GIF hareketli olabilir). Küçültülemeyen fotoğraf olduğu gibi kalır.
 */
@Slf4j
public final class GorselKucultucu {

    /** Uzun kenarın en fazla kaç piksel olacağı */
    public static final int FOTOGRAF = 1280, AVATAR = 400;

    private static final float KALITE = 0.82f;
    /** Bellek sınırı: bundan büyük fotoğraf okunurken satır ve sütun atlanır */
    private static final double EN_COK_PIKSEL = 26_000_000;

    static {
        ImageIO.setUseCache(false); // geçici dosya yazılmasın
    }

    private GorselKucultucu() {}

    /**
     * @param g           GorselTemizleyici'den çıkmış fotoğraf
     * @param bicimiKoru  true ise PNG, PNG kalır (dosya adı değişmeyecekse)
     * @return küçültülmüş fotoğraf; gerek yoksa ya da yapılamıyorsa verilen fotoğrafın kendisi
     */
    public static synchronized Gorsel kucult(Gorsel g, int enFazla, boolean bicimiKoru) { // sırayla: aynı anda birkaç büyük fotoğraf belleği doldurmasın
        boolean jpegMi = g.uzanti().equals(".jpg");
        if (!jpegMi && !g.uzanti().equals(".png")) return g;
        try (ImageInputStream giris = ImageIO.createImageInputStream(new ByteArrayInputStream(g.icerik()))) {
            ImageReader okuyucu = ImageIO.getImageReadersByFormatName(jpegMi ? "jpeg" : "png").next();
            try {
                okuyucu.setInput(giris, true, true);
                int en = okuyucu.getWidth(0), boy = okuyucu.getHeight(0);
                if (Math.max(en, boy) <= enFazla) return g;
                ImageReadParam ayar = okuyucu.getDefaultReadParam();
                int atla = (int) Math.ceil(Math.sqrt((double) en * boy / EN_COK_PIKSEL));
                if (atla > 1) ayar.setSourceSubsampling(atla, atla, 0, 0);

                BufferedImage kucuk = olcekle(okuyucu.read(0, ayar), enFazla);
                if (jpegMi) kucuk = dondur(kucuk, GorselTemizleyici.yon(g.icerik()));
                boolean png = !jpegMi && (bicimiKoru || kucuk.getColorModel().hasAlpha());
                byte[] sonuc = yaz(kucuk, png);
                return sonuc.length < g.icerik().length ? new Gorsel(png ? ".png" : ".jpg", sonuc) : g;
            } finally {
                okuyucu.dispose();
            }
        } catch (IOException | RuntimeException e) {
            log.warn("Fotoğraf küçültülemedi, olduğu gibi kalıyor: {}", e.toString());
            return g;
        }
    }

    /** Her adımda en fazla yarıya iner; tek adımda küçültmek ince çizgileri bozar. */
    private static BufferedImage olcekle(BufferedImage kaynak, int enFazla) {
        int tur = kaynak.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        double oran = Math.min(1, (double) enFazla / Math.max(kaynak.getWidth(), kaynak.getHeight()));
        int hedefEn = Math.max(1, (int) Math.round(kaynak.getWidth() * oran)), hedefBoy = Math.max(1, (int) Math.round(kaynak.getHeight() * oran));
        BufferedImage simdiki = kaynak;
        do {
            int en = Math.max(hedefEn, (simdiki.getWidth() + 1) / 2), boy = Math.max(hedefBoy, (simdiki.getHeight() + 1) / 2);
            BufferedImage yeni = new BufferedImage(en, boy, tur);
            Graphics2D c = yeni.createGraphics();
            c.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            c.drawImage(simdiki, 0, 0, en, boy, null);
            c.dispose();
            simdiki = yeni;
        } while (simdiki.getWidth() > hedefEn || simdiki.getHeight() > hedefBoy);
        return simdiki;
    }

    /** Telefonun yan çekip "döndürerek göster" diye işaretlediği fotoğrafı gerçekten döndürür (EXIF yönü 1-8). */
    private static BufferedImage dondur(BufferedImage k, int yon) {
        if (yon <= 1 || yon > 8) return k;
        int en = k.getWidth(), boy = k.getHeight();
        AffineTransform t = switch (yon) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, en, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, en, boy);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, boy);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, boy, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, boy, en);
            default -> new AffineTransform(0, -1, 1, 0, 0, en);
        };
        BufferedImage yeni = yon >= 5 ? new BufferedImage(boy, en, k.getType()) : new BufferedImage(en, boy, k.getType());
        Graphics2D c = yeni.createGraphics();
        c.drawImage(k, t, null);
        c.dispose();
        return yeni;
    }

    private static byte[] yaz(BufferedImage gorsel, boolean png) throws IOException {
        ByteArrayOutputStream cikti = new ByteArrayOutputStream();
        ImageWriter yazici = ImageIO.getImageWritersByFormatName(png ? "png" : "jpeg").next();
        try (ImageOutputStream akis = ImageIO.createImageOutputStream(cikti)) {
            ImageWriteParam ayar = yazici.getDefaultWriteParam();
            if (!png) {
                ayar.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                ayar.setCompressionQuality(KALITE);
                ayar.setProgressiveMode(ImageWriteParam.MODE_DEFAULT); // yavaş bağlantıda önce bulanık, sonra net görünür
            }
            yazici.setOutput(akis);
            yazici.write(null, new IIOImage(gorsel, null, null), ayar);
        } finally {
            yazici.dispose();
        }
        return cikti.toByteArray();
    }
}
