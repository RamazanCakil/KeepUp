package com.ramazan.keepup;

import com.ramazan.keepup.config.WebSocketYetkilendirici;
import com.ramazan.keepup.exception.CokFazlaIstekException;
import com.ramazan.keepup.exception.HataliIstekException;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.*;
import com.ramazan.keepup.service.DenemeSinirlayici;
import com.ramazan.keepup.service.GorselTemizleyici;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@TestPropertySource(properties = {"keepup.site-url=https://test.keepup", "keepup.upload-dir=target/test-uploads", "keepup.eposta-dogrulama=false"})
class GuvenlikTests {

    @Autowired WebApplicationContext baglam;
    @Autowired KullaniciRepository kullanicilar;
    @Autowired RotaRepository rotalar;
    @Autowired GrupEtkinligiRepository etkinlikler;
    @Autowired AktiviteRepository aktiviteler;
    @Autowired WebSocketYetkilendirici webSocket;
    MockMvc mvc;

    @BeforeEach
    void kur() {
        mvc = MockMvcBuilders.webAppContextSetup(baglam).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private Kullanici kullanici() {
        String ad = "g" + UUID.randomUUID().toString().substring(0, 12);
        return kullanicilar.save(Kullanici.builder().kullaniciAdi(ad).adSoyad("Test").email(ad + "@gizli.com").build());
    }

    private static UsernamePasswordAuthenticationToken giris(Kullanici k) {
        return new UsernamePasswordAuthenticationToken(k, null, AuthorityUtils.createAuthorityList("ROLE_USER"));
    }

    private Rota rota(Kullanici k) {
        return rotalar.save(Rota.builder().kullanici(k).baslik("Ev").aktiviteTuru(AktiviteTuru.RUNNING).mesafeKm(1.0).tahminiDakika(6)
                .rotaKoordinatlariJson("[[41.123456,29.0],[41.2,29.1]]").build());
    }

    private static byte[] jpeg() throws Exception {
        ByteArrayOutputStream c = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB), "jpg", c);
        return c.toByteArray();
    }

    private String kayit(String ad, boolean okudu) {
        return "{\"kullaniciAdi\":\"" + ad + "\",\"adSoyad\":\"A B\",\"email\":\"" + ad + "@t.com\",\"sifre\":\"dogruSifre1\",\"kosullarKabul\":true,\"onSekizYasinda\":true,\"aydinlatmaOkundu\":" + okudu + "}";
    }

    @Test
    void herkeseAcikProfilEpostayiVermez() throws Exception {
        Kullanici k = kullanici();
        mvc.perform(get("/api/users/" + k.getId() + "/profile")).andExpect(status().isOk())
                .andExpect(content().string(containsString(k.getKullaniciAdi()))).andExpect(content().string(not(containsString("@gizli.com"))));
    }

    @Test
    void baskasininOzelRotasiAktiviteyeKopyalanamaz() throws Exception {
        Kullanici sahip = kullanici(), yabanci = kullanici();
        String govde = "{\"rotaId\":" + rota(sahip).getId() + ",\"mesafeKm\":1,\"sureSaniye\":60}";
        mvc.perform(post("/api/activities/finish").with(authentication(giris(yabanci))).contentType(MediaType.APPLICATION_JSON).content(govde))
                .andExpect(status().isForbidden()).andExpect(content().string(not(containsString("41.123456"))));
        mvc.perform(post("/api/activities/finish").with(authentication(giris(sahip))).contentType(MediaType.APPLICATION_JSON).content(govde))
                .andExpect(status().isOk());
    }

    @Test
    void canliKonumKanaliniYalnizcaKatilimciDinler() {
        Kullanici katilimci = kullanici(), yabanci = kullanici();
        GrupEtkinligi e = etkinlikler.save(GrupEtkinligi.builder().rota(rota(katilimci)).organizator(katilimci).baslik("E")
                .aktiviteTuru(AktiviteTuru.RUNNING).etkinlikTarihi(LocalDate.now().plusDays(1)).etkinlikSaati(LocalTime.NOON)
                .katilimcilar(new ArrayList<>(List.of(AktiviteKatilimcisi.of(katilimci)))).build());
        String kanal = "/topic/event." + e.getId() + ".location";
        assertNotNull(webSocket.preSend(stomp(StompCommand.SUBSCRIBE, kanal, katilimci), null));
        assertThrows(AccessDeniedException.class, () -> webSocket.preSend(stomp(StompCommand.SUBSCRIBE, kanal, yabanci), null));
        assertThrows(AccessDeniedException.class, () -> webSocket.preSend(stomp(StompCommand.SUBSCRIBE, kanal, null), null));
        assertThrows(AccessDeniedException.class, () -> webSocket.preSend(stomp(StompCommand.SUBSCRIBE, "/topic/**", katilimci), null));
        assertThrows(AccessDeniedException.class, () -> webSocket.preSend(stomp(StompCommand.SEND, kanal, katilimci), null));
    }

    private static Message<?> stomp(StompCommand komut, String hedef, Kullanici k) {
        StompHeaderAccessor h = StompHeaderAccessor.create(komut);
        h.setDestination(hedef);
        if (k != null) h.setUser(giris(k));
        return MessageBuilder.createMessage(new byte[0], h.getMessageHeaders());
    }

    @Test
    void kayitAydinlatmaIsterCerezGuvenlidirVeSifreDenemesiSinirlanir() throws Exception {
        String ad = "k" + UUID.randomUUID().toString().substring(0, 10);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(kayit(ad, false))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(kayit(ad, true))).andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", allOf(containsString("HttpOnly"), containsString("Secure"), containsString("SameSite=Lax"), not(containsString("Max-Age")))));
        Kullanici kayitli = kullanicilar.findByKullaniciAdi(ad).orElseThrow();
        assertNotNull(kayitli.getAydinlatmaZamani());
        assertNotNull(kayitli.getKosullarKabulZamani());

        String dogru = "{\"kullaniciAdiVeyaEmail\":\"" + ad + "\",\"sifre\":\"dogruSifre1\",\"beniHatirla\":true}";
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(dogru)).andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=604800")));
        String yanlis = "{\"kullaniciAdiVeyaEmail\":\"" + ad + "\",\"sifre\":\"yanlis\"}";
        for (int i = 0; i < 10; i++) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(yanlis)).andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(dogru)).andExpect(status().isTooManyRequests());
        // aynı kişi başka bir ağdan girebilmeli
        mvc.perform(post("/api/auth/login").with(r -> { r.setRemoteAddr("9.9.9.9"); return r; })
                .contentType(MediaType.APPLICATION_JSON).content(dogru)).andExpect(status().isOk());
    }

    @Test
    void sinirSuresiDolunca() throws Exception {
        DenemeSinirlayici s = new DenemeSinirlayici();
        s.say("a", Duration.ofMillis(50));
        assertThrows(CokFazlaIstekException.class, () -> s.kontrolEt("a", 1));
        Thread.sleep(80);
        assertDoesNotThrow(() -> s.kontrolEt("a", 1));
    }

    @Test
    void fotografSahteyseReddedilirBaskasininkiPaylasilamazSilinincePostunDosyasiSilinir() throws Exception {
        Kullanici k = kullanici();
        mvc.perform(multipart("/api/upload").file(new MockMultipartFile("dosya", "a.jpg", "image/jpeg", "<script>alert(1)</script>".getBytes()))
                .with(authentication(giris(k)))).andExpect(status().isBadRequest());
        String yanit = mvc.perform(multipart("/api/upload").file(new MockMultipartFile("dosya", "a.jpg", "image/jpeg", jpeg()))
                .with(authentication(giris(k)))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String url = yanit.replaceAll(".*(/uploads/[^\"]+).*", "$1");
        Path dosya = Path.of("target/test-uploads").resolve(url.substring(9));
        assertTrue(Files.exists(dosya));

        Aktivite a = aktiviteler.save(Aktivite.builder().kullanici(k).baslik("Koşu").aktiviteTuru(AktiviteTuru.RUNNING).mesafeKm(1.0)
                .sureSaniye(60).sureDakika(1).build());
        String paylas = "/api/activities/" + a.getId() + "/share";
        for (String yabanci : List.of("https://kotu.site/a.jpg", url.replace("/" + k.getId() + "-", "/999999-"), "/uploads/" + k.getId() + "-/../../x.jpg")) {
            mvc.perform(post(paylas).with(authentication(giris(k))).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"gorseller\":[\"" + yabanci + "\"]}")).andExpect(status().isBadRequest());
        }
        String paylasildi = mvc.perform(post(paylas).with(authentication(giris(k))).contentType(MediaType.APPLICATION_JSON)
                .content("{\"gorseller\":[\"" + url + "\"]}")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String postId = paylasildi.replaceAll(".*\"postId\":(\\d+).*", "$1");
        mvc.perform(delete("/api/posts/" + postId).with(authentication(giris(k)))).andExpect(status().isOk());
        assertFalse(Files.exists(dosya));

        mvc.perform(put("/api/users/me").with(authentication(giris(k))).contentType(MediaType.APPLICATION_JSON)
                .content("{\"avatarUrl\":\"https://izleyici.site/x.png\"}")).andExpect(status().isBadRequest());
    }

    @Test
    void fotografinKonumBilgisiSilinirYonuKalir() throws Exception {
        byte[] ham = jpeg();
        byte[] exif = exif(6);
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(ham, 0, 2);
        b.write(new byte[]{(byte) 0xFF, (byte) 0xE1, (byte) ((exif.length + 2) >> 8), (byte) (exif.length + 2)});
        b.write(exif);
        b.write(ham, 2, ham.length - 2);
        b.write("GPS-KUYRUK".getBytes()); // telefonların görüntünün arkasına eklediği veri
        var sonuc = GorselTemizleyici.temizle(b.toByteArray());
        String metin = new String(sonuc.icerik(), StandardCharsets.ISO_8859_1);
        assertEquals(".jpg", sonuc.uzanti());
        assertFalse(metin.contains("GPS-GIZLI") || metin.contains("GPS-KUYRUK"));
        assertTrue(metin.contains("Exif"));
        BufferedImage g = ImageIO.read(new ByteArrayInputStream(sonuc.icerik()));
        assertEquals(40, g.getWidth());
        // ikinci kez temizlemek sonucu değiştirmez: yön bilgisi yazılıp geri okunabiliyor
        assertArrayEquals(sonuc.icerik(), GorselTemizleyici.temizle(sonuc.icerik()).icerik());

        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), "png", png);
        byte[] p = png.toByteArray();
        ByteArrayOutputStream pb = new ByteArrayOutputStream();
        pb.write(p, 0, 33);
        pb.write(new byte[]{0, 0, 0, 9, 't', 'E', 'X', 't'});
        pb.write("GPS-GIZLI".getBytes());
        pb.write(new byte[4]);
        pb.write(p, 33, p.length - 33);
        assertArrayEquals(p, GorselTemizleyici.temizle(pb.toByteArray()).icerik());
        assertThrows(HataliIstekException.class, () -> GorselTemizleyici.temizle(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1}));
        assertThrows(HataliIstekException.class, () -> GorselTemizleyici.temizle("<svg onload=alert(1)>".getBytes()));
    }

    /** II (küçük uçlu) TIFF: yön alanı + düz metin gizli bilgi */
    private static byte[] exif(int yon) {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.writeBytes("Exif\0\0II".getBytes());
        b.writeBytes(new byte[]{42, 0, 8, 0, 0, 0, 1, 0, 0x12, 1, 3, 0, 1, 0, 0, 0, (byte) yon, 0, 0, 0, 0, 0, 0, 0});
        b.writeBytes("GPS-GIZLI".getBytes());
        return b.toByteArray();
    }

    @Test
    void yasalSayfalarAcikVeGuvenlikBasliklariVar() throws Exception {
        for (String s : List.of("/gizlilik", "/mesafeli-satis", "/iade", "/hakkimizda")) {
            mvc.perform(get(s)).andExpect(status().isOk())
                    .andExpect(content().string(containsString("Taslak metin")))
                    .andExpect(content().string(containsString("[DOLDURULACAK: ")))
                    .andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
                    .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"));
        }
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(content().string(containsString("/mesafeli-satis")))
                .andExpect(content().string(not(containsString("googleapis"))));
    }

    @Test
    void sozlesmeOnaylanmadanOdemeBaslamaz() throws Exception {
        String govde = "{\"ad\":\"A\",\"soyad\":\"B\",\"tcKimlikNo\":\"12345678901\",\"telefon\":\"05321234567\",\"adres\":\"x\",\"sehir\":\"y\"}";
        mvc.perform(post("/api/premium/buy").with(authentication(giris(kullanici()))).contentType(MediaType.APPLICATION_JSON).content(govde))
                .andExpect(status().isBadRequest()).andExpect(content().string(containsString("sözleşmeyi onayla")));
    }
}
