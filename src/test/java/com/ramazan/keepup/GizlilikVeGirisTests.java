package com.ramazan.keepup;

import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.*;
import com.ramazan.keepup.scheduler.HesapTemizleyici;
import com.ramazan.keepup.service.EpostaService;
import com.ramazan.keepup.service.TakipService;
import com.ramazan.keepup.service.TotpService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Konum gizliliği, gönderi görünürlüğü, e-posta doğrulaması ve yöneticinin iki adımlı girişi */
@SpringBootTest
@TestPropertySource(properties = {"keepup.site-url=https://test.keepup", "keepup.upload-dir=target/test-uploads"})
class GizlilikVeGirisTests {

    private static final String SIFRE = "dogruSifre1", EV = "41.012345,29.012345";
    private static final String ROTA = "[[" + EV + "],[41.05,29.05],[41.1,29.1]]";

    @Autowired com.ramazan.keepup.service.AuthService authService;
    @Autowired WebApplicationContext baglam;
    @Autowired KullaniciRepository kullanicilar;
    @Autowired RotaRepository rotalar;
    @Autowired GrupEtkinligiRepository etkinlikler;
    @Autowired PostRepository postlar;
    @Autowired AktiviteRepository aktiviteler;
    @Autowired TokenService tokenler;
    @Autowired TotpService totp;
    @Autowired TakipService takip;
    @Autowired HesapTemizleyici temizleyici;
    @Autowired PasswordEncoder sifreKodlayici;
    @MockitoBean EpostaService eposta;
    MockMvc mvc;

