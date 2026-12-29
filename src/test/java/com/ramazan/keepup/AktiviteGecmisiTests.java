package com.ramazan.keepup;

import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Profildeki aktivite geçmişi: kimler görür, silme, tamamlanan ayrımı ve profil fotoğrafı bağlantıları */
@SpringBootTest
@TestPropertySource(properties = "keepup.upload-dir=target/test-uploads")
class AktiviteGecmisiTests {

    private static final String ROTA = "[[41.100000,29.000000],[41.150000,29.050000],[41.200000,29.100000]]";

    @Autowired WebApplicationContext baglam;
    @Autowired KullaniciRepository kullanicilar;
    @Autowired RotaRepository rotalar;
    @Autowired GrupEtkinligiRepository etkinlikler;
    @Autowired AktiviteRepository aktiviteler;
    @Autowired PostRepository postlar;
    @Autowired TakipRepository takipler;
    @Autowired TokenService tokenler;
    MockMvc mvc;

    @BeforeEach
    void kur() {
        mvc = MockMvcBuilders.webAppContextSetup(baglam).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    @Test
    void secimYapilmadiysaGecmisiYalnizcaSahibiGorur() throws Exception {
        Kullanici ben = kullanici(), yabanci = kullanici();
        aktivite(ben, "Gizli tur", true, null);
        gecmis(ben, yabanci).andExpect(jsonPath("$", hasSize(0)));
        gecmis(ben, null).andExpect(jsonPath("$", hasSize(0)));
        gecmis(ben, ben).andExpect(jsonPath("$", hasSize(1)));
        istek(get("/users/" + ben.getKullaniciAdi()), yabanci).andExpect(status().isOk())
                .andExpect(content().string(allOf(not(containsString("Gizli tur")), not(containsString("data-tab=\"activities\"")))));
        profil(ben, yabanci).andExpect(jsonPath("$.veri.acikBolumler", not(hasItem("ACTIVITIES"))))
                .andExpect(jsonPath("$.veri.gorunurlukler").value(nullValue()));
        profil(ben, ben).andExpect(jsonPath("$.veri.gorunurlukler.ACTIVITIES").value("PRIVATE"));
    }

    @Test
    void takipcilereAcilanGecmisiYabanciVeEngelliGoremez() throws Exception {
        Kullanici ben = kullanici(), takipci = kullanici(), yabanci = kullanici();
        aktivite(ben, "Takipçi turu", true, null);
        takipler.save(Takip.builder().takipci(takipci).takipEdilen(ben).build());
        gorunurluk(ben, "FOLLOWERS").andExpect(status().isOk());
        gecmis(ben, takipci).andExpect(jsonPath("$", hasSize(1)));
        gecmis(ben, yabanci).andExpect(jsonPath("$", hasSize(0)));
        gecmis(ben, null).andExpect(jsonPath("$", hasSize(0)));

        gorunurluk(ben, "PUBLIC").andExpect(status().isOk());
        gecmis(ben, null).andExpect(jsonPath("$", hasSize(1)));
        istek(post("/api/users/" + yabanci.getId() + "/block"), ben).andExpect(status().isOk());
        gecmis(ben, yabanci).andExpect(status().isNotFound());
        gecmis(yabanci, ben).andExpect(jsonPath("$", hasSize(0)));

        gorunurluk(ben, "PRIVATE").andExpect(status().isOk());
        gecmis(ben, takipci).andExpect(jsonPath("$", hasSize(0)));
        gorunurluk(ben, "HERKES").andExpect(status().isBadRequest());
        mvc.perform(put("/api/users/me/profile-visibility").contentType(MediaType.APPLICATION_JSON).content("{\"bolum\":\"ACTIVITIES\",\"gorunurluk\":\"PUBLIC\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void baskasinaRotaninUclariSaatVeBaglantilarGitmez() throws Exception {
        Kullanici ben = kullanici(), yabanci = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.COMPLETED, ben);
        Aktivite a = aktivite(ben, "Açık tur", true, e);
        Post gizli = postlar.save(Post.builder().kullanici(ben).baslik("Gizli gönderi").aktiviteTuru(AktiviteTuru.CYCLING).gorunurluk(Gorunurluk.PRIVATE).build());
        a.setPost(gizli);
        a.setPostOlarakPaylasildi(true);
        aktiviteler.save(a);
        gorunurluk(ben, "PUBLIC");
        gecmis(ben, yabanci)
                .andExpect(jsonPath("$[0].rotaKoordinatlariJson", allOf(startsWith("[["), not(containsString("[41.1,29.0]")), not(containsString("[41.2,29.1]")))))
                .andExpect(jsonPath("$[0].uclariGizli").value(true))
                .andExpect(jsonPath("$[0].tamamlanmaZamani", containsString("T00:00")))
                .andExpect(jsonPath("$[0].baslamaZamani").value(nullValue()))
                .andExpect(jsonPath("$[0].etkinlikId").value(nullValue()))
                .andExpect(jsonPath("$[0].rotaId").value(nullValue()))
                .andExpect(jsonPath("$[0].postId").value(nullValue()));
        istek(get("/users/" + ben.getKullaniciAdi()), yabanci).andExpect(status().isOk())
                .andExpect(content().string(allOf(containsString("Açık tur"), not(containsString("41.100000,29.000000")),
                        not(containsString("/posts/" + gizli.getId() + "\"")), not(containsString("aktiviteSil(" + a.getId())), not(containsString("data-bolum")))));
        gecmis(ben, ben).andExpect(jsonPath("$[0].rotaKoordinatlariJson").value(ROTA)).andExpect(jsonPath("$[0].postId").value(gizli.getId()));
    }

    @Test
    void yalnizcaSahibiSilerGonderisiKalir() throws Exception {
        Kullanici ben = kullanici(), yabanci = kullanici();
        Aktivite a = aktivite(ben, "Silinecek", true, etkinlik(EtkinlikDurumu.COMPLETED, ben));
        Post p = postlar.save(Post.builder().kullanici(ben).baslik("Paylaşım").aktiviteTuru(AktiviteTuru.CYCLING).build());
        a.setPost(p);
        aktiviteler.save(a);
        istek(delete("/api/activities/" + a.getId()), yabanci).andExpect(status().isForbidden());
        istek(delete("/api/activities/" + a.getId()), ben).andExpect(status().isOk());
        assertFalse(aktiviteler.existsById(a.getId()));
        assertTrue(postlar.existsById(p.getId()));
        profil(ben, ben).andExpect(jsonPath("$.veri.toplamAktivite").value(0)).andExpect(jsonPath("$.veri.toplamMesafeKm").value(0.0));
    }

    @Test
    void grupHalaYoldaykenSilinemezAyrilincaSilinir() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben);
        Aktivite a = aktivite(ben, "Erken bitti", false, e);
        istek(delete("/api/activities/" + a.getId()), ben).andExpect(status().isBadRequest()).andExpect(jsonPath("$.mesaj", containsString("hâlâ sürüyor")));
        assertTrue(aktiviteler.existsById(a.getId()));
        istek(post("/api/events/" + e.getId() + "/leave"), ben).andExpect(status().isOk());
        istek(delete("/api/activities/" + a.getId()), ben).andExpect(status().isOk());
    }

