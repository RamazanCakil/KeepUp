package com.ramazan.keepup;

import com.jayway.jsonpath.JsonPath;
import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.data_transfer.KonumGuncellemeIstegi;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.*;
import com.ramazan.keepup.service.*;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** İçerik şikayeti, kullanıcı engelleme ve yöneticinin şikayetleri sonuçlandırması */
@SpringBootTest
@TestPropertySource(properties = {"keepup.satici.eposta=destek@test.keepup", "keepup.upload-dir=target/test-uploads"})
class SikayetEngelTests {

    @Autowired WebApplicationContext baglam;
    @Autowired KullaniciRepository kullanicilar;
    @Autowired RotaRepository rotalar;
    @Autowired GrupEtkinligiRepository etkinlikler;
    @Autowired PostRepository postlar;
    @Autowired YorumRepository yorumlar;
    @Autowired ChatMesajiRepository mesajlar;
    @Autowired TakipRepository takipler;
    @Autowired EngellemeRepository engeller;
    @Autowired SikayetRepository sikayetler;
    @Autowired PostService postService;
    @Autowired ChatService chatService;
    @Autowired CanliKonumService konumService;
    @Autowired VeritabaniYedekService yedekService;
    @Autowired TokenService tokenService;
    @Autowired PasswordEncoder sifreKodlayici;
    @MockitoBean EpostaService epostaService;
    MockMvc mvc;