    @BeforeEach
    void kur() {
        mvc = MockMvcBuilders.webAppContextSetup(baglam).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private static String rastgeleAd() {
        return "g" + UUID.randomUUID().toString().substring(0, 12);
    }

    private Kullanici uye() {
        String ad = rastgeleAd();
        return kullanicilar.save(Kullanici.builder().kullaniciAdi(ad).adSoyad("Ad " + ad).email(ad + "@t.com").sifre(sifreKodlayici.encode(SIFRE))
                .kosullarSurumu(com.ramazan.keepup.config.SaticiBilgileri.METIN_SURUMU).yasBeyanZamani(LocalDateTime.now()).build());
    }

    private ResultActions yap(MockHttpServletRequestBuilder i, Kullanici k) throws Exception {
        if (k != null) i.cookie(new Cookie(TokenService.CEREZ_ADI, tokenler.uret(k, k.getTotpAnahtari() != null)));
        return mvc.perform(i);
    }

    private ResultActions gonder(String adres, String json, Kullanici k) throws Exception {
        // Her istek ayrı IP'den: deneme sınırları testleri birbirine karıştırmasın
        String ip = "10.%d.%d.%d".formatted((int) (Math.random() * 250), (int) (Math.random() * 250), (int) (Math.random() * 250));
        return yap(post(adres).contentType(MediaType.APPLICATION_JSON).content(json).with(r -> { r.setRemoteAddr(ip); return r; }), k);
    }

    // ---- Etkinlik ----

    private GrupEtkinligi etkinlik(Kullanici organizator, Kullanici katilimci) {
        Rota rota = rotalar.save(Rota.builder().kullanici(organizator).baslik("Evden sahile").aciklama("SakliRotaNotu").aktiviteTuru(AktiviteTuru.RUNNING).mesafeKm(12.0)
                .tahminiDakika(60).baslangicKonumAdi("SakliSokak").bitisKonumAdi("SakliBitis").baslangicLat(41.012345).baslangicLng(29.012345)
                .rotaKoordinatlariJson(ROTA).build());
        return etkinlikler.save(GrupEtkinligi.builder().rota(rota).organizator(organizator).organizatorAdSoyad(organizator.getAdSoyad()).baslik("Pazar koşusu")
                .aktiviteTuru(AktiviteTuru.RUNNING).bulusmaNoktasi("SakliBulusma").uzunAciklama("SakliAciklama").zorluk("Orta")
                .etkinlikTarihi(LocalDate.now().plusDays(1)).etkinlikSaati(LocalTime.NOON)
                .katilimcilar(new ArrayList<>(List.of(AktiviteKatilimcisi.of(organizator), AktiviteKatilimcisi.of(katilimci)))).build());
    }

    @Test
    void etkinligiHerkesKendiYetkisiKadarGorur() throws Exception {
        Kullanici duzenleyen = uye(), katilimci = uye(), yabanci = uye();
        GrupEtkinligi e = etkinlik(duzenleyen, katilimci);
        for (String adres : List.of("/api/events/" + e.getId(), "/events/" + e.getId(), "/api/events", "/routes")) {
            yap(get(adres), null).andExpect(status().isOk()).andExpect(content().string(allOf(containsString("Pazar koşusu"),
                    not(containsString("Sakli")), not(containsString(EV)), not(containsString("41.012345")), not(containsString(katilimci.getKullaniciAdi())))));
        }
        for (String adres : List.of("/api/events/" + e.getId(), "/events/" + e.getId())) {
            yap(get(adres), yabanci).andExpect(status().isOk()).andExpect(content().string(allOf(containsString("SakliBulusma"), containsString(katilimci.getKullaniciAdi()),
                    not(containsString("41.012345")), not(containsString("SakliSokak")), not(containsString("SakliBitis")), not(containsString("SakliRotaNotu")))));
            for (Kullanici k : List.of(duzenleyen, katilimci)) {
                yap(get(adres), k).andExpect(status().isOk()).andExpect(content().string(containsString(EV)));
            }
        }
        yap(get("/api/events/" + e.getId()), null).andExpect(jsonPath("$.girisGerekli").value(true)).andExpect(jsonPath("$.katilimciSayisi").value(2))
                .andExpect(jsonPath("$.rota.uclariGizli").value(true));
        yap(get("/api/events/" + e.getId()), katilimci).andExpect(jsonPath("$.katilimciMi").value(true)).andExpect(jsonPath("$.rota.uclariGizli").value(false));
        yap(get("/users/" + katilimci.getKullaniciAdi()), null).andExpect(status().isOk()).andExpect(content().string(not(containsString("Pazar koşusu"))));
        // Kırpılmış rota veritabanına yazılmamalı
        assertEquals(ROTA, rotalar.findById(e.getRota().getId()).orElseThrow().getRotaKoordinatlariJson());
    }

    // ---- Gönderi ----

    private Post gonderi(Kullanici k, Gorunurluk g) {
        return postlar.save(Post.builder().kullanici(k).kullaniciAdSoyad(k.getAdSoyad()).baslik("Baslik" + k.getKullaniciAdi()).aktiviteTuru(AktiviteTuru.RUNNING).gorunurluk(g)
                .konum("SakliAdres").rotaKoordinatlariJson(ROTA).mesafeKm(12.0).build());
    }

    @Test
    void gonderininGercekUclariYalnizcaSahibineGider() throws Exception {
        Kullanici sahip = uye(), yabanci = uye();
        Post p = gonderi(sahip, Gorunurluk.PUBLIC);
        for (Kullanici k : new Kullanici[]{null, yabanci}) {
            for (String adres : List.of("/api/posts", "/api/posts/" + p.getId(), "/feed", "/posts/" + p.getId(), "/api/users/" + sahip.getId() + "/posts", "/users/" + sahip.getKullaniciAdi())) {
                yap(get(adres), k).andExpect(status().isOk()).andExpect(content().string(allOf(containsString(p.getBaslik()),
                        not(containsString("41.012345")), not(containsString("SakliAdres")))));
            }
        }
        yap(get("/posts/" + p.getId()), sahip).andExpect(content().string(allOf(containsString(EV), containsString("Tam rotayı yalnızca sen görürsün"))));
        yap(get("/api/posts/" + p.getId()), sahip).andExpect(jsonPath("$.uclariGizli").value(false));
    }

    @Test
    void gorunurlukHerYoldaUygulanir() throws Exception {
        Kullanici sahip = uye(), takipci = uye(), yabanci = uye();
        takip.kullaniciTakipEt(takipci.getId(), sahip.getId());
        Post p = gonderi(sahip, Gorunurluk.FOLLOWERS);
        String detay = "/api/posts/" + p.getId();

        gorur(p, sahip, true); gorur(p, takipci, true); gorur(p, yabanci, false); gorur(p, null, false);
        yap(get("/api/users/feed/following"), takipci).andExpect(content().string(containsString(p.getBaslik())));
        gonder(detay + "/like", "", yabanci).andExpect(status().isNotFound());
        gonder(detay + "/comments", "{\"icerik\":\"x\"}", yabanci).andExpect(status().isNotFound());
        yap(get("/api/comments/post/" + p.getId()), yabanci).andExpect(status().isNotFound());
        gonder("/api/reports", "{\"tur\":\"GONDERI\",\"hedefId\":" + p.getId() + ",\"neden\":\"SPAM\"}", yabanci).andExpect(status().isNotFound());

        // yalnızca sahibi değiştirebilir
        gorunurlukDegistir(p, takipci, "PRIVATE").andExpect(status().isForbidden());
        gorunurlukDegistir(p, sahip, "HERKES").andExpect(status().isBadRequest());
        gorunurlukDegistir(p, sahip, "PRIVATE").andExpect(status().isOk());
        gorur(p, takipci, false);
        // "Yalnızca Ben" gönderisi akışa düşmez, sahibi onu profilinde ve kendi sayfasında görür
        yap(get("/feed"), sahip).andExpect(content().string(not(containsString(p.getBaslik()))));
        yap(get("/posts/" + p.getId()), sahip).andExpect(status().isOk());
        yap(get("/profile"), sahip).andExpect(content().string(containsString(p.getBaslik())));
        yap(get("/api/users/feed/following"), takipci).andExpect(content().string(not(containsString(p.getBaslik()))));
        gorunurlukDegistir(p, sahip, "PUBLIC").andExpect(status().isOk());
        gorur(p, null, true);
    }

    private ResultActions gorunurlukDegistir(Post p, Kullanici k, String g) throws Exception {
        return yap(put("/api/posts/" + p.getId() + "/visibility").contentType(MediaType.APPLICATION_JSON).content("{\"gorunurluk\":\"" + g + "\"}"), k);
    }

    private void gorur(Post p, Kullanici k, boolean gormeli) throws Exception {
        var var = containsString(p.getBaslik());
        for (String detay : List.of("/api/posts/" + p.getId(), "/posts/" + p.getId())) yap(get(detay), k).andExpect(status().is(gormeli ? 200 : 404));
        for (String liste : List.of("/api/posts", "/feed", "/api/users/" + p.getKullanici().getId() + "/posts", p.getKullanici().equals(k) ? "/profile" : "/users/" + p.getKullanici().getKullaniciAdi())) {
            yap(get(liste), k).andExpect(status().isOk()).andExpect(content().string(gormeli ? var : not(var)));
        }
    }

    @Test
    void paylasirkenSecilenGorunurlukKaydedilirBulusmaYeriKopyalanmaz() throws Exception {
        Kullanici k = uye();
        GrupEtkinligi e = etkinlik(k, uye());
        for (String[] durum : new String[][]{{",\"gorunurluk\":\"FOLLOWERS\"", "FOLLOWERS"}, {"", "PUBLIC"}, {",\"gorunurluk\":\"herkes\"", null}}) {
            Aktivite a = aktiviteler.save(Aktivite.builder().kullanici(k).grupEtkinligi(e).rota(e.getRota()).baslik("Koşu").aktiviteTuru(AktiviteTuru.RUNNING)
                    .mesafeKm(1.0).sureSaniye(60).sureDakika(1).rotaKoordinatlariJson(ROTA).build());
            ResultActions s = gonder("/api/activities/" + a.getId() + "/share", "{\"baslik\":\"P\",\"gorseller\":[\"" + foto(k) + "\"]" + durum[0] + "}", k);
            if (durum[1] == null) { s.andExpect(status().isBadRequest()); continue; }
            s.andExpect(status().isOk());
            Post p = postlar.findByKullaniciIdOrderByOlusturulmaZamaniDesc(k.getId()).getFirst();
            assertEquals(durum[1], p.getGorunurluk().name());
            assertNull(p.getKonum());
        }
    }

    private String foto(Kullanici k) throws Exception {
        var cikti = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(8, 8, java.awt.image.BufferedImage.TYPE_INT_RGB), "jpg", cikti);
        return mvc.perform(multipart("/api/upload").file(new org.springframework.mock.web.MockMultipartFile("dosya", "a.jpg", "image/jpeg", cikti.toByteArray()))
                        .cookie(new Cookie(TokenService.CEREZ_ADI, tokenler.uret(k, false)))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString().replaceAll(".*(/uploads/[^\"]+).*", "$1");
    }

    // ---- E-posta doğrulaması ----

    private ResultActions kayitOl(String ad, String email, String sifre) throws Exception {
        return gonder("/api/auth/register", "{\"kullaniciAdi\":\"" + ad + "\",\"adSoyad\":\"A B\",\"email\":\"" + email + "\",\"sifre\":\"" + sifre
                + "\",\"aydinlatmaOkundu\":true,\"kosullarKabul\":true,\"onSekizYasinda\":true}", null);
    }

    private ResultActions girisYap(String ad, String sifre, String kod) throws Exception {
        return gonder("/api/auth/login", "{\"kullaniciAdiVeyaEmail\":\"" + ad + "\",\"sifre\":\"" + sifre + "\"" + (kod == null ? "" : ",\"kod\":\"" + kod + "\"") + "}", null);
    }

    private String sonBaglantiAnahtari(String adres) {
        ArgumentCaptor<String> metin = ArgumentCaptor.forClass(String.class);
        verify(eposta, atLeastOnce()).gonder(eq(adres), any(), metin.capture());
        return metin.getValue().replaceAll("(?s).*/eposta-dogrula#(\\S+).*", "$1");
    }

    @Test
    void dogrulanmayanHesapGiremezVeGorunmezBaglantiVeSifreyleAcilir() throws Exception {
        String ad = rastgeleAd(), adres = ad + "@t.com";
        kayitOl(ad, adres, SIFRE).andExpect(status().isOk()).andExpect(header().doesNotExist("Set-Cookie")).andExpect(jsonPath("$.veri").value(nullValue()));
        Kullanici k = kullanicilar.findByKullaniciAdi(ad).orElseThrow();
        assertTrue(k.isDogrulamaBekliyor());
        girisYap(ad, SIFRE, null).andExpect(status().isForbidden()).andExpect(jsonPath("$.neden").value("EPOSTA_DOGRULANMADI"));
        girisYap(ad, "yanlis", null).andExpect(status().isUnauthorized());
        yap(get("/api/auth/me"), k).andExpect(status().isUnauthorized());
        yap(get("/users/" + ad), uye()).andExpect(status().isNotFound());
        yap(get("/api/users/" + k.getId() + "/profile"), null).andExpect(status().isNotFound());

        String anahtar = sonBaglantiAnahtari(adres);
        gonder("/api/auth/eposta-dogrula", "{\"token\":\"" + anahtar + "\",\"sifre\":\"baskaSifre\"}", null).andExpect(status().isBadRequest());
        gonder("/api/auth/eposta-dogrula", "{\"token\":\"" + tokenler.sifirlamaTokeniUret(k) + "\",\"sifre\":\"" + SIFRE + "\"}", null).andExpect(status().isBadRequest());
        gonder("/api/auth/eposta-dogrula", "{\"token\":\"" + anahtar + "\",\"sifre\":\"" + SIFRE + "\"}", null).andExpect(status().isOk()).andExpect(cookie().exists(TokenService.CEREZ_ADI));
        girisYap(ad, SIFRE, null).andExpect(status().isOk());
        gonder("/api/auth/eposta-dogrula", "{\"token\":\"" + anahtar + "\",\"sifre\":\"" + SIFRE + "\"}", null).andExpect(status().isBadRequest());
        kayitOl(rastgeleAd(), adres, SIFRE).andExpect(status().isBadRequest());
    }

    @Test
    void adresinSahibiDogrulanmamisHesabinYerineKayitOlabilir() throws Exception {
        String adres = rastgeleAd() + "@t.com", ad = rastgeleAd();
        kayitOl(ad, adres, "saldirganSifre").andExpect(status().isOk());
        String eski = sonBaglantiAnahtari(adres);
        kayitOl(ad, adres, SIFRE).andExpect(status().isOk());
        gonder("/api/auth/eposta-dogrula", "{\"token\":\"" + eski + "\",\"sifre\":\"saldirganSifre\"}", null).andExpect(status().isBadRequest());
        gonder("/api/auth/eposta-dogrula", "{\"token\":\"" + sonBaglantiAnahtari(adres) + "\",\"sifre\":\"" + SIFRE + "\"}", null).andExpect(status().isOk());
    }

    @Test
    void yenidenGondermeVarOlanHesabiEleVermezVeSinirlidir() throws Exception {
        String ad = rastgeleAd();
        kayitOl(ad, ad + "@t.com", SIFRE);
        String varolan = null;
        for (String kim : List.of(ad, "olmayan-kisi", uye().getKullaniciAdi())) {
            String govde = gonder("/api/auth/dogrulama-gonder", "{\"kullaniciAdiVeyaEmail\":\"" + kim + "\"}", null).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString().replaceAll("\"zamanDamgasi\":\"[^\"]*\"", "");
            if (varolan == null) varolan = govde;
            assertEquals(varolan, govde);
        }
        verify(eposta, times(2)).gonder(eq(ad + "@t.com"), any(), any());
    }

    @Test
    void sifreYenilemekAdresiDeDogrularSuresiDolanHesapSilinir() throws Exception {
        String ad = rastgeleAd(), eskiAd = rastgeleAd();
        kayitOl(ad, ad + "@t.com", SIFRE);
        gonder("/api/auth/sifre-yenile", "{\"token\":\"" + tokenler.sifirlamaTokeniUret(kullanicilar.findByKullaniciAdi(ad).orElseThrow()) + "\",\"yeniSifre\":\"yeniSifre123\"}", null).andExpect(status().isOk());
        girisYap(ad, "yeniSifre123", null).andExpect(status().isOk());

        kayitOl(eskiAd, eskiAd + "@t.com", SIFRE);
        temizleyici.dogrulanmayanlariSil();
        Kullanici eski = kullanicilar.findByKullaniciAdi(eskiAd).orElseThrow();
        eski.setOlusturulmaZamani(LocalDateTime.now().minusDays(3));
        kullanicilar.save(eski);
        temizleyici.dogrulanmayanlariSil();
        assertTrue(kullanicilar.findByKullaniciAdi(eskiAd).isEmpty());
        assertTrue(kullanicilar.findByKullaniciAdi(ad).isPresent());
    }

    @Test
    void kosullarKabulEdilmedenKayitOlmaz() throws Exception {
        String ad = rastgeleAd();
        gonder("/api/auth/register", "{\"kullaniciAdi\":\"" + ad + "\",\"adSoyad\":\"A B\",\"email\":\"" + ad + "@t.com\",\"sifre\":\"" + SIFRE + "\",\"aydinlatmaOkundu\":true}", null)
                .andExpect(status().isBadRequest()).andExpect(content().string(containsString("kullanım koşullarını kabul et")));
        yap(get("/kullanim-kosullari"), null).andExpect(status().isOk()).andExpect(content().string(containsString("112")));
    }

    @Test
    void kosullarDegisinceGiristeYenidenOnayIstenir() throws Exception {
        Kullanici k = uye();
        k.setKosullarSurumu("eski");
        k = kullanicilar.save(k);
        girisYap(k.getKullaniciAdi(), SIFRE, null).andExpect(status().isForbidden()).andExpect(jsonPath("$.neden").value("KOSULLAR_ONAYLANMADI"));
        String onayli = "{\"kullaniciAdiVeyaEmail\":\"" + k.getKullaniciAdi() + "\",\"sifre\":\"" + SIFRE + "\",\"kosullarKabul\":true";
        gonder("/api/auth/login", onayli + "}", null).andExpect(status().isForbidden()); // 18 yaş beyanı eksik
        gonder("/api/auth/login", onayli + ",\"onSekizYasinda\":true}", null).andExpect(status().isOk());
        girisYap(k.getKullaniciAdi(), SIFRE, null).andExpect(status().isOk()); // bir kez onaylamak yeter
    }

    @Test
    void onSekizYasBeyaniOlmadanVeYanlisDavetKoduylaKayitOlmaz() throws Exception {
        String ad = rastgeleAd(), govde = "{\"kullaniciAdi\":\"" + ad + "\",\"adSoyad\":\"A B\",\"email\":\"" + ad + "@t.com\",\"sifre\":\"" + SIFRE
                + "\",\"aydinlatmaOkundu\":true,\"kosullarKabul\":true";
        gonder("/api/auth/register", govde + "}", null).andExpect(status().isBadRequest()).andExpect(content().string(containsString("18 yaşını")));
        Object servis = AopTestUtils.getTargetObject(authService);
        ReflectionTestUtils.setField(servis, "davetKodu", "gizli-davet");
        try {
            gonder("/api/auth/register", govde + ",\"onSekizYasinda\":true,\"davetKodu\":\"yanlis\"}", null)
                    .andExpect(status().isBadRequest()).andExpect(content().string(containsString("davetle")));
            yap(get("/register"), null).andExpect(content().string(containsString("inviteCode\"")));
            gonder("/api/auth/register", govde + ",\"onSekizYasinda\":true,\"davetKodu\":\"gizli-davet\"}", null).andExpect(status().isOk());
        } finally {
            ReflectionTestUtils.setField(servis, "davetKodu", "");
        }
    }

    // ---- İki adımlı giriş ----

    private static long adim() {
        return Instant.now().getEpochSecond() / 30;
    }

    @Test
    void yoneticiYetkisiYalnizcaIkiAdimliOturumda() throws Exception {
        Kullanici y = uye();
        y.setRol("ADMIN");
        y = kullanicilar.save(y);
        String ad = y.getKullaniciAdi();
        yap(get("/api/admin/reports"), y).andExpect(status().isForbidden());
        yap(get("/profile"), y).andExpect(content().string(allOf(containsString("/iki-adim"), not(containsString("id=\"tab-db\"")))));
        yap(get("/iki-adim"), y).andExpect(status().isOk());
        gonder("/api/auth/iki-adim/baslat", "{\"sifre\":\"" + SIFRE + "\"}", uye()).andExpect(status().isForbidden());
        gonder("/api/auth/iki-adim/baslat", "{\"sifre\":\"" + SIFRE + "\"}", null).andExpect(status().isUnauthorized());
        gonder("/api/auth/iki-adim/baslat", "{\"sifre\":\"yanlis\"}", y).andExpect(status().isBadRequest());

        String anahtar = gonder("/api/auth/iki-adim/baslat", "{\"sifre\":\"" + SIFRE + "\"}", y).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString().replaceAll(".*\"anahtar\":\"([A-Z2-7]+)\".*", "$1");
        assertNull(kullanicilar.findById(y.getId()).orElseThrow().getTotpAnahtari());
        gonder("/api/auth/iki-adim/onayla", "{\"kod\":\"abc\"}", y).andExpect(status().isBadRequest());
        Cookie eskiOturum = new Cookie(TokenService.CEREZ_ADI, tokenler.uret(y, false));
        Cookie yeni = gonder("/api/auth/iki-adim/onayla", "{\"kod\":\"" + totp.kodUret(anahtar, adim() - 1) + "\"}", y).andExpect(status().isOk())
                .andReturn().getResponse().getCookie(TokenService.CEREZ_ADI);
        mvc.perform(get("/api/auth/me").cookie(eskiOturum)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/reports").cookie(yeni)).andExpect(status().isOk());
        mvc.perform(get("/profile").cookie(yeni)).andExpect(content().string(containsString("id=\"tab-db\"")));

        girisYap(ad, SIFRE, null).andExpect(status().isForbidden()).andExpect(jsonPath("$.neden").value("IKI_ADIM")).andExpect(header().doesNotExist("Set-Cookie"));
        girisYap(ad, "yanlis", null).andExpect(status().isUnauthorized());
        girisYap(ad, SIFRE, "000").andExpect(status().isForbidden());
        String kod = totp.kodUret(anahtar, adim());
        girisYap(ad, SIFRE, kod).andExpect(status().isOk());
        girisYap(ad, SIFRE, kod).andExpect(status().isForbidden()); // aynı kod ikinci kez kullanılamaz
        // kod denemeleri farklı IP'lerden gelse de sınırlı
        for (int i = 0; i < 10; i++) girisYap(ad, SIFRE, "000");
        girisYap(ad, SIFRE, "000").andExpect(status().isTooManyRequests());

        // kod sorulmadan açılmış bir oturum yönetici sayılmaz
        Cookie kodsuz = new Cookie(TokenService.CEREZ_ADI, tokenler.uret(kullanicilar.findById(y.getId()).orElseThrow(), false));
        mvc.perform(get("/api/admin/reports").cookie(kodsuz)).andExpect(status().isForbidden());
    }

    @Test
    void rolVeGizliAlanlarJsonaYazilmaz() throws Exception {
        Kullanici y = uye();
        y.setRol("ADMIN");
        y.setTotpAnahtari("JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP");
        y = kullanicilar.save(y);
        yap(get("/api/auth/me"), y).andExpect(status().isOk()).andExpect(content().string(allOf(not(containsString("ADMIN")), not(containsString("JBSWY")), not(containsString("totp")), not(containsString("osullar")))));
        yap(get("/api/database/export-sql"), y).andExpect(status().isOk()).andExpect(content().string(not(containsString("JBSWY"))));
    }
}
