package com.ramazan.keepup;

import com.ramazan.keepup.service.DosyaDepolamaService;
import com.ramazan.keepup.service.GorselKucultucu;
import com.ramazan.keepup.service.GorselTemizleyici;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Fotoğraf küçültme ve dosyaların tarayıcıda saklanması */
@SpringBootTest
@TestPropertySource(properties = "keepup.upload-dir=target/test-uploads")
class FotografVeOnbellekTests {

    @Autowired WebApplicationContext baglam;
    @Autowired DosyaDepolamaService depo;

    @Test
    void buyukFotografKuculurVeDogruYoneDoner() throws Exception {
        // Sol yarısı kırmızı, sağ yarısı mavi. Yön 6: saat yönünde 90 derece dönünce kırmızı üstte olur
        byte[] ham = resim(2000, 1000, "jpeg", BufferedImage.TYPE_INT_RGB);
        BufferedImage k = oku(kucult(yonEkle(ham, 6), 1280, false).icerik());
        assertEquals(640, k.getWidth());
        assertEquals(1280, k.getHeight());
        assertTrue(kirmiziMi(k, 320, 200) && !kirmiziMi(k, 320, 1080));
        BufferedImage sekiz = oku(kucult(yonEkle(ham, 8), 1280, false).icerik());
        assertTrue(!kirmiziMi(sekiz, 320, 200) && kirmiziMi(sekiz, 320, 1080));
        BufferedImage uc = oku(kucult(yonEkle(ham, 3), 1280, false).icerik());
        assertTrue(uc.getWidth() == 1280 && !kirmiziMi(uc, 200, 320) && kirmiziMi(uc, 1080, 320));
        // Küçük fotoğrafa dokunulmaz
        GorselTemizleyici.Gorsel ufak = GorselTemizleyici.temizle(resim(300, 200, "jpeg", BufferedImage.TYPE_INT_RGB));
        assertSame(ufak, GorselKucultucu.kucult(ufak, 1280, false));
    }

    @Test
    void pngSaydamsaPngKalir() throws Exception {
        assertEquals(".jpg", kucult(resim(2000, 900, "png", BufferedImage.TYPE_INT_RGB), 1280, false).uzanti());
        assertEquals(".png", kucult(resim(2000, 900, "png", BufferedImage.TYPE_INT_RGB), 1280, true).uzanti());
        assertEquals(".png", kucult(resim(2000, 900, "png", BufferedImage.TYPE_INT_ARGB), 1280, false).uzanti());
    }

    @Test
    void eskiFotograflarYedeklenipKuculurSilinceYedegiDeGider(@TempDir Path klasor) throws Exception {
        DosyaDepolamaService d = new DosyaDepolamaService(klasor.resolve("uploads").toString());
        Path up = klasor.resolve("uploads"), yedek = klasor.resolve("uploads-yedek");
        String foto = "7-11111111-1111-1111-1111-111111111111.jpg", avatar = "7-22222222-2222-2222-2222-222222222222.jpg";
        byte[] asil = resim(2000, 1500, "jpeg", BufferedImage.TYPE_INT_RGB);
        Files.write(up.resolve(foto), asil);
        Files.write(up.resolve(avatar), asil);
        Files.write(up.resolve("bozuk.jpg"), new byte[]{1, 2, 3});

        assertEquals(2, d.eskileriKucult(Set.of("/uploads/" + avatar)));
        assertEquals(1280, oku(Files.readAllBytes(up.resolve(foto))).getWidth());
        assertEquals(400, oku(Files.readAllBytes(up.resolve(avatar))).getWidth());
        assertArrayEquals(asil, Files.readAllBytes(yedek.resolve(foto)));
        assertEquals(0, d.eskileriKucult(Set.of("/uploads/" + avatar)));

        d.kendiDosyalariniSil(List.of("/uploads/" + foto), 7L);
        assertFalse(Files.exists(up.resolve(foto)) || Files.exists(yedek.resolve(foto)));
        d.kullanicininTumDosyalariniSil(7L);
        assertFalse(Files.exists(up.resolve(avatar)) || Files.exists(yedek.resolve(avatar)));
    }

    @Test
    void dosyalarTarayicidaSaklanirSayfalarSaklanmaz() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(baglam).apply(SecurityMockMvcConfigurers.springSecurity())
                .addFilters(((org.springframework.boot.web.servlet.FilterRegistrationBean<?>) baglam.getBean("resourceUrlEncodingFilter")).getFilter()).build();
        String url = depo.gorselKaydet(new MockMultipartFile("dosya", resim(1600, 900, "jpeg", BufferedImage.TYPE_INT_RGB)), 999L, GorselKucultucu.FOTOGRAF);
        mvc.perform(get(url)).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("max-age=604800"))).andExpect(header().string("Cache-Control", containsString("private")));
        depo.kullanicininTumDosyalariniSil(999L);

        String html = mvc.perform(get("/login")).andExpect(header().string("Cache-Control", containsString("no-store"))).andReturn().getResponse().getContentAsString();
        Matcher m = Pattern.compile("/css/stil-[0-9a-f]{32}\\.css").matcher(html);
        assertTrue(m.find(), "CSS adresinde içerik özeti olmalı");
        String css = mvc.perform(get(m.group())).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("max-age=2592000"))).andReturn().getResponse().getContentAsString();
        assertTrue(css.contains("-wght-normal-"), "Yazı tipi adresinde de içerik özeti olmalı");
        mvc.perform(get("/images/avatar.svg")).andExpect(status().isOk());
    }

    private static GorselTemizleyici.Gorsel kucult(byte[] b, int enFazla, boolean koru) {
        return GorselKucultucu.kucult(GorselTemizleyici.temizle(b), enFazla, koru);
    }

    private static boolean kirmiziMi(BufferedImage b, int x, int y) {
        Color c = new Color(b.getRGB(x, y));
        return c.getRed() > c.getBlue();
    }

    private static BufferedImage oku(byte[] b) throws Exception {
        return ImageIO.read(new ByteArrayInputStream(b));
    }

    private static byte[] resim(int en, int boy, String bicim, int tur) throws Exception {
        BufferedImage b = new BufferedImage(en, boy, tur);
        Random r = new Random(1);
        for (int y = 0; y < boy; y++) for (int x = 0; x < en; x++) {
            int g = r.nextInt(60);
            b.setRGB(x, y, x < en / 2 ? new Color(200, g, g).getRGB() : new Color(g, g, 200).getRGB());
        }
        ByteArrayOutputStream c = new ByteArrayOutputStream();
        ImageIO.write(b, bicim, c);
        return c.toByteArray();
    }

    /** Telefonların yazdığı gibi, başına yön bilgisi taşıyan bir EXIF parçası koyar. */
    private static byte[] yonEkle(byte[] jpeg, int yon) {
        ByteBuffer t = ByteBuffer.allocate(jpeg.length + 36);
        t.put(jpeg, 0, 2).putShort((short) 0xFFE1).putShort((short) 34).put("Exif\0\0MM".getBytes()).putShort((short) 42).putInt(8)
                .putShort((short) 1).putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) yon).putShort((short) 0).putInt(0);
        return t.put(jpeg, 2, jpeg.length - 2).array();
    }
}