    @Test
    void profildeTamamlananlarAyriListelenir() throws Exception {
        Kullanici ben = kullanici();
        aktivite(ben, "Biten tur", true, etkinlik(EtkinlikDurumu.COMPLETED, ben));
        aktivite(ben, "Yarım tur", false, null);
        aktivite(ben, "Eski kayıt", null, null);
        etkinlik(EtkinlikDurumu.PLANNED, ben);
        String sayfa = istek(get("/profile"), ben).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(sayfa.contains("✓ Tamamlanan (1)") && sayfa.contains("Tamamlanmayan (2)"));
        String tamamlanan = sayfa.substring(sayfa.indexOf("data-gecmis-liste=\"tamamlanan\""), sayfa.indexOf("data-gecmis-liste=\"tamamlanmayan\""));
        assertTrue(tamamlanan.contains("Biten tur") && !tamamlanan.contains("Yarım tur") && !tamamlanan.contains("Eski kayıt"));
        assertTrue(sayfa.contains("Yaklaşan ve sürenler (1)") && sayfa.contains("Tamamlananlar (1)") && !sayfa.contains("İptal edilenler"));
    }

    @Test
    void profilFotografiKisininProfilineGoturur() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        istek(get("/users/id/" + dost.getId()), ben).andExpect(redirectedUrl("/users/" + dost.getKullaniciAdi()));
        istek(get("/users/id/999999999"), ben).andExpect(status().isNotFound());
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.PLANNED, dost, ben);
        for (String sayfa : List.of("/routes", "/chat/" + e.getId())) {
            istek(get(sayfa), ben).andExpect(status().isOk()).andExpect(content().string(containsString("href=\"/users/id/" + dost.getId() + "\"")));
        }
        istek(post("/api/users/" + ben.getId() + "/block"), dost).andExpect(status().isOk());
        istek(get("/users/id/" + dost.getId()), ben).andExpect(status().isNotFound());
    }

    private Kullanici kullanici() {
        String ad = "g" + UUID.randomUUID().toString().substring(0, 12);
        return kullanicilar.save(Kullanici.builder().kullaniciAdi(ad).adSoyad("Üye " + ad).email(ad + "@test.com").sifre("x").build());
    }

    private Aktivite aktivite(Kullanici k, String baslik, Boolean tamam, GrupEtkinligi e) {
        return aktiviteler.save(Aktivite.builder().kullanici(k).baslik(baslik).aktiviteTuru(AktiviteTuru.CYCLING).mesafeKm(12.0).sureSaniye(1800).sureDakika(30)
                .grupEtkinligi(e).rota(e != null ? e.getRota() : null).rotaTamamlandi(tamam).rotaKoordinatlariJson(ROTA)
                .baslamaZamani(LocalDateTime.now().minusHours(1)).tamamlanmaZamani(LocalDateTime.of(2026, 12, 20, 18, 45)).build());
    }

    /** İlk kişi organizatördür */
    private GrupEtkinligi etkinlik(EtkinlikDurumu durum, Kullanici... uyeler) {
        boolean planli = durum == EtkinlikDurumu.PLANNED;
        Rota rota = rotalar.save(Rota.builder().kullanici(uyeler[0]).baslik("Tur").aktiviteTuru(AktiviteTuru.CYCLING).rotaKoordinatlariJson(ROTA).build());
        return etkinlikler.save(GrupEtkinligi.builder().rota(rota).organizator(uyeler[0]).baslik("Pazar turu").aktiviteTuru(AktiviteTuru.CYCLING)
                .etkinlikTarihi(LocalDate.now().plusDays(planli ? 1 : 0)).etkinlikSaati(planli ? LocalTime.NOON : LocalTime.MIDNIGHT)
                .durum(durum).baslamaZamani(planli ? null : LocalDateTime.now())
                .katilimcilar(new ArrayList<>(Stream.of(uyeler).map(AktiviteKatilimcisi::of).toList())).build());
    }

    private ResultActions gecmis(Kullanici sahip, Kullanici bakan) throws Exception {
        return istek(get("/api/users/" + sahip.getId() + "/activities"), bakan);
    }

    private ResultActions profil(Kullanici sahip, Kullanici bakan) throws Exception {
        return istek(get("/api/users/" + sahip.getId() + "/profile"), bakan);
    }

    private ResultActions gorunurluk(Kullanici k, String secim) throws Exception {
        return istek(put("/api/users/me/profile-visibility").contentType(MediaType.APPLICATION_JSON).content("{\"bolum\":\"ACTIVITIES\",\"gorunurluk\":\"" + secim + "\"}"), k);
    }

    private ResultActions istek(MockHttpServletRequestBuilder istek, Kullanici k) throws Exception {
        return mvc.perform(k == null ? istek : istek.header("Authorization", "Bearer " + tokenler.uret(k, false)));
    }
}