    @BeforeEach
    void kur() {
        mvc = MockMvcBuilders.webAppContextSetup(baglam).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private Kullanici kullanici(String rol) {
        String ad = "s" + UUID.randomUUID().toString().substring(0, 12);
        return kullanicilar.save(Kullanici.builder().kullaniciAdi(ad).adSoyad("Ad " + ad).email(ad + "@t.com")
                .sifre(sifreKodlayici.encode("dogruSifre1")).rol(rol)
                .kosullarSurumu(com.ramazan.keepup.config.SaticiBilgileri.METIN_SURUMU).yasBeyanZamani(LocalDateTime.now())
                .totpAnahtari("ADMIN".equals(rol) ? "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP" : null).build());
    }

    private Kullanici uye() {
        return kullanici("USER");
    }

    private ResultActions istek(HttpMethod metot, String adres, Kullanici k, String govde) throws Exception {
        var i = request(metot, adres);
        if (k != null) i.cookie(new Cookie(TokenService.CEREZ_ADI, tokenService.uret(k, k.getTotpAnahtari() != null)));
        if (govde != null) i.contentType(MediaType.APPLICATION_JSON).content(govde);
        return mvc.perform(i);
    }

    private ResultActions al(String adres, Kullanici k) throws Exception {
        return istek(HttpMethod.GET, adres, k, null);
    }

    private ResultActions gonder(String adres, Kullanici k) throws Exception {
        return istek(HttpMethod.POST, adres, k, null);
    }

    private void engelle(Kullanici kim, Kullanici kimi) throws Exception {
        gonder("/api/users/" + kimi.getId() + "/block", kim).andExpect(status().isOk());
    }

    private ResultActions sikayet(Kullanici kim, SikayetTuru tur, Long id) throws Exception {
        return istek(HttpMethod.POST, "/api/reports", kim, "{\"tur\":\"" + tur + "\",\"hedefId\":" + id + ",\"neden\":\"HAKARET\",\"aciklama\":\"rahatsız edici\"}");
    }

    private Post gonderi(Kullanici k) {
        return postlar.save(Post.builder().kullanici(k).baslik("Başlık-" + k.getKullaniciAdi()).gorunurluk(Gorunurluk.PUBLIC)
                .aktiviteTuru(AktiviteTuru.RUNNING).rotaKoordinatlariJson("[]").build());
    }

    private GrupEtkinligi etkinlik(EtkinlikDurumu durum, Kullanici duzenleyen, Kullanici... katilanlar) {
        Rota rota = rotalar.save(Rota.builder().kullanici(duzenleyen).baslik("R").aktiviteTuru(AktiviteTuru.RUNNING).mesafeKm(1.0).tahminiDakika(6)
                .rotaKoordinatlariJson("[[41.1,29.0],[41.2,29.1]]").build());
        List<AktiviteKatilimcisi> liste = new ArrayList<>(List.of(AktiviteKatilimcisi.of(duzenleyen)));
        Arrays.stream(katilanlar).map(AktiviteKatilimcisi::of).forEach(liste::add);
        return etkinlikler.save(GrupEtkinligi.builder().rota(rota).organizator(duzenleyen).baslik("Etkinlik-" + duzenleyen.getKullaniciAdi()).durum(durum)
                .bulusmaNoktasi("Park").aktiviteTuru(AktiviteTuru.RUNNING).etkinlikTarihi(LocalDate.now().plusDays(1)).etkinlikSaati(LocalTime.NOON)
                .katilimcilar(liste).build());
    }

    @Test
    void engelIkiYonluGizlerVeKaldirilincaGeriGelir() throws Exception {
        Kullanici ali = uye(), veli = uye(), can = uye();
        Post aliPost = gonderi(ali), veliPost = gonderi(veli), canPost = gonderi(can);
        GrupEtkinligi veliEtkinlik = etkinlik(EtkinlikDurumu.PLANNED, veli, ali, can);
        postService.yorumEkle(canPost.getId(), "aliden", ali);
        postService.yorumEkle(canPost.getId(), "veliden", veli);
        takipler.save(Takip.builder().takipci(ali).takipEdilen(veli).build());
        takipler.save(Takip.builder().takipci(veli).takipEdilen(ali).build());

        engelle(ali, veli);
        engelle(ali, veli); // ikinci kez basmak hata vermez
        assertEquals(List.of(veli.getId()), engeller.engellediklerininIdleri(ali.getId()));

        for (Kullanici[] cift : new Kullanici[][]{{ali, veli}, {veli, ali}}) {
            Kullanici bakan = cift[0], diger = cift[1];
            Post digerPost = diger == ali ? aliPost : veliPost;
            String baslik = digerPost.getBaslik();
            al("/api/posts", bakan).andExpect(content().string(not(containsString(baslik)))).andExpect(content().string(containsString(canPost.getBaslik())));
            al("/", bakan).andExpect(status().isOk()).andExpect(content().string(not(containsString(baslik))));
            al("/api/posts/" + digerPost.getId(), bakan).andExpect(status().isNotFound());
            al("/posts/" + digerPost.getId(), bakan).andExpect(status().isNotFound());
            gonder("/api/posts/" + digerPost.getId() + "/like", bakan).andExpect(status().isNotFound());
            istek(HttpMethod.POST, "/api/posts/" + digerPost.getId() + "/comments", bakan, "{\"icerik\":\"x\"}").andExpect(status().isNotFound());
            al("/api/comments/post/" + digerPost.getId(), bakan).andExpect(status().isNotFound());
            gonder("/api/users/" + diger.getId() + "/follow", bakan).andExpect(status().isNotFound());

            String gizli = diger == ali ? "aliden" : "veliden", acik = diger == ali ? "veliden" : "aliden";
            al("/api/comments/post/" + canPost.getId(), bakan).andExpect(jsonPath("$.veri", hasSize(1))).andExpect(jsonPath("$.veri[0].icerik").value(acik));
            al("/api/posts/" + canPost.getId(), bakan).andExpect(jsonPath("$.yorumSayisi").value(1));
            al("/posts/" + canPost.getId(), bakan).andExpect(status().isOk()).andExpect(content().string(not(containsString(gizli))));
        }
        // Üçüncü kişi ve girişsiz ziyaretçi için bir şey değişmez
        al("/api/posts/" + canPost.getId(), can).andExpect(jsonPath("$.yorumSayisi").value(2));
        al("/api/posts/" + veliPost.getId(), null).andExpect(status().isOk());

        assertFalse(takipler.existsByTakipciIdAndTakipEdilenId(ali.getId(), veli.getId()));
        assertFalse(takipler.existsByTakipciIdAndTakipEdilenId(veli.getId(), ali.getId()));

        // Başlamamış etkinlikten çıkarıldı, göremez ve yeniden katılamaz; can etkilenmez
        String e = "/api/events/" + veliEtkinlik.getId();
        al(e, ali).andExpect(status().isNotFound());
        al("/events/" + veliEtkinlik.getId(), ali).andExpect(status().isNotFound());
        gonder(e + "/join", ali).andExpect(status().isNotFound());
        al("/api/events", ali).andExpect(content().string(not(containsString(veliEtkinlik.getBaslik()))));
        al("/routes", ali).andExpect(status().isOk()).andExpect(content().string(not(containsString(veliEtkinlik.getBaslik()))));
        al("/api/users/" + can.getId() + "/events", ali).andExpect(jsonPath("$", hasSize(0)));
        al(e, can).andExpect(jsonPath("$.katilimcilar", hasSize(2)));

        // Engellenen, engelleyenin profilini hiç açamaz; engelleyen yalnızca engeli kaldırmak için açar
        al("/api/users/" + ali.getId() + "/profile", veli).andExpect(status().isNotFound());
        al("/users/" + ali.getKullaniciAdi(), veli).andExpect(status().isNotFound());
        al("/api/users/" + veli.getId() + "/profile", ali).andExpect(jsonPath("$.veri.engelledimMi").value(true));
        al("/api/users/" + veli.getId() + "/posts", ali).andExpect(jsonPath("$", hasSize(0)));
        al("/users/" + veli.getKullaniciAdi(), ali).andExpect(status().isOk()).andExpect(content().string(containsString("Engeli Kaldır")))
                .andExpect(content().string(not(containsString(veliPost.getBaslik()))));
        al("/api/users/me/blocked", ali).andExpect(jsonPath("$.veri", hasSize(1))).andExpect(jsonPath("$.veri[0].id").value(veli.getId()))
                .andExpect(content().string(not(containsString("@t.com"))));
        al("/api/users/me/blocked", veli).andExpect(jsonPath("$.veri", hasSize(0)));

        // Engellenen kişi engeli kendisi kaldıramaz
        istek(HttpMethod.DELETE, "/api/users/" + ali.getId() + "/block", veli, null).andExpect(status().isOk());
        al("/api/posts/" + aliPost.getId(), veli).andExpect(status().isNotFound());
        istek(HttpMethod.DELETE, "/api/users/" + veli.getId() + "/block", ali, null).andExpect(status().isOk());
        al("/api/posts/" + aliPost.getId(), veli).andExpect(status().isOk());
        al("/api/posts/" + veliPost.getId(), ali).andExpect(status().isOk());
    }

    @Test
    void ortakSohbetteMesajVeCanliKonumGizlenir() throws Exception {
        Kullanici ali = uye(), veli = uye(), can = uye();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, veli, ali, can);
        chatService.mesajGonder(e.getId(), "veliden mesaj", veli);
        chatService.mesajGonder(e.getId(), "candan mesaj", can);
        engelle(ali, veli);

        String adres = "/api/events/" + e.getId();
        // Süren etkinliğin katılımcısı olarak kalır, yalnızca birbirlerini görmezler
        al(adres, ali).andExpect(status().isOk());
        al(adres + "/messages", ali).andExpect(content().string(not(containsString("veliden")))).andExpect(content().string(containsString("candan")));
        al(adres + "/messages?sonra=0", ali).andExpect(content().string(not(containsString("veliden"))));
        al("/chat/" + e.getId(), ali).andExpect(status().isOk()).andExpect(content().string(not(containsString("veliden"))));
        chatService.mesajGonder(e.getId(), "aliden mesaj", ali);
        al(adres + "/messages", veli).andExpect(content().string(not(containsString("aliden"))));
        al(adres + "/messages", can).andExpect(content().string(allOf(containsString("aliden"), containsString("veliden"))));

        for (Kullanici k : List.of(ali, veli, can)) {
            KonumGuncellemeIstegi konum = new KonumGuncellemeIstegi();
            konum.setLat(41.0);
            konum.setLng(29.0);
            konumService.konumGuncelle(e.getId(), k, konum);
        }
        al(adres + "/live-locations", ali).andExpect(jsonPath("$.veri[*].kullaniciId", containsInAnyOrder(ali.getId().intValue(), can.getId().intValue())));
        al(adres + "/live-locations", veli).andExpect(jsonPath("$.veri[*].kullaniciId", containsInAnyOrder(veli.getId().intValue(), can.getId().intValue())));
        al(adres + "/live-locations", can).andExpect(jsonPath("$.veri", hasSize(3)));
    }

