package com.ramazan.keepup;

import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.*;
import com.ramazan.keepup.service.GrupEtkinligiService;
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

/** Gruptan ayrılma: etkinlik başlamadan, sürerken ve bittikten sonra */
@SpringBootTest
@TestPropertySource(properties = "keepup.upload-dir=target/test-uploads")
class GruptanAyrilmaTests {

    @Autowired WebApplicationContext baglam;
    @Autowired KullaniciRepository kullanicilar;
    @Autowired RotaRepository rotalar;
    @Autowired GrupEtkinligiRepository etkinlikler;
    @Autowired AktiviteRepository aktiviteler;
    @Autowired ChatMesajiRepository mesajlar;
    @Autowired GrupEtkinligiService servis;
    @Autowired TokenService tokenler;
    MockMvc mvc;

    @BeforeEach
    void kur() {
        mvc = MockMvcBuilders.webAppContextSetup(baglam).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    @Test
    void bittiktenSonraAyrilaninGecmisiKalirSohbetiKapanir() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.COMPLETED, dost, ben);
        Aktivite a = aktivite(e, ben);
        ayril(e, ben).andExpect(status().isOk()).andExpect(jsonPath("$.etkinlikSilindi").value(false));

        assertTrue(aktiviteler.existsById(a.getId()));
        istek(get("/api/events/" + e.getId() + "/messages"), ben).andExpect(status().isForbidden());
        istek(get("/api/users/" + ben.getId() + "/events"), ben).andExpect(jsonPath("$", hasSize(0)));
        istek(get("/api/activities/my"), ben).andExpect(jsonPath("$.veri", hasSize(1)));
    }

    @Test
    void surerkenAyrilaninKonumuHemenKaybolur() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben);
        String yol = "/api/events/" + e.getId() + "/live-locations", konum = "{\"lat\":41.1,\"lng\":29.0}";
        istek(post(yol).contentType(MediaType.APPLICATION_JSON).content(konum), ben).andExpect(status().isOk());
        istek(get(yol), dost).andExpect(jsonPath("$.veri", hasSize(1)));

        ayril(e, ben).andExpect(status().isOk());
        istek(get(yol), dost).andExpect(jsonPath("$.veri", hasSize(0)));
        istek(post(yol).contentType(MediaType.APPLICATION_JSON).content(konum), ben).andExpect(status().isForbidden());
        istek(get("/api/events/" + e.getId() + "/status"), ben).andExpect(jsonPath("$.katilimciMi").value(false));
    }

    @Test
    void bitirenAyrilincaYoldakininEtkinligiKapanmaz() {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.ACTIVE, dost, ben);
        aktivite(e, ben);
        servis.etkinliktenAyril(e.getId(), ben);
        assertEquals(EtkinlikDurumu.ACTIVE, servis.durumuGuncelle(oku(e)).getDurum());
        aktivite(e, dost);
        assertEquals(EtkinlikDurumu.COMPLETED, servis.durumuGuncelle(oku(e)).getDurum());
    }

    @Test
    void organizatorAyrilincaSiradakiKatilimciOrganizatorOlur() throws Exception {
        Kullanici ben = kullanici(), askida = kullanici(), dost = kullanici();
        askida.setAskiyaAlinmaZamani(LocalDateTime.now());
        kullanicilar.save(askida);
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.PLANNED, ben, askida, dost);
        ayril(e, ben).andExpect(status().isOk());

        GrupEtkinligi sonra = oku(e);
        assertTrue(sonra.organizatorMu(dost));
        assertFalse(sonra.katilimciMi(ben));
        istek(get("/api/events/" + e.getId() + "/messages"), dost)
                .andExpect(jsonPath("$[*].icerik", hasItem("Etkinliğin yeni organizatörü: " + dost.getAdSoyad())));
        istek(post("/api/events/" + e.getId() + "/start"), ben).andExpect(status().isForbidden());
        istek(post("/api/events/" + e.getId() + "/start"), dost).andExpect(status().isOk());
    }

    @Test
    void bitmisEtkinliginOrganizatoruAyrilincaOrganizatorDegismez() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.COMPLETED, ben, dost);
        ayril(e, ben).andExpect(status().isOk());
        assertTrue(oku(e).organizatorMu(ben));
        assertFalse(oku(e).katilimciMi(ben));
    }

    @Test
    void sonKisiAyrilincaEtkinlikSilinirAktivitelerKalir() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.COMPLETED, ben, dost);
        Aktivite benim = aktivite(e, ben), onun = aktivite(e, dost);
        ayril(e, dost).andExpect(jsonPath("$.etkinlikSilindi").value(false));
        ayril(e, ben).andExpect(status().isOk()).andExpect(jsonPath("$.etkinlikSilindi").value(true));

        assertFalse(etkinlikler.existsById(e.getId()));
        assertTrue(mesajlar.findByGrupEtkinligiIdOrderByGonderilmeZamaniAsc(e.getId()).isEmpty());
        assertTrue(aktiviteler.existsById(benim.getId()));
        assertTrue(aktiviteler.existsById(onun.getId()));
    }

    @Test
    void yabanciAyrilmaIstegiyleEtkinligiEtkileyemez() throws Exception {
        Kullanici sahip = kullanici(), yabanci = kullanici();
        GrupEtkinligi e = etkinlik(EtkinlikDurumu.PLANNED, sahip);
        ayril(e, yabanci).andExpect(status().isOk()).andExpect(jsonPath("$.etkinlikSilindi").value(false));
        assertEquals(1, oku(e).getKatilimciSayisi());
        mvc.perform(post("/api/events/" + e.getId() + "/leave")).andExpect(status().isUnauthorized());
    }

    @Test
    void dugmeHerDurumdaUcSayfadaDaVar() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici(), yabanci = kullanici();
        for (EtkinlikDurumu durum : EtkinlikDurumu.values()) {
            GrupEtkinligi e = etkinlik(durum, ben, dost);
            for (Kullanici k : List.of(ben, dost)) {
                // İptal edilen etkinliğin canlı takip sayfası açılmaz
                for (String sayfa : durum == EtkinlikDurumu.CANCELLED ? List.of("/events/", "/chat/") : List.of("/events/", "/chat/", "/live/")) {
                    istek(get(sayfa + e.getId()), k).andExpect(status().isOk()).andExpect(content().string(allOf(
                            containsString("id=\"ayrilBtn\""), containsString("data-organizator=\"" + (k == ben) + "\""))));
                }
            }
            istek(get("/events/" + e.getId()), yabanci).andExpect(content().string(not(containsString("id=\"ayrilBtn\""))));
        }
    }

    private Kullanici kullanici() {
        String ad = "g" + UUID.randomUUID().toString().substring(0, 12);
        return kullanicilar.save(Kullanici.builder().kullaniciAdi(ad).adSoyad("Üye " + ad).email(ad + "@test.com").sifre("x").build());
    }

    /** İlk kişi organizatördür */
    private GrupEtkinligi etkinlik(EtkinlikDurumu durum, Kullanici... uyeler) {
        Rota rota = rotalar.save(Rota.builder().kullanici(uyeler[0]).baslik("Tur").aktiviteTuru(AktiviteTuru.CYCLING)
                .rotaKoordinatlariJson("[[41.1,29.0],[41.2,29.1]]").build());
        boolean planli = durum == EtkinlikDurumu.PLANNED;
        return etkinlikler.save(GrupEtkinligi.builder().rota(rota).organizator(uyeler[0]).baslik("Pazar turu").aktiviteTuru(AktiviteTuru.CYCLING)
                .etkinlikTarihi(LocalDate.now().plusDays(planli ? 1 : 0)).etkinlikSaati(planli ? LocalTime.NOON : LocalTime.MIDNIGHT)
                .durum(durum).baslamaZamani(planli ? null : LocalDateTime.now())
                .katilimcilar(new ArrayList<>(Stream.of(uyeler).map(AktiviteKatilimcisi::of).toList())).build());
    }

    private Aktivite aktivite(GrupEtkinligi e, Kullanici k) {
        return aktiviteler.save(Aktivite.builder().kullanici(k).grupEtkinligi(e).baslik("Bitti").aktiviteTuru(AktiviteTuru.CYCLING).build());
    }

    private GrupEtkinligi oku(GrupEtkinligi e) {
        return etkinlikler.findById(e.getId()).orElseThrow();
    }

    private ResultActions ayril(GrupEtkinligi e, Kullanici k) throws Exception {
        return istek(post("/api/events/" + e.getId() + "/leave"), k);
    }

    private ResultActions istek(MockHttpServletRequestBuilder istek, Kullanici k) throws Exception {
        return mvc.perform(istek.header("Authorization", "Bearer " + tokenler.uret(k, false)));
    }
}
