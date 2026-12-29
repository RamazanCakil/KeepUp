package com.ramazan.keepup;

import com.ramazan.keepup.config.TokenService;
import com.ramazan.keepup.model.*;
import com.ramazan.keepup.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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

/** Paylaşılmış rotanın silinmesi: etkinliklere ve katılanlara ne olur */
@SpringBootTest
@TestPropertySource(properties = "keepup.upload-dir=target/test-uploads")
class RotaSilmeTests {

    @Autowired WebApplicationContext baglam;
    @Autowired KullaniciRepository kullanicilar;
    @Autowired RotaRepository rotalar;
    @Autowired GrupEtkinligiRepository etkinlikler;
    @Autowired AktiviteRepository aktiviteler;
    @Autowired TokenService tokenler;
    MockMvc mvc;

    @BeforeEach
    void kur() {
        mvc = MockMvcBuilders.webAppContextSetup(baglam).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    @Test
    void paylasilmamisRotaSilinirAktivitesiKalir() throws Exception {
        Kullanici ben = kullanici();
        Rota r = rota(ben);
        Aktivite a = aktiviteler.save(Aktivite.builder().kullanici(ben).rota(r).baslik("Tek").aktiviteTuru(AktiviteTuru.CYCLING).build());
        ozet(r, ben).andExpect(jsonPath("$.aciklama").value("Rota kalıcı olarak silinir, geri alınamaz."));
        sil(r, ben).andExpect(status().isOk());
        assertFalse(rotalar.existsById(r.getId()));
        assertTrue(aktiviteler.existsById(a.getId()));
    }

    @Test
    void baslamamisEtkinlikIptalOlurKatilanaHaberGider() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        Rota r = rota(ben);
        GrupEtkinligi e = etkinlik(r, EtkinlikDurumu.PLANNED, ben, dost);
        ozet(r, ben).andExpect(jsonPath("$.aciklama", containsString("1 etkinlik iptal edilir")));
        sil(r, ben).andExpect(status().isOk());

        assertEquals(EtkinlikDurumu.CANCELLED, etkinlikler.findById(e.getId()).orElseThrow().getDurum());
        istek(get("/api/events/" + e.getId() + "/messages"), dost)
                .andExpect(jsonPath("$[*].icerik", hasItem("❌ Organizatör etkinliği iptal etti.")));
        istek(get("/api/routes"), ben).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void kimseninKatilmadigiEtkinlikRotaylaSilinir() throws Exception {
        Kullanici ben = kullanici();
        Rota r = rota(ben);
        GrupEtkinligi e = etkinlik(r, EtkinlikDurumu.PLANNED, ben);
        ozet(r, ben).andExpect(jsonPath("$.aciklama", containsString("başka kimsenin katılmadığı 1 etkinlik")));
        sil(r, ben).andExpect(status().isOk());
        assertFalse(etkinlikler.existsById(e.getId()));
        assertFalse(rotalar.existsById(r.getId()));
    }

    @Test
    void bitenEtkinlikKatilanlarIcinKalirHerYerdeListedenKalkar() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        Rota r = rota(ben);
        GrupEtkinligi e = etkinlik(r, EtkinlikDurumu.COMPLETED, ben, dost);
        Aktivite a = aktiviteler.save(Aktivite.builder().kullanici(dost).rota(r).grupEtkinligi(e).baslik("Bitti").aktiviteTuru(AktiviteTuru.CYCLING).build());
        istek(get("/api/events"), dost).andExpect(jsonPath("$[*].id", hasItem(e.getId().intValue())));
        sil(r, ben).andExpect(status().isOk());

        istek(get("/api/events"), dost).andExpect(status().isOk()).andExpect(jsonPath("$[*].id", not(hasItem(e.getId().intValue()))));
        istek(get("/events/" + e.getId()), dost).andExpect(status().isOk());
        istek(get("/chat/" + e.getId()), dost).andExpect(status().isOk());
        istek(get("/api/activities/my"), dost).andExpect(jsonPath("$.veri", hasSize(1)));
        // Silinen rota yeniden açılamaz, paylaşılamaz, ikinci kez silinemez
        istek(get("/api/routes/" + r.getId()), ben).andExpect(status().isNotFound());
        istek(get("/routes/" + r.getId() + "/share"), ben).andExpect(status().isNotFound());
        sil(r, ben).andExpect(status().isNotFound());

        // Son kişi de ayrılınca rotanın kaydı da kalkar
        istek(post("/api/events/" + e.getId() + "/leave"), dost).andExpect(status().isOk());
        istek(post("/api/events/" + e.getId() + "/leave"), ben).andExpect(status().isOk());
        assertFalse(rotalar.existsById(r.getId()));
        assertTrue(aktiviteler.existsById(a.getId()));
    }