    @Test
    void engelleVeSikayetKurallari() throws Exception {
        Kullanici ali = uye(), veli = uye(), yabanci = uye();
        gonder("/api/users/" + ali.getId() + "/block", ali).andExpect(status().isBadRequest());
        gonder("/api/users/999999999/block", ali).andExpect(status().isNotFound());
        gonder("/api/users/" + ali.getId() + "/block", null).andExpect(status().isUnauthorized());

        Post post = gonderi(ali);
        sikayet(null, SikayetTuru.GONDERI, post.getId()).andExpect(status().isUnauthorized());
        sikayet(ali, SikayetTuru.GONDERI, post.getId()).andExpect(status().isBadRequest());
        sikayet(veli, SikayetTuru.GONDERI, 999999999L).andExpect(status().isNotFound());
        istek(HttpMethod.POST, "/api/reports", veli, "{\"tur\":\"GONDERI\",\"hedefId\":" + post.getId() + "}").andExpect(status().isBadRequest());

        // Sohbet mesajını yalnızca o grubun üyesi şikayet edebilir, yoksa numara deneyerek mesaj varlığı öğrenilirdi
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.PLANNED, ali, veli);
        Long mesaj = chatService.mesajGonder(e.getId(), "kötü söz", ali).getId();
        sikayet(yabanci, SikayetTuru.MESAJ, mesaj).andExpect(status().isNotFound());
        sikayet(veli, SikayetTuru.MESAJ, mesaj).andExpect(status().isOk());

