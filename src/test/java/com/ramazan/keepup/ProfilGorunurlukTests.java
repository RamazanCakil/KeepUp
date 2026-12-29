package com.ramazan.keepup;

import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.*;
import com.ramazan.keepup.service.VeritabaniYedekService;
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
import java.util.UUID;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Profildeki etkinlikleri, kayıtlı rotaları ve Premium istatistikleri kimler görür? */
@SpringBootTest
@TestPropertySource(properties = "keepup.upload-dir=target/test-uploads")
class ProfilGorunurlukTests {

    private static final String ROTA = "[[41.100000,29.000000],[41.150000,29.050000],[41.200000,29.100000]]";

    @Autowired WebApplicationContext baglam;
    @Autowired KullaniciRepository kullanicilar;
    @Autowired RotaRepository rotalar;
    @Autowired GrupEtkinligiRepository etkinlikler;
    @Autowired AktiviteRepository aktiviteler;
    @Autowired TakipRepository takipler;
    @Autowired TokenService tokenler;
    @Autowired VeritabaniYedekService yedek;
    MockMvc mvc;

    @BeforeEach
    void kur() {
        mvc = MockMvcBuilders.webAppContextSetup(baglam).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    @Test
    void secimYapilmadiysaEskisiGibidir() throws Exception {
        Kullanici ben = premium(), yabanci = kullanici(false);
        rota(ben, "Evden sahile");
        etkinlik("Pazar turu", EtkinlikDurumu.PLANNED, ben);
        al(ben, "routes", yabanci).andExpect(jsonPath("$", hasSize(0)));
        al(ben, "statistics", yabanci).andExpect(jsonPath("$.veri").value(nullValue()));
        al(ben, "events", yabanci).andExpect(jsonPath("$", hasSize(1)));
        al(ben, "events", null).andExpect(jsonPath("$", hasSize(0)));
        al(ben, "profile", yabanci).andExpect(jsonPath("$.veri.acikBolumler", containsInAnyOrder("PLANNED_EVENTS", "COMPLETED_EVENTS")))
                .andExpect(jsonPath("$.veri.kayitliRotaSayisi").value(nullValue())).andExpect(jsonPath("$.veri.gorunurlukler").value(nullValue()));
        al(ben, "profile", ben).andExpect(jsonPath("$.veri.gorunurlukler.PLANNED_EVENTS").value("PUBLIC"))
                .andExpect(jsonPath("$.veri.gorunurlukler.ROUTES").value("PRIVATE")).andExpect(jsonPath("$.veri.gorunurlukler.STATISTICS").value("PRIVATE"));
        sayfa(ben, yabanci).andExpect(content().string(allOf(not(containsString("Evden sahile")), not(containsString("data-tab=\"routes\"")),
                not(containsString("data-tab=\"stats\"")), containsString("data-tab=\"events\""))));
    }

    @Test
    void planlananVeTamamlananEtkinliklerAyriAyriGizlenir() throws Exception {
        Kullanici ben = kullanici(false), yabanci = kullanici(false), takipci = kullanici(false);
        takipler.save(Takip.builder().takipci(takipci).takipEdilen(ben).build());
        etkinlik("Gelecek tur", EtkinlikDurumu.PLANNED, ben);
        etkinlik("Süren tur", EtkinlikDurumu.ACTIVE, ben);
        etkinlik("İptal tur", EtkinlikDurumu.CANCELLED, ben);
        etkinlik("Biten tur", EtkinlikDurumu.COMPLETED, ben);

        sec(ben, "PLANNED_EVENTS", "PRIVATE");
        al(ben, "events", yabanci).andExpect(jsonPath("$[*].baslik", contains("Biten tur")));
        sec(ben, "PLANNED_EVENTS", "FOLLOWERS");
        sec(ben, "COMPLETED_EVENTS", "PRIVATE");
        al(ben, "events", takipci).andExpect(jsonPath("$[*].baslik", containsInAnyOrder("Gelecek tur", "Süren tur", "İptal tur")));
        al(ben, "events", yabanci).andExpect(jsonPath("$", hasSize(0)));
        sayfa(ben, yabanci).andExpect(content().string(allOf(not(containsString("Gelecek tur")), not(containsString("Biten tur")), not(containsString("data-tab=\"events\"")))));
        // Kendi listem (uygulamada sohbet listesi de budur) seçimden etkilenmez
        al(ben, "events", ben).andExpect(jsonPath("$", hasSize(4)));
    }

    @Test
    void acilsaBileKisiSartiBekleyenGrubaKatildigiAnlasilmaz() throws Exception {
        Kullanici ben = kullanici(false), dost = kullanici(false), yabanci = kullanici(false);
        GrupEtkinligi e = etkinlik("Bekleyen tur", EtkinlikDurumu.PLANNED, dost, ben);
        e.setKisiSarti(4);
        etkinlikler.save(e);
        sec(ben, "PLANNED_EVENTS", "PUBLIC");
        al(ben, "events", yabanci).andExpect(jsonPath("$", hasSize(0)));
        al(ben, "events", dost).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void acilanRotalarinUclariVeYerAdlariGitmez() throws Exception {
        Kullanici ben = kullanici(false), yabanci = kullanici(false);
        Rota r = rota(ben, "Sahil turu");
        sec(ben, "ROUTES", "PUBLIC");
        for (Kullanici bakan : new Kullanici[]{yabanci, null}) {
            al(ben, "routes", bakan).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].baslik").value("Sahil turu"))
                    .andExpect(jsonPath("$[0].uclariGizli").value(true))
                    .andExpect(jsonPath("$[0].rotaKoordinatlariJson", startsWith("[[")))
                    .andExpect(content().string(allOf(not(containsString("41.1,29.0]")), not(containsString("41.2,29.1]")), not(containsString("41.100000")),
                            not(containsString("Ev sokağı")), not(containsString("Gizli not")), not(containsString("baslangicLat")), not(containsString("@test.com")))));
            sayfa(ben, bakan).andExpect(content().string(allOf(containsString("Sahil turu"), containsString("Rotaları"), not(containsString("41.100000,29.000000")),
                    not(containsString("Ev sokağı")), not(containsString("rotaSil(" + r.getId())), not(containsString("/gpx")), not(containsString("data-bolum")))));
        }
        al(ben, "routes", ben).andExpect(jsonPath("$[0].rotaKoordinatlariJson").value(ROTA)).andExpect(jsonPath("$[0].uclariGizli").value(false));
        // Açık olması rotanın kendisine erişim vermez
        istek(get("/api/routes/" + r.getId()), yabanci).andExpect(status().isForbidden());

        istek(post("/api/users/" + yabanci.getId() + "/block"), ben).andExpect(status().isOk());
        al(ben, "routes", yabanci, 404);
    }

    @Test
    void istatistikleriPremiumOlmayanDaGorurSahibininUyeligiBitinceKapanir() throws Exception {
        Kullanici ben = premium(), yabanci = kullanici(false);
        aktiviteler.save(Aktivite.builder().kullanici(ben).baslik("Uzun tur").aktiviteTuru(AktiviteTuru.CYCLING).mesafeKm(37.5).sureSaniye(5400).sureDakika(90)
                .rotaKoordinatlariJson(ROTA).baslamaZamani(LocalDateTime.now()).tamamlanmaZamani(LocalDateTime.now()).build());
        sec(ben, "STATISTICS", "PUBLIC");
        al(ben, "statistics", yabanci).andExpect(jsonPath("$.veri.enUzunMesafeKm").value(37.5));
        sayfa(ben, yabanci).andExpect(content().string(allOf(containsString("data-tab=\"stats\""), containsString("Kişisel rekorlar"), not(containsString("data-bolum")))));
        al(ben, "activities", yabanci).andExpect(jsonPath("$", hasSize(0)));

        Kullanici k = kullanicilar.findById(ben.getId()).orElseThrow();
        k.setPremiumBitis(LocalDateTime.now().minusMinutes(1));
        kullanicilar.save(k);
        al(ben, "statistics", yabanci).andExpect(jsonPath("$.veri").value(nullValue()));
        sayfa(ben, yabanci).andExpect(content().string(not(containsString("data-tab=\"stats\""))));
        al(ben, "statistics", ben).andExpect(jsonPath("$.veri").value(nullValue()));
        istek(get("/profile"), ben).andExpect(content().string(allOf(containsString("Gelişmiş istatistikler"), not(containsString("data-bolum=\"STATISTICS\"")), containsString("data-bolum=\"ROUTES\""))));
    }

    @Test
    void eksikYaDaGirissizSecimReddedilirSecimYedegeYazilir() throws Exception {
        Kullanici ben = kullanici(false);
        for (String govde : new String[]{"{\"gorunurluk\":\"PUBLIC\"}", "{\"bolum\":\"ROUTES\"}", "{\"bolum\":\"HEPSI\",\"gorunurluk\":\"PUBLIC\"}"}) {
            istek(put("/api/users/me/profile-visibility").contentType(MediaType.APPLICATION_JSON).content(govde), ben).andExpect(status().isBadRequest());
        }
        istek(put("/api/users/me/profile-visibility").contentType(MediaType.APPLICATION_JSON).content("{\"bolum\":\"ROUTES\",\"gorunurluk\":\"PUBLIC\"}"), null)
                .andExpect(status().isUnauthorized());
        sec(ben, "ROUTES", "FOLLOWERS");
        String satir = yedek.sqlDokumuUret().lines().filter(l -> l.startsWith("INSERT INTO `users`") && l.contains("'" + ben.getKullaniciAdi() + "'")).findFirst().orElseThrow();
        assertTrue(satir.contains("'PRIVATE', 'PUBLIC', 'PUBLIC', 'FOLLOWERS', 'PRIVATE')"), satir);
    }

    private Kullanici premium() {
        return kullanici(true);
    }

    private Kullanici kullanici(boolean premium) {
        String ad = "p" + UUID.randomUUID().toString().substring(0, 12);
        return kullanicilar.save(Kullanici.builder().kullaniciAdi(ad).adSoyad("Üye " + ad).email(ad + "@test.com").sifre("x")
                .premiumBitis(premium ? LocalDateTime.now().plusDays(5) : null).build());
    }

    private Rota rota(Kullanici k, String baslik) {
        return rotalar.save(Rota.builder().kullanici(k).baslik(baslik).aciklama("Gizli not").aktiviteTuru(AktiviteTuru.CYCLING).mesafeKm(14.0).tahminiDakika(42)
                .baslangicKonumAdi("Ev sokağı").bitisKonumAdi("İş").baslangicLat(41.1).baslangicLng(29.0).bitisLat(41.2).bitisLng(29.1).rotaKoordinatlariJson(ROTA).build());
    }

    /** İlk kişi organizatördür */
    private GrupEtkinligi etkinlik(String baslik, EtkinlikDurumu durum, Kullanici... uyeler) {
        boolean planli = durum == EtkinlikDurumu.PLANNED;
        return etkinlikler.save(GrupEtkinligi.builder().rota(rota(uyeler[0], "Rota")).organizator(uyeler[0]).baslik(baslik).aktiviteTuru(AktiviteTuru.CYCLING)
                .etkinlikTarihi(LocalDate.now().plusDays(planli ? 1 : 0)).etkinlikSaati(planli ? LocalTime.NOON : LocalTime.MIDNIGHT)
                .durum(durum).baslamaZamani(planli ? null : LocalDateTime.now())
                .katilimcilar(new ArrayList<>(Stream.of(uyeler).map(AktiviteKatilimcisi::of).toList())).build());
    }

    private void sec(Kullanici k, String bolum, String secim) throws Exception {
        istek(put("/api/users/me/profile-visibility").contentType(MediaType.APPLICATION_JSON)
                .content("{\"bolum\":\"" + bolum + "\",\"gorunurluk\":\"" + secim + "\"}"), k).andExpect(status().isOk());
    }

    private ResultActions al(Kullanici sahip, String ne, Kullanici bakan) throws Exception {
        return al(sahip, ne, bakan, 200);
    }

    private ResultActions al(Kullanici sahip, String ne, Kullanici bakan, int durum) throws Exception {
        return istek(get("/api/users/" + sahip.getId() + "/" + ne), bakan).andExpect(status().is(durum));
    }

    private ResultActions sayfa(Kullanici sahip, Kullanici bakan) throws Exception {
        return istek(get("/users/" + sahip.getKullaniciAdi()), bakan).andExpect(status().isOk());
    }

    private ResultActions istek(MockHttpServletRequestBuilder istek, Kullanici k) throws Exception {
        return mvc.perform(k == null ? istek : istek.header("Authorization", "Bearer " + tokenler.uret(k, false)));
    }
}
