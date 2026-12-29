package com.ramazan.keepup.service;

import com.ramazan.keepup.exception.HataliIstekException;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;

/**
 * Yüklenen fotoğrafın gerçekten fotoğraf olduğunu ilk baytlarından anlar ve içindeki gizli bilgileri siler.
 * Telefonlar fotoğrafa çekildiği yerin GPS konumunu yazar; silinmezse fotoğrafı indiren herkes evin adresini görebilir.
 * Burada görüntüye dokunulmaz; küçültmeyi GorselKucultucu yapar. JPEG'de yalnızca "fotoğraf hangi yöne dönük" bilgisi korunur.
 */
public final class GorselTemizleyici {

    public record Gorsel(String uzanti, byte[] icerik) {}

    private static final Set<String> SILINEN_PNG_PARCALARI = Set.of("eXIf", "tEXt", "zTXt", "iTXt", "tIME");

    private GorselTemizleyici() {}

    public static Gorsel temizle(byte[] b) {
        try {
            if (basliyor(b, 0, 0xFF, 0xD8, 0xFF)) return new Gorsel(".jpg", jpeg(b));
            if (basliyor(b, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) return new Gorsel(".png", png(b));
            if (basliyor(b, 0, 'R', 'I', 'F', 'F') && basliyor(b, 8, 'W', 'E', 'B', 'P')) return new Gorsel(".webp", webp(b));
            if (basliyor(b, 0, 'G', 'I', 'F', '8')) return new Gorsel(".gif", b);
        } catch (IndexOutOfBoundsException | IllegalArgumentException e) {
            throw new HataliIstekException("Fotoğraf dosyası bozuk görünüyor. Başka bir fotoğraf dene.");
        }
        throw new HataliIstekException("Yalnızca JPG, PNG, WEBP veya GIF fotoğraf yükleyebilirsiniz.");
    }

    private static byte[] jpeg(byte[] b) {
        ByteArrayOutputStream govde = new ByteArrayOutputStream(b.length);
        int yon = 1, i = 2;
        boolean goruntuVar = false;
        while (i + 1 < b.length) {
            if ((b[i] & 0xFF) != 0xFF) throw new IllegalArgumentException("JPEG işareti bekleniyordu");
            int isaret = b[i + 1] & 0xFF;
            if (isaret == 0xFF) { i++; continue; } // dolgu baytı
            if (isaret == 0xD9) break;             // görüntünün sonu: arkasına eklenen her şey atılır
            int uzunluk = ((b[i + 2] & 0xFF) << 8) | (b[i + 3] & 0xFF);
            int son = i + 2 + uzunluk;
            if (uzunluk < 2 || son > b.length) throw new IllegalArgumentException("JPEG parçası eksik");

            boolean exif = isaret == 0xE1 && basliyor(b, i + 4, 'E', 'x', 'i', 'f', 0, 0);
            if (exif) yon = exifYonu(Arrays.copyOfRange(b, i + 10, son));
            boolean renkProfili = isaret == 0xE2 && basliyor(b, i + 4, 'I', 'C', 'C', '_');
            boolean ekBilgi = (isaret >= 0xE1 && isaret <= 0xEF && isaret != 0xEE && !renkProfili) || isaret == 0xFE;
            if (!ekBilgi) govde.write(b, i, son - i);
            i = son;

            if (isaret == 0xDA) { // sıkıştırılmış görüntü verisi: bir sonraki gerçek işarete kadar aynen kopyala
                goruntuVar = true;
                int bas = i;
                while (i + 1 < b.length) {
                    int sonraki = b[i + 1] & 0xFF;
                    if ((b[i] & 0xFF) == 0xFF && sonraki != 0 && sonraki != 0xFF && (sonraki < 0xD0 || sonraki > 0xD7)) break;
                    i++;
                }
                if (i + 1 >= b.length) i = b.length;
                govde.write(b, bas, i - bas);
            }
        }
        if (!goruntuVar) throw new IllegalArgumentException("JPEG içinde görüntü yok");

        ByteArrayOutputStream cikti = new ByteArrayOutputStream(govde.size() + 64);
        cikti.writeBytes(new byte[]{(byte) 0xFF, (byte) 0xD8});
        if (yon != 1) cikti.writeBytes(yonBilgisi(yon));
        cikti.writeBytes(govde.toByteArray());
        cikti.writeBytes(new byte[]{(byte) 0xFF, (byte) 0xD9});
        return cikti.toByteArray();
    }

    /** temizle()'den çıkmış JPEG'in yönü: baştaki EXIF parçası yonBilgisi()'nin yazdığıdır. */
    static int yon(byte[] temizJpeg) {
        return basliyor(temizJpeg, 2, 0xFF, 0xE1) && basliyor(temizJpeg, 6, 'E', 'x', 'i', 'f') ? temizJpeg[31] : 1;
    }

    /** EXIF içindeki 0x0112 (yön) alanı; okunamazsa 1 (düz). */
    private static int exifYonu(byte[] tiff) {
        try {
            ByteBuffer t = ByteBuffer.wrap(tiff).order(tiff[0] == 'I' ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
            int dizin = t.getInt(4);
            int adet = t.getShort(dizin) & 0xFFFF;
            for (int k = 0; k < adet; k++) {
                int alan = dizin + 2 + k * 12;
                if ((t.getShort(alan) & 0xFFFF) == 0x0112) {
                    int yon = t.getShort(alan + 8);
                    return yon >= 1 && yon <= 8 ? yon : 1;
                }
            }
        } catch (IndexOutOfBoundsException e) {
            return 1;
        }
        return 1;
    }

    /** Yalnızca yön bilgisini taşıyan en küçük EXIF parçası */
    private static byte[] yonBilgisi(int yon) {
        return ByteBuffer.allocate(36)
                .putShort((short) 0xFFE1).putShort((short) 34)
                .put("Exif\0\0".getBytes(StandardCharsets.US_ASCII))
                .put("MM".getBytes(StandardCharsets.US_ASCII)).putShort((short) 42).putInt(8)
                .putShort((short) 1)
                .putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) yon).putShort((short) 0)
                .putInt(0)
                .array();
    }