        clearInvocations(epostaService);
        sikayet(veli, SikayetTuru.GONDERI, post.getId()).andExpect(status().isOk());
        sikayet(veli, SikayetTuru.GONDERI, post.getId()).andExpect(status().isOk()); // ikinci kez kaydedilmez
        verify(epostaService, times(1)).gonder(eq("destek@test.keepup"), anyString(), contains("Gönderi"));
        assertEquals(2, sikayetler.findAll().stream().filter(s -> s.getSikayetEden().getId().equals(veli.getId())).count());

        for (int i = 0; i < 17; i++) sikayet(veli, SikayetTuru.GONDERI, post.getId()).andExpect(status().isOk());
        sikayet(veli, SikayetTuru.GONDERI, post.getId()).andExpect(status().isTooManyRequests());
    }

    private Integer sikayetNo(Kullanici yonetici, SikayetTuru tur, Long hedefId) throws Exception {
        String json = al("/api/admin/reports", yonetici).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Integer> idler = JsonPath.read(json, "$.veri[?(@.tur=='" + tur + "' && @.hedefId==" + hedefId + ")].id");
        return idler.isEmpty() ? null : idler.get(0);
    }

    @Test
    void yoneticiSikayetleriSonuclandirir() throws Exception {
        Kullanici yonetici = kullanici("ADMIN"), kotu = uye(), ali = uye(), veli = uye();
        Post post = gonderi(kotu), aliPost = gonderi(ali);
        postService.begeniDegistir(post.getId(), ali);
        Yorum yorum = postService.yorumEkle(aliPost.getId(), "kötü yorum", kotu);
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.PLANNED, kotu, ali);
        ChatMesaji mesaj = chatService.mesajGonder(e.getId(), "kötü mesaj", kotu);
        sikayet(ali, SikayetTuru.GONDERI, post.getId()).andExpect(status().isOk());
        sikayet(veli, SikayetTuru.GONDERI, post.getId()).andExpect(status().isOk());
        sikayet(ali, SikayetTuru.YORUM, yorum.getId()).andExpect(status().isOk());
        sikayet(ali, SikayetTuru.MESAJ, mesaj.getId()).andExpect(status().isOk());
        sikayet(ali, SikayetTuru.ETKINLIK, e.getId()).andExpect(status().isOk());
        sikayet(ali, SikayetTuru.KULLANICI, kotu.getId()).andExpect(status().isOk());

        // Üye yönetici adreslerini kullanamaz
        Integer no = sikayetNo(yonetici, SikayetTuru.GONDERI, post.getId());
        al("/api/admin/reports", ali).andExpect(status().isForbidden());
        al("/api/admin/reports", null).andExpect(status().isUnauthorized());
        gonder("/api/admin/reports/" + no + "/remove", ali).andExpect(status().isForbidden());
        gonder("/api/admin/users/" + veli.getId() + "/suspend", ali).andExpect(status().isForbidden());
        al("/profile", ali).andExpect(content().string(not(containsString("tab-reports"))));
        al("/profile", yonetici).andExpect(status().isOk()).andExpect(content().string(containsString("tab-reports")));

        gonder("/api/admin/reports/" + no + "/remove", yonetici).andExpect(status().isOk());
        assertFalse(postlar.existsById(post.getId()));
        assertNull(sikayetNo(yonetici, SikayetTuru.GONDERI, post.getId())); // iki kişinin şikayeti de kapandı

        gonder("/api/admin/reports/" + sikayetNo(yonetici, SikayetTuru.YORUM, yorum.getId()) + "/remove", yonetici).andExpect(status().isOk());
        assertFalse(yorumlar.existsById(yorum.getId()));
        assertTrue(postlar.existsById(aliPost.getId()));
        gonder("/api/admin/reports/" + sikayetNo(yonetici, SikayetTuru.MESAJ, mesaj.getId()) + "/close", yonetici).andExpect(status().isOk());
        assertTrue(mesajlar.existsById(mesaj.getId()));
        gonder("/api/admin/reports/" + sikayetNo(yonetici, SikayetTuru.ETKINLIK, e.getId()) + "/remove", yonetici).andExpect(status().isOk());
        assertFalse(etkinlikler.existsById(e.getId()));

        String yedek = yedekService.sqlDokumuUret();
        assertTrue(yedek.contains("INSERT INTO `reports`") && yedek.contains("CREATE TABLE `user_blocks`"));
    }

    @Test
    void askidakiHesapGirisYapamazVeIcerigiGorunmez() throws Exception {
        Kullanici yonetici = kullanici("ADMIN"), kotu = uye(), ali = uye();
        Post post = gonderi(kotu);
        sikayet(ali, SikayetTuru.KULLANICI, kotu.getId()).andExpect(status().isOk());
        Integer no = sikayetNo(yonetici, SikayetTuru.KULLANICI, kotu.getId());
        gonder("/api/admin/reports/" + no + "/remove", yonetici).andExpect(status().isBadRequest());
        gonder("/api/admin/users/" + yonetici.getId() + "/suspend", yonetici).andExpect(status().isBadRequest());

        al("/api/auth/me", kotu).andExpect(status().isOk());
        gonder("/api/admin/users/" + kotu.getId() + "/suspend", yonetici).andExpect(status().isOk());
        assertNull(sikayetNo(yonetici, SikayetTuru.KULLANICI, kotu.getId()));
        al("/api/auth/me", kotu).andExpect(status().isUnauthorized()); // açık oturumu da kapandı
        String giris = "{\"kullaniciAdiVeyaEmail\":\"" + kotu.getKullaniciAdi() + "\",\"sifre\":\"dogruSifre1\"}";
        istek(HttpMethod.POST, "/api/auth/login", null, giris).andExpect(status().isForbidden()).andExpect(content().string(containsString("askıya alındı")));
        al("/api/posts/" + post.getId(), null).andExpect(status().isNotFound());
        al("/api/posts", null).andExpect(content().string(not(containsString(post.getBaslik()))));
        al("/api/users/" + kotu.getId() + "/profile", ali).andExpect(status().isNotFound());

        istek(HttpMethod.DELETE, "/api/admin/users/" + kotu.getId() + "/suspend", yonetici, null).andExpect(status().isOk());
        istek(HttpMethod.POST, "/api/auth/login", null, giris).andExpect(status().isOk());
        al("/api/posts/" + post.getId(), null).andExpect(status().isOk());
    }

    @Test
    void hesapSilinincaEngelVeSikayetleriDeSilinir() throws Exception {
        Kullanici ali = uye(), veli = uye();
        engelle(ali, veli);
        engelle(veli, ali);
        sikayet(ali, SikayetTuru.KULLANICI, veli.getId()).andExpect(status().isOk());
        sikayet(veli, SikayetTuru.KULLANICI, ali.getId()).andExpect(status().isOk());
        istek(HttpMethod.POST, "/api/auth/hesabimi-sil", ali, "{\"sifre\":\"dogruSifre1\"}").andExpect(status().isOk());
        assertFalse(kullanicilar.existsById(ali.getId()));
        assertTrue(engeller.engellediklerininIdleri(veli.getId()).isEmpty());
        assertTrue(sikayetler.findAll().stream().noneMatch(s -> s.getHedefId().equals(ali.getId()) && s.getTur() == SikayetTuru.KULLANICI));
    }
}