    @Test
    void surenVeDevredilenEtkinlikDevamEder() throws Exception {
        Kullanici ben = kullanici(), dost = kullanici();
        Rota r = rota(ben);
        GrupEtkinligi suren = etkinlik(r, EtkinlikDurumu.ACTIVE, ben, dost), devredilen = etkinlik(r, EtkinlikDurumu.PLANNED, dost);
        ozet(r, ben).andExpect(jsonPath("$.aciklama", allOf(containsString("yarıda kesilmez"), containsString("devam eder"))));
        sil(r, ben).andExpect(status().isOk());
        assertEquals(EtkinlikDurumu.ACTIVE, etkinlikler.findById(suren.getId()).orElseThrow().getDurum());
        assertEquals(EtkinlikDurumu.PLANNED, etkinlikler.findById(devredilen.getId()).orElseThrow().getDurum());
        istek(get("/live/" + suren.getId()), dost).andExpect(status().isOk());
        istek(get("/api/events"), dost).andExpect(jsonPath("$[*].id", hasItem(devredilen.getId().intValue())));
    }

    @Test
    void baskasininRotasiSilinemez() throws Exception {
        Kullanici ben = kullanici(), yabanci = kullanici();
        Rota r = rota(ben);
        ozet(r, yabanci).andExpect(status().isForbidden());
        sil(r, yabanci).andExpect(status().isForbidden());
        assertTrue(rotalar.existsById(r.getId()));
    }

    private Kullanici kullanici() {
        String ad = "r" + UUID.randomUUID().toString().substring(0, 12);
        return kullanicilar.save(Kullanici.builder().kullaniciAdi(ad).adSoyad("Üye " + ad).email(ad + "@test.com").sifre("x").build());
    }

    private Rota rota(Kullanici sahip) {
        return rotalar.save(Rota.builder().kullanici(sahip).baslik("Tur").aktiviteTuru(AktiviteTuru.CYCLING)
                .rotaKoordinatlariJson("[[41.1,29.0],[41.2,29.1]]").build());
    }

    /** İlk kişi organizatördür */
    private GrupEtkinligi etkinlik(Rota rota, EtkinlikDurumu durum, Kullanici... uyeler) {
        boolean planli = durum == EtkinlikDurumu.PLANNED;
        return etkinlikler.save(GrupEtkinligi.builder().rota(rota).organizator(uyeler[0]).baslik("Pazar turu").aktiviteTuru(AktiviteTuru.CYCLING)
                .etkinlikTarihi(LocalDate.now().plusDays(planli ? 1 : 0)).etkinlikSaati(planli ? LocalTime.NOON : LocalTime.MIDNIGHT)
                .durum(durum).baslamaZamani(planli ? null : LocalDateTime.now())
                .katilimcilar(new ArrayList<>(Stream.of(uyeler).map(AktiviteKatilimcisi::of).toList())).build());
    }

    private ResultActions ozet(Rota r, Kullanici k) throws Exception {
        return istek(get("/api/routes/" + r.getId() + "/deletion"), k);
    }

    private ResultActions sil(Rota r, Kullanici k) throws Exception {
        return istek(delete("/api/routes/" + r.getId()), k);
    }

    private ResultActions istek(MockHttpServletRequestBuilder istek, Kullanici k) throws Exception {
        return mvc.perform(istek.header("Authorization", "Bearer " + tokenler.uret(k, false)));
    }
}