    private static byte[] png(byte[] b) {
        ByteArrayOutputStream cikti = new ByteArrayOutputStream(b.length);
        cikti.write(b, 0, 8);
        ByteBuffer okuyucu = ByteBuffer.wrap(b);
        int i = 8;
        while (true) {
            int uzunluk = okuyucu.getInt(i);
            String tur = new String(b, i + 4, 4, StandardCharsets.US_ASCII);
            if (uzunluk < 0 || uzunluk > b.length - i - 12) throw new IllegalArgumentException("PNG parçası eksik");
            if (!SILINEN_PNG_PARCALARI.contains(tur)) cikti.write(b, i, uzunluk + 12);
            if (tur.equals("IEND")) return cikti.toByteArray();
            i += uzunluk + 12;
        }
    }

    private static byte[] webp(byte[] b) {
        ByteArrayOutputStream parcalar = new ByteArrayOutputStream(b.length);
        ByteBuffer okuyucu = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);
        int i = 12;
        while (i + 8 <= b.length) {
            String tur = new String(b, i, 4, StandardCharsets.US_ASCII);
            int uzunluk = okuyucu.getInt(i + 4);
            if (uzunluk < 0 || uzunluk > b.length - i - 8) throw new IllegalArgumentException("WEBP parçası eksik");
            int son = Math.min(b.length, i + 8 + uzunluk + (uzunluk & 1));
            if (!tur.equals("EXIF") && !tur.equals("XMP ")) {
                byte[] parca = Arrays.copyOfRange(b, i, son);
                if (tur.equals("VP8X")) parca[8] &= ~0x0C; // "EXIF/XMP var" işaretlerini kaldır
                parcalar.writeBytes(parca);
            }
            i = son;
        }
        if (parcalar.size() == 0) throw new IllegalArgumentException("WEBP boş");
        return ByteBuffer.allocate(12 + parcalar.size()).order(ByteOrder.LITTLE_ENDIAN)
                .put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(4 + parcalar.size())
                .put("WEBP".getBytes(StandardCharsets.US_ASCII)).put(parcalar.toByteArray())
                .array();
    }

    private static boolean basliyor(byte[] b, int bas, int... beklenen) {
        if (b.length < bas + beklenen.length) return false;
        for (int k = 0; k < beklenen.length; k++) {
            if ((b[bas + k] & 0xFF) != beklenen[k]) return false;
        }
        return true;
    }
}
